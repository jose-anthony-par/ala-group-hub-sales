# AGENTS.md — ALA Group Automotive & Sales CRM Ecosystem

This document serves as the single source of truth for autonomous coding agents, engineers, and AI assistants working on the **ALA Group Automotive Management System** and its accompanying **ALA Sales Mobile Application**.

---

## 1. System & Architecture Overview

The ALA Group ecosystem consists of two core applications:

```
+-----------------------------------------------------------------------------------------+
|                                    ALA Group Platform                                   |
+-----------------------------------------------------------------------------------------+
|  1. Web CRM & Backend Engine                |  2. Mobile Field CRM (KMP)                |
|     Location: E:\Projects\MultiPlatform\     |     Location: E:\Projects\MultiPlatform\ |
|               ALA Group\AlaGroup            |               ALA Group\ALASales          |
|     Stack: Spring Boot 3, Java 21, Maven,    |     Stack: Kotlin Multiplatform (KMP),   |
|            Thymeleaf, Tailwind, Tabulator.js|            Compose Multiplatform, Ktor,   |
|            MySQL, Flyway, Spring Security   |            Koin, KStore, Coil 3           |
+-----------------------------------------------------------------------------------------+
                                          |
                                          v
+-----------------------------------------------------------------------------------------+
|                               Cloud & Infrastructure                                    |
|  - Cloud Backend URL: https://alagroup-hub.appspot.com (Google App Engine)              |
|  - Local Dev Database: MySQL 8.x on 127.0.0.1:3307, database `alagroup`                 |
|  - Google Cloud / Drive SA: E:\Projects\Credentials\parreno-integrations-743862faeed9.json|
|  - Production APK Drop: H:\My Drive\ALA Group\Android\                                  |
+-----------------------------------------------------------------------------------------+
```

---

## 2. Repositories & Directory Layout

### A. Web Backend & Portal (`AlaGroup` Multi-Module Maven Reactor)
- **Path:** `E:\Projects\MultiPlatform\ALA Group\AlaGroup`
- **Parent POM:** `org.flexidev:alagroup-parent:0.0.1-SNAPSHOT` (`packaging = pom`)
- **Maven Submodules:**
  - `alagroup-core/` — Shared authentication (`SecurityConfig`, `JwtTokenService`), RBAC (`UserAccount`, `Role`, `Module`), `Branch`, `Salesperson`, Jdbi configuration, and common Thymeleaf layouts (`templates/common/`).
  - `alagroup-crm/` — Automotive Sales CRM, Vehicle Services, Parts Inventory, Showroom Catalogue, Customer Follow-ups, and JasperReports.
  - `alagroup-hr/` — Human Resource Management System (`/hr/**` and `/api/v1/hr/**`), Employee 201 records, DTR, Leave Management, Payroll, Self-Service (ESS), Broadcasts, Holidays, ID Cards, and Contract Monitoring.
  - `alagroup-web/` — Main Spring Boot application runner (`AlaGroupApplication`), static assets/Vite bundle, `application*.properties`, and Google App Engine deployment descriptor (`src/main/appengine/app.yaml`).

### B. Mobile Sales App (`ALASales`)
- **Path:** `E:\Projects\MultiPlatform\ALA Group\ALASales`
- **Key Modules & Directories:**
  - `shared/src/commonMain/kotlin/org/flexidev/alasales/`
    - `data/remote/AlaSalesApi.kt` — Ktor client communicating with `https://alagroup-hub.appspot.com`.
    - `data/model/` — Kotlinx Serializable data models (`VehicleSaleRequest`, `CustomerDocument`, `FollowUpItem`, `Customer`, etc.).
    - `screens/` — Koin ViewModels (`CustomerViewModel`, `VehicleCatalogueViewModel`, `FollowUpViewModel`).
  - `androidApp/src/main/kotlin/org/flexidev/alasales/`
    - `screens/AlaSalesApp.kt` — Unified Jetpack Compose Multiplatform UI:
      - Showroom Catalogue & Stock Filter
      - Customer Profile & Quick Actions
      - Vehicle Sales Record Dialog
      - Insurance Expiry & Policy Dialog
      - KYC & Document Upload Dialog (with Android system file picker)
      - Follow-up Agenda & Outcome Completion Dialog
    - `alasales-release.keystore` — Production signing keystore.

