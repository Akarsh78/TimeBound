<p align="center">
  <img src="app/src/main/res/drawable/logo_timebound.png" alt="TIME BOUND Logo" height="90" />
</p>

<h1 align="center">TIME BOUND — Commercial Freight Logistics Platform</h1>

<p align="center">
  A native Android logistics application built with <strong>Kotlin</strong>, <strong>Jetpack Compose</strong>, <strong>Material 3</strong>, <strong>Room</strong>, <strong>DataStore</strong>, and <strong>Firebase</strong> — featuring complete <strong>Customer Booking</strong>, <strong>Driver Partner KYC</strong>, and <strong>Admin Operations</strong> workflows.
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Platform-Android-3DDC84?logo=android&logoColor=white" alt="Android" />
  <img src="https://img.shields.io/badge/Language-Kotlin-7F52FF?logo=kotlin&logoColor=white" alt="Kotlin" />
  <img src="https://img.shields.io/badge/UI-Jetpack%20Compose%20%2B%20M3-4285F4?logo=jetpackcompose&logoColor=white" alt="Jetpack Compose" />
  <img src="https://img.shields.io/badge/Database-Room%20v2%20%2B%20Firestore-FFCA28?logo=firebase&logoColor=black" alt="Room and Firestore" />
  <img src="https://img.shields.io/badge/Min%20SDK-24-blue" alt="Min SDK 24" />
  <img src="https://img.shields.io/badge/Target%20SDK-37-0B2545" alt="Target SDK 37" />
</p>

---

## Table of Contents

