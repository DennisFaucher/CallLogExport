# CallLogExport

Android app for selecting a single phone number, applying an optional date range, and saving that number's call history as a readable PDF locally.

Call details never leave the device: there is no network access, analytics, or cloud processing. The PDF is saved to a location you choose through Android's document picker.

## Open and build

Open this folder in Android Studio and allow Gradle sync. Or build from a shell with a JDK and Android SDK installed:

```sh
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest
./gradlew :app:connectedDebugAndroidTest
```

Run connected instrumentation tests on an emulator where possible. Android's connected-test task may uninstall/reinstall the app on a physical device and reset its runtime permissions.

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

## How it works

- The app reads call records exposed by Android's call log provider (`CallLog.Calls`).
- Numbers are grouped by their normalized form so the same contact appears once even when stored with different formatting.
- Call rows include date/time, call type (incoming, outgoing, missed, voicemail, rejected, blocked, answered elsewhere), duration, and location/notes when available.
- Contact names are optional and resolved only after you grant `READ_CONTACTS`; otherwise phone numbers are used.
- The PDF includes a report title, number, date range, call count, total call time, time zone, generation date, a numbered table, and page numbers.

## Privacy and distribution

`READ_CALL_LOG` is a restricted permission on Android distribution platforms. Review the current Google Play policy and your intended distribution path before publishing. Sideloading or private distribution may be required. This project does not assume Play Store approval.

The app does not log phone numbers, call details, or other sensitive call metadata.

## License

[MIT](LICENSE)