---

## 3. Environment & Credentials

### Local Database
- **Host / Port:** `127.0.0.1:3307`
- **Database:** `alagroup`
- **Username:** `anthony`
- **Password:** `acta526dawn751`
- **Collation Requirement:** All tables **must** use `utf8mb4_0900_ai_ci` to prevent MySQL error 1267 collation mismatches during cross-table joins.

### Google Cloud / Workspace Service Account
- **Credential File:** `E:\Projects\Credentials\parreno-integrations-743862faeed9.json`
- **Project ID:** `parreno-integrations`
- **Service Account Email:** `parreno-bot@parreno-integrations.iam.gserviceaccount.com`

---

## 4. Key Workflows & API Contracts

### 1. Vehicle Catalogue & Showroom Availability
- **Query Logic:** Available showroom stock is computed dynamically:
  $$\text{Available Stock} = \text{Total Inventory} - \text{Assigned Sold Units in } `customer\_vehicle`$$
- **Public Image Serving:**
  `GET /api/v1/vehicles/catalogue-master/images/{filename}`
  - Whitelisted in `SecurityConfig.java` for unauthenticated Coil image loading on mobile devices.

### 2. Vehicle Sale Recording
- **Endpoint:** `POST /api/v1/vehicles/sale`
- **Payload:**
  ```json
  {
    "customerId": 101,
    "make": "Ford",
    "model": "Ranger Wildtrak 4x4",
    "csNumber": "CS-99182",
    "plateNumber": "ABC-1234",
    "vsiNumber": "VSI-00921",
    "financingBank": "BDO Unibank",
    "soldDate": "2026-11-05",
    "insurance": "Standard Insurance",
    "insuranceDate": "2026-11-05",
    "insuranceExpiry": "2027-11-05"
  }
  ```
- **Action:** Creates `customer_vehicle` row and marks the unit as sold.

### 3. KYC & Insurance Document Uploads
- **Endpoint:** `POST /api/v1/customers/{id}/documents`
- **Form Data:**
  - `docType`: `GOV_ID`, `INSURANCE_POLICY`, `PROOF_OF_INCOME`, `BANK_APPLICATION`, `OR_CR`, `OTHER`
  - `file`: Multipart binary
  - `vehicleId` (optional): Links document to specific purchased unit.
- **Mobile Integration:** Native Android `rememberLauncherForActivityResult(ActivityResultContracts.GetContent())` streams file bytes directly through Ktor `submitFormWithBinaryData`.

### 4. Follow-up Schedules & Reminders
- **Schedule Endpoint:** `POST /api/v1/customers/{id}/follow-ups`
  - Types: `PHONE_CALL`, `VISIT`, `TEST_DRIVE`, `DOC_COLLECTION`, `INSURANCE_RENEWAL`, `PAYMENT`
- **Completion Endpoint:** `PUT /api/v1/customers/follow-ups/{id}/complete`
  - Records resolution timestamp and outcome notes.
- **Offline Outbox:** The mobile client queues unsynced actions in local storage when offline and drains the outbox once network connectivity is reestablished.

---

## 5. Critical Development Guidelines

> [!IMPORTANT]
> **Thymeleaf Layout Dialect Rule:**
> When editing templates extending `layout/main_display.html`, you **MUST** put scripts inside:
> ```html
> <th:block layout:fragment="body-scripts">
>   <script> ... </script>
> </th:block>
> ```
> Do **NOT** use `layout:fragment="scripts"`; the UltraQ dialect will silently drop the script block.

> [!WARNING]
> **Android Network Security:**
> Cleartext HTTP is disabled by default on Android. Always target the production HTTPS endpoint:
> `https://alagroup-hub.appspot.com`
> If local testing is needed on emulator `10.0.2.2:8080`, ensure `android:usesCleartextTraffic="true"` is enabled in `androidApp/src/main/AndroidManifest.xml`.

