# Build Android Kiosk

## Recommended
Use Android Studio with:
- JDK 17
- Android SDK Platform 36 installed

Project:
`android_kiosk`

The project pins:
- Android Gradle Plugin 9.2.1
- Gradle 9.4.1

## Build APK from Android Studio
1. File > Open
2. Select the `android_kiosk` folder.
3. Let Gradle Sync finish.
4. Install Android SDK Platform 36 if requested.
5. Build > Build App Bundle(s) / APK(s) > Build APK(s).
6. Install the generated debug APK on the kiosk tablet for Phase 4 testing.

## Gradle Wrapper Note
This source package contains `gradle-wrapper.properties` but does not ship a
Gradle wrapper JAR binary.

If `gradlew` has not yet been generated on your development PC, either:
- use Android Studio to sync/build the project; or
- with Gradle 9.4.1 installed, run:
  `gradle wrapper --gradle-version 9.4.1`

Then:
`gradlew.bat assembleDebug`

## Before Testing
1. Pair the printer in Android Bluetooth settings.
2. Start the FastAPI server on the PC.
3. Verify the tablet can open:
   `http://SERVER_IP:8000/health`
4. Install/open the kiosk app.
5. Allow Nearby Devices.
6. Configure the server URL and paired printer.
7. Run TEST PRINT.
8. Open kiosk and create an A/B/C ticket.

## Debug APK
Expected output after a successful Gradle build:
`app\build\outputs\apk\debug\app-debug.apk`
