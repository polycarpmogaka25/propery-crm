# Project X1 • five rental workspaces

This Android Studio project contains a working offline demonstration and an HTTP adapter. The attached debug APK is configured for demonstration. Use fictional data only. All five personas share one local dataset. There is no live bank, messaging, legal signature or staff provisioning service in the APK.

## Run and build

Use JDK 25 for Gradle with Java and Kotlin bytecode targeting 17, Android SDK 37 and Android 8.0 (API 26) or newer. Open the folder containing settings.gradle.kts. Choose the app configuration. Windows users can run

    gradlew.bat :core:testDebugUnitTest :app:assembleDebug

On Linux or macOS use

    ./gradlew :core:testDebugUnitTest :app:assembleDebug

Demo choices are available only when API_BASE is blank. Sign out via Switch role. Confirmed changes persist locally in SharedPreferences. Clearing app storage resets the demo and removes all local changes. Unsaved forms may reset when configuration changes. If an earlier debug APK has a different signing key, use a separate emulator or preserve your data before uninstalling it.

## A guided tour

1. Select Tenant. Under Properties, A01 and B06 are available, A02 is reserved with a signed lease and B04 is occupied. Open My queue to review the B04 handover. Record a short comment when confirming any action.
2. Select Agent and open viewing #1. Confirm it. Switch to Tenant and check All activity. Cancel the visit and verify the record is read only.
3. Select Tenant and choose M-Pesa. Select A02, Deposit, 30000 and 254712345678. Confirm, open the new pending record and simulate success. The balance drops to KES 30,000. Repeat with Initial rent in two parts of 20000 and 10000. A02 becomes occupied. Try a failed attempt and verify the statement.
4. Select Admin to review direct payment #4. A verified payment appears in the landlord's gross rent receipts. Rejecting it creates no receipt. Inspect Overdue work for repair #2.
5. As Caretaker start repair #2. Create a Repair quote against number 2 on B04. Have the Landlord endorse it and Admin authorize it. Complete the quote and record the repair as Caretaker. Admin verifies closure.
6. On B04 submit Move-out. The Agent acknowledges and schedules the inspection. The Caretaker records key return. Admin ends the tenancy. The agent submits settlement with deductions, the Landlord endorses it and Admin approves it. The Tenant accepts or disputes. For a disputed amount Admin enters a final deduction in KES. Initiate payout as Admin, then record failure or confirmation as Landlord. Clearance follows a separate Caretaker and Agent path.
7. Select Landlord to review listing #3 and try an owner request. All services includes secondary actions. Search activity by property unit ID, status or service.

## Code map

- app owns MainActivity, role routing, the light sans-serif theme and launcher.
- core owns Api.kt, Flow.kt and Portfolio.kt. Each flow has an origin role, form fields and a bounded transition table. An absent next-state key means the record is terminal. The local engine checks the role and expected status before applying an action. FlowTest.kt exercises the engine.
- ui owns the reusable fragment host, cards, gradients, forms, statements, searchable queues, activity history and review screen. A role module subclasses Desk with its title, icon and shortcuts. Add fields and routes in Flow.kt, business rules in Portfolio.kt and tests alongside FlowTest.
- tenant hosts the shared sign-in, role chooser and original tenant screens. agent, caretaker, admin and landlord supply their own entry fragments.
- Backlog.md is the supplied 43-story design reference. It describes the intended product. See Coverage.md for implementation limits.

## Google signup and sign-in

The debug APK starts in demo mode when API_BASE is blank. Choose **Connect a server for Google or email** and enter your trusted HTTPS origin and public Web OAuth client ID. This overrides the demo only for the current process. Never use a client secret. For a permanently configured build use the properties below.

1. In the Google Cloud project used by Spring Boot, create an Android OAuth client for package x1.app and the SHA-1 of the signing certificate. Run gradlew.bat :app:signingReport for your own builds. Register the Play signing certificate separately for Play distributions.
2. Set the backend GOOGLE_CLIENT_ID and Android GOOGLE_WEB_ID to the same **Web** OAuth client ID. The Android client ID is not the token audience.
3. Open Create tenant account, then Sign up with Google on a Google Play device. Pick a Google account. A new user should be a tenant. Signing in again should reuse that account. Cancel the chooser to stay on the form. Sign out through View profile.
4. Android posts idToken and role TENANT to /api/users/google. The server verifies Google and returns a JWT. The app requests /api/users/me and opens the verified role only after the profile loads. Demo previews do not use real credentials.
5. For production, verify the backend account-linking policy for existing emails and persist Google subject identifiers. The current controller matches existing users by email.

## Live integration

Set API_BASE to the HTTPS origin without /api and GOOGLE_WEB_ID to the OAuth web client ID in your user Gradle properties. Register the Android OAuth client with the app signing certificate and package x1.app. Rebuild. Keep all provider secrets on the server. JWTs live in memory. Google token validation, user verification and authorization must be performed on the server.

Live tenants land directly on Home, which uses the existing tenant routes. Staff dashboards still require the workspace endpoints below. See Tenant-API.md for field assumptions. API sign-in uses /api/users/login or /api/users/google and /api/users/me for role selection. Only TENANT self-registration is exposed.

The new workspaces propose two additional endpoints. They are a client contract to implement or map to existing Spring Boot controllers. Never return another user's records or rely on mobile role checks.

- GET /api/workspace returns a JSON object with units and records arrays scoped to the authenticated user. See samplePortfolio() and Portfolio.seed() for examples. Use string-compatible IDs, ISO dates and exact case-sensitive flow, status and field names from Flow.kt. Each record includes kind, id, unit, status, due, history (array of display strings) and visible fields. Redact bank and contact data before returning responses.
- POST /api/workspace/commands accepts a requestId plus kind, unit, fields for creation, or id, expected, action, note for decisions. Escalate takes id and expected. Return 2xx with a JSON object or 204. Reject stale commands with 409. Refresh before retrying an uncertain transfer. The client generates a new UUID per submission. The server must deduplicate by business reference as well.
- Serve the same ledger through both interfaces. Derive actor, organization, permissions and assignments from the verified session. Enforce status, amounts, reviewer separation, immutable versions, locking, callback idempotency and reconciliation on the server. Never accept simulated successes in production. Only a verified provider result can settle funds.

## Artwork

The generated house and keyhole mark uses the original violet palette with a mint roof. The adaptive launcher uses vector foreground and themed layers. The Google G identifies the Google authentication buttons. Vector drawables adapted from Google's Material Symbols Filled font served by IconKitchen, converted to Android vector paths. Google Material Symbols are licensed under Apache 2.0, included in Material-Symbols-LICENSE.txt. Android system sans-serif handles type without external font downloads.
