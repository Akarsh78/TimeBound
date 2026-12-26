# TIMEBOUND FTL Logistics Platform — Phase 1 Audit & Target Architecture

**Repository:** `https://github.com/Akarsh78/TimeBound`  
**Android Package:** `com.aistudio.timebound.fltgx` (`namespace = "com.example"`)  
**Platform Version:** `versionCode = 1`, `versionName = "1.0"` (`minSdk = 24`, `targetSdk = 37`, `compileSdk = 37`)  
**Audit Mode:** Read-only code inspection (zero application source changes made)

---

## Executive Summary

TIMEBOUND currently ships as a **well-structured, native Android (Kotlin + Jetpack Compose + Material 3) offline-first application** with working local authentication, Room persistence (14 tables), multi-stop FTL quote calculation, GST/company signup capture, a 9-document driver KYC wizard, an admin master-data console, real routing/geocoding integrations (Google APIs with OpenStreetMap fallback), a zero-trust Firestore ruleset for personal cloud data, and Firebase AI Logic (`Firebase.ai`) logistics advisory features.

However, **no production backend server exists in the repository**, and **five architectural blockers** prevent real multi-user commercial FTL operations today:

1. **Split Identity & Dual Persistence:** Google Sign-In (`Firebase.auth`) maps users into the single shared local demo account (`MainActivity.kt:319`), while mobile/password/OTP accounts never authenticate with Firebase and stay trapped device-locally in Room.
2. **Missing Business Roles & Central FTL Workflow:** Only `CUSTOMER`, `DRIVER`, and generic admin roles exist (`firestore.rules:24` allows only `CUSTOMER`/`DRIVER`). There is no `OWNER`, `FTL_MANAGER`, `FTL_EMPLOYEE / DISPATCHER`, or `VENDOR` separation, and no central order/dispatch/fleet backend.
3. **Destructive DB Migration & Production Demo Data:** `TimeboundDatabase.kt:60` uses `.fallbackToDestructiveMigration(true)` and `TimeboundApp.kt:33` unconditionally seeds demo accounts (including admin credentials) in all builds.
4. **No Fleet Dispatch, Driver Trip Execution, or Continuous Tracking:** The Driver portal only displays KYC status; the Admin panel only manages master data and KYC; there is no truck/driver assignment, no active trip state machine, no background GPS foreground service, no push notifications (FCM), and no cloud document storage.
5. **Client-Side Trust Violations:** Local repository methods allow self-marked customer KYC (`updateCustomerKyc`), unverified wallet top-ups (`rechargeWallet`), hard-deletion of driver applications (`deleteApplicationById`), and self-deletion of cloud user/trip docs (`firestore.rules:100,120`).

---

## Deliverable 1: Existing Functionality Inventory (10-Category Audit)

### 1. Fully Implemented Features (Working Locally / With Existing Integrations)
| Area | Evidence | Notes |
|---|---|---|
| Core Android & M3 UI Foundation | `app/build.gradle.kts`, `MainActivity.kt`, `Theme.kt` | Edge-to-edge Compose UI, adaptive wide/narrow admin layouts, brand palette preserved. |
| Room Relational Schema (v2, 14 tables) | `Entities.kt`, `TimeboundDatabase.kt`, `TimeboundDao.kt` | Users, OTPs, Cities, VehicleTypes, GoodsTypes, Trips (with multi-stop fields & fare range), Owners, Vehicles, Drivers, Applications, IdentityDocs, VerificationHistory, Notifications, AuditLogs. |
| GST, Official Mail, Accounts Mail Capture | `Entities.kt`, `AuthScreens.kt`, `CustomerProfileAndTabs.kt` | Validated GSTIN format and separate official/accounts email fields in signup & Business Details. |
| Full Truck Multi-Stop & Estimated Fare Range | `Entities.kt`, `SessionManager.kt`, `CustomerHomeAndPricing.kt` | Extra loading/unloading stops persisted locally; range pricing (`₹min – ₹max`) replaces exact fare promise. |
| Geocoding & Route Calculation | `PlacesSearchService.kt`, `RoutingService.kt`, `RoutingServiceTest.kt` | Live Google Places (New)/Geocoding/Routes v2 when `GOOGLE_MAPS_API_KEY` is configured, with Photon/Nominatim/OSRM fallback and clear error messaging. |
| Driver KYC Wizard & Local Validation | `DriverRegistrationScreen.kt` (1009 lines) | 4-step UI (5 logical steps) capturing owner, vehicle, driver, and 9 documents using zero-permission Android Photo Picker (`PickVisualMedia`) + Camera (`FileProvider`). |
| Admin Master-Data & KYC Review UI | `AdminPanelScreens.kt`, `AdminMasterTabs.kt`, `AdminDriverKycAndDialogs.kt` | Searchable/filterable CRUD for Cities, Vehicle Types, Goods Types, KYC status review, and read-only audit log list. Responsive split-pane layout on wide screens. |
| AI Logistics Advisor (Gemini via Firebase AI Logic) | `AiAssistantRepository.kt` | Streaming chat, multimodal document analyzer (<= 19 MB), structured JSON cargo compliance check with split-timeout failover (`gemini-4-hydrogen` → `gemini-3.5-flash-lite`) and App Check integration. |
| Firestore Personal Security Rules + Emulator Tests | `firestore.rules`, `firestore.test.js`, `firebase.json` | Default deny, owner isolation, schema key allowlists, immutable audit-like AI logs, non-future timestamp validation. |
| Basic Input Hygiene & Crypto Helpers | `SecurityUtils.kt` | PBKDF2WithHmacSHA256 hashing, constant-time `MessageDigest.isEqual`, 60s login lockout, admin OTP takeover guard, canonical path confinement on saved images. |

### 2. Partially Implemented Features
| Feature | What Works | What Is Missing | Evidence |
|---|---|---|---|
| Authentication | Local Room password/OTP login + Firebase Credential Manager Google Sign-In | Unified identity linking Firebase UID/JWT to backend user record; real SMS OTP gateway; password reset; token refresh & server sessions | `GoogleAuthHelper.kt`, `MainActivity.kt:316-326`, `TimeboundRepository.kt` |
| Cloud Trip Sync | Syncs basic trip fields for Google-signed-in users | Drops `extraLoadingStops`, `extraUnloadingStops`, `estimatedFareMin/Max`, `originAddress`, `destState`, cargo weight/material, assigned truck/driver; unreachable for mobile/password users | `CloudRepository.kt`, `FirestoreModelsAndError.kt:83-97` |
| Customer Profile & 5-Tab Footer | Home, My Trips, Payments (Due Payments card), AI, Help | Due payments/invoices are not backed by an authoritative ledger, GST invoice generator, or payment gateway | `MainActivity.kt:110-295`, `CustomerProfileAndTabs.kt` |
| Role-Based Navigation | Routes `CUSTOMER`, `DRIVER`, and `ADMIN`/`SUPER_ADMIN`/`OPERATIONS` | `ADMIN`, `SUPER_ADMIN`, and `OPERATIONS` all land on the identical `AdminPanelScreen` with zero permission differentiation | `MainActivity.kt:211-216` |
| App Check Attestation | Debug provider in debug builds, reCAPTCHA in release builds | `recaptcha_site_key` resource existence must be verified for release; `firebase-appcheck-debug` is declared as `implementation` rather than `debugImplementation` | `AppCheckHelper.kt:50-67`, `app/build.gradle.kts:117` |

