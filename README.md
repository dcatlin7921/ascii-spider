# ASCII Spider · Android live wallpaper

**[Download the signed APK for Android](https://github.com/dcatlin7921/ascii-spider/releases/download/v1.0.1/ASCII-Spider-1.0.1.apk)** · [Release notes and SHA-256](https://github.com/dcatlin7921/ascii-spider/releases/tag/v1.0.1) · [Build from source](#build)

An offline Android live wallpaper drawn from thousands of tiny characters. Eight jointed legs carry a glowing jumping spider between short runs and curious pauses. Its silk stays anchored at takeoff. After a jump, three quick bites send out rings of sparks and leave branching red marks that fade.

Jesse C. Hale designed and developed the [original ASCII Jumping Spider](https://github.com/JesseCHale/HaleHound-ASCII-Jumping-Spider). [dcatlin7921](https://github.com/dcatlin7921) adapted it for Android. This independent version runs offline and requests no Android permissions.

<img src="app/src/main/res/drawable-nodpi/spider_preview.png" width="324" alt="An amber, crimson and emerald spider rendered in punctuation on a black background">

## Set the wallpaper

You need Android 8.0 or newer, live wallpaper support and OpenGL ES 3.0.

1. Download [`ASCII-Spider-1.0.1.apk`](https://github.com/dcatlin7921/ascii-spider/releases/download/v1.0.1/ASCII-Spider-1.0.1.apk) and open it on your phone. If Android asks, allow installation from the app you used to open the file. You can turn this off again after installation.
2. Open **ASCII Spider** and choose a mode. Try the gestures in the preview without adding to your wallpaper statistics.
3. Tap **Set wallpaper** and confirm the destination in Android’s picker.

- **Auto Hunt** starts by default. The spider skitters, pauses and jumps on its own.
- **Stalker** follows a drag for up to six seconds. Without input it prowls without leaping.
- **Tap** in either mode to aim a jump. Near an edge the spider lands at the closest safe position. If it is already in flight, it remembers the latest tap for after its retreat.

Launchers can reserve taps or swipes, including double-tap to lock. Try gestures directly in the app preview. The preview uses its own spider and records no statistics. The applied wallpaper shares one simulation across visible displays and pauses when hidden or asleep.

**Layout** stores size, position, cutout handling and black areas independently for cover and inner screens. The editor simulates both shapes. A short-to-long side ratio of at least 0.70 selects the inner profile on the actual display. **Settings** includes colours, fur detail, motion, battery limits and statistics. Reduce motion slows the spider and removes the jump zoom and shake. The default redraw cap is 30 fps.

## Privacy and permissions

The app uses no network access, camera, ads or analytics. Android restricts wallpaper binding to the system. Depending on your Android backup and transfer settings, your wallpaper preferences and lifetime counters can follow you to another device.

You can export counters as JSON in **Settings**. Diagnostics also include the app and Android versions, device model, settings, screen sizes and frame timings. Version 1.0.1 creates reports in private cache storage. Choose a recipient in the Android share sheet to grant temporary read access to that file. Updating leaves any reports previously created by 1.0.0 in its app-specific external folder.

## Verify your download

Version 1.0.1 updates the signed 1.0.0 installation of `com.dave.asciispider` in place. Keep the existing app installed to retain your settings and counters. Download [SHA256SUMS](https://github.com/dcatlin7921/ascii-spider/releases/download/v1.0.1/SHA256SUMS) beside the APK. On Linux, use the following commands with Android SDK Build Tools on your path.

```sh
sha256sum -c SHA256SUMS
apksigner verify --verbose --print-certs ASCII-Spider-1.0.1.apk
```

The signing certificate’s SHA-256 fingerprint is `eb816aa30cb97b8a47ce3fe100f9d19857a3febebbb70474250dbee5d849c173`. For security concerns, see [private reporting](SECURITY.md).

## How it works

The Android interface, EGL lifecycle and glyph renderer build on [ASCII Eye](https://github.com/dcatlin7921/ascii-eye) and [ASCII Spruce](https://github.com/dcatlin7921/ascii-spruce). The native renderer batches the spider and ground effects in one OpenGL draw. The simulation uses a 60 Hz clock, independent of the display cap. Adaptations for narrow screens include safe landing bounds, leg spacing during pivots and a local glow at impact.

## Build

Install JDK 17, Android SDK Platform 36 and Build Tools 36.0.0. Set `ANDROID_HOME` to your SDK directory. The included wrapper uses Gradle 9.4.1 with a pinned distribution checksum. The Android Gradle Plugin version is 9.2.1. The first build needs access to the dependency repositories.

```sh
git clone --branch v1.0.1 https://github.com/dcatlin7921/ascii-spider.git
cd ascii-spider
export ANDROID_HOME="$HOME/Android/Sdk"
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleRelease :app:lintRelease
```

The test APK is `app/build/outputs/apk/debug/app-debug.apk`. The unsigned release is `app/build/outputs/apk/release/app-release-unsigned.apk`. Sign personal builds with your own key outside the checkout. Android requires the original signer for updates. Use an emulator or a different application ID to test a build signed with another key alongside the published app.

The icons and picker thumbnail are included. To regenerate them, run `tools/make-art` with JDK 17 and ImageMagick.

### Prompts for a coding assistant

**Build a test APK**

> Check JDK 17, Android SDK 36 and Build Tools 36.0.0 for ASCII Spider. Use this repository’s Gradle wrapper to run unit tests and build a debug APK. Show me the output path and how to test it on an emulator.

**Sign a personal release**

> Guide me through signing my own release of ASCII Spider using Android SDK Build Tools. Keep the key outside Git, use interactive password prompts and verify the package ID, alignment and certificate. Explain update compatibility before installation.

**Troubleshoot a build**

> Identify the first actionable error in my redacted Gradle output. Check the JDK, SDK path and dependency availability against this README. Suggest the smallest fix and a command that verifies it.

## License and credits

The [MIT License](LICENSE) covers Jesse C. Hale’s [original ASCII Jumping Spider](https://github.com/JesseCHale/HaleHound-ASCII-Jumping-Spider/tree/1740d56767e6c5e5b07f1491474f8d46f11c05fa) and dcatlin7921’s Android adaptation. The [original browser code](https://github.com/JesseCHale/HaleHound-ASCII-Jumping-Spider/blob/1740d56767e6c5e5b07f1491474f8d46f11c05fa/index.html) provided the basis for the spider anatomy, leg movement and strike effects. Keep the copyright and permission notice with copies or substantial portions of the software.

Both this repository and the [APK](https://github.com/dcatlin7921/ascii-spider/blob/v1.0.1/app/src/main/assets/LICENSE.txt) preserve Jesse C. Hale’s [2026 MIT notice](https://github.com/JesseCHale/HaleHound-ASCII-Jumping-Spider/blob/1740d56767e6c5e5b07f1491474f8d46f11c05fa/LICENSE) verbatim. **Settings → Help & credits** includes the [designer credits](app/src/main/assets/CREDITS.txt) and license text. The HaleHound™ name and branding belong to Jesse C. Hale. See his [trademark notice](https://github.com/JesseCHale/HaleHound-ASCII-Jumping-Spider/blob/1740d56767e6c5e5b07f1491474f8d46f11c05fa/TRADEMARK.md).

The APK includes [third-party library credits and versions](app/src/main/assets/THIRD_PARTY_NOTICES.txt) and the [Apache License 2.0](app/src/main/assets/Apache-2.0.txt). The Gradle wrapper JAR carries its own Apache License 2.0 in `META-INF/LICENSE`.
