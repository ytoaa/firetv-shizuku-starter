# Fire TV Shizuku Starter

A standalone Android/Fire TV diagnostic MVP for investigating local ADB connectivity on legacy Fire OS devices.

## Why this exists

On a Fire OS 7 / Android 9 device, local ADB on `127.0.0.1:5555` was observed to remain available after reboot, while Shizuku's built-in starter failed with `EOFException`. Starting Shizuku through external ADB worked in the same environment. A listening TCP port therefore does not prove that the local Shizuku-start path is usable.

This app provides repeatable diagnostics:

1. **Run TCP connectivity probe** reports `CONNECTED`, `REFUSED`, `TIMEOUT`, or `ERROR` for `127.0.0.1:5555`.
2. **Probe ADB handshake** opens a fresh socket, sends one protocol-level ADB `CNXN` packet, and classifies only the first response as `CNXN (authenticated)`, `AUTH (authorization needed)`, `FAIL`, `EOF`, `TIMEOUT`, or `ERROR`.
3. **Compare loopback, device, and Mac relay** sends that same `CNXN` probe to `127.0.0.1:5555`, the visibly labeled diagnostic-only test address `100.64.1.95:5555`, and a Mac LAN relay at `192.168.0.111:37655`. The LAN address is used because Fire TV-to-Mac traffic on the Mac Tailscale address times out, while direct LAN connectivity is verified. The relay must be started separately and forward bytes byte-for-byte to `100.64.1.95:5555`; the app reports TCP status and the first ADB outcome for each.

`CONNECTED` proves only transport: the TCP listener accepted a socket. It does **not** prove that the peer speaks ADB, that ADB authorization succeeded, or that Shizuku can start. The handshake result is the stronger protocol diagnostic, but it is still not a Shizuku launcher.

## Scope and security boundaries

- This is an honest diagnostic foundation, not a Shizuku starter and not a workaround claim.
- The handshake sends `CNXN` only. It does **not** attempt authentication or authorization.
- It does **not** copy or ship ADB keys, generate/export/use an ADB private key, execute `adb` or Shizuku, request root, or alter system settings.
- Both diagnostics run on a background executor with a short timeout and close their socket when finished.
- A first `CNXN` response indicates the peer accepted the protocol connection; it is not evidence that this app can launch a privileged service.
- The Tailscale and Mac relay addresses are fixed diagnostic labels, not a production workaround or configurable service endpoint.
- The Mac relay is diagnostic-only: it must not generate, inspect, alter, authenticate, or respond to ADB messages. Stop it after the comparison.

## Build

Requires a current Android SDK and JDK supported by Android Gradle Plugin 8.5.2.

```bash
./gradlew --no-daemon testDebugUnitTest lintDebug assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`.