### 3. UI-Only Features
| Feature | Location | Reality |
|---|---|---|
| Wallet Recharge UI | `CustomerProfileAndTabs.kt:997-1010`, `TimeboundRepository.kt:436-446` | Directly adds client-supplied number to Room `walletBalance` without Razorpay/UPI/server verification. |
| Self-Service KYC Toggle | `CustomerProfileAndTabs.kt:479`, `TimeboundRepository.kt:431` | Marks `kycDone = true` client-side without reviewer approval or document upload. |
| Driver "View Route" Preview | `DriverStatusScreen.kt`, `RouteMapScreen.kt` | Displays static/preview corridor only; no active assigned trip route or live driver telemetry. |
| Demo Role Quick-Login Buttons | `AuthScreens.kt:208, 233, 256` | One-tap `CUSTOMER`, `DRIVER`, and `SUPER_ADMIN` login bypassing real authentication. |

### 4. Local-Only Features (Not Shared Across Devices or Roles)
- All Vendor/Customer trips created via mobile/password accounts (never uploaded to Firestore or backend).
- All Driver KYC applications, owner/vehicle/driver records, verification history, and uploaded image files (`filesDir/private_docs/` — Admin on another device cannot view them!).
- All master data (`cities`, `vehicle_types`, `goods_types`) — Admin edits only modify the Admin's own phone.
- All in-app notifications (`notifications` table) and audit logs (`audit_logs` table).
- Saved booking drafts and multi-stop lists (DataStore).

### 5. Missing Backend Integrations
- **Zero backend server** (no NestJS/Node.js, no ASP.NET Core, no PostgreSQL/MySQL).
- `TimeboundApiContract.kt` is an unused Retrofit interface with no Retrofit builder, interceptor, auth token refresh, or OkHttp client wired to it.
- **Missing SDKs/Services:**
  - Firebase Cloud Messaging (`firebase-messaging`) — not in `libs.versions.toml` or `app/build.gradle.kts`.
  - Cloud Object Storage (`firebase-storage` or S3/GCS pre-signed upload client) — absent.
  - Location SDK (`play-services-location`) — **commented out** at `app/build.gradle.kts:123`.
  - WorkManager (`androidx.work:work-runtime-ktx`) — absent (needed for offline GPS/document upload retry).
  - CameraX (`camera-*`) — commented out at `app/build.gradle.kts:90-93` (system camera intent is used instead).
  - Real SMS OTP provider (MSG91 / Twilio / Firebase Phone Auth), Payment Gateway (Razorpay), and Email/GST verification API.

### 6. Security Weaknesses
| Severity | Finding | Location | Remediation |
|---|---|---|---|
| **Critical** | Demo admin/customer/driver accounts seeded unconditionally in all builds (including release) | `TimeboundApp.kt:33`, `TimeboundDatabase.kt:67` | Gate strictly behind `BuildConfig.DEBUG` or move to separate debug test fixtures; never seed privileged credentials in release APKs. |
| **Critical** | Unauthenticated role switchers (`loginDemoRole`) exposed in login UI and wired to Google Sign-In callback | `AuthScreens.kt:208,233,256`, `MainActivity.kt:319` | Remove demo buttons from release builds; bind Google Sign-In directly to Firebase UID / backend account record. |
| **Critical** | No backend-enforced RBAC for 5 business roles; `firestore.rules` rejects all staff roles | `firestore.rules:24`, `MainActivity.kt:211-216` | Move authoritative authorization to backend API with RBAC middleware + custom claims/server role tables. |
| **High** | Hard-coded starting wallet balance (`4250.0` cloud / `2450.0` default) & unverified client recharge | `CloudRepository.kt:55`, `FirestoreModelsAndError.kt:76`, `Entities.kt:105`, `TimeboundRepository.kt:436` | Default balance to `0.0`; record immutable double-entry ledger entries server-side via payment webhooks only. |
| **High** | Client-side self-approval of customer KYC | `CustomerProfileAndTabs.kt:479`, `TimeboundRepository.kt:431` | Enforce server-side KYC review workflow before flipping `kyc_verified`. |
| **High** | Hard-deletion of driver applications and cloud users/trips undermines audit & financial trails | `AdminDriverKycAndDialogs.kt:437`, `TimeboundDao.kt:151`, `firestore.rules:100,120` | Replace with soft-delete (`deleted_at`, `status = DEACTIVATED`) and immutable audit logs; block client deletes on trips/invoices. |
| **Medium** | PII logged on Firestore errors (`email`, `userId`, `tenantId`, `providerInfo`) | `FirestoreModelsAndError.kt:40-63` | Redact PII in release builds; route structured sanitized telemetry to Crashlytics/observability. |
| **Medium** | `PBKDF2WithHmacSHA256` with client-side execution (consider Argon2id / scrypt or >= 210k PBKDF2 on server) | `SecurityUtils.kt` | Perform password hashing strictly on the backend server (Argon2id/scrypt). |
| **Medium** | `firebase-appcheck-debug` included in `implementation` configuration | `app/build.gradle.kts:117` | Switch to `debugImplementation` so debug factory code is excluded from release builds. |
| **Medium** | Release code shrinking disabled (`isMinifyEnabled = false`) | `app/build.gradle.kts:46` | Enable R8 minification & resource shrinking after testing ProGuard/Moshi/Room/Firebase keep rules. |

### 7. Database Design Problems (Current Room Schema)
- `.fallbackToDestructiveMigration(true)` (`TimeboundDatabase.kt:60`) **wipes all user data on any schema upgrade**.
- `TripEntity` lacks FTL operational attributes: cargo weight/unit, package count/quantity, material description, preferred loading date/time window, special instructions, assigned `truck_id`/`driver_id`, `assigned_by`, `internal_remarks`, structured order state machine, `idempotency_key`, and document/invoice links.
- Multi-stop addresses are serialized strings inside `TripEntity` rather than a normalized `order_stops` table (prevents per-stop ETA, geofence arrival, loading/unloading photos, and POD tracking).
- No `trucks` (fleet master distinct from driver onboarding apps), `assignments` (with single-active-trip lock), `trip_events`, `gps_locations`, `invoices`, `payments`, `employees`, or `roles_permissions` tables.
- `IdentityDocumentEntity` is scoped exclusively to driver KYC and stores local device paths instead of cloud object keys + signed URL metadata + expiry dates.
- Currency fields use `Double` (floating-point precision risk for GST/invoicing); production DB must use `NUMERIC(12,2)` or integer paise (`BIGINT`).

### 8. Broken or Incomplete Workflows
1. **Google Sign-In Account Collision (`MainActivity.kt:319`):** Signing in with any Google account logs into the shared local demo customer (`9876543210`) instead of an isolated user profile keyed to `firebaseUser.uid`.
2. **Cross-Device Document Review Impossible:** Admin cannot view driver KYC images uploaded from a driver's phone.
3. **Missing Order-to-Cash Lifecycle:** Customer creates a trip → stops at `"Confirmed"` locally. No FTL review/approval, no truck/driver assignment, no driver accept/reject, no pickup/loading/LR, no transit GPS, no unloading/POD, no invoice/settlement.
4. **Driver Portal Dead-End:** `DriverStatusScreen.kt` has no trips inbox, no status update actions, no LR/POD uploader, no delay/incident form.
5. **No Duplicate Order Protection:** Tapping book twice can create duplicate trips (no idempotency key).
6. **Admin Deletion of KYC Records:** Hard-deletes application history instead of archiving.

