# Aidlab Android example

This Compose app scans for Aidlab devices, connects to a selected address
and displays live measurements and events. It uses the connected device’s
capabilities to select the channels for live streaming and offline recording.
Disconnecting leaves offline recording in place.

For answers to common questions about Aidlab, visit our [developer portal](https://www.aidlab.com/developer).

## Technical overview

- Requires Android 12+ (API level 31+)
- compileSdk 37, targetSdk 36
- Uses `com.aidlab:sdk:3.0.0` by default
- Works with recent Android Studio versions (e.g., 2025.1.2+)

## Build

Open this repository directly in Android Studio or run `./gradlew build`.

When developing the SDK from the Aidlab SDK monorepo, explicitly use the
adjacent SDK sources with the following command.

```bash
./gradlew -PuseLocalAidlabSdk=true build
```
