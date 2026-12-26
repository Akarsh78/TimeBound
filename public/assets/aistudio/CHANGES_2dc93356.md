# TIME BOUND remediation, pass 1 (26 December 2026)

IDs refer to the audit report. The app is NOT yet production-ready.

## Verification
- Rate engine: 11 behaviour checks run against the real Kotlin code with stand-in Room/Android classes.
  6 failed on the original code; all 11 pass now.
- Kotlin: compiled without Android libraries and compared with the original. No syntax errors found.
  This is NOT an Android build.
- NOT run: Gradle build, existing unit tests, Firestore emulator tests, device testing.

## Fixed in code
- TB-03 demo accounts, sample data and one-tap role login: debug builds only
- TB-04 Google sign-in now uses that Google user's own record and cloud role
- TB-07, TB-08 Seller actions can no longer confirm rejected quotes or move confirmed orders backwards
- TB-09 expired quotes cannot be shared, accepted or confirmed
- TB-13 customer cancellation before confirmation (on this phone only)
- TB-19, TB-29 submitted or superseded rate revisions cannot be silently changed, approved or shared
- TB-20 KYC resubmission saves corrected details
- TB-23 no emails or user IDs in Firestore error logs
- TB-24 admin screens deny by default
- OTP attempt counter no longer resets on re-request (part of TB-14)
- Release builds: no free wallet recharge or self-KYC; new users start at 0 (part of TB-15)
- KYC camera temp files and deleted applications' files are removed (part of TB-16)
- App now says when a booking did not reach the server (part of TB-02)

## Fixed in firestore.rules (run the emulator tests before deploying)
TB-02, TB-05, TB-06, TB-10, TB-11, TB-12, TB-27, TB-28, expired-quote acceptance.
firestore.test.js: updated two payloads and added one security regression test.

## Not done
- TB-01 cloud sync of rates, approval, quotes, sellers, tracking and cancellation (largest item)
- TB-14 real SMS OTP; payments gateway; TB-16 central private KYC storage
- TB-18 multi-stop distance; TB-21 Part Load dates; TB-25 truck/driver assignment and POD upload
- TB-17 cloud transactions; TB-22 duplicate warning; TB-26 release hardening

## Before you run it
- Uninstall any earlier build: existing installs still hold the demo accounts.
- In release builds, staff sign in with Google and get their role from /roles/{uid}.
- Until TB-01 is done, each phone has its own data. In a release build the Owner's phone
  therefore has no Seller accounts to assign.

## Commands
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleDebug
./gradlew :app:assembleRelease
firebase emulators:exec --only firestore "node --test firestore.test.js"

## Pass 2: Live Trips (see LIVE_TRIPS_SETUP.md)
Cloud booking requests, price approval, driver registration and approval, assignment, driver
status updates and push notifications (Cloud Function in functions/).
Checked: 5 tests of the notification routing pass and the function file loads.
NOT checked: Android build, the new Firestore rules, deployment, or a real push on a phone.