### 9. Performance & Maintainability Issues
- Oversized Compose screen files exceeding modularity guidelines: `DriverRegistrationScreen.kt` (1009 lines), `AdminMasterTabs.kt` (889 lines), `AdminDriverKycAndDialogs.kt` (655 lines), `CustomerProfileAndTabs.kt` (>1010 lines). Should be split into focused feature packages during Phase 2+.
- Pre-existing deprecation warning: `MenuAnchorType` → `ExposedDropdownMenuAnchorType` in `DriverRegistrationScreen.kt:56,406,439`.
- `DriverRegistrationScreen.kt` decodes full document files synchronously on main/UI thread risk inside picker callbacks if large images are selected — move copying/downsampling strictly to `Dispatchers.IO`.
- Missing pagination on Room/Admin queries (`allTrips`, `audit_logs`, driver KYC queue) — will degrade once orders/GPS rows reach thousands.

### 10. Deployment & Google Play Store Blockers
- **Missing Android Manifest Permissions** (when implementing Phases 6–8):
  - `POST_NOTIFICATIONS` (Android 13+ FCM runtime permission)
  - `FOREGROUND_SERVICE` & `FOREGROUND_SERVICE_LOCATION` (Android 14+ targetSdk 37 requirement)
  - `ACCESS_BACKGROUND_LOCATION` (only if driver selects "Allow all the time" during active trip, with prominent in-app disclosure + Play Console declaration video)
- **Play Store Compliance Strengths (Keep!):** Uses zero-permission Android Photo Picker (`PickVisualMedia`), `allowBackup="false"`, no broad storage permissions (`READ_MEDIA_IMAGES` / `READ_EXTERNAL_STORAGE`), app title `TIME BOUND` is 10 chars (<= 30 limit), no DCL.
- **Release Config Verification Needed:**
  - `KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_PASSWORD` env vars must be supplied in CI/CD (`app/build.gradle.kts:28-34` — do not alter `signingConfigs` in AI Studio).
  - Verify `recaptcha_site_key` string resource for release App Check.
  - Complete Play Data Safety form (precise location, identity documents, business email/GST, financial/invoice info, camera/photos).
  - Provide Privacy Policy URL, account deletion request flow, and Demo Reviewer credentials (isolated sandbox environment, never production admin).
  - Configure release R8/ProGuard rules & enable `isMinifyEnabled = true`.

---

## Deliverable 2: Missing Functionality Report (Mapped to Phases 2–14)

| Phase | Required Capability | Current Status | Gap Summary |
|---|---|---|---|
| **Phase 2** | 5 Business Roles (`OWNER`, `FTL_MANAGER`, `FTL_EMPLOYEE`, `VENDOR`, `DRIVER`) | Missing | Replace flat roles with granular RBAC matrix enforced server-side + role-specific Android dashboards/navigation. |
| **Phase 3** | Vendor Order Management | Partial (UI only locally) | Add material description, weight/quantity/unit, preferred loading date, special instructions, supporting doc uploads, order ref ID generator, idempotency, server-side status/assignment/invoice views. |
| **Phase 4** | Central FTL Order Management | Missing | Order queue with filters (status, city, truck type, date, vendor, driver), timeline, internal remarks, approval/rejection workflow, assignment & status history, immutable audit log. |
| **Phase 5** | Truck & Driver Dispatch | Missing | Fleet CRUD (RC/insurance/fitness/permit/PUC expiry tracking + alerts), driver license expiry, manual & suggested matching (city/capacity/availability), transactional double-allocation lock. |
| **Phase 6** | Driver Trip Execution | Missing | Trip assignment inbox, Accept/Reject with reason, controlled state transitions (`ASSIGNED → ACCEPTED → EN_ROUTE_TO_LOADING → ARRIVED_LOADING → LOADING → IN_TRANSIT → ARRIVED_UNLOADING → UNLOADING → DELIVERED`), LR/loading/POD photo uploads, delay/incident reporting. |
| **Phase 7** | Live Continuous GPS & Map Tracking | Partial (one-shot routing only) | Foreground service (`foregroundServiceType="location"`), WorkManager offline queue, adaptive sampling (e.g., 10–30s moving / 2m idle), active-trip-only privacy gate, vendor-scoped tracking API, staff live fleet map. |
| **Phase 8** | Real-Time Push Notifications (FCM) | Missing | `firebase-messaging`, device token registration/rotation, event-driven triggers (order placed/approved, assigned, accepted, delayed, delivered, doc expiry), in-app notification center, unread badge, deep linking. |
| **Phase 9** | Cloud Document Management | Missing | Object storage upload via pre-signed URLs for LR, Invoice, E-way bill, loading/unloading photos, POD, vehicle/driver compliance docs; MIME/size validation; malware scan hook; role-scoped short-lived download URLs. |
| **Phase 10** | Centralized Backend & DB | Missing | Production API service, relational DB, migrations, OpenAPI spec, background job queue, health/readiness probes. |
| **Phase 11** | Security & Compliance Hardening | Partial | Remove prod demo seeds/logins, rate limiting, MFA for `OWNER`/`FTL_MANAGER`, R8 minify, PII log scrubbing, audit immutability, Play Store background location compliance. |
| **Phase 12** | Independent QA (25 Workflows) | Partial (17 unit + 4 rules tests) | Automated API integration, DB concurrency (double-allocation), RBAC negative tests, Robolectric UI tests, E2E staging suite, load tests. |
| **Phase 13** | Performance & UI/UX Polish | Partial | Modularize large screens, pagination/Paging 3, offline cache indicators, loading/empty/error states, fix `MenuAnchorType` deprecation. |
| **Phase 14** | Production Deployment | Not Started | Docker/CI-CD, PostgreSQL backups/PITR, staging/prod secrets, monitoring/Crashlytics, signed AAB Play Store checklist. |

---

## Deliverable 3: Target Architecture

### Evaluation: Firebase-Only vs. Node.js/NestJS + PostgreSQL (Hybrid)

| Criterion | Option A: Firebase-Only (Firestore + Cloud Functions) | Option B: **Recommended Hybrid** — NestJS (TypeScript) + PostgreSQL + Firebase Auth/FCM/AI |
|---|---|---|
| **Preventing Double Truck Allocation** | Requires careful transaction docs; harder under complex multi-truck/driver/schedule overlap queries. | **Native ACID PostgreSQL** partial unique indexes & `SELECT ... FOR UPDATE` row locking guarantee zero double-booking. |
| **Complex FTL Filtering & Reporting** | Weak ad-hoc joins/aggregations across vendors, orders, stops, trucks, drivers, invoices, expiry dates; composite index sprawl. | **First-class SQL joins**, materialized views, GST/revenue/utilization reports, indexed date/city/status filters. |
| **GPS Time-Series Telemetry** | Expensive per-write Firestore billing at high ping frequency (e.g., 100 trucks × 15s = 576k writes/day!). | **Cost-predictable PostgreSQL + PostGIS/partitioned monthly table** (or TimescaleDB) with batch ingestion. |
| **5-Role Backend RBAC & Audit Trail** | Complex security rules mirroring business logic; easy to misconfigure across cross-tenant FTL staff queries. | **Centralized NestJS Guards + Policy Service + append-only `audit_logs`** with clean TypeScript unit/E2E tests. |
| **Money & GST Precision** | JS number / Firestore float risks. | Exact `NUMERIC(12,2)` / integer paise ledger math. |
| **Mobile Ecosystem Fit** | Native SDK, built-in offline cache. | Keeps **Firebase Auth**, **FCM**, **App Check**, and **Firebase AI Logic** (no client API key); Retrofit + Room handles offline cache/outbox cleanly. |
| **Operational Overhead** | Lowest (zero server ops). | Requires hosted container + managed PostgreSQL (e.g., Cloud Run + Cloud SQL or Railway/Render/ECS). |

