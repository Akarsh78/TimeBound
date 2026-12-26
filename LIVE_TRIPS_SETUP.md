# Live Trips: booking requests and push notifications between phones

Flow: customer books -> staff notified -> price approved -> customer accepts ->
staff assign an approved driver -> driver notified, accepts, updates the trip.

## Set up once
1. Firebase console > Project settings: add the Android app (use the applicationId in
   app/build.gradle.kts) and your signing SHA-1/SHA-256, then put google-services.json in app/.
2. Authentication: enable Google sign-in.
3. Upgrade the project to the Blaze plan and set a budget alert.
4. Firestore: note the database location and set REGION in functions/index.js to match.
5. Deploy (test with the emulator first):
   cd functions && npm install && npm test && cd ..
   firebase deploy --only firestore:rules,functions
   When asked for OWNER_EMAIL, enter the owner email used in firestore.rules.
6. Build and install the app on two or three phones.

## Test
Phone A (owner): sign in with Google, allow notifications.
Phone B (driver): sign in, Live Trips > I am a driver. Owner approves after checking KYC.
Phone C (customer): sign in, make a booking.
Owner: Live Trips > enter price > Approve. Customer: Accept price. Owner: Assign driver.
Driver: notification arrives > Accept > Mark PICKUP > IN TRANSIT > DELIVERED.

## Limits
- Live Trips is separate from the older rate, seller and admin screens. Those are still
  per-phone, so process live bookings in Live Trips only.
- Staff roles other than the owner need a /roles/{uid} document.
- No driver live location, proof of delivery upload, payments or SMS OTP.
- Cancelling is possible until a driver is assigned.
