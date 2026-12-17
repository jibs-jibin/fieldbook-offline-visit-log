# Fieldbook

A small Android field log that saves shop visits on the device first. Kotlin, Android Views and SQLite keep the runtime dependency footprint small.

## Run

Install Android Studio with Android SDK Platform 34, build tools and platform tools. Use JDK 17 or newer. Start an Android emulator or connect a device with USB debugging enabled. Set `ANDROID_HOME` to the SDK directory.

On Windows, from the repository root run

```powershell
.\run.ps1
```

This builds, installs and launches the app on the connected device. On macOS or Linux, run `./run.sh` with `adb` on your PATH.

## Try it

1. Tap **Log a visit**, enter a shop, choose an outcome and save.
2. The visit appears immediately as pending. The local stub deliberately fails its first delivery, then succeeds after the retry delay.
3. Close and reopen the app. The visit remains in the list. Pending visits resume syncing when the app opens.

## How it works

SQLite stores each visit and its sync state in one row. A foreground worker checks for due visits every second. Failed attempts persist an exponentially increasing delay, capped at 320 seconds. The local endpoint uses the visit UUID as an idempotency key and records receipt and sync status in a transaction. No network or account is required. Today is calculated in the device's local time zone.

The worker runs while the app is visible. Android may stop it in the background. Queued visits remain on disk and are retried on the next launch. Uninstalling the app or clearing its data deletes the local database.

## Verify

```sh
./gradlew :app:testDebugUnitTest
```

On Windows use `.\gradlew.bat :app:testDebugUnitTest`. Unit tests cover retry timing, the backoff cap and a failed delivery followed by a successful retry.

## What I'd do next

Replace the foreground timer with WorkManager and a real authenticated endpoint. Preserve UUID idempotency and add an instrumented test for process death during delivery. This would allow reliable background retries under Android's scheduling constraints.