### Recommended Architecture Decision: **Option B (Hybrid Enterprise FTL)**
- **Authoritative Backend:** **Node.js (NestJS + TypeScript)** REST API + **Prisma** (or Drizzle/TypeORM) migrations + **OpenAPI/Swagger**.
- **Primary Database:** **PostgreSQL 16+** (with PostGIS extension for geofencing/distance queries and monthly partitioning for `gps_locations`).
- **Object Storage:** **Google Cloud Storage** or **S3-compatible private bucket** (zero public ACLs; pre-signed PUT/GET URLs, 5–15 min TTL).
- **Retained Firebase Services (Keep What Already Works):**
  - **Firebase Auth** (Google Sign-In + Phone/Email) — Android sends Firebase ID Token (`Authorization: Bearer <token>`), NestJS verifies token with `firebase-admin` SDK and maps to backend `users` + `employees`/`vendors`/`drivers` roles.
  - **Firebase Cloud Messaging (FCM)** — server-triggered push notifications & topic/token routing.
  - **Firebase App Check** — bot/abuse protection on AI & sensitive endpoints.
  - **Firebase AI Logic (`Firebase.ai`)** — stays directly on Android for logistics chat, doc summary, and cargo compliance check.
  - **Crashlytics / Cloud Logging** — redacted production crash & API observability.
- **Background Jobs:** **BullMQ + Redis** (or Cloud Tasks) for doc expiry daily alerts, FCM retries, invoice PDF generation, and GPS rollup.
- **Android Client Strategy:** Keep existing Kotlin/Compose/M3 app, keep existing **Room** as **read cache + offline mutation outbox** (using real versioned migrations — removing `fallbackToDestructiveMigration`), wire **Retrofit + OkHttp + Moshi** to NestJS API with Auth interceptor, token refresh, and WorkManager sync worker.

```
┌─────────────────────────────────────────────────────────────────────────┐
│                     ANDROID APP (TIME BOUND - Kotlin/Compose)          │
│  [Vendor UI] [Driver UI + FGS GPS] [Owner/Manager/Dispatcher Console]   │
│  [Room Cache + Outbox]  [Retrofit/OkHttp]  [WorkManager]  [Firebase.ai] │
└───────────────┬──────────────────────────────────────────┬──────────────┘
                │ HTTPS + Bearer Firebase ID Token         │ Attested
                ▼                                          ▼
┌───────────────────────────────────────────┐   ┌─────────────────────────┐
│     NESTJS API (Node.js / TypeScript)     │   │    FIREBASE SERVICES    │
│  Auth Guard + 5-Role RBAC + Rate Limiter  │◄──┤  Auth (ID Tokens)       │
│  Orders • Dispatch • Fleet • Trips • Docs │   │  FCM (Push Alerts)      │
│  GPS Batch Ingest • Invoices • Audit Logs │   │  App Check • AI Logic   │
└───────┬───────────────────────┬───────────┘   └─────────────────────────┘
        │ ACID Tx / Locks       │ Pre-Signed URLs
        ▼                       ▼
┌─────────────────────┐  ┌─────────────────────────┐
│   POSTGRESQL 16+    │  │  PRIVATE OBJECT STORAGE │
│  + PostGIS (Geo)    │  │  (GCS / S3 Bucket)      │
│  + Partitioned GPS  │  │  LR, POD, E-Way, KYC    │
└─────────────────────┘  └─────────────────────────┘
```

*(Alternative Note: If zero external backend hosting is preferred initially inside AI Studio, **Option A — Firebase Firestore + Cloud Functions + Storage + FCM** can deliver a phased MVP, though PostgreSQL + NestJS is strongly superior for commercial FTL dispatch locking, GPS volume, and GST financial reporting.)*

---

## Deliverable 4: Complete Relational Database Design (PostgreSQL 16+)

**Conventions:** `UUID` primary keys (`gen_random_uuid()`), `TIMESTAMPTZ` UTC timestamps, `NUMERIC(12,2)` for money (INR), soft delete via `deleted_at TIMESTAMPTZ NULL`, zero hard-deletes on operational/financial/audit records.

### Core Tables, Keys, Constraints & Indexes

1. **`users`** (Identity anchor linked to Firebase Auth UID)
   - `id UUID PK`, `firebase_uid TEXT UNIQUE NOT NULL`, `email TEXT UNIQUE`, `phone_e164 TEXT UNIQUE`, `full_name TEXT NOT NULL`, `primary_role TEXT NOT NULL CHECK (primary_role IN ('OWNER','FTL_MANAGER','FTL_EMPLOYEE','VENDOR','DRIVER'))`, `status TEXT NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE','SUSPENDED','DEACTIVATED'))`, `mfa_enabled BOOLEAN DEFAULT FALSE`, `last_login_at TIMESTAMPTZ`, `created_at`, `updated_at`, `deleted_at`.
   - **Indexes:** `idx_users_role_status (primary_role, status)`.

2. **`role_permissions`** (Server-driven capability matrix)
   - `role TEXT NOT NULL`, `permission_code TEXT NOT NULL`, `PK (role, permission_code)`.
   - Example codes: `ORDER_CREATE`, `ORDER_READ_ALL`, `ORDER_APPROVE`, `ORDER_ASSIGN`, `FLEET_MANAGE`, `EMPLOYEE_MANAGE`, `REPORT_FINANCE`, `AUDIT_READ`, `TRIP_EXECUTE`, `GPS_VIEW_ALL`, `DOC_VERIFY`.

3. **`employees`** (Owner, FTL Managers, FTL Dispatchers)
   - `id UUID PK`, `user_id UUID UNIQUE NOT NULL FK → users(id)`, `employee_code TEXT UNIQUE NOT NULL`, `department TEXT DEFAULT 'FTL'`, `can_assign_trucks BOOLEAN DEFAULT FALSE`, `can_approve_orders BOOLEAN DEFAULT FALSE`, `assigned_region_city_ids UUID[]`, `created_by UUID FK → users(id)`, `created_at`, `updated_at`, `deleted_at`.

4. **`vendors`** (Shipper / Business customers)
   - `id UUID PK`, `user_id UUID UNIQUE NOT NULL FK → users(id)`, `company_name TEXT NOT NULL`, `gstin CHAR(15) UNIQUE CHECK (gstin ~ '^[0-9]{2}[A-Z]{5}[0-9]{4}[A-Z][1-9A-Z]Z[0-9A-Z]$')`, `official_email TEXT NOT NULL`, `accounts_email TEXT NOT NULL`, `billing_address TEXT`, `credit_limit_inr NUMERIC(12,2) DEFAULT 0`, `payment_terms_days INT DEFAULT 0`, `kyc_status TEXT NOT NULL DEFAULT 'PENDING' CHECK (kyc_status IN ('PENDING','UNDER_REVIEW','APPROVED','REJECTED'))`, `verified_by UUID FK → employees(id)`, `verified_at TIMESTAMPTZ`, `created_at`, `updated_at`, `deleted_at`.