1. [Interface Previews](#interface-previews)
2. [Key Features](#key-features)
3. [Pricing & Estimated Budget Range Logic](#pricing--estimated-budget-range-logic)
4. [Complete Data Model (Room Database v2)](#complete-data-model-room-database-v2)
5. [Cloud Data Model (Firebase Firestore)](#cloud-data-model-firebase-firestore)
6. [Session Persistence (DataStore)](#session-persistence-datastore)
7. [Seeded Master Data & Sample Records](#seeded-master-data--sample-records)
8. [App Screens & Navigation Routes](#app-screens--navigation-routes)
9. [Driver KYC Documents & Status Workflow](#driver-kyc-documents--status-workflow)
10. [API Contract & External Integrations](#api-contract--external-integrations)
11. [Architecture & Project Structure](#architecture--project-structure)
12. [Permissions & Security](#permissions--security)
13. [Getting Started](#getting-started)
14. [Demo Accounts (Debug Builds Only)](#demo-accounts-debug-builds-only)
15. [Testing & QA](#testing--qa)
16. [Capturing Live Screenshots](#capturing-live-screenshots)
17. [Roadmap](#roadmap)

---

## Interface Previews

> **Note:** The images below are illustrative interface previews generated from the app's Material 3 design system and branding (`docs/screenshots/`). Live device/emulator captures can replace these files using the `adb` commands in [Capturing Live Screenshots](#capturing-live-screenshots).

| Customer Home & Multi-Stop Booking | Route Map & Estimated Budget | Payments, Due Payments & Wallet | Admin Console & Driver KYC |
| :---: | :---: | :---: | :---: |
| ![Customer Home Screen](docs/screenshots/customer-home.jpg) | ![Interactive Route Map Screen](docs/screenshots/route-map.jpg) | ![Payments and Due Payments Screen](docs/screenshots/payments-due.jpg) | ![Admin Operations Console Screen](docs/screenshots/admin-console.jpg) |

---

## Key Features

### Customer Experience
- **Business-Ready Signup & Profile:** Supports Sign In (username, user ID, mobile, or email + password), Mobile OTP (debug mode), and Google Sign-In via Jetpack Credential Manager. Customer signup and Business Details include **Company Name**, **GST Registration No. (15-character GSTIN)**, **Official Mail ID**, and **Accounts Mail ID** — all format-validated and stored in Room.
- **Full Truck & Part Load Modes:** Segmented toggle switching dynamically between dedicated full-truck loads and cost-sharing part loads.
- **Multi-Stop Support (Full Truck):** Add and remove up to 5 extra **Loading Points** (`L2`, `L3`…) and 5 extra **Unloading Points** (`U2`, `U3`…) from the Home route card or inside the booking confirmation sheet. Stops persist in DataStore, save onto `TripEntity`, appear in **My Trips**, and export in shareable booking summaries.
- **Estimated Budget Range Quotes:** All truck rate cards, route explorer cards, confirmation sheets, trip history items, and payment ledger rows display an **estimated budget range (`₹min – ₹max`)** instead of a single exact quote, with clear confirmation notes.
- **Google Maps + OpenStreetMap Fallback:** Interactive location picker and route map with address search, map-tap selection, current location permission flow, pickup/drop markers, and driving distance/ETA calculation. Uses `GOOGLE_MAPS_API_KEY` when available and automatically falls back to OpenStreetMap / Nominatim / OSRM when unavailable.
- **5-Tab Footer Navigation:** **Home**, **My Trips**, **Payments** (with a **Due Payments** summary card, wallet recharge, and ledger), **AI** (Firebase AI Logic assistant), and **Help** (24×7 dispatch desk).

### Driver Partner Experience
- **9-Document KYC Onboarding:** Wizard collecting owner details, masked Aadhaar/PAN, consent, vehicle plate number, city, vehicle type, self-driving vs. assigned driver info, and all 9 required KYC document photos.
- **Private Storage & Verification:** Uploaded images undergo MIME check, 5 MB cap, image header decoding (`BitmapFactory.Options.inJustDecodeBounds`), and canonical path confinement inside `filesDir/private_docs/`.
- **Status Tracking & Resubmission:** Tracks all 7 application statuses with timestamped review history, remarks, in-app notifications, and one-tap resubmission of rejected or flagged documents.
- **Driver Map View:** Displays pickup/drop route prepared for future continuous GPS tracking.

### Admin Operations Console
- **Driver KYC Review Queue:** Filterable dashboard with status badges, KPI counts, document preview modal, mandatory remarks for rejection/resubmission/suspension, delete confirmation dialog, and audit log trail.
- **Master Data CRUD:** Manage **Operating Cities**, **Vehicle Types** (dimensions, capacity, minimum fare, per-km rate, additional charges), and **Goods Categories** (including restricted flags). Any rate change immediately updates customer budget ranges.

---

## Pricing & Estimated Budget Range Logic

Pricing is computed dynamically from the `vehicle_types` table — never hardcoded in UI screens.

```text
extraStopsCharge = (extraLoadingStops.size + extraUnloadingStops.size) * ₹800   (Full Truck only)
rawFare          = minimumFare + (distanceKm * perKmRate) + additionalCharges + extraStopsCharge
adjustedFare     = isPartLoad ? (rawFare * 0.42) : rawFare
midpointFare     = roundToNearest100(adjustedFare)

estimatedFareMin = max(₹100, roundToNearest100(midpointFare * 0.95))
estimatedFareMax = max(estimatedFareMin + ₹200, roundToNearest100(midpointFare * 1.12))
```

- **Distance Source:** Uses live road distance from the routing API when available; otherwise calculates inter-city distance from `cities.distanceFromHubKm` (minimum 120 km for same-city lanes; `delta + 180 km` or `420 km` when delta < 80 km).
- **Authoritative Re-Computation:** `TimeboundRepository.createTripBooking(...)` always ignores caller-supplied fare amounts and recomputes `midpointFare`, `estimatedFareMin`, and `estimatedFareMax` from trusted Room DB rates.

---

## Complete Data Model (Room Database v2)

Local relational database: **`timebound_logistics.db`** (`TimeboundDatabase`, version `2`, 14 entities).

| Table | Entity | Key Fields | Purpose |
| --- | --- | --- | --- |
| `users` | `UserEntity` | `id`, `fullName`, `mobileNumber` (unique), `email` (unique), `passwordHash`, `passwordSalt`, `role`, `isMobileVerified`, `isEmailVerified`, `companyName`, `gstNumber`, `officialEmail`, `accountsEmail`, `kycCompleted`, `walletBalance`, `createdAt`, `updatedAt` | Customer, Driver, and Admin accounts with GST & business email fields |
| `cities` | `CityEntity` | `id`, `name` (unique), `state`, `distanceFromHubKm`, `isActive`, `createdAt`, `updatedAt` | Operating cities managed by Admin |
| `vehicle_types` | `VehicleTypeEntity` | `id`, `name` (unique), `bodyLength`, `weightCapacityTons`, `dimensions`, `description`, `imageKey`, `minimumFare`, `perKmRate`, `additionalCharges`, `isActive` | Truck categories & dynamic rate cards |
| `goods_types` | `GoodsTypeEntity` | `id`, `name` (unique), `description`, `handlingInstructions`, `isRestricted`, `isActive` | Cargo categories & prohibited item rules |
| `trips` | `TripEntity` | `id`, `bookingRef`, `userId`, `originCity`, `originAddress`, `destCity`, `destState`, `vehicleTypeName`, `truckImageKey`, `goodsName`, `loadType`, `distanceKm`, `estimatedFare`, `estimatedFareMin`, `estimatedFareMax`, `extraLoadingStops`, `extraUnloadingStops`, `status`, `createdAt` | Customer bookings, multi-stop lists (newline-encoded), and budget ranges |
| `addresses` | `AddressEntity` | `id`, `userId`, `label`, `fullAddress`, `cityName`, `stateName`, `addressType` | Saved customer loading/unloading address book |
| `owner_details` | `OwnerDetailsEntity` | `id`, `userId` (FK), `fullName`, `maskedAadhaar`, `maskedPan`, `consentAcceptedAt`, `createdAt` | Fleet owner KYC profile |
| `vehicles` | `VehicleEntity` | `id`, `ownerId` (FK), `registrationNumber` (unique), `cityId` (FK), `vehicleTypeId` (FK), `createdAt` | Registered trucks linked to owners |
| `driver_details` | `DriverDetailsEntity` | `id`, `ownerId` (FK), `fullName`, `mobileNumber`, `isSelfDriving`, `createdAt` | Assigned or self-driving driver record |
| `driver_applications` | `DriverApplicationEntity` | `id`, `referenceId` (unique), `userId` (FK), `ownerId` (FK), `vehicleId` (FK), `driverId` (FK), `cityId`, `vehicleTypeId`, `status`, `remarks`, `createdAt`, `updatedAt` | Driver onboarding submission & review state |
| `identity_documents` | `IdentityDocumentEntity` | `id`, `applicationId` (FK), `docType`, `localFilePath`, `fileName`, `mimeType`, `fileSizeBytes`, `needsCorrection`, `uploadedAt` | Metadata for KYC images stored privately on disk |
| `application_status_history` | `ApplicationStatusHistoryEntity` | `id`, `applicationId` (FK), `previousStatus`, `newStatus`, `adminName`, `remarks`, `changedAt` | Immutable timeline of status changes |
| `notifications` | `NotificationEntity` | `id`, `userId`, `title`, `message`, `isRead`, `createdAt` | User & driver in-app alerts |
| `audit_logs` | `AuditLogEntity` | `id`, `actorName`, `action`, `entityType`, `entityRef`, `details`, `createdAt` | Platform-wide security & admin audit trail |

---

## Cloud Data Model (Firebase Firestore)

When signed in with Google, user data syncs to Cloud Firestore protected by zero-trust security rules (`firestore.rules`):

| Collection Path | Schema | Required Fields | Purpose |
| --- | --- | --- | --- |
| `/users/{userId}` | `UserProfile` | `userId`, `displayName`, `role`, `createdAt`, `updatedAt` | Cloud profile (`CUSTOMER`, `DRIVER`, `SUPER_ADMIN`) with company, KYC, wallet balance |
| `/users/{userId}/trips/{tripId}` | `CloudTrip` | `userId`, `bookingRef`, `originCity`, `destCity`, `vehicleTypeName`, `goodsName`, `loadType`, `distanceKm`, `estimatedFare`, `status`, `createdAt`, `updatedAt` | Synced freight bookings |
| `/users/{userId}/chat_messages/{messageId}` | `ChatMessage` | `userId`, `sender`, `text`, `modelName`, `createdAt` | Multi-turn Firebase AI Logic assistant chat |
| `/users/{userId}/doc_analyses/{analysisId}` | `DocAnalysis` | `userId`, `fileName`, `mimeType`, `summary`, `modelName`, `createdAt` | Multimodal PDF/image document analysis history |
| `/users/{userId}/decision_checks/{checkId}` | `DecisionCheck` | `userId`, `cargoDescription`, `allowed`, `decision`, `riskScore`, `recommendedVehicle`, `reasoning`, `createdAt` | Structured cargo compliance & vehicle recommendation checks |

---

## Session Persistence (DataStore)

`SessionManager` persists active session and booking draft state in Preferences DataStore (`timebound_session`):

| Key | Type | Purpose |
| --- | --- | --- |
| `session_user_id`, `session_user_role` | `Long`, `String` | Active logged-in user & role |
| `origin_label`, `origin_full`, `origin_city`, `origin_state`, `origin_lat`, `origin_lng` | `String`, `Double` | Selected pickup location & GPS coordinates |
| `dest_label`, `dest_full`, `dest_city`, `dest_state`, `dest_lat`, `dest_lng` | `String`, `Double` | Selected drop location & GPS coordinates |
| `route_distance_km`, `route_duration_min`, `route_provider` | `Double`, `Int`, `String` | Cached live road distance, ETA, and provider name |
| `extra_loading_stops`, `extra_unloading_stops` | `String` (`\n`-delimited) | Full Truck multi-stop addresses (up to 5 each) |

---

## Seeded Master Data & Sample Records

On first launch, `TimeboundDatabase.seedIfEmpty(...)` initializes realistic sample data if the database is empty:

### Operating Cities (8)
| City | State | Distance from Hub (km) |
| --- | --- | :---: |
| Gautam Buddha Nagar | Uttar Pradesh | 55 |
| Delhi | Delhi NCR | 40 |
| Lucknow | Uttar Pradesh | 520 |
| Mumbai | Maharashtra | 1,410 |
| Pune | Maharashtra | 1,440 |
| Kolkata | West Bengal | 1,480 |
| Bengaluru | Karnataka | 2,140 |
| Chennai | Tamil Nadu | 2,170 |

### Vehicle Types & Rate Cards (6)
| Vehicle Name | Body | Capacity | Dimensions | Min Fare | Per-km Rate | Extra Charges |
| --- | :---: | :---: | --- | :---: | :---: | :---: |
| Tata Ace • 7ft | 7ft | 1.0 ton | 7ft × 4.8ft × 4.8ft | ₹1,800 | ₹16/km | ₹480 |
| Bolero • 8ft | 8ft | 1.5 ton | 8ft × 5.5ft × 5ft | ₹2,000 | ₹16/km | ₹280 |
| 14 Feet Truck | 14ft | 4.0 ton | 14ft × 6ft × 6ft | ₹4,200 | ₹28/km | ₹650 |
| Half Daala • 32ft | 32ft | 9.0 ton | 32ft × 8ft × 4ft | ₹10,500 | ₹58/km | ₹840 |
| Container • 32ft | 32ft | 18.0 ton | 32ft × 8ft × 8.5ft | ₹9,500 | ₹52/km | ₹1,060 |
| Low Bed • 40ft | 40ft | 60.0 ton | 40ft × 9.5ft | ₹12,800 | ₹67/km | ₹1,160 |

### Goods Categories (6)
| Category | Restricted | Handling Notes |
| --- | :---: | --- |
| FMCG & Packaged Food | No | Keep dry and stack max 4 cartons high |
| Industrial Machinery | No | Strapping and wooden skids required |
| Electronics & Appliances | No | Closed container mandatory; handle fragile |
| Textiles & Garments | No | Use waterproof tarpaulin on open trucks |
| Flammable Chemicals & Explosives | **Yes** | Prohibited under standard freight booking |
| Live Animals & Livestock | **Yes** | Not supported by commercial fleet |

### Sample Records
- **Sample Trip:** `TB-FTL-894210` — Gautam Buddha Nagar → Lucknow (`Container • 32ft`, Full Truck, 520 km, Est. budget **₹35,700 – ₹42,100**, `In Transit`).
- **Sample Driver Application:** `TB-DRV-401982` — Rajesh Kumar, Vehicle `UP16KT4821` (`Container • 32ft`, Noida, 9/9 KYC docs, `Under Review`).
- **Sample Customer Addresses:** `Adclan Media Service` (Loading, Sector 6 Noida) & `Transport Nagar Hub` (Unloading, Lucknow).

---

## App Screens & Navigation Routes

Defined in `Routes` inside `MainActivity.kt`:

| Route ID | Screen | Role |
| --- | --- | --- |
| `splash` | SplashScreen | All |
| `first_auth` | FirstAuthScreen (Sign In / Sign Up / Mobile OTP + Google Sign-In) | All |
| `welcome` | WelcomeRoleScreen | All |
| `login/{role}` | LoginSignupScreen (with GST, Official Mail, Accounts Mail on signup) | Customer / Driver / Admin |
| `customer_home` | CustomerHomeScreen (Full/Part toggle, multi-stop route card, rate previews) | Customer |
| `location_picker/{mode}` | LocationPickerScreen (`loading` / `unloading` search & autocomplete) | Customer |
| `route_map/{mode}` | RouteMapScreen (`customer` / `driver` interactive map & route polyline) | Customer / Driver |
| `route_explorer?dest={dest}` | RoutePriceExplorerScreen (city tabs, live map card, truck budget ranges) | Customer |
| `customer_trips` | CustomerTripsScreen (search, extra stops display, route map intent, share) | Customer |
| `customer_payment` | CustomerPaymentScreen (Due Payments summary, wallet recharge, estimates ledger) | Customer |
| `ai_hub` | AiHubScreen (AI chat, document analysis, compliance decision check) | Customer |
| `customer_help` | CustomerHelpScreen (24×7 dispatch desk contact) | Customer |
| `customer_profile` | CustomerProfileScreen (Business Details with GST/emails, KYC, address book, policies) | Customer |
| `driver_otp` | DriverOtpVerificationScreen | Driver |
| `driver_register` | DriverRegistrationWizardScreen (9-doc KYC upload) | Driver |
| `driver_success/{refId}` | DriverSubmissionSuccessScreen | Driver |
| `driver_status` | DriverStatusDashboardScreen (status timeline, notifications, resubmission) | Driver |
| `admin_panel` | AdminPanelScreen (Applications, Cities, Trucks, Goods, Audit Logs) | Admin / Super Admin |

---

## Driver KYC Documents & Status Workflow

### Required KYC Documents (9)
1. `AADHAAR_FRONT` — Aadhaar Front
2. `AADHAAR_BACK` — Aadhaar Back
3. `PAN_FRONT` — PAN Card Front
4. `PAN_BACK` — PAN Card Back
5. `OWNER_SELFIE` — Owner Selfie
6. `RC_FRONT` — Vehicle RC Front
7. `RC_BACK` — Vehicle RC Back
8. `DL_FRONT` — Driving Licence Front
9. `DL_BACK` — Driving Licence Back

### Application Lifecycle Statuses (7)
`PENDING` → `UNDER_REVIEW` → `APPROVED` | `RESUBMISSION_REQUIRED` | `REJECTED` | `SUSPENDED` | `DEACTIVATED`
*(Rejection, resubmission, and suspension require mandatory admin remarks of 4+ characters.)*

---

## API Contract & External Integrations

### Planned Backend Contract (`TimeboundApiService.kt`)
Retrofit contract ready for connecting an ASP.NET Core Web API / MySQL backend:
- `GET api/v1/cities/active`
- `GET api/v1/vehicle-types/active`
- `GET api/v1/goods-types/active`
- `POST api/v1/auth/otp/verify`
- `POST api/v1/drivers/applications`
- `GET api/v1/drivers/applications/{refId}/status`
- `PUT api/v1/admin/drivers/{appId}/status`

### Mapping & Routing Services
- `PlacesSearchService.kt` — Live address autocomplete & geocoding (Google Places API when `GOOGLE_MAPS_API_KEY` is provided, OpenStreetMap Nominatim fallback).
- `RoutingService.kt` — Driving route polyline, distance, and ETA calculation with automatic fallback handling.

---

## Architecture & Project Structure

```text
TIMEBOUND/
├── app/
│   ├── build.gradle.kts                    # App config, Secrets Gradle Plugin, dependencies
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml
│       │   ├── java/com/example/
│       │   │   ├── MainActivity.kt         # Edge-to-edge host, NavHost, 5-tab customer footer
│       │   │   ├── TimeboundApp.kt         # App container initialization
│       │   │   ├── data/
│       │   │   │   ├── local/              # TimeboundDatabase (v2) & TimeboundDao
│       │   │   │   ├── model/              # 14 Room entities + stop encode/decode helpers
│       │   │   │   ├── remote/             # PlacesSearchService, RoutingService, TimeboundApiContract
│       │   │   │   ├── repository/         # TimeboundRepository & SessionManager (DataStore)
│       │   │   │   └── security/           # PBKDF2 hashing, GST/email/mobile/plate validation
│       │   │   ├── firebase/               # CloudRepository, GoogleAuth, AppCheck, AI Assistant
│       │   │   └── ui/
│       │   │       ├── MainViewModel.kt    # Reactive UI state, fare ranges & multi-stop actions
│       │   │       ├── components/         # Brand logo, RoutePriceCard, formatFareRange
│       │   │       ├── theme/              # Material 3 colors, typography & shapes
│       │   │       └── screens/            # All Customer, Driver, AI, Map & Admin screens
│       │   └── res/drawable/               # TIME BOUND logo, truck thumbnails & route map art
│       └── test/java/com/example/
│           ├── TimeboundQaSuiteTest.kt     # Security, auth, GST, multi-stop, budget range & admin tests
│           ├── RoutingServiceTest.kt       # Routing & fallback tests
│           └── ExampleRobolectricTest.kt
├── docs/screenshots/                       # Interface preview images for README
├── .env.example                            # Placeholder config for optional API keys
├── firebase-blueprint.json                 # Firestore schema documentation
├── firebase.json                           # Firebase project config
├── firestore.rules                         # Zero-trust Firestore security rules
├── firestore.test.js                       # Firestore emulator rules test suite
└── metadata.json                           # Platform metadata
```

---

## Permissions & Security

### Android Manifest Permissions
- `INTERNET` — Map search, routing, Firebase cloud sync, and AI assistant
- `ACCESS_COARSE_LOCATION` / `ACCESS_FINE_LOCATION` — Optional runtime current-location pickup selection
- `CAMERA` (`hardware.camera` optional) — Driver KYC document capture via `FileProvider`

### Security Controls
- **Passwords:** `PBKDF2WithHmacSHA256` (10,000 iterations, 256-bit key, unique 16-byte random salt) with constant-time `MessageDigest.isEqual` check and backward-compatible legacy SHA-256 verification.
- **OTP Safety:** Development OTP (`1234`) is strictly restricted to `BuildConfig.DEBUG`, enforces a 5-attempt lockout with a 60-second cooldown, and blocks OTP takeover of admin accounts.
- **Validation & Access Control:** GSTIN (`^[0-9]{2}[A-Z]{5}[0-9]{4}[A-Z]{1}[1-9A-Z]{1}Z[0-9A-Z]{1}$`), Indian mobile (`^[6-9][0-9]{9}$`), email, vehicle plate normalization, restricted-goods block, ownership checks on driver resubmissions, and `allowBackup="false"`.
- **Secrets:** Never commit `.env`, `debug.keystore`, or `*.jks`. All keys are managed through `.env` / AI Studio Secrets and injected via `BuildConfig`.

---

## Getting Started

```bash
# 1. Clone the repository
git clone https://github.com/<your-username>/<your-repo>.git
cd <your-repo>

# 2. Optional: configure Google Maps key (OpenStreetMap works automatically without it)
cp .env.example .env

# 3. Build debug APK
./gradlew :app:assembleDebug
```

> Firebase AI Logic uses **Firebase App Check** — no `GEMINI_API_KEY` is needed. When modifying `firestore.rules`, deploy with `firebase deploy --only firestore:rules`.

---

## Demo Accounts (Debug Builds Only)

| Role | Identifier | Password |
| --- | --- | --- |
| **Customer** | `9876543210` | `Timebound@123` |
| **Driver Partner** | `9811223344` | `Driver@123` |
| **Super Admin** | `admin@timebound.in` | `Admin@123` |

*(Quick autofill chips and dev OTP hints are disabled automatically in release builds.)*

---

## Testing & QA

```bash
# Run JVM & Robolectric test suite (17 tests covering auth, GST, multi-stop, budget range, admin & routing)
./gradlew :app:testDebugUnitTest

# Run Firestore security rules emulator tests (4 tests)
firebase emulators:exec --only firestore "node --test firestore.test.js"
```

---

## Capturing Live Screenshots

When running the app on a connected Android device or emulator:

```bash
adb exec-out screencap -p > docs/screenshots/customer-home.png
adb exec-out screencap -p > docs/screenshots/route-map.png
adb exec-out screencap -p > docs/screenshots/payments-due.png
adb exec-out screencap -p > docs/screenshots/admin-console.png
```

Update the `.jpg` extensions in this README if replacing with `.png` captures.

---

## Roadmap

- Live DLT-registered SMS OTP gateway
- ASP.NET Core Web API + MySQL backend integration
- Continuous background driver GPS telemetry & live trip tracking
- Production UPI / Razorpay payment gateway integration

---

## License

Copyright © TIME BOUND. Proprietary software — all rights reserved unless otherwise specified by the repository owner.
