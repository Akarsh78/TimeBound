# TIME BOUND: start here (28 December 2026)

Status: NOT yet production-ready. This code has not been built as an Android app.

## What is inside
- app/        Android app (Kotlin, Jetpack Compose)
- functions/  Cloud Function that sends push notifications
- firestore.rules, firestore.test.js   database security rules and their tests
- .github/workflows/build.yml          builds a debug APK on GitHub
- CHANGES.md            fixes made, and what is not done
- LIVE_TRIPS_SETUP.md   Firebase and notification setup

## Push to GitHub (GitHub Desktop)
1. Clone or pull TimeBound, then create the branch "ready".
2. Extract this ZIP, select everything inside and copy it.
3. Repository > Show in Explorer, paste, choose Replace.
4. Delete TimeBound-final.zip and public/assets/aistudio from the project folder.
5. Write a summary, Commit, then Publish branch.

## Build
Open the Actions tab on GitHub. Green: download timebound-debug-apk.
Red: open the failed step and copy the error lines.

## Before notifications and Google sign-in can work
Follow LIVE_TRIPS_SETUP.md: google-services.json, Google sign-in, Blaze plan,
function region, then deploy rules and the function (run the emulator tests first).

## Use for live bookings
Use the Live Trips screen: customer books, price approved, customer accepts,
staff assign an approved driver, driver updates the trip. A "vendor" is the customer.

## Checked
11 rate-engine checks with stand-in database classes (pass, run on the restored code
before the cloud-quote addition); 5 notification routing tests (pass).
Not checked: Android build, existing unit tests, security rules, real phones.

## Still to do before Play Store
Payments, SMS OTP, proof-of-delivery upload, central KYC storage, account deletion,
privacy policy, release signing, one single booking flow. iOS is not supported:
this is an Android-only project.

## Keep private
Make the repository private. Never commit API keys, keystores or passwords.