5. **`cities`**, **`vehicle_types`**, **`goods_types`** (Master configuration synced from Admin)
   - `cities`: `id UUID PK`, `name TEXT NOT NULL`, `state TEXT NOT NULL`, `lat DOUBLE PRECISION`, `lng DOUBLE PRECISION`, `hub_distance_km INT`, `is_active BOOLEAN DEFAULT TRUE`, `UNIQUE (LOWER(name), LOWER(state))`.
   - `vehicle_types`: `id UUID PK`, `name TEXT UNIQUE NOT NULL`, `body_length TEXT`, `dimensions TEXT`, `capacity_tons NUMERIC(6,2) NOT NULL CHECK (capacity_tons > 0)`, `min_fare_inr NUMERIC(12,2) NOT NULL`, `per_km_rate_inr NUMERIC(10,2) NOT NULL`, `extra_charges_inr NUMERIC(12,2) DEFAULT 0`, `image_key TEXT`, `is_active BOOLEAN DEFAULT TRUE`.
   - `goods_types`: `id UUID PK`, `name TEXT UNIQUE NOT NULL`, `handling_instructions TEXT`, `is_restricted BOOLEAN DEFAULT FALSE`, `requires_review BOOLEAN DEFAULT FALSE`, `is_active BOOLEAN DEFAULT TRUE`.

6. **`drivers`** (Operational driver profile + KYC status)
   - `id UUID PK`, `user_id UUID UNIQUE NOT NULL FK → users(id)`, `owner_full_name TEXT NOT NULL`, `aadhaar_last4 CHAR(4)`, `pan_masked TEXT`, `license_number TEXT UNIQUE`, `license_expiry_date DATE`, `operating_city_id UUID FK → cities(id)`, `kyc_status TEXT NOT NULL DEFAULT 'PENDING' CHECK (kyc_status IN ('PENDING','UNDER_REVIEW','RESUBMISSION_REQUIRED','APPROVED','REJECTED','SUSPENDED','DEACTIVATED'))`, `availability_status TEXT NOT NULL DEFAULT 'OFFLINE' CHECK (availability_status IN ('AVAILABLE','ASSIGNED','ON_TRIP','OFFLINE','SUSPENDED'))`, `consent_accepted_at TIMESTAMPTZ`, `reviewed_by UUID FK → employees(id)`, `reviewed_at TIMESTAMPTZ`, `review_remarks TEXT`, `created_at`, `updated_at`, `deleted_at`.
   - **Indexes:** `idx_drivers_city_avail (operating_city_id, availability_status) WHERE kyc_status = 'APPROVED'`, `idx_drivers_lic_expiry (license_expiry_date)`.

7. **`trucks`** (Company-managed / attached fleet)
   - `id UUID PK`, `registration_number TEXT UNIQUE NOT NULL` (normalized uppercase alphanumeric), `vehicle_type_id UUID NOT NULL FK → vehicle_types(id)`, `home_city_id UUID FK → cities(id)`, `ownership_type TEXT NOT NULL CHECK (ownership_type IN ('COMPANY_OWNED','ATTACHED_PARTNER','MARKET_HIRED'))`, `owner_driver_id UUID FK → drivers(id)`, `capacity_tons NUMERIC(6,2) NOT NULL`, `operational_status TEXT NOT NULL DEFAULT 'AVAILABLE' CHECK (operational_status IN ('AVAILABLE','RESERVED','IN_TRANSIT','MAINTENANCE','INACTIVE'))`, `rc_expiry DATE`, `insurance_expiry DATE`, `fitness_expiry DATE`, `permit_expiry DATE`, `puc_expiry DATE`, `created_at`, `updated_at`, `deleted_at`.
   - **Indexes:** `idx_trucks_dispatch (vehicle_type_id, home_city_id, operational_status)`, `idx_trucks_expiries (insurance_expiry, fitness_expiry, permit_expiry, puc_expiry)`.

8. **`ftl_orders`** (Central FTL booking lifecycle)
   - `id UUID PK`, `order_ref TEXT UNIQUE NOT NULL` (e.g., `TB-FTL-2026-000142`), `vendor_id UUID NOT NULL FK → vendors(id)`, `vehicle_type_id UUID NOT NULL FK → vehicle_types(id)`, `goods_type_id UUID NOT NULL FK → goods_types(id)`, `load_type TEXT NOT NULL DEFAULT 'FTL' CHECK (load_type IN ('FTL','PTL'))`, `material_description TEXT NOT NULL`, `weight_tons NUMERIC(8,2) NOT NULL CHECK (weight_tons > 0)`, `package_quantity INT`, `package_unit TEXT`, `preferred_loading_date DATE NOT NULL`, `preferred_loading_slot TEXT`, `special_instructions TEXT`, `distance_km NUMERIC(8,2)`, `estimated_fare_min_inr NUMERIC(12,2)`, `estimated_fare_max_inr NUMERIC(12,2)`, `agreed_freight_inr NUMERIC(12,2)`, `status TEXT NOT NULL CHECK (status IN ('SUBMITTED','UNDER_REVIEW','APPROVED','REJECTED','DISPATCH_PENDING','ASSIGNED','DRIVER_ACCEPTED','LOADING','IN_TRANSIT','UNLOADING','DELIVERED','CANCELLED'))`, `internal_remarks TEXT`, `rejection_reason TEXT`, `approved_by UUID FK → employees(id)`, `approved_at TIMESTAMPTZ`, `idempotency_key TEXT UNIQUE NOT NULL`, `version INT NOT NULL DEFAULT 1` (optimistic locking), `created_at`, `updated_at`.
   - **Indexes:** `idx_orders_vendor_created (vendor_id, created_at DESC)`, `idx_orders_status_date (status, preferred_loading_date)`, `idx_orders_ref_trgm` (fast search).

9. **`order_stops`** (Normalized multi-stop loading & unloading points)
   - `id UUID PK`, `order_id UUID NOT NULL FK → ftl_orders(id)`, `stop_type TEXT NOT NULL CHECK (stop_type IN ('LOADING','UNLOADING'))`, `sequence_no INT NOT NULL`, `contact_name TEXT`, `contact_phone TEXT`, `address_line TEXT NOT NULL`, `city TEXT NOT NULL`, `state TEXT`, `pincode CHAR(6)`, `lat DOUBLE PRECISION`, `lng DOUBLE PRECISION`, `status TEXT NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING','ARRIVED','IN_PROGRESS','COMPLETED'))`, `arrived_at TIMESTAMPTZ`, `completed_at TIMESTAMPTZ`, `UNIQUE (order_id, stop_type, sequence_no)`.

