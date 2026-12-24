# Security Summary

SVBP Sandipani HSS Shajapur has been hardened across client-side AI privacy, Firebase App Check resilience, export accountability, device/network hygiene, and Firestore audit immutability without removing existing modules or weakening access checks.

## Key Protections Implemented

1. **Firebase App Check Resilience & Paper Scanner UX**:
   - All 4 Gemini callers (`PratibhaParvPaperAiAnalyzer`, `FlnAiGenerator`, `LessonPlanAiGenerator`, `SchoolAiChatViewModel`) route through `AppCheckTokenHelper.runWithAppCheckRefreshRetry` for token pre-fetch and a single forced-refresh retry (`getAppCheckToken(true)`) while keeping App Check enforcement intact.
   - Added non-secret diagnostic codes (`ERR_OFFLINE`, `ERR_NETWORK_TIMEOUT`, `ERR_QUOTA_429`, `ERR_APPCHECK_CLOCK_SKEW`, `ERR_APPCHECK_UNREGISTERED_APK`, `ERR_APPCHECK_TOKEN_EXPIRED`, `ERR_API_KEY_BLOCKED`, `ERR_UNKNOWN`), JPEG payload budgeting, and preserved captured exam pages (`capturedUris`) with a 1-tap Retry button.

2. **Client-Side AI Privacy Shield**:
   - `AiPrivacyGuard` redacts Aadhaar, Samagra ID, 10-digit phone numbers, emails, GPS coordinates, counseling terms, and student names locally before any prompt leaves the device.
   - A persistent **Privacy Shield Active** banner appears inside the AI Paper Scanner modal.

3. **Export Accountability & Tamper-Evident Controls**:
   - `DocumentVerificationHelper` adds deterministic SHA-256 verification codes (`DOC-XXXXXXXXXXXX`), downloader identity, and timestamps across Prapatra-1/2/3 (HTML/PDF/XLSX), Attendance/Student/Bus Route PDFs, MPBSE/UMANG Marksheets, Exam Timetables, Room Seating Charts, Admit Cards, and DPI Pre-Board schedules.
   - `PratibhaParvRepository` enforces `0.0..questionMax` marks bounds and requires a non-blank justification reason when unlocking `APPROVED`/`PUBLISHED` sheets.

4. **Network, Backup & Shared-Device Hygiene**:
   - Enforced HTTPS-only communication via `res/xml/network_security_config.xml` (`cleartextTrafficPermitted="false"`) and `ExternalUrlGuard` (blocking `http://`, `localhost`, loopback, and private RFC1918/link-local IPs).
   - Excluded Room databases, `sharedpref`, `exports`, and `camera_scans` from unencrypted cloud backups and device transfers in `backup_rules.xml` and `data_extraction_rules.xml`.
   - Added optional **Clear local cache on shared device** checkbox in `SignOutConfirmationDialog` and a configurable 30/45/60-minute non-destructive **Idle Session Lock** inside `AuthenticatedSchoolApp`.
   - Added a bilingual Hindi/English **Privacy Charter (DPDP Act, 2023)** modal accessible from both `AuthScreen` and `OwnerSuperAdminConsoleScreen` (with discreet `cybercrime.gov.in` / Helpline `1930` reference).

5. **Immutable Security Audit Trail & Master Deck**:
   - Extended `AuditLogAction` with `SECURITY_EXPORT_BULK`, `MARKSHEET_UNLOCKED`, `APPCHECK_VERIFICATION_FAILED`, and `AI_PRIVACY_REDACTED`, surfaced in the Super Admin Console with an active security alert summary card.
   - Deployed updated `/firestore.rules` adding `/security_audit_logs/{logId}` alongside `/audit_logs/{logId}` with explicit `allow update, delete: if false;`.
   - Expanded the Master Presentation Deck from 30 to **33 slides** with dedicated visuals for Anti-Fraud Governance, DPDP Act 2023 Privacy Charter, and App Check Verification Matrix.

## PoC Verification

- **Firestore Emulator Verification (`T47`)**: Verified against `127.0.0.1:8085` that approved teachers can create the 4 new security audit entries in `/audit_logs` and `/security_audit_logs`, only Admin/Principal can read them, spoofed `actorUid` / outsider writes fail, and update/delete are strictly denied even for Admin. (`47/53` total emulator tests pass; 6 pre-existing tests hit Firestore's 1000-expression evaluation limit on legacy wildcard blocks.)
- **Automated Kotlin Unit Tests**: `SecurityPrivacyVerificationTest`, `PratibhaParvPrapatra1EngineTest`, `PratibhaParvPaperAiAnalyzerTest`, and `AppPresentationAndBusAttendanceTest` cover AI redaction, SHA-256 export watermarks, HTTPS/private-IP URL blocking, App Check diagnostic classification, Prapatra-1 header alignment, and 33-slide deck validation.
- **Rules Deployment**: Deployed verified `/firestore.rules` successfully via Firebase RPC (`DeployRules`).
- **Console Release Action Items**: Confirm release/upload SHA-256 fingerprints are registered in Firebase App Check (Play Integrity / reCAPTCHA Enterprise) and Google Cloud API key restrictions are scoped to package `com.aistudio.sandipanishajapur.mrvkqp`.
