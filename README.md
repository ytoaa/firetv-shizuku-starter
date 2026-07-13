# Fire TV Shizuku Starter

A standalone Android/Fire TV diagnostic MVP for investigating local ADB connectivity on legacy Fire OS devices.

## Why this exists

On a Fire OS 7 / Android 9 device, local ADB on `127.0.0.1:5555` was observed to remain available after reboot, while Shizuku's built-in starter failed with `EOFException`. Starting Shizuku through external ADB worked in the same environment. A listening TCP port therefore does not prove that the local Shizuku-start path is usable.

This app provides a small, repeatable connectivity probe to make that distinction visible. It reports `CONNECTED`, `REFUSED`, `TIMEOUT`, or `ERROR`, including the exception class and message.

## Scope and security boundaries

- This is an honest diagnostic foundation, not a Shizuku starter and not a workaround claim.
- It does **not** perform ADB authentication, copy or ship ADB keys, execute `adb` or Shizuku, request root, or alter system settings.
- The probe only attempts a TCP connection to `127.0.0.1:5555` with a short timeout, on a background executor.
- A successful socket connection means only that TCP accepted a connection; it does not prove ADB protocol compatibility, authentication, or Shizuku startup.

## Build

Requires a current Android SDK and JDK supported by Android Gradle Plugin 8.5.2.

```bash
./gradlew --no-daemon testDebugUnitTest lintDebug assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`.