10. **`assignments`** (Double-Allocation Prevention Core!)
    - `id UUID PK`, `order_id UUID NOT NULL FK → ftl_orders(id)`, `truck_id UUID NOT NULL FK → trucks(id)`, `driver_id UUID NOT NULL FK → drivers(id)`, `assigned_by UUID NOT NULL FK → employees(id)`, `assignment_status TEXT NOT NULL CHECK (assignment_status IN ('OFFERED','ACCEPTED','REJECTED','ACTIVE','COMPLETED','CANCELLED','REASSIGNED'))`, `rejection_reason TEXT`, `offered_at TIMESTAMPTZ DEFAULT NOW()`, `responded_at TIMESTAMPTZ`, `started_at TIMESTAMPTZ`, `completed_at TIMESTAMPTZ`, `is_active BOOLEAN NOT NULL DEFAULT TRUE`.
    - **Critical Concurrency Constraints (Partial Unique Indexes):**
      - `CREATE UNIQUE INDEX uq_active_order_assignment ON assignments (order_id) WHERE is_active = TRUE;`
      - `CREATE UNIQUE INDEX uq_active_truck_assignment ON assignments (truck_id) WHERE is_active = TRUE;`
      - `CREATE UNIQUE INDEX uq_active_driver_assignment ON assignments (driver_id) WHERE is_active = TRUE;`
    - Executed inside a single PostgreSQL transaction locking `trucks`, `drivers`, and `ftl_orders` rows with `SELECT ... FOR UPDATE`.

11. **`trip_events`** (Immutable chronological timeline + incidents/delays)
    - `id UUID PK`, `order_id UUID NOT NULL FK → ftl_orders(id)`, `assignment_id UUID FK → assignments(id)`, `actor_user_id UUID NOT NULL FK → users(id)`, `event_type TEXT NOT NULL` (`STATUS_CHANGE`, `DELAY_REPORTED`, `INCIDENT_REPORTED`, `STOP_ARRIVED`, `DOC_UPLOADED`, `NOTE`), `from_status TEXT`, `to_status TEXT`, `delay_minutes INT`, `incident_severity TEXT CHECK (incident_severity IN ('LOW','MEDIUM','HIGH','CRITICAL'))`, `remarks TEXT`, `lat DOUBLE PRECISION`, `lng DOUBLE PRECISION`, `created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()`.
    - **Index:** `idx_trip_events_order_time (order_id, created_at ASC)`.

12. **`gps_locations`** (Monthly range-partitioned high-volume telemetry)
    - `id BIGSERIAL`, `assignment_id UUID NOT NULL`, `order_id UUID NOT NULL`, `truck_id UUID NOT NULL`, `driver_id UUID NOT NULL`, `lat DOUBLE PRECISION NOT NULL`, `lng DOUBLE PRECISION NOT NULL`, `speed_mps REAL`, `heading_deg REAL`, `accuracy_m REAL`, `battery_pct SMALLINT`, `recorded_at TIMESTAMPTZ NOT NULL`, `received_at TIMESTAMPTZ NOT NULL DEFAULT NOW()`, `PRIMARY KEY (id, recorded_at)` **PARTITION BY RANGE (`recorded_at`)**.
    - **Indexes per partition:** `(order_id, recorded_at DESC)`, `(truck_id, recorded_at DESC)`. Plus a compact `truck_last_locations` 1-row-per-truck materialized/upsert table for instant fleet map rendering.
    - **Retention Policy:** Hot 90 days in PostgreSQL → archive compressed Parquet/JSON to Cold GCS/S3 for 12–24 months.

13. **`documents`** (Unified cloud document registry)
    - `id UUID PK`, `owner_entity_type TEXT NOT NULL CHECK (owner_entity_type IN ('ORDER','TRUCK','DRIVER','VENDOR'))`, `owner_entity_id UUID NOT NULL`, `doc_type TEXT NOT NULL` (`LR_COPY`, `INVOICE`, `EWAY_BILL`, `LOADING_PHOTO`, `UNLOADING_PHOTO`, `POD`, `RC_FRONT`, `RC_BACK`, `DL_FRONT`, `DL_BACK`, `AADHAAR_FRONT`, `AADHAAR_BACK`, `PAN_FRONT`, `PAN_BACK`, `OWNER_SELFIE`, `INSURANCE`, `FITNESS`, `PERMIT`, `PUC`, `GST_CERT`), `storage_key TEXT UNIQUE NOT NULL`, `original_filename TEXT`, `mime_type TEXT NOT NULL`, `size_bytes BIGINT NOT NULL CHECK (size_bytes > 0 AND size_bytes <= 20971520)`, `sha256_hex CHAR(64)`, `expiry_date DATE`, `verification_status TEXT DEFAULT 'UPLOADED' CHECK (verification_status IN ('UPLOADED','VERIFIED','REJECTED','EXPIRED'))`, `uploaded_by UUID NOT NULL FK → users(id)`, `verified_by UUID FK → employees(id)`, `created_at TIMESTAMPTZ`, `deleted_at TIMESTAMPTZ`.

14. **`invoices` & `payments`** (Authoritative billing & due-payment ledger)
    - `invoices`: `id UUID PK`, `invoice_number TEXT UNIQUE NOT NULL`, `order_id UUID UNIQUE NOT NULL FK → ftl_orders(id)`, `vendor_id UUID NOT NULL FK → vendors(id)`, `subtotal_inr NUMERIC(12,2) NOT NULL`, `gst_rate_pct NUMERIC(5,2) NOT NULL`, `gst_amount_inr NUMERIC(12,2) NOT NULL`, `total_inr NUMERIC(12,2) NOT NULL`, `amount_paid_inr NUMERIC(12,2) NOT NULL DEFAULT 0`, `due_date DATE`, `status TEXT NOT NULL CHECK (status IN ('DRAFT','ISSUED','PARTIALLY_PAID','PAID','OVERDUE','CANCELLED'))`, `pdf_document_id UUID FK → documents(id)`, `created_at`, `updated_at`.
    - `payments`: `id UUID PK`, `invoice_id UUID NOT NULL FK → invoices(id)`, `gateway_provider TEXT`, `gateway_payment_id TEXT UNIQUE`, `amount_inr NUMERIC(12,2) NOT NULL CHECK (amount_inr > 0)`, `status TEXT NOT NULL CHECK (status IN ('PENDING','CONFIRMED','FAILED','REFUNDED'))`, `recorded_by UUID FK → users(id)`, `paid_at TIMESTAMPTZ`, `created_at`.

15. **`notifications` & `device_tokens`**
    - `device_tokens`: `id UUID PK`, `user_id UUID NOT NULL FK → users(id)`, `fcm_token TEXT UNIQUE NOT NULL`, `platform TEXT DEFAULT 'ANDROID'`, `app_version TEXT`, `last_seen_at TIMESTAMPTZ`, `revoked_at TIMESTAMPTZ`.
    - `notifications`: `id UUID PK`, `user_id UUID NOT NULL FK → users(id)`, `title TEXT NOT NULL`, `body TEXT NOT NULL`, `category TEXT NOT NULL`, `deep_link_type TEXT`, `deep_link_id UUID`, `is_read BOOLEAN DEFAULT FALSE`, `read_at TIMESTAMPTZ`, `created_at TIMESTAMPTZ`.
    - **Index:** `idx_notif_user_unread (user_id, created_at DESC) WHERE is_read = FALSE`.

16. **`audit_logs`** (Append-only, non-mutable compliance log)
    - `id BIGSERIAL PK`, `actor_user_id UUID FK → users(id)`, `actor_role TEXT`, `action TEXT NOT NULL`, `entity_type TEXT NOT NULL`, `entity_id TEXT NOT NULL`, `before_json JSONB`, `after_json JSONB`, `ip_address INET`, `user_agent TEXT`, `request_id UUID`, `created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()`.
    - **Security Rule:** Database role used by NestJS API receives `INSERT, SELECT` only on `audit_logs` (`REVOKE UPDATE, DELETE`).

