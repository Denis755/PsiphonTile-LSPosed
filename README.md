# Psiphon Tile (LSPosed)

An LSPosed module that adds a Psiphon tile to the Quick Settings panel (HyperOS, MIUI, stock Android), like regular VPN apps have. Tapping the tile turns the VPN on and off without opening the app. Psiphon itself is not modified: it keeps its original signature and updates as usual.

## How it works

- The hook runs only inside Psiphon. Enable the module in LSPosed for Psiphon only; there is no need to select the System Framework.
- If Psiphon is running, the tile sends it a command and the panel stays open.
- If Psiphon is not running, the tile opens Psiphon's launcher activity with a custom action. Psiphon closes it on its own without showing any UI, and the hook starts the VPN at that moment. The panel collapses in this case.
- Commands are protected by a `signature`-level permission, so only the module itself can control Psiphon through it.
- The VPN starts with the settings Psiphon saved on its last connection, so you need to connect once from the app itself.

The module looks for an app with the `ca.psiphon.library.PsiphonVpnService` service (Psiphon 4) and is not tied to a package name. Tested on Psiphon 2.5.21 (`com.psiphon3.subscription`), including builds patched with Morphe.

## Installation

1. Install the APK from [Releases](../../releases).
2. Enable the module in LSPosed and select only Psiphon.
3. Force-stop Psiphon in Android app settings.
4. Connect once from Psiphon, then add the tile to Quick Settings (pencil icon → drag the Psiphon tile).

## Building

Requires JDK 17+ and Python 3. No Android SDK is needed: the code is compiled against API stubs in `dev/stubs`, and apktool, r8 and uber-apk-signer are downloaded into `tools/`.

```
python build.py
```

Output: `out/PsiphonTile-LSPosed.apk`, signed with the key in `keystore/` (created on the first build).
