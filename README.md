# Project X1 • Android

Open this folder as a Gradle project. Use JDK 25 to run Gradle, Android SDK 37 and Android 8 or later. Java and Kotlin target JVM 17 across all modules. On Windows use gradlew.bat.

    ./gradlew :app:assembleDebug :core:testDebugUnitTest
    ./gradlew :app:assembleRelease

The default destination is https://unblock-showman-baked.ngrok-free.dev. This app can submit real requests. Use an isolated server with Daraja sandbox credentials for testing. Override the origin using -PAPI_BASE=https://your-host without /api. Override the Google web audience using -PGOOGLE_WEB_ID=your-client-id.apps.googleusercontent.com. These are public build settings. Keep private keys and provider credentials on the server.

## Install the matching server

Apply backend.patch from the delivery bundle to a clean checkout of polycarpmogaka25/Property-CRM-Backend at 9c5f8a0. Use git apply --check ../backend.patch then git apply ../backend.patch with the patch outside the checkout. Review and run the Maven tests with JDK 25. Configure database, JWT signing, Google audience and Daraja secrets in the deployment environment. Deploy the patched server before relying on the inbox or permission checks. The app alone cannot enforce permissions.

For Android, use the included source or apply exactly one patch to polycarpmogaka25/propery-crm. Choose android.patch for ad5a361 or after-google.patch for c846d6a. Save existing edits first. Applying to a separate clean worktree avoids disturbing staged files.

## Sign-in and release checks

In the Google Cloud project for the configured web client, register Android package x1.app and the SHA-1 of the installed signing certificate. The supplied debug APK uses 59:AA:A0:5E:EB:33:6D:9C:F3:6F:AC:0F:CE:44:FF:26:3F:F2:84:22. A local rebuild can have another fingerprint. Use the app signing certificate for Play production. Set the same web audience on Spring. Test on a device with Google Play services.

Sign the release build with your own release key. The test APK is debug signed. Use a stable HTTPS origin for launch. Verify provider callback authenticity, reconciliation, replay handling and recovery with sandbox transactions before real collections. Check the role matrix and cross-property denials on staging. Test rotation, network interruptions, light/dark contrast and accessibility on devices. No device or live financial acceptance results are implied.

## Server bootstrap

The repository's sample account seeder and its development schema adjustments run only under the Spring test profile after patching. Never activate that profile in production. Provision the first administrator through your controlled database bootstrap process on a new installation. On an existing server review previously seeded accounts, disable unneeded accounts, rotate any default credentials and invalidate old sessions. Check database constraints against a staging copy before rollout.