**Migration Policy:** Zero destructive migrations in staging/prod. Every schema change ships as a forward-only Prisma/SQL migration (`V001__init.sql`, `V002__...`), tested in CI on a seeded database copy before deployment. Android Room also switches to explicit `Migration(from, to)` classes.

---

## Deliverable 5: REST API Specification (`/api/v1`)

**Common Headers:** `Authorization: Bearer <Firebase ID Token>`, `X-Request-Id: <uuid>`, `Idempotency-Key: <uuid>` (required on `POST /orders`, `POST /assignments`, `POST /payments`).  
**Standard Error Envelope:**
```json
{ "success": false, "error": { "code": "TRUCK_ALREADY_ASSIGNED", "message": "...", "requestId": "..." } }
```

### Role Access Matrix (`✓` Allowed, `Own` Scoped to Self, `—` Denied)
| Module / Action | OWNER | FTL_MANAGER | FTL_EMPLOYEE | VENDOR | DRIVER |
|---|:---:|:---:|:---:|:---:|:---:|
| Manage employees & roles | ✓ | — | — | — | — |
| Financial reports & invoices (all) | ✓ | Read | — | Own | — |
| Approve / Reject vendor orders | ✓ | ✓ | —* | — | — |
| Create / Cancel own FTL order | — | — | — | Own | — |
| View / Filter central orders | ✓ | ✓ | ✓ | Own | Assigned |
| Assign / Reassign truck & driver | ✓ | ✓ | If flag set | — | — |
| Manage fleet trucks & expiry docs | ✓ | ✓ | Read | — | Own RC |
| Verify Driver / Vendor KYC | ✓ | ✓ | Read | — | — |
| Accept / Reject / Execute trip | — | — | — | — | Assigned |
| Submit GPS location pings | — | — | — | — | Active Trip |
| View Live Fleet Map (all trucks) | ✓ | ✓ | ✓ | — | — |
| View Single Order Live Location | ✓ | ✓ | ✓ | Own | Assigned |
| Read Immutable Audit Logs | ✓ | Read (Ops) | — | — | — |

*\* Configurable per `employees.can_approve_orders` / `employees.can_assign_trucks` flags.*

### Key Endpoints
- **Auth & Session:**
  - `POST /auth/sync` — verifies Firebase ID token, creates/fetches user profile, returns role + permissions + profile.
  - `POST /auth/device-tokens` / `DELETE /auth/device-tokens/{token}` — register/revoke FCM token.
- **Employees (Owner only):**
  - `GET /employees`, `POST /employees`, `PATCH /employees/{id}` (flags, region, suspend).
- **Master Data:**
  - `GET /master/cities|vehicle-types|goods-types` (public/auth active list).
  - `POST / PATCH /admin/master/{resource}` (Owner / FTL Manager).
- **Vendors:**
  - `GET /vendors/me`, `PUT /vendors/me` (company, GSTIN, official/accounts mail).
  - `GET /vendors`, `PATCH /vendors/{id}/kyc` (Owner / FTL Manager).
- **Orders (Vendor & FTL Central):**
  - `POST /orders` (`Idempotency-Key` required) — validates active city/truck/non-restricted goods, creates `ftl_orders` + `order_stops`, emits FCM to FTL dept.
  - `GET /orders` — cursor pagination + filters (`status`, `city`, `vehicleTypeId`, `vendorId`, `driverId`, `fromDate`, `toDate`, `q`).
  - `GET /orders/{id}` — full detail + stops + active assignment + timeline + authorized docs + invoice summary.
  - `POST /orders/{id}/approve`, `POST /orders/{id}/reject`, `POST /orders/{id}/cancel`, `PATCH /orders/{id}/internal-remarks`.
- **Fleet & Drivers:**
  - `GET /trucks`, `POST /trucks`, `PATCH /trucks/{id}`, `GET /trucks/expiring?days=30`.
  - `POST /drivers/applications`, `GET /drivers/applications`, `PATCH /drivers/applications/{id}/review`.
  - `GET /dispatch/suggestions?orderId=...` — ranks available approved trucks + drivers matching city, vehicle type, capacity, and valid (non-expired) documents.
- **Dispatch & Assignments (Transactional Locks):**
  - `POST /orders/{id}/assignments` (`Idempotency-Key`) — locks order/truck/driver, enforces unique active indexes, creates `OFFERED` assignment, pushes FCM to driver.
  - `POST /assignments/{id}/respond` (`ACCEPTED` / `REJECTED` + reason).
  - `POST /orders/{id}/reassign` — atomically marks prior assignment `REASSIGNED` (`is_active=false`) and creates new active assignment with audit entry.
- **Trip Execution & Incidents (Strict State Machine):**
  - `POST /trips/{assignmentId}/status` — validates legal transitions (`ACCEPTED → LOADING → IN_TRANSIT → UNLOADING → DELIVERED`), logs `trip_events`, requires mandatory docs where configured (e.g., LR before `IN_TRANSIT`, POD before `DELIVERED`).
  - `POST /trips/{assignmentId}/incidents` — logs delay minutes, severity, photo doc ID, triggers FTL Manager FCM alert.
- **Live GPS & Fleet Map:**
  - `POST /tracking/pings/batch` — accepts up to 50 buffered pings per call, rejects if assignment is not active or driver does not own it; updates `truck_last_locations` + inserts into `gps_locations`.
  - `GET /tracking/orders/{orderId}/live` — vendor-scoped latest position + breadcrumb trail (masked when trip completed).
  - `GET /tracking/fleet/live` — Owner/Manager/Dispatcher map feed with filters.
- **Documents (Pre-Signed Direct Upload):**
  - `POST /documents/upload-url` — validates entity ownership, doc type, MIME (`image/jpeg`, `image/png`, `image/webp`, `application/pdf`), and max size (20 MB); returns short-lived PUT URL + `documentId`.
  - `POST /documents/{id}/confirm` — verifies uploaded object checksum/size and links to entity.
  - `GET /documents/{id}/download-url` — checks RBAC & ownership, returns 5-min GET URL.
- **Invoices & Payments:**
  - `GET /invoices`, `GET /invoices/{id}`, `POST /invoices/{orderId}/issue` (Owner/Manager).
  - `POST /payments/webhook/{provider}` (HMAC signature verified, idempotent).
- **Notifications, Reports & Audit:**
  - `GET /notifications`, `GET /notifications/unread-count`, `POST /notifications/{id}/read`, `POST /notifications/read-all`.
  - `GET /reports/summary`, `GET /reports/fleet-utilization`, `GET /reports/outstanding-dues`.
  - `GET /audit-logs` (Owner / Manager read-only, cursor-paginated).

### Controlled Trip State Machine
```
SUBMITTED → UNDER_REVIEW → APPROVED → DISPATCH_PENDING → ASSIGNED (OFFERED)
                                                             ├── REJECTED → DISPATCH_PENDING
                                                             └── DRIVER_ACCEPTED
                                                                   → EN_ROUTE_TO_LOADING
                                                                   → ARRIVED_LOADING
                                                                   → LOADING (LR / loading photos)
                                                                   → IN_TRANSIT (GPS active)
                                                                   → ARRIVED_UNLOADING
                                                                   → UNLOADING
                                                                   → DELIVERED (POD required, GPS stops)
```
Cancellation allowed strictly from `SUBMITTED`, `UNDER_REVIEW`, `APPROVED`, `DISPATCH_PENDING`, or `ASSIGNED` (with reason + audit log). Backward transitions require `OWNER` / `FTL_MANAGER` override endpoint with mandatory reason.

