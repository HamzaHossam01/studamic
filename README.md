<p align="center"><img src="app/src/main/res/drawable-nodpi/logo_mark.png" width="88" alt="Studamic logo"></p>

# Studamic

Studamic is a free Android app for timing study sessions, blocking distractions, and planning and tracking your study time.

[Website](https://hamzahossam01.github.io/studamic-site/) · [Download the APK](https://github.com/HamzaHossam01/studamic-site/releases/latest/download/Studamic.apk) · [Privacy policy](https://hamzahossam01.github.io/studamic-site/privacy.html)

## Screenshots

<p>
  <img src="docs/screens/home.png" width="170" alt="Home">
  <img src="docs/screens/timer.png" width="170" alt="Study timer">
  <img src="docs/screens/subjects.png" width="170" alt="Subjects">
</p>
<p>
  <img src="docs/screens/stats.png" width="170" alt="Study statistics">
  <img src="docs/screens/planner.png" width="170" alt="Daily planner">
  <img src="docs/screens/groups.png" width="170" alt="Groups sign-in">
</p>
<p>
  <img src="docs/screens/tab-order.png" width="170" alt="Tab order">
  <img src="docs/screens/settings.png" width="170" alt="Settings">
  <img src="docs/screens/settings-bottom.png" width="170" alt="Language and permissions settings">
</p>

## Features

- **Study timer:** use a stopwatch or Pomodoro timer and log sessions by subject.
- **App blocking:** block distracting apps during a focus session, with an allowlist and a strict mode.
- **Stats and planning:** review your study history and activity map, and organize tasks in a daily planner.
- **Study groups:** sign in with Google to create or join a group and see its study-time rankings.
- **Personalization:** reorder the bottom tabs, choose a profile frame, and use the app in Arabic or English.
- **Optional Drive backup:** back up your study data to your own Google Drive.

## Privacy

Timers, subjects, study history, and planning work on your device. Studamic has no dedicated Studamic server, no ads, and no analytics tracking. The app is free. Optional study groups use Firebase, and optional backups use Google Drive. Both need a Google sign-in; the core study tools do not.

## Build from source

1. Install Android Studio, JDK 17, and Android SDK Platform 34. Open the repository directory in Android Studio.
2. In your own Firebase project, register the Android app `com.studamic.app`. Download your `google-services.json` and place it in `app/google-services.json`. The config is not included in this repository. For group sign-in, enable Google authentication, add your debug signing certificate fingerprint, and set up Cloud Firestore. For Drive backup, enable the Google Drive API in the associated Google Cloud project.
3. Sync Gradle and run the `app` configuration on an Android device or emulator. To build a debug APK from a terminal, run `./gradlew assembleDebug` (`gradlew.bat assembleDebug` on Windows). The APK is written to `app/build/outputs/apk/debug/`.

The official release signing key is not included. Use your own signing key for any release builds from this repository.

## Tech stack

Java and XML layouts, AndroidX and Material Components, and Gradle. Firebase Authentication and Cloud Firestore support optional groups; Google Drive supports optional backups.