---

## 6. Build, Run, and Deployment Commands

### Web Backend (Multi-Module Maven Reactor)
```powershell
cd "E:\Projects\MultiPlatform\ALA Group\AlaGroup"

# Fast compile check across all modules (core, crm, hr, web)
./mvnw.cmd compile -DskipTests

# Run local development server (port 8080) via alagroup-web
./mvnw.cmd -pl alagroup-web spring-boot:run -Dspring-boot.run.profiles=devlive

# Production App Engine Live Deployment (builds reactor and deploys alagroup-web)
cmd.exe /c "mvnw.cmd clean package -DskipTests && mvnw.cmd -pl alagroup-web appengine:deploy -Dapp.deploy.version=v1 -Dapp.deploy.promote=true -Dapp.deploy.projectId=alagroup-hub -DskipTests"
```

### Android Mobile App
```powershell
cd "E:\Projects\MultiPlatform\ALA Group\ALASales"

# Build Debug APK
./gradlew.bat :androidApp:assembleDebug

# Build Signed Release APK
./gradlew.bat :androidApp:assembleRelease
```

### APK Locations & Google Drive Sync
- **Debug APK:** `E:\Projects\MultiPlatform\ALA Group\ALASales\androidApp\build\outputs\apk\debug\androidApp-debug.apk`
- **Signed Release APK:** `E:\Projects\MultiPlatform\ALA Group\ALASales\androidApp\build\outputs\apk\release\androidApp-release.apk`
- **Release Directory (Google Drive):** `H:\My Drive\ALA Group\Android\`

Copying latest builds to Google Drive:
```powershell
Copy-Item "E:\Projects\MultiPlatform\ALA Group\ALASales\androidApp\build\outputs\apk\debug\androidApp-debug.apk" -Destination "H:\My Drive\ALA Group\Android\androidApp-debug.apk" -Force
Copy-Item "E:\Projects\MultiPlatform\ALA Group\ALASales\androidApp\build\outputs\apk\release\androidApp-release.apk" -Destination "H:\My Drive\ALA Group\Android\androidApp-release.apk" -Force
```

### Keystore Details
- **Location:** `E:\Projects\MultiPlatform\ALA Group\ALASales\androidApp\alasales-release.keystore`
- **Alias:** `alasales`
- **Store / Key Pass:** `alagroup2026`

---

## 7. Human Resource Management System (HRMS) — `/hr` Module & Route Mapping

All Human Resources web views, controllers, permissions, and mobile self-service endpoints are namespaced under the `/hr` path prefix (and `/api/v1/hr` for mobile REST APIs).

### A. System Roles & Responsibilities
| Role Code | Role Name | Primary Responsibilities |
| :--- | :--- | :--- |
| `ROLE_HR_EMPLOYEE` | **Employee** | Web/Mobile DTR clock-in/out (Geo-tagged for field sales), leave requests, leave balance viewing, payslip PDF/Excel download, company loan applications, personal info updates, personalized branch holiday calendar. |
| `ROLE_HR_MANAGER` | **Manager** | Approve timesheet adjustments & leaves, monitor daily team attendance & team leave calendar, conduct performance evaluations (5th-month probationary regularization & annual review), submit job vacancy requests. |
| `ROLE_HR_ADMIN` | **HR Administrator** | Onboard employees, manage 201 digital documents & requirements checklist, approve employee info updates, configure shifts & branch holidays, track attendance anomalies, monitor contracts/tenure, generate ID cards & QR/barcodes. |
| `ROLE_HR_SUPERVISOR` | **HR Supervisor / Payroll Admin** | Configure shift grace periods & absence limits, run payroll cycles (import DTR/leaves, compute SSS/PhilHealth/Pag-IBIG/BIR tax deductions, input bonuses/commissions/loans), approve 3- & 6-month probationary contracts, send mass SMS/email broadcasts, generate bank export files & labor reports. |
| `ROLE_HR_APPROVER` | **Super Admin / Upper Management (CFO/CEO)** | Approve final payroll computations for bank disbursement, view executive summaries of all HR and financial reports. |

### B. `/hr` Subdirectory Route & Module Mapping
All web controllers map to `/hr/**` and dynamic RBAC permissions in the `modules` table follow the `HR_<MODULE>_<VIEW|ADD|EDIT|DELETE>` convention:

| Module # | Module Name | Web Route Prefix | Mobile API Prefix | Key Sub-routes & Features |
| :--- | :--- | :--- | :--- | :--- |
| **0** | **HR Portal & Dashboard** | `/hr`, `/hr/dashboard` | `/api/v1/hr/dashboard` | Overview metrics, pending approvals, attendance snapshot, contract expiry alerts. |
| **1** | **Employee Information (HRMS)** | `/hr/employees` | `/api/v1/hr/profile` | `/hr/employees/list`, `/hr/employees/save`, `/hr/employees/documents` (201 files), `/hr/employees/checklist` (onboarding requirements), `/hr/employees/profile-updates` (self-service change approval), `/hr/vacancies` (manager job requests). |
| **2** | **Daily Time Record (DTR)** | `/hr/dtr`, `/hr/shifts` | `/api/v1/hr/dtr` | `/hr/dtr/clock` (web/QR punch & mobile geo-tagged punch with offline sync), `/hr/dtr/adjustments` (manual time correction requests), `/hr/dtr/team-status` (manager live board), `/hr/dtr/anomalies` (late/OT/missed punch flags), `/hr/shifts` (shift schedules, grace periods, allowed absences). |
| **3** | **Leave & Absence Management** | `/hr/leaves` | `/api/v1/hr/leaves` | `/hr/leaves/request`, `/hr/leaves/balances`, `/hr/leaves/approvals`, `/hr/leaves/calendar` (team staffing calendar), `/hr/leaves/summary` (annual attendance summary). |
| **4** | **Payroll Processing** | `/hr/payroll` | — | `/hr/payroll/runs` (DTR & leave import, expired-contract halt check), `/hr/payroll/deductions` (SSS, PhilHealth, Pag-IBIG, withholding tax), `/hr/payroll/adjustments` (bonuses, commissions, loans), `/hr/payroll/approval` (CFO/CEO sign-off), `/hr/payroll/bank-export` (bulk direct deposit file). |
| **5** | **Self-Service (ESS), Loans & Reports** | `/hr/ess`, `/hr/loans`, `/hr/reports` | `/api/v1/hr/ess`, `/api/v1/hr/loans` | `/hr/ess/payslips` (PDF/Excel download), `/hr/ess/dtr-history`, `/hr/loans` (online loan application & deduction ledger), `/hr/reports` (monthly labor cost, OT expense, absentee rate reports). |
| **6** | **Communications & Mass Broadcasting** | `/hr/broadcasts` | `/api/v1/hr/announcements` | `/hr/broadcasts/send` (SMS & email blasts filtered by branch, department, shift, or role), `/hr/broadcasts/status` (delivered, failed, bounced tracking). |
| **7** | **Holiday & Branch Management** | `/hr/holidays` | `/api/v1/hr/holidays` | `/hr/holidays/list` (Regular, Special Non-Working, Company holidays), `/hr/holidays/branch-assign` (links to `branch` table for localized holiday pay premiums & shift calendars). |
| **8** | **ID Generation & Credentials** | `/hr/id-cards` | — | `/hr/id-cards/templates` (custom branding/layout), `/hr/id-cards/generate` (auto `EMP-YYYY-NNN` sequence, portrait, signature, DTR QR/barcode), `/hr/id-cards/batch-pdf` (bulk print export). |
| **9** | **Contract & Tenure Monitoring** | `/hr/contracts`, `/hr/evaluations` | — | `/hr/contracts/list` (Probationary, Fixed-Term, Project-Based, Regular timeline), `/hr/contracts/expiry-report` (30/60/90-day alerts), `/hr/evaluations` (3-month, 5th-month/6-month regularization with 15-day reminder, 30-day year-end review). |