---

## Deliverable 6: Incremental Implementation Plan (Phases 2–14)

| Step | Scope | Key Deliverables | External Requirements |
|---|---|---|---|
| **P2** | Backend Foundation + Auth/RBAC | NestJS monorepo (`/backend`), Prisma + PostgreSQL schema V001, Firebase ID token guard, 5-role RBAC, remove Android demo logins & destructive migration, migrate `MainActivity` Google Sign-In bug (`loginDemoRole`). | Managed PostgreSQL URL, Firebase Admin service account JSON. |
| **P3** | Vendor Order Management | Normalized multi-stop `ftl_orders` + `order_stops`, cargo/weight/date/instructions, `Idempotency-Key`, Android Retrofit + Room cache sync, vendor screens. | Staging API base URL. |
| **P4** | Central FTL Order Console | Queue + filters, approve/reject, timeline, internal remarks, role-aware Owner/Manager/Dispatcher dashboards (split large Compose files). | None beyond P2. |
| **P5** | Fleet & Dispatch Engine | `trucks` CRUD, expiry tracker, suggested dispatch matching, transactional double-allocation lock + concurrency tests. | None beyond P2. |
| **P6** | Driver Trip Execution | Assigned trips inbox, accept/reject, state machine, LR/loading/POD capture, delay/incident reporting. | None beyond P2. |
| **P7** | Cloud Documents & Storage | Private GCS/S3 bucket, pre-signed PUT/GET URLs, driver KYC cross-device viewing, LR/POD/E-way/Invoice links. | GCS/S3 bucket + IAM signing key. |
| **P8** | Live GPS & Fleet Map | Uncomment `play-services-location`, WorkManager outbox, Foreground Service (`location`), prominent disclosure UX, active-trip-only upload, vendor & staff maps. | `GOOGLE_MAPS_API_KEY` (already in `.env.example`), Play Console location review. |
| **P9** | FCM Push Notifications | Add `firebase-messaging`, `POST_NOTIFICATIONS` prompt, server triggers, in-app center, unread badge, deep linking. | Firebase Cloud Messaging enabled on project. |
| **P10** | Billing, Ledger & Reports | Authoritative `invoices`/`payments` replacing client-side wallet recharge, GST PDF generation, Owner reports. | Razorpay keys (if online payments enabled) / SMTP for email invoices. |
| **P11** | Security & Release Hardening | `debugImplementation` App Check debug, R8 minify + keep rules, PII log scrubbing, rate limits, Owner MFA, Play Data Safety checklist. | Upload keystore env vars + `recaptcha_site_key`. |
| **P12–14** | QA, Polish & Launch | Execute 25-workflow QA matrix, load tests, Docker/CI-CD, PITR backups, monitoring, staged Play Store rollout. | Staging/prod cloud hosting. |

---

## Deliverable 7: Independent QA & Verification Plan (25 Workflows)

| Layer | Target Coverage | Tools |
|---|---|---|
| **Unit Tests** | Pricing range, GSTIN/email/vehicle regex, state machine legality, RBAC policy matrix, polyline/route formatting, ViewModel flows | JUnit 4/5, Jest/Vitest |
| **API & Integration** | Auth sync, 401/403 RBAC matrix across all 5 roles, order validation, idempotency replay, pagination, pre-signed doc lifecycle, error envelopes | Supertest + Testcontainers PostgreSQL |
| **Database & Concurrency** | Partial unique index proof (2 simultaneous dispatch requests → 1 succeeds `201`, 1 fails `409 CONFLICT`), soft delete preservation, `audit_logs` immutability (`UPDATE/DELETE` rejected), decimal precision | Parallel `Promise.all` DB tests |
| **Android UI / Robolectric** | Role routing, multi-stop order form, driver trip execution buttons, permission rationale dialogs, `POST_NOTIFICATIONS`/location denial states | Robolectric + Compose UI Test |
| **Security & Rules** | Cross-vendor order isolation, driver cannot view unassigned orders or spoof GPS, customer cannot approve KYC or mutate wallet, release APK contains zero demo accounts/logins, rate-limit check | OWASP checklist + Firestore rules emulator |
| **Performance** | Batch GPS ingest throughput, 10k-order filtered list `< 300ms` p95, truck-last-location map feed `< 200ms` p95 | k6 / Autocannon |

### 25 Mandatory End-to-End Workflows
1. Vendor registration (GST + Official/Accounts mail) → login → profile edit
2. Vendor KYC pending → Manager review/approval
3. Vendor creates multi-stop FTL order (weight, material, loading date, instructions)
4. Duplicate tap order submission returns original order via `Idempotency-Key`
5. Restricted goods booking is blocked server-side and client-side
6. Unauthorized role attempt (`VENDOR` calling `/orders/{id}/approve` → `403`)
7. `FTL_MANAGER` filters, reviews, adds internal remark, and approves order
8. `FTL_MANAGER` rejects order with mandatory reason → Vendor receives FCM
9. `OWNER` creates `FTL_EMPLOYEE` with restricted flags and verifies enforced permissions
10. Admin adds/deactivates City, Vehicle Type, Goods Type → syncs to all clients
11. Driver 9-document KYC uploaded to cloud storage → viewable by Admin on second device
12. Expiring truck insurance/fitness/permit/DL triggers alert & dispatch warning
13. Dispatch suggestion ranks only available, matching-capacity, compliant trucks/drivers
14. **Concurrent double-allocation test:** Two dispatchers assign same truck simultaneously → exactly one succeeds
15. Driver rejects assignment with reason → order returns cleanly to `DISPATCH_PENDING`
16. Reassignment deactivates old assignment atomically and preserves audit trail
17. Driver accepts → `LOADING` → uploads LR & loading photos → `IN_TRANSIT`
18. Illegal transition attempt (`ASSIGNED → DELIVERED`) rejected `422`
19. Offline GPS pings buffer in Room/WorkManager and batch-flush on reconnect
20. Vendor tracks only own active order; GPS stops and hides automatically upon `DELIVERED`
21. Driver reports breakdown/delay incident → Manager receives high-priority FCM
22. Driver completes `UNLOADING` → uploads POD → marks `DELIVERED`
23. Invoice issued with exact `NUMERIC(12,2)` GST calculation → appears in Vendor Due Payments
24. Payment webhook updates ledger idempotently (client cannot self-recharge wallet)
25. Audit log records all privileged mutations and rejects `UPDATE`/`DELETE` attempts

---

## Play Store & Compliance Checklist (Phase 1 Snapshot)
- **Storage/Media:** Continue using zero-permission Android Photo Picker (`PickVisualMedia`); do not add `READ_EXTERNAL_STORAGE` / `READ_MEDIA_IMAGES`.
- **Foreground Service (`targetSdk = 37`):** Declare `android:foregroundServiceType="location"` + persistent notification showing trip ID and Stop button during active trips only.
- **Background Location:** Request foreground location first; trigger `ACCESS_BACKGROUND_LOCATION` only via explicit prominent disclosure dialog explaining active-trip fleet tracking, and prepare Play Console demo video.
- **Metadata & Safety:** Title `TIME BOUND` (10 chars, compliant), no DCL, keep `allowBackup="false"`, publish Privacy Policy & Account Deletion flow, complete Play Data Safety form.
