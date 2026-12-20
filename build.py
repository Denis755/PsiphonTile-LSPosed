import os
import secrets
import shutil
import struct
import subprocess
import sys
import urllib.request
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent
TOOLS = ROOT / "tools"
WORK = ROOT / "work"
OUT = ROOT / "out"
KEYSTORE_DIR = ROOT / "keystore"

JARS = {
    "apktool_3.0.3.jar": "https://github.com/iBotPeaches/Apktool/releases/download/v3.0.3/apktool_3.0.3.jar",
    "uber-apk-signer-1.3.0.jar": "https://github.com/patrickfav/uber-apk-signer/releases/download/v1.3.0/uber-apk-signer-1.3.0.jar",
    "r8-8.13.25.jar": "https://dl.google.com/android/maven2/com/android/tools/r8/8.13.25/r8-8.13.25.jar",
}


def run(cmd, capture=False):
    result = subprocess.run(cmd, text=True, encoding="utf-8", errors="replace",
                            stdout=subprocess.PIPE if capture else None,
                            stderr=subprocess.STDOUT if capture else None)
    if result.returncode != 0:
        if capture and result.stdout:
            print(result.stdout)
        sys.exit(f"command failed: {' '.join(map(str, cmd))}")
    return result


def tool(name):
    path = TOOLS / name
    if not path.is_file():
        TOOLS.mkdir(parents=True, exist_ok=True)
        print(f"[*] downloading {name}")
        urllib.request.urlretrieve(JARS[name], path)
    return path


def jdk():
    javac = shutil.which("javac")
    if not javac:
        sys.exit("javac not found: install a JDK 17+")
    bin_dir = Path(javac).resolve().parent
    return bin_dir / "javac", bin_dir / "java", bin_dir / "keytool", bin_dir.parent


def compile_dex(javac, java, java_home, dex_dir):
    stubs_out = WORK / "stubs"
    classes_out = WORK / "classes"
    for d in (stubs_out, classes_out, dex_dir):
        if d.exists():
            shutil.rmtree(d)
        d.mkdir(parents=True)
    stubs = [str(p) for p in (ROOT / "dev" / "stubs").rglob("*.java")]
    run([javac, "--release", "8", "-nowarn", "-Xlint:-options", "-d", str(stubs_out), *stubs])
    stubs_jar = WORK / "stubs.jar"
    with zipfile.ZipFile(stubs_jar, "w") as z:
        for p in stubs_out.rglob("*.class"):
            z.write(p, p.relative_to(stubs_out).as_posix())
    sources = [str(p) for p in (ROOT / "src").rglob("*.java")]
    run([javac, "--release", "8", "-nowarn", "-Xlint:-options", "-encoding", "UTF-8", "-cp", str(stubs_jar),
         "-d", str(classes_out), *sources])
    classes = [str(p) for p in classes_out.rglob("*.class")]
    run([java, "-cp", str(tool("r8-8.13.25.jar")), "com.android.tools.r8.D8", "--release", "--min-api", "26",
         "--lib", str(java_home), "--lib", str(stubs_jar), "--output", str(dex_dir), *classes])


def zip_align(src, dst):
    with zipfile.ZipFile(src) as zin, open(src, "rb") as fin, open(dst, "wb") as out:
        central = []
        for info in zin.infolist():
            fin.seek(info.header_offset)
            header = fin.read(30)
            name_len, extra_len = struct.unpack("<HH", header[26:30])
            fin.seek(info.header_offset + 30 + name_len + extra_len)
            raw = fin.read(info.compress_size)
            name = info.filename.encode("utf-8")
            offset = out.tell()
            extra = b""
            if info.compress_type == zipfile.ZIP_STORED:
                pad = (-(offset + 30 + len(name))) % 4
                if pad:
                    pad += 4 if pad < 4 else 0
                    extra = struct.pack("<HH", 0xD935, pad - 4) + b"\0" * (pad - 4)
            t = info.date_time
            dos_time = (t[3] << 11) | (t[4] << 5) | (t[5] // 2)
            dos_date = ((max(t[0], 1980) - 1980) << 9) | (t[1] << 5) | t[2]
            out.write(struct.pack("<IHHHHHIIIHH", 0x04034B50, 20, 0, info.compress_type, dos_time, dos_date,
                                  info.CRC, len(raw), info.file_size, len(name), len(extra)))
            out.write(name + extra + raw)
            central.append((name, info, dos_time, dos_date, len(raw), offset))
        cd_start = out.tell()
        for name, info, dos_time, dos_date, csize, offset in central:
            out.write(struct.pack("<IHHHHHHIIIHHHHHII", 0x02014B50, 20, 20, 0, info.compress_type, dos_time,
                                  dos_date, info.CRC, csize, info.file_size, len(name), 0, 0, 0, 0,
                                  info.external_attr, offset))
            out.write(name)
        cd_size = out.tell() - cd_start
        out.write(struct.pack("<IHHHHIIH", 0x06054B50, 0, 0, len(central), len(central), cd_size, cd_start, 0))


def keystore(keytool):
    KEYSTORE_DIR.mkdir(parents=True, exist_ok=True)
    ks = KEYSTORE_DIR / "psiphon-tile-module.jks"
    pw_file = KEYSTORE_DIR / "password.txt"
    if ks.is_file() and pw_file.is_file():
        return ks, pw_file.read_text(encoding="utf-8").strip()
    password = secrets.token_hex(16)
    run([keytool, "-genkeypair", "-keystore", str(ks), "-storetype", "PKCS12", "-alias", "module",
         "-keyalg", "RSA", "-keysize", "4096", "-validity", "36500", "-storepass", password,
         "-keypass", password, "-dname", "CN=Psiphon Tile Module"], capture=True)
    pw_file.write_text(password, encoding="utf-8")
    return ks, password


def main():
    javac, java, keytool, java_home = jdk()
    WORK.mkdir(parents=True, exist_ok=True)
    OUT.mkdir(parents=True, exist_ok=True)
    dex_dir = WORK / "dex"
    print("[*] compiling module code")
    compile_dex(javac, java, java_home, dex_dir)

    project = WORK / "project"
    if project.exists():
        shutil.rmtree(project)
    shutil.copytree(ROOT / "project", project)
    unsigned = WORK / "unsigned.apk"
    print("[*] building resources with apktool")
    run([java, "-jar", str(tool("apktool_3.0.3.jar")), "b", "-f", "-o", str(unsigned), str(project)], capture=True)
    with zipfile.ZipFile(unsigned, "a", zipfile.ZIP_DEFLATED) as z:
        z.write(dex_dir / "classes.dex", "classes.dex")

    aligned = WORK / "aligned.apk"
    zip_align(unsigned, aligned)
    ks, password = keystore(keytool)
    signed_dir = WORK / "signed"
    if signed_dir.exists():
        shutil.rmtree(signed_dir)
    print("[*] signing")
    run([java, "-jar", str(tool("uber-apk-signer-1.3.0.jar")), "-a", str(aligned), "-o", str(signed_dir),
         "--ks", str(ks), "--ksAlias", "module", "--ksPass", password, "--ksKeyPass", password,
         "--skipZipAlign"], capture=True)
    produced = next(signed_dir.glob("*.apk"))
    output = OUT / "PsiphonTile-LSPosed.apk"
    shutil.move(str(produced), output)
    print(f"[*] done: {output}")


if __name__ == "__main__":
    main()
