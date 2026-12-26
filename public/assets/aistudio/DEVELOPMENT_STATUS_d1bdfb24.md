# TIMEBOUND — Development Status

**Last Updated:** Manual FTL Rate Management by Supply Team — Implemented, Tested & Firestore Rules Deployed  
**Target:** Production-Ready FTL Logistics Management Platform  
**Detailed Audit & Specs:** [`docs/PHASE1_AUDIT_AND_ARCHITECTURE.md`](docs/PHASE1_AUDIT_AND_ARCHITECTURE.md)

---

## 1. Completed Features (Verified)
- **Manual FTL Rate Management by Supply Team (Central Firestore + Room v3):**
  - **Zero Automatic FTL Pricing:** Full Truck (`"Full Truck"`) submissions create an FTL lead (`NEW_LEAD` / `RATE_PENDING`) with `estimatedFare = 0.0` and zero auto-fare breakdowns across `CustomerHomeScreen`, `RoutePriceExplorerScreen`, `BookingConfirmSheet`, and `CustomerTripsScreen`. `Part Load` indicative estimates remain intact.
  - **Idempotent Lead Creation:** Every lead enforces unique `idempotencyKey` (`idempotencyKey == leadId` in Firestore) preventing duplicate submissions.
  - **Supply Team Manual Rate Entry & Revision History:** Authorised `SUPPLY_TEAM`, `OWNER`, `ADMIN`, and `SUPER_ADMIN` users manually enter Proposed Freight Rate, Additional Charges, Vehicle Type, Origin/Destination, Validity Date, Quotation Remarks (public once shared), and Internal Notes (strictly confidential). Drafts are editable pre-approval; approved, shared, or rejected revisions are never overwritten (new revisions increment atomically).
  - **Rate Approval Governance:** Supports `RATE_PENDING`, `RATE_ENTERED`, `PENDING_APPROVAL`, `RATE_APPROVED`, `RATE_REJECTED`, `RATE_REVISED`, and `RATE_SHARED`. Owner/Admin can toggle `approvalRequired` (fail-safe default: `true`) and `negotiationEnabled` (default: `true`) in `ftl_config/rate_settings` and Room `ftl_settings`.
  - **Strict Split Visibility & Vendor Responses:** Vendors never read `internal_rates`, `rate_history`, unapproved proposals, or confidential internal notes. Only explicitly shared approved quotations appear in `CustomerFtlQuotesSection` via sanitized `FtlVendorLeadView`. Vendors can Accept (`ORDER_CONFIRMED`), Reject (`SUPPLY_REVIEW`), or Request Negotiation (`NEGOTIATION`, gated on `negotiationEnabled`).
  - **Full FTL Workflow & Fulfillment Stepper:** `NEW_LEAD → RATE_PENDING → SUPPLY_REVIEW → RATE_ENTERED → PENDING_APPROVAL → RATE_FINALISED → RATE_SHARED → NEGOTIATION → ORDER_CONFIRMED → TRUCK_ASSIGNED → PICKUP → IN_TRANSIT → DELIVERED → POD_SUBMITTED → ORDER_COMPLETED` (+ `CANCELLED`).
  - **Supply Team Dashboard & KPIs:** 6 real-time KPI cards (Awaiting Rates, Pending Approval, Rates Finalised, Quotations Shared, Negotiations in Progress, Confirmed FTL Orders), search/filter chips, tablet split-pane / phone modal rate editor, Team Roles assignment tab (Owner/Admin only), and append-only audit logs.
  - **Zero Dummy FTL Rates:** Sample seed uses `"Part Load"` (`TB-PTL-894210`), leaving fresh installs with 0 dummy FTL leads or rates.
- **Database Migration (Room v3):** Non-destructive `MIGRATION_2_3` replaced `.fallbackToDestructiveMigration(true)` and added `ftl_settings`, `ftl_leads`, `ftl_rate_entries`, and `ftl_rate_history` tables.
- **Hardened Firestore Security Rules (Deployed):**
  - Named database: `ai-studio-android-timeboun-2e2aff75-b9f9-4318-8fba-56db78a9f186`.
  - RBAC backed by Owner/Admin-controlled `/roles/{uid}` plus verified bootstrap owner (`email_verified == true` enforced).
  - Optimized single-pass role and field validation keeping `/ftl_leads` updates well under Firestore's 1,000-expression limit.
  - Fail-safe approval rule: Supply Team cannot self-approve unless `ftl_config/rate_settings` exists with `approvalRequired == false`.
  - Append-only `rate_history` and `audit_logs` (update/delete denied; vendor read denied).
- **Existing Verified Baseline:** Android Core & Branding (`com.aistudio.timebound.fltgx`), GST/multi-stop customer UX, live routing/geocoding with Photon/Nominatim/OSRM fallback, Driver KYC wizard, Admin master-data console, and Firebase AI Logic advisor (`Firebase.ai`).

## 2. Build, Security & Test Results (Executed)
- **`compile_applet` (Debug build):** **PASS** (`Build succeeded`).
- **Firestore Security Rules (`firestore.test.js` on port `8085`):** **PASS** (**9/9** tests passed, 0 failures — covers unauthenticated denial, bootstrap Owner email verification, RBAC role assignment, `idempotencyKey == leadId`, zero rate fields on create, strict vendor denial on `internal_rates`/`rate_history`/`audit_logs`, fail-safe `approvalRequired`, no sharing unapproved rates, vendor quote responses, fulfillment progression, and append-only logs).
- **`rpc_action` (`fax.DeployRules`):** **PASS** (`firestore.rules` deployed to backend).
- **JVM / Robolectric Unit Tests (`./gradlew :app:testDebugUnitTest`):** **PASS** (**22/22** tests passed, 0 failures, 0 errors):
  - `FtlRateManagementTest`: 5/5
  - `TimeboundQaSuiteTest`: 12/12
  - `RoutingServiceTest`: 3/3
  - `ExampleRobolectricTest`: 1/1
  - `ExampleUnitTest`: 1/1
- **Auth Security Grep (`app/src/main/`):** **0 matches** for `signInAnonymously`, `signInWithEmailAndPassword`, or hardcoded `.apps.googleusercontent.com`.
- **Blocked / Pending External Environment:**
  - Live Android Emulator / physical device E2E tests — **BLOCKED** (no Android emulator / ADB available in build container).
  - Release signed AAB build — **BLOCKED** (requires release keystore credentials & `recaptcha_site_key`).

## 3. Remaining Work / Future Enhancements
- Unify Google Sign-In user mapping with Room user records (`MainActivity.kt`) and move remaining legacy local master data/KYC documents to central cloud storage.
- Implement authoritative invoice/payment gateway ledger and FCM push notifications.
- Modularize legacy oversized Compose files (`DriverRegistrationScreen.kt`, `AdminMasterTabs.kt`, `AdminDriverKycAndDialogs.kt`, `CustomerProfileAndTabs.kt`) and replace deprecated `MenuAnchorType` warnings in `DriverRegistrationScreen.kt`.
- Complete release hardening (`isMinifyEnabled = true`, release App Check configuration, Play Data Safety checklist).
