package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.auth.AuthRolePolicy
import com.example.auth.LoginPortalChoice
import com.example.auth.PendingPortalCredentials
import com.example.auth.UserAuthRoleProfile
import com.example.data.model.AccountStatus
import com.example.data.model.AppReleaseInfo
import com.example.data.model.BOOTSTRAP_PRINCIPAL_EMAIL
import com.example.data.model.SCHOOL_FULL_NAME_HI
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceStatus
import com.example.data.model.AuditLogAction
import com.example.data.model.BusBoardingStatus
import com.example.data.model.BusGpsDevice
import com.example.data.model.BusLiveLocation
import com.example.data.model.BusRoute
import com.example.data.model.BusTripType
import com.example.data.model.ClassSectionAttendanceSummary
import com.example.data.model.EffectivePermissions
import com.example.data.model.GpsTrackingMode
import com.example.data.model.LocationCheckIn
import com.example.data.model.MissingFieldFilter
import com.example.data.model.MissingInfoScanReport
import com.example.data.model.OverallAttendanceSummary
import com.example.data.model.PrincipalDashboardAnalytics
import com.example.data.model.RegisteredUser
import com.example.data.model.SchoolSettings
import com.example.data.model.StaffProfile
import com.example.data.model.StaffRole
import com.example.data.model.Student
import com.example.data.model.StudentDocument
import com.example.data.model.AcademicDataScopeOverride
import com.example.data.model.AppModuleKey
import com.example.data.model.ModuleActionKey
import com.example.data.model.PermissionAuditLogDoc
import com.example.data.model.TransportAttendanceRecord
import com.example.data.model.TriStateOverride
import com.example.data.model.UserPermissionOverrideDoc
import com.example.data.model.WorkspaceAccessState
import com.example.data.firestore.FirestoreCacheConfigurator
import com.example.data.firestore.FirestoreCachedQueryStore
import com.example.data.repository.FirestoreStudentRepository
import com.example.data.repository.OfflineSchoolCacheRepository
import com.example.data.repository.PrincipalAttendanceAggregator
import com.example.data.repository.SchoolRepository
import com.example.data.repository.StudentMissingInfoScanner
import com.example.util.BirthdayCelebrant
import com.example.util.BirthdayHelper
import com.example.util.OfflineFastStartHelper
import com.example.util.isLikelyOfflineError
import com.example.util.mergeCloudAndPendingOfflineStudents
import com.example.util.newOfflineStudentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class PendingDocumentUpload(
    val docType: String,
    val title: String,
    val fileName: String,
    val mimeType: String,
    val fileSizeBytes: Long,
    val base64Content: String
)

class SchoolViewModel(
    private val repository: SchoolRepository,
    val currentUserId: String,
    private val initialPortal: LoginPortalChoice = LoginPortalChoice.ADMIN_PRINCIPAL,
    private val initialCredentials: PendingPortalCredentials? = null,
    private val offlineCacheRepository: OfflineSchoolCacheRepository? = null,
    private val isOnlineProvider: () -> Boolean = { true },
    private val onOfflineSavedNotify: (String) -> Unit = {}
) : ViewModel() {

    private val auth: com.google.firebase.auth.FirebaseAuth
        get() = com.google.firebase.auth.FirebaseAuth.getInstance()

    private val _selectedDateIso = MutableStateFlow(todayIso())
    val selectedDateIso: StateFlow<String> = _selectedDateIso.asStateFlow()

    // Allows Principal/Admin to test Teacher, Staff, Driver/Conductor, or Student/Parent views live
    private val _previewRoleOverride = MutableStateFlow<StaffRole?>(
        when (initialPortal) {
            LoginPortalChoice.TEACHER -> StaffRole.TEACHER
            LoginPortalChoice.STUDENT_PARENT -> StaffRole.PARENT
            LoginPortalChoice.TRANSPORT_CREW -> StaffRole.BUS_STAFF
            LoginPortalChoice.ADMIN_PRINCIPAL -> null
        }
    )
    val previewRoleOverride: StateFlow<StaffRole?> = _previewRoleOverride.asStateFlow()

    private val _activeRegisteredSession = MutableStateFlow<RegisteredUser?>(null)

    val previewTeacherMode: StateFlow<Boolean> = _previewRoleOverride
        .map { it == StaffRole.TEACHER }
        .stateIn(viewModelScope, SharingStarted.Lazily, initialPortal == LoginPortalChoice.TEACHER)

    private val _initializedProfile = MutableStateFlow<StaffProfile?>(null)

    private val _workspaceAccessState = MutableStateFlow<WorkspaceAccessState>(WorkspaceAccessState.Loading)
    val workspaceAccessState: StateFlow<WorkspaceAccessState> = _workspaceAccessState.asStateFlow()

    /**
     * Authoritative central school ownerId — ONLY populated once [workspaceAccessState] resolves
     * to [WorkspaceAccessState.Approved]. Pending/Rejected/Unregistered users get `null`, ensuring
     * ZERO school data streams are ever attached for unapproved users.
     */
    private val _centralSchoolOwnerId = MutableStateFlow<String?>(null)
    val centralSchoolOwnerId: StateFlow<String?> = _centralSchoolOwnerId.asStateFlow()

    private val _roleAccessNotice = MutableStateFlow<String?>(null)
    val roleAccessNotice: StateFlow<String?> = _roleAccessNotice.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _workspaceReady = MutableStateFlow(false)
    val workspaceReady: StateFlow<Boolean> = _workspaceReady.asStateFlow()

    private val _studentSearchQuery = MutableStateFlow("")
    val studentSearchQuery: StateFlow<String> = _studentSearchQuery.asStateFlow()

    private val _selectedStudentClassFilter = MutableStateFlow("ALL")
    val selectedStudentClassFilter: StateFlow<String> = _selectedStudentClassFilter.asStateFlow()

    private val _selectedStudentSectionFilter = MutableStateFlow("ALL")
    val selectedStudentSectionFilter: StateFlow<String> = _selectedStudentSectionFilter.asStateFlow()

    private val _isScanningMissingInfo = MutableStateFlow(false)
    val isScanningMissingInfo: StateFlow<Boolean> = _isScanningMissingInfo.asStateFlow()

    private val _lastFirestoreScanReport = MutableStateFlow<MissingInfoScanReport?>(null)

    private val _lastStudentVerificationReport = MutableStateFlow<com.example.util.StudentVerificationReport?>(null)
    val lastStudentVerificationReport: StateFlow<com.example.util.StudentVerificationReport?> =
        _lastStudentVerificationReport.asStateFlow()

    private val _lastIdCardSyncResult = MutableStateFlow<com.example.util.StudentIdCardSyncResult?>(null)
    val lastIdCardSyncResult: StateFlow<com.example.util.StudentIdCardSyncResult?> =
        _lastIdCardSyncResult.asStateFlow()

    private val _dismissedUpdateVersionCode = MutableStateFlow<Int?>(null)
    val dismissedUpdateVersionCode: StateFlow<Int?> = _dismissedUpdateVersionCode.asStateFlow()

    val latestAppRelease: StateFlow<AppReleaseInfo?> =
        repository.observeLatestAppRelease()
            .stateIn(viewModelScope, SharingStarted.Lazily, null)

    fun dismissAppUpdateBanner(versionCode: Int) {
        _dismissedUpdateVersionCode.value = versionCode
    }

    // NOTE: init { initializeWorkspace(); observeRealtimeRoleAndAccessChanges() } is placed
    // AFTER all StateFlow property declarations below so Dispatchers.Main.immediate never
    // accesses an uninitialized StateFlow property on the main thread during construction.

    fun refreshWorkspaceAccess() {
        initializeWorkspace()
    }

    fun refreshAllWorkspaceData() {
        FirestoreCachedQueryStore.refreshAll()
        _statusMessage.value = if (FirestoreCacheConfigurator.isOnlineNow()) {
            "डेटा सिंक किया जा रहा है… (Syncing latest cloud records)"
        } else {
            "ऑफ़लाइन मोड — कैश डेटा दिखाया जा रहा है।"
        }
    }

    fun initializeWorkspace() {
        viewModelScope.launch {
            // Instant offline-first hydration: returning approved users enter the workspace in <100ms
            // without waiting on network or Firestore round-trips when offline or on slow connections.
            var hydratedFromCache = false
            val cachedReg = runCatching {
                offlineCacheRepository?.getCachedApprovedRegistration(currentUserId)
            }.getOrNull()
            val instantApproved = OfflineFastStartHelper.resolveInstantCachedAccess(
                authUid = currentUserId,
                cachedRegistration = cachedReg
            )
            if (instantApproved != null) {
                hydratedFromCache = true
                _workspaceAccessState.value = instantApproved
                _centralSchoolOwnerId.value = instantApproved.centralOwnerId
                _initializedProfile.value = instantApproved.profile
                applyLoginPortalChoiceInternal(
                    authoritativeRole = instantApproved.role,
                    portal = initialPortal
                )
                _workspaceReady.value = true
            }

            // If completely offline and already hydrated from local Room cache, skip blocking cloud check
            if (hydratedFromCache && !isOnlineProvider()) {
                _isBusy.value = false
                return@launch
            }

            if (!hydratedFromCache) {
                _isBusy.value = true
            }
            val timeoutMs = if (hydratedFromCache) 4_500L else 8_000L
            val result = withTimeoutOrNull(timeoutMs) {
                repository.resolveWorkspaceAccessState()
            }
            if (result == null) {
                Log.w(TAG, "Workspace access resolution timed out (hydratedFromCache=$hydratedFromCache)")
                if (!hydratedFromCache) {
                    _statusMessage.value = "नेटवर्क धीमा है — कृपया पुनः प्रयास करें। (Network slow, please retry.)"
                }
            } else {
                result.onSuccess { accessState ->
                    _workspaceAccessState.value = accessState
                    when (accessState) {
                        is WorkspaceAccessState.Approved -> {
                            _centralSchoolOwnerId.value = accessState.centralOwnerId
                            _initializedProfile.value = accessState.profile
                            applyLoginPortalChoiceInternal(
                                authoritativeRole = accessState.role,
                                portal = initialPortal
                            )
                            // Cache approved staff session locally in Room for instant next offline launch
                            runCatching {
                                offlineCacheRepository?.recordAuthenticatedStaffSession(
                                    profile = accessState.profile
                                )
                            }
                            // Optional secondary ID+password verification for pre-registered users
                            val creds = initialCredentials
                            if (creds != null && creds.identifier.isNotBlank() && creds.password.isNotEmpty()) {
                                val verifyResult = withTimeoutOrNull(5_000L) {
                                    repository.verifyRegisteredUserCredentials(
                                        ownerId = accessState.centralOwnerId,
                                        identifier = creds.identifier,
                                        plainPassword = creds.password
                                    )
                                }
                                verifyResult?.onSuccess { regUser ->
                                    _activeRegisteredSession.value = regUser
                                    val regRole = regUser.staffRole
                                    if (!regRole.isAdminOrPrincipal) {
                                        _previewRoleOverride.value = regRole
                                    } else {
                                        _previewRoleOverride.value = null
                                    }
                                    _roleAccessNotice.value = null
                                    _statusMessage.value = "सत्यापित लॉगिन सफल: ${regUser.fullName} (${regUser.userId} • ${regRole.hindiLabel})"
                                }?.onFailure { err ->
                                    _roleAccessNotice.value = err.localizedMessage ?: "यूज़र ID / ईमेल या पासवर्ड सत्यापन विफल।"
                                    _statusMessage.value = err.localizedMessage ?: "यूज़र ID / ईमेल या पासवर्ड सत्यापन विफल।"
                                }
                            }
                        }

                        is WorkspaceAccessState.NeedsSelfRegistration,
                        is WorkspaceAccessState.NeedsImportedTeacherActivation,
                        is WorkspaceAccessState.PendingApproval,
                        is WorkspaceAccessState.Rejected,
                        is WorkspaceAccessState.Inactive,
                        WorkspaceAccessState.Loading -> {
                            // Strictly clear central school access so ZERO school data is loaded
                            _centralSchoolOwnerId.value = null
                            _initializedProfile.value = null
                            _previewRoleOverride.value = null
                        }
                    }
                }.onFailure { err ->
                    if (!hydratedFromCache) {
                        _statusMessage.value = "वर्कस्पेस सेटअप त्रुटि: ${err.localizedMessage ?: "अज्ञात त्रुटि"}"
                    }
                }
            }
            _workspaceReady.value = true
            _isBusy.value = false
        }
    }

    /**
     * Completes first-time Google Auth account activation for an imported teacher without
     * showing a registration form or creating any duplicate teacher record.
     */
    fun activateImportedTeacherAccount(
        activation: WorkspaceAccessState.NeedsImportedTeacherActivation,
        onResult: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.activateImportedTeacherAccount(activation)
            _isBusy.value = false
            res.onSuccess { approved ->
                _workspaceAccessState.value = approved
                _centralSchoolOwnerId.value = approved.centralOwnerId
                _initializedProfile.value = approved.profile
                applyLoginPortalChoiceInternal(
                    authoritativeRole = approved.role,
                    portal = initialPortal
                )
                _statusMessage.value = "खाता सफलतापूर्वक सक्रिय हुआ: ${approved.profile.displayName} (${approved.role.hindiLabel})"
                onResult(true, "Account activated successfully")
            }.onFailure { err ->
                val msg = err.localizedMessage ?: "खाता सक्रिय करने में त्रुटि।"
                _statusMessage.value = msg
                onResult(false, msg)
            }
        }
    }

    private fun applyLoginPortalChoiceInternal(
        authoritativeRole: StaffRole,
        portal: LoginPortalChoice
    ) {
        val decision = AuthRolePolicy.evaluateLoginAccess(
            authoritativeRole = authoritativeRole,
            requestedPortal = portal
        )
        _previewRoleOverride.value = decision.previewRoleOverride
        if (decision.accessDeniedReason != null) {
            _roleAccessNotice.value = decision.accessDeniedReason
            _statusMessage.value = decision.accessDeniedReason
        } else if (decision.previewRoleOverride != null) {
            _roleAccessNotice.value = null
            _statusMessage.value = "${decision.previewRoleOverride.hindiLabel} प्रीव्यू मोड सक्रिय है — प्रिंसिपल सेटिंग्स के अनुसार अनुमतियां लागू हैं।"
        } else {
            _roleAccessNotice.value = null
        }
    }

    fun dismissRoleAccessNotice() {
        _roleAccessNotice.value = null
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val staffProfileState: StateFlow<UiState<StaffProfile?>> =
        _centralSchoolOwnerId
            .flatMapLatest { ownerId ->
                if (ownerId.isNullOrBlank()) {
                    flowOf<UiState<StaffProfile?>>(UiState.Success(null))
                } else {
                    repository.observeStaffProfile(currentUserId)
                        .map<StaffProfile?, UiState<StaffProfile?>> { UiState.Success(it) }
                        .catch { emit(handleStreamError("staffProfile", it)) }
                }
            }
            .stateIn(viewModelScope, SharingStarted.Lazily, UiState.Loading)

    @OptIn(ExperimentalCoroutinesApi::class)
    val settingsState: StateFlow<UiState<SchoolSettings>> =
        _centralSchoolOwnerId
            .flatMapLatest { ownerId ->
                if (ownerId.isNullOrBlank()) {
                    flowOf<UiState<SchoolSettings>>(UiState.Loading)
                } else {
                    repository.observeSchoolSettingsForOwner(currentUserId, ownerId)
                        .map<SchoolSettings?, UiState<SchoolSettings>> { loaded ->
                            if (loaded != null) {
                                UiState.Success(loaded)
                            } else {
                                // Safe read-only placeholder preserving central ownerId (NEVER currentUserId!)
                                UiState.Success(SchoolSettings(ownerId = ownerId))
                            }
                        }
                        .catch { emit(handleStreamError("settings", it)) }
                }
            }
            .stateIn(viewModelScope, SharingStarted.Lazily, UiState.Loading)

    /**
     * Database-level student query scope:
     * - `null` = unrestricted school-wide query (Principal / Super Admin / Admin / Transport Crew)
     * - Non-null `List<ClassSectionKey>` = strict teacher/read-only Firestore query scoped ONLY
     *   to authorized class-sections (zero reads if empty).
     */
    private val _studentQueryScope = MutableStateFlow<List<com.example.util.ClassSectionKey>?>(null)

    /**
     * Verified linked student IDs scope for Parent & Student accounts:
     * - `null` = not a Parent/Student account (use [_studentQueryScope] / school-wide scope)
     * - Non-null `List<String>` = STRICT Parent/Student privacy mode: ONLY reads the verified
     *   linked student documents via [SchoolRepository.observeStudentsByIds] and NEVER reads
     *   classmates or local Room cache.
     */
    private val _linkedStudentIdsScope = MutableStateFlow<List<String>?>(null)

    fun bindStudentQueryScope(scope: List<com.example.util.ClassSectionKey>?) {
        val normalized = scope?.distinct()
        if (_studentQueryScope.value != normalized) {
            _studentQueryScope.value = normalized
        }
    }

    fun bindLinkedStudentIdsScope(linkedStudentIds: List<String>?) {
        val normalized = linkedStudentIds?.map { it.trim() }?.filter { it.isNotBlank() }?.distinct()
        if (_linkedStudentIdsScope.value != normalized) {
            _linkedStudentIdsScope.value = normalized
        }
    }

    private val _optimisticDeletedStudentIds = MutableStateFlow<Set<String>>(emptySet())
    private val _optimisticStudentUpserts = MutableStateFlow<Map<String, Student>>(emptyMap())
    private val _optimisticAttendanceOverrides = MutableStateFlow<Map<String, AttendanceRecord>>(emptyMap())

    private fun applyOptimisticStudentOverrides(
        base: List<Student>,
        upserts: Map<String, Student>,
        deletedIds: Set<String>,
        scope: List<com.example.util.ClassSectionKey>?
    ): List<Student> {
        val allowed = scope?.toSet()
        val scopedUpserts = if (allowed == null) upserts.values else {
            upserts.values.filter { com.example.util.ClassSectionKey(it.className, it.section) in allowed }
        }
        val baseFiltered = base.filterNot { it.id in deletedIds }
        if (scopedUpserts.isEmpty()) return baseFiltered
        val byId = linkedMapOf<String, Student>()
        baseFiltered.forEach { byId[it.id] = it }
        scopedUpserts.forEach { if (it.id !in deletedIds) byId[it.id] = it }
        return byId.values.toList()
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val studentsState: StateFlow<UiState<List<Student>>> =
        combine(_centralSchoolOwnerId, _studentQueryScope, _linkedStudentIdsScope) { ownerId, scope, linkedIds ->
            Triple(ownerId, scope, linkedIds)
        }
            .flatMapLatest { (ownerId, scope, linkedIds) ->
                if (ownerId.isNullOrBlank()) {
                    flowOf<UiState<List<Student>>>(UiState.Success(emptyList()))
                } else if (linkedIds != null) {
                    // STRICT Parent / Student privacy isolation: ONLY verified linked student IDs, ZERO Room cache leakage
                    combine(
                        repository.observeStudentsByIds(currentUserId, ownerId, linkedIds)
                            .map<List<Student>, UiState<List<Student>>> { UiState.Success(it) }
                            .catch { emit(handleStreamError("students_linked", it)) },
                        _optimisticStudentUpserts,
                        _optimisticDeletedStudentIds
                    ) { baseState, upserts, deletedIds ->
                        if (baseState is UiState.Success) {
                            UiState.Success(applyOptimisticStudentOverrides(baseState.data, upserts, deletedIds, null))
                        } else baseState
                    }
                } else {
                    val cloudFlow = if (scope == null) {
                        repository.observeStudentsForSchool(currentUserId, ownerId)
                    } else {
                        repository.observeStudentsForClassSections(currentUserId, ownerId, scope)
                    }
                    val cacheRepo = offlineCacheRepository
                    if (cacheRepo == null) {
                        combine(
                            cloudFlow
                                .map<List<Student>, UiState<List<Student>>> { UiState.Success(it) }
                                .catch { emit(handleStreamError("students", it)) },
                            _optimisticStudentUpserts,
                            _optimisticDeletedStudentIds
                        ) { baseState, upserts, deletedIds ->
                            if (baseState is UiState.Success) {
                                UiState.Success(applyOptimisticStudentOverrides(baseState.data, upserts, deletedIds, scope))
                            } else baseState
                        }
                    } else {
                        combine(
                            cloudFlow.onStart { emit(emptyList()) }.catch {
                                handleStreamError("students_cloud", it)
                                emit(emptyList())
                            },
                            cacheRepo.allStudents.catch { emit(emptyList()) },
                            cacheRepo.pendingSyncStudents.catch { emit(emptyList()) },
                            _optimisticStudentUpserts,
                            _optimisticDeletedStudentIds
                        ) { cloudList, cachedAll, pendingLocal, upserts, deletedIds ->
                            val scopedCache = if (scope == null) cachedAll else {
                                val allowed = scope.toSet()
                                cachedAll.filter { com.example.util.ClassSectionKey(it.className, it.section) in allowed }
                            }
                            val scopedPending = if (scope == null) pendingLocal else {
                                val allowed = scope.toSet()
                                pendingLocal.filter { com.example.util.ClassSectionKey(it.className, it.section) in allowed }
                            }
                            val base = if (cloudList.isNotEmpty() || (isOnlineProvider() && scopedCache.isEmpty())) cloudList else scopedCache
                            val merged = mergeCloudAndPendingOfflineStudents(base, scopedPending)
                            UiState.Success(applyOptimisticStudentOverrides(merged, upserts, deletedIds, scope)) as UiState<List<Student>>
                        }.catch { emit(handleStreamError("students", it)) }
                    }
                }
            }
            .stateIn(viewModelScope, SharingStarted.Lazily, UiState.Loading)

    @OptIn(ExperimentalCoroutinesApi::class)
    val attendanceState: StateFlow<UiState<List<AttendanceRecord>>> =
        combine(_centralSchoolOwnerId, _linkedStudentIdsScope) { ownerId, linkedIds ->
            ownerId to (linkedIds != null)
        }
            .flatMapLatest { (ownerId, isRestrictedFamily) ->
                if (ownerId.isNullOrBlank() || isRestrictedFamily) {
                    flowOf<UiState<List<AttendanceRecord>>>(UiState.Success(emptyList()))
                } else {
                    combine(
                        repository.observeAttendanceForSchool(currentUserId, ownerId)
                            .map<List<AttendanceRecord>, UiState<List<AttendanceRecord>>> { UiState.Success(it) }
                            .catch { emit(handleStreamError("attendance", it)) },
                        _optimisticAttendanceOverrides
                    ) { baseState, overrides ->
                        if (baseState !is UiState.Success || overrides.isEmpty()) {
                            baseState
                        } else {
                            val byKey = linkedMapOf<String, AttendanceRecord>()
                            baseState.data.forEach { rec ->
                                val key = "${rec.dateIso.trim()}|${rec.className.trim().lowercase(Locale.ROOT)}|${rec.section.trim().ifBlank { "A" }.lowercase(Locale.ROOT)}"
                                byKey[key] = rec
                            }
                            overrides.forEach { (key, localRec) ->
                                val cloudRec = byKey[key]
                                if (cloudRec == null || localRec.submittedAtMillis >= cloudRec.submittedAtMillis) {
                                    byKey[key] = localRec
                                }
                            }
                            UiState.Success(byKey.values.toList())
                        }
                    }
                }
            }
            .stateIn(viewModelScope, SharingStarted.Lazily, UiState.Loading)

    @OptIn(ExperimentalCoroutinesApi::class)
    val documentsState: StateFlow<UiState<List<StudentDocument>>> =
        combine(_centralSchoolOwnerId, _linkedStudentIdsScope) { ownerId, linkedIds ->
            ownerId to (linkedIds != null)
        }
            .flatMapLatest { (ownerId, isRestrictedFamily) ->
                if (ownerId.isNullOrBlank() || isRestrictedFamily) {
                    flowOf<UiState<List<StudentDocument>>>(UiState.Success(emptyList()))
                } else {
                    repository.observeDocuments(currentUserId, ownerId)
                        .map<List<StudentDocument>, UiState<List<StudentDocument>>> { UiState.Success(it) }
                        .catch { emit(handleStreamError("documents", it)) }
                }
            }
            .stateIn(viewModelScope, SharingStarted.Lazily, UiState.Loading)

    private val autoCleanedBusRouteOwners = mutableSetOf<String>()
    private val _rawBusRouteDuplicateCount = MutableStateFlow(0)

    @OptIn(ExperimentalCoroutinesApi::class)
    val busRoutesState: StateFlow<UiState<List<BusRoute>>> =
        _centralSchoolOwnerId
            .flatMapLatest { ownerId ->
                if (ownerId.isNullOrBlank()) {
                    _rawBusRouteDuplicateCount.value = 0
                    flowOf<UiState<List<BusRoute>>>(UiState.Success(emptyList()))
                } else {
                    repository.observeBusRoutesWithDuplicateCount(currentUserId, ownerId)
                        .map<Pair<List<BusRoute>, Int>, UiState<List<BusRoute>>> { (uniqueRoutes, dupCount) ->
                            _rawBusRouteDuplicateCount.value = dupCount
                            UiState.Success(uniqueRoutes)
                        }
                        .catch { emit(handleStreamError("bus_routes", it)) }
                }
            }
            .stateIn(viewModelScope, SharingStarted.Lazily, UiState.Loading)

    // transportAttendanceState is declared below accessibleBusRoutes to support assignment-scoped queries for transport crew.

    @OptIn(ExperimentalCoroutinesApi::class)
    val busLiveLocationsState: StateFlow<UiState<List<BusLiveLocation>>> =
        _centralSchoolOwnerId
            .flatMapLatest { ownerId ->
                if (ownerId.isNullOrBlank()) {
                    flowOf<UiState<List<BusLiveLocation>>>(UiState.Success(emptyList()))
                } else {
                    repository.observeBusLiveLocations(currentUserId, ownerId)
                        .map<List<BusLiveLocation>, UiState<List<BusLiveLocation>>> { UiState.Success(it) }
                        .catch { emit(handleStreamError("bus_live_locations", it)) }
                }
            }
            .stateIn(viewModelScope, SharingStarted.Lazily, UiState.Loading)

    @OptIn(ExperimentalCoroutinesApi::class)
    val busGpsDevicesState: StateFlow<UiState<List<BusGpsDevice>>> =
        _centralSchoolOwnerId
            .flatMapLatest { ownerId ->
                if (ownerId.isNullOrBlank()) {
                    flowOf<UiState<List<BusGpsDevice>>>(UiState.Success(emptyList()))
                } else {
                    repository.observeBusGpsDevices(currentUserId, ownerId)
                        .map<List<BusGpsDevice>, UiState<List<BusGpsDevice>>> { UiState.Success(it) }
                        .catch { emit(handleStreamError("bus_gps_devices", it)) }
                }
            }
            .stateIn(viewModelScope, SharingStarted.Lazily, UiState.Loading)

    @OptIn(ExperimentalCoroutinesApi::class)
    val schoolStaffState: StateFlow<List<StaffProfile>> =
        _centralSchoolOwnerId
            .flatMapLatest { ownerId ->
                if (ownerId.isNullOrBlank()) flowOf(emptyList())
                else repository.observeSchoolStaffProfiles(currentUserId, ownerId)
            }
            .catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val userAuthRoleState: StateFlow<UserAuthRoleProfile?> =
        _centralSchoolOwnerId
            .flatMapLatest { ownerId ->
                if (ownerId.isNullOrBlank()) flowOf(null)
                else repository.observeCurrentUserAuthRole()
            }
            .catch { emit(null) }
            .stateIn(viewModelScope, SharingStarted.Lazily, null)

    @OptIn(ExperimentalCoroutinesApi::class)
    val ownUserPermissionOverrideState: StateFlow<UserPermissionOverrideDoc?> =
        _centralSchoolOwnerId
            .flatMapLatest { ownerId ->
                if (ownerId.isNullOrBlank()) flowOf(null)
                else repository.observeOwnUserPermissionOverride(currentUserId)
            }
            .catch { emit(null) }
            .stateIn(viewModelScope, SharingStarted.Lazily, null)

    @OptIn(ExperimentalCoroutinesApi::class)
    val registeredUsersState: StateFlow<List<RegisteredUser>> =
        combine(
            _centralSchoolOwnerId,
            workspaceAccessState,
            staffProfileState,
            settingsState,
            userAuthRoleState
        ) { ownerId, access, profState, setState, authRoleDoc ->
            if (ownerId.isNullOrBlank() || access !is WorkspaceAccessState.Approved) {
                return@combine null
            }
            val liveProfile = (profState as? UiState.Success)?.data
            val profile = liveProfile ?: access.profile
            val settings = (setState as? UiState.Success)?.data
            val resolvedEmail = (
                profile.email.takeIf { it.isNotBlank() }
                    ?: authRoleDoc?.email?.takeIf { it.isNotBlank() }
                    ?: auth.currentUser?.email.orEmpty()
                ).trim().lowercase()
            val isBootstrap = resolvedEmail.equals(BOOTSTRAP_PRINCIPAL_EMAIL, ignoreCase = true)
            val mappedByUid = settings?.roleByUid?.get(currentUserId)
                ?.takeIf { it.isNotBlank() }
                ?.let { StaffRole.safeValueOf(it) }
            val mappedByEmail = resolvedEmail.takeIf { it.isNotBlank() }?.let { em ->
                settings?.roleByEmail?.entries
                    ?.firstOrNull { it.key.trim().equals(em, ignoreCase = true) }
                    ?.value
                    ?.takeIf { it.isNotBlank() }
                    ?.let { StaffRole.safeValueOf(it) }
            }
            val authDocRole = authRoleDoc?.role?.takeIf { it.isNotBlank() }?.let { StaffRole.safeValueOf(it) }
            val liveProfileRole = liveProfile?.role?.takeIf { it.isNotBlank() }?.let { StaffRole.safeValueOf(it) }
            val resolvedRole = when {
                isBootstrap -> StaffRole.SUPER_ADMIN
                access.centralOwnerId == currentUserId -> mappedByUid?.takeIf { it.isAdminOrPrincipal } ?: StaffRole.PRINCIPAL
                mappedByUid != null -> mappedByUid
                authDocRole != null -> authDocRole
                liveProfileRole != null -> liveProfileRole
                mappedByEmail != null -> mappedByEmail
                else -> StaffRole.safeValueOf(profile.role)
            }
            if (resolvedRole.isAdminOrPrincipal || access.centralOwnerId == currentUserId) ownerId else null
        }
            .flatMapLatest { adminOwnerId ->
                if (adminOwnerId.isNullOrBlank()) flowOf(emptyList())
                else repository.observeRegisteredUsers(currentUserId, adminOwnerId)
            }
            .catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    /**
     * Real-time active registered session: automatically merges live Firestore updates from
     * `registered_users` so role, class, or activation changes reflect immediately without re-login.
     */
    val activeRegisteredSession: StateFlow<RegisteredUser?> = combine(
        _activeRegisteredSession,
        registeredUsersState
    ) { current, allUsers ->
        if (current == null) {
            null
        } else {
            allUsers.firstOrNull { candidate ->
                (current.id.isNotBlank() && candidate.id == current.id) ||
                    (current.userId.isNotBlank() && candidate.userId.equals(current.userId, ignoreCase = true)) ||
                    (current.linkedAuthUid.isNotBlank() && candidate.linkedAuthUid == current.linkedAuthUid) ||
                    (current.email.isNotBlank() && candidate.email.equals(current.email, ignoreCase = true))
            } ?: current
        }
    }.stateIn(viewModelScope, SharingStarted.Lazily, null)

    val birthdayCelebrants: StateFlow<List<BirthdayCelebrant>> =
        combine(studentsState, schoolStaffState) { stuState, staffList ->
            val students = (stuState as? UiState.Success)?.data.orEmpty()
            BirthdayHelper.findBirthdayCelebrants(
                students = students,
                staffMembers = staffList
            )
        }.stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val todaysBirthdays: StateFlow<List<BirthdayCelebrant>> =
        birthdayCelebrants
            .map { list -> list.filter { it.isToday } }
            .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val currentStaffRole: StateFlow<StaffRole> = combine(
        workspaceAccessState,
        staffProfileState,
        settingsState,
        userAuthRoleState,
        activeRegisteredSession
    ) { access, profState, setState, authRoleDoc, liveReg ->
        if (access !is WorkspaceAccessState.Approved) {
            return@combine StaffRole.TEACHER
        }
        val liveProfile = (profState as? UiState.Success)?.data
        val profile = liveProfile ?: access.profile
        val settings = (setState as? UiState.Success)?.data
        val resolvedEmail = (
            liveReg?.email?.takeIf { it.isNotBlank() }
                ?: profile.email.takeIf { it.isNotBlank() }
                ?: authRoleDoc?.email.orEmpty()
            ).trim().lowercase()

        val isBootstrapSuperAdmin = resolvedEmail.equals(BOOTSTRAP_PRINCIPAL_EMAIL, ignoreCase = true)
        val mappedByUid = settings?.roleByUid?.get(currentUserId)
            ?.takeIf { it.isNotBlank() }
            ?.let { StaffRole.safeValueOf(it) }
        val mappedByEmail = resolvedEmail.takeIf { it.isNotBlank() }?.let { em ->
            settings?.roleByEmail?.entries
                ?.firstOrNull { it.key.trim().equals(em, ignoreCase = true) }
                ?.value
                ?.takeIf { it.isNotBlank() }
                ?.let { StaffRole.safeValueOf(it) }
        }
        val authDocRole = authRoleDoc?.role?.takeIf { it.isNotBlank() }?.let { StaffRole.safeValueOf(it) }
        val liveProfileRole = liveProfile?.role?.takeIf { it.isNotBlank() }?.let { StaffRole.safeValueOf(it) }
        val regRole = liveReg?.role?.takeIf { it.isNotBlank() }?.let { StaffRole.safeValueOf(it) }

        when {
            isBootstrapSuperAdmin -> StaffRole.SUPER_ADMIN
            access.centralOwnerId == currentUserId -> mappedByUid?.takeIf { it.isAdminOrPrincipal } ?: StaffRole.PRINCIPAL
            mappedByUid != null -> mappedByUid
            authDocRole != null -> authDocRole
            liveProfileRole != null -> liveProfileRole
            mappedByEmail != null -> mappedByEmail
            regRole != null -> regRole
            else -> StaffRole.safeValueOf(profile.role)
        }
    }.stateIn(viewModelScope, SharingStarted.Lazily, StaffRole.TEACHER)

    @OptIn(ExperimentalCoroutinesApi::class)
    val allUserPermissionOverridesState: StateFlow<List<UserPermissionOverrideDoc>> =
        combine(_centralSchoolOwnerId, currentStaffRole, ownUserPermissionOverrideState, settingsState) { ownerId, role, ownOverride, setState ->
            val settings = (setState as? UiState.Success)?.data
            val email = auth.currentUser?.email.orEmpty()
            val canManage = role.isAdminOrPrincipal ||
                com.example.util.DynamicRbacEngine.isVerifiedSuperAdmin(role, email) ||
                (settings != null && com.example.util.ModulePermissionResolver.resolveAction(
                    module = AppModuleKey.USER_PERMISSIONS,
                    action = ModuleActionKey.MANAGE,
                    role = role,
                    settings = settings,
                    overrideDoc = ownOverride,
                    userUid = currentUserId,
                    userEmail = email
                ))
            if (!ownerId.isNullOrBlank() && canManage) ownerId else null
        }
            .flatMapLatest { adminOwnerId ->
                if (adminOwnerId.isNullOrBlank()) flowOf(emptyList())
                else repository.observeUserPermissionOverridesForSchool(adminOwnerId)
            }
            .catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    private val _extraPermissionAuditLogs = MutableStateFlow<List<PermissionAuditLogDoc>>(emptyList())
    private val _hasMorePermissionAuditLogs = MutableStateFlow(true)
    val hasMorePermissionAuditLogs: StateFlow<Boolean> = _hasMorePermissionAuditLogs.asStateFlow()
    private val _isLoadingMorePermissionAuditLogs = MutableStateFlow(false)
    val isLoadingMorePermissionAuditLogs: StateFlow<Boolean> = _isLoadingMorePermissionAuditLogs.asStateFlow()
    private var permissionAuditLogsCursor: DocumentSnapshot? = null

    @OptIn(ExperimentalCoroutinesApi::class)
    val permissionAuditLogsState: StateFlow<List<PermissionAuditLogDoc>> =
        combine(_centralSchoolOwnerId, currentStaffRole, ownUserPermissionOverrideState, settingsState) { ownerId, role, ownOverride, setState ->
            val settings = (setState as? UiState.Success)?.data
            val email = auth.currentUser?.email.orEmpty()
            val canViewLogs = role.isAdminOrPrincipal ||
                com.example.util.DynamicRbacEngine.isVerifiedSuperAdmin(role, email) ||
                (settings != null && com.example.util.ModulePermissionResolver.resolveAction(
                    module = AppModuleKey.USER_PERMISSIONS,
                    action = ModuleActionKey.VIEW,
                    role = role,
                    settings = settings,
                    overrideDoc = ownOverride,
                    userUid = currentUserId,
                    userEmail = email
                ))
            if (!ownerId.isNullOrBlank() && canViewLogs) ownerId else null
        }
            .flatMapLatest { adminOwnerId ->
                _extraPermissionAuditLogs.value = emptyList()
                permissionAuditLogsCursor = null
                _hasMorePermissionAuditLogs.value = true
                if (adminOwnerId.isNullOrBlank()) flowOf(emptyList())
                else combine(
                    repository.observePermissionAuditLogsForSchool(adminOwnerId),
                    _extraPermissionAuditLogs
                ) { base, extra ->
                    if (extra.isEmpty() && base.size < 50) {
                        _hasMorePermissionAuditLogs.value = false
                    }
                    (base + extra)
                        .distinctBy { it.id }
                        .sortedByDescending { it.timestampMillis }
                }
            }
            .catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    fun loadMorePermissionAuditLogs() {
        val ownerId = _centralSchoolOwnerId.value?.trim().orEmpty()
        if (ownerId.isBlank() || _isLoadingMorePermissionAuditLogs.value || !_hasMorePermissionAuditLogs.value) return
        viewModelScope.launch {
            _isLoadingMorePermissionAuditLogs.value = true
            try {
                val existingIds = permissionAuditLogsState.value.mapTo(mutableSetOf()) { it.id }
                var cursor = permissionAuditLogsCursor
                var page = repository.loadPermissionAuditLogsPage(
                    ownerId = ownerId,
                    pageSize = if (cursor == null) 50 else 40,
                    startAfterCursor = cursor
                ).getOrNull()
                if (page != null && cursor == null && page.hasMore && page.lastCursor != null &&
                    page.items.all { it.id in existingIds }
                ) {
                    cursor = page.lastCursor
                    page = repository.loadPermissionAuditLogsPage(
                        ownerId = ownerId,
                        pageSize = 40,
                        startAfterCursor = cursor
                    ).getOrNull()
                }
                if (page != null) {
                    permissionAuditLogsCursor = page.lastCursor
                    _hasMorePermissionAuditLogs.value = page.hasMore
                    if (page.items.isNotEmpty()) {
                        _extraPermissionAuditLogs.value = (_extraPermissionAuditLogs.value + page.items)
                            .distinctBy { it.id }
                    }
                }
            } finally {
                _isLoadingMorePermissionAuditLogs.value = false
            }
        }
    }

    private fun observeRealtimeRoleAndAccessChanges() {
        // 1. Live role sync: when Principal/Admin promotes or demotes this user in Firestore,
        // immediately clear any stale portal preview override, update offline cache, and notify UI.
        viewModelScope.launch {
            var lastAuthoritativeRole: StaffRole? = null
            combine(workspaceAccessState, currentStaffRole, staffProfileState) { access, role, profState ->
                Triple(access, role, (profState as? UiState.Success)?.data)
            }.catch { err ->
                Log.w(TAG, "Realtime role sync stream error", err)
            }.collect { (access, role, liveProfile) ->
                if (access !is WorkspaceAccessState.Approved) {
                    lastAuthoritativeRole = null
                    return@collect
                }
                val previous = lastAuthoritativeRole
                lastAuthoritativeRole = role
                if (previous != null && previous != role) {
                    // Clear stale preview override so newly assigned role takes effect immediately
                    _previewRoleOverride.value = null
                    _roleAccessNotice.value = "आपकी भूमिका अपडेट हुई: ${role.hindiLabel} (${role.englishLabel})"
                    _statusMessage.value = "आपकी भूमिका रियल-टाइम में अपडेट हुई: ${role.hindiLabel} (${role.englishLabel})"
                    val updatedProfile = (liveProfile ?: access.profile).copy(role = role.name)
                    _initializedProfile.value = updatedProfile
                    runCatching {
                        offlineCacheRepository?.recordAuthenticatedStaffSession(profile = updatedProfile)
                    }
                }
            }
        }

        // 2. Live secondary registered session role sync (for users logged in via ID+Password credential switch)
        viewModelScope.launch {
            var lastRegRole: StaffRole? = null
            activeRegisteredSession.collect { liveReg ->
                if (liveReg == null) {
                    lastRegRole = null
                    return@collect
                }
                val newRole = liveReg.staffRole
                if (lastRegRole != null && lastRegRole != newRole &&
                    !liveReg.linkedAuthUid.equals(currentUserId, ignoreCase = true)
                ) {
                    _previewRoleOverride.value = if (newRole.isAdminOrPrincipal) null else newRole
                    _statusMessage.value = "खाते की भूमिका अपडेट हुई: ${liveReg.fullName} (${newRole.hindiLabel})"
                }
                lastRegRole = newRole
            }
        }

        // 3. Live account revocation / deactivation sync: if Admin deactivates or rejects a non-owner account,
        // terminate workspace access immediately without requiring app restart.
        viewModelScope.launch {
            combine(
                workspaceAccessState,
                userAuthRoleState,
                staffProfileState,
                activeRegisteredSession,
                settingsState
            ) { access, authDoc, profState, liveReg, setState ->
                listOf(access, authDoc, (profState as? UiState.Success)?.data, liveReg, (setState as? UiState.Success)?.data)
            }.catch { err ->
                Log.w(TAG, "Account revocation sync error", err)
            }.collect { values ->
                val access = values[0] as? WorkspaceAccessState.Approved ?: return@collect
                if (access.centralOwnerId == currentUserId) return@collect
                val authDoc = values[1] as? UserAuthRoleProfile
                val liveProfile = values[2] as? StaffProfile
                val liveReg = values[3] as? RegisteredUser
                val settings = values[4] as? SchoolSettings
                val email = (liveProfile?.email?.ifBlank { null } ?: authDoc?.email.orEmpty()).trim()
                if (email.equals(BOOTSTRAP_PRINCIPAL_EMAIL, ignoreCase = true)) return@collect

                val authBlocked = authDoc != null && authDoc.statusEnum in setOf(AccountStatus.INACTIVE, AccountStatus.REJECTED)
                val profileBlocked = liveProfile != null && liveProfile.resolvedAccountStatus in setOf(AccountStatus.INACTIVE, AccountStatus.REJECTED)
                val regDeactivated = liveReg != null && !liveReg.active

                if (authBlocked || profileBlocked || regDeactivated) {
                    val schoolName = settings?.schoolName?.ifBlank { SCHOOL_FULL_NAME_HI } ?: SCHOOL_FULL_NAME_HI
                    _centralSchoolOwnerId.value = null
                    _previewRoleOverride.value = null
                    _workspaceAccessState.value = WorkspaceAccessState.Inactive(
                        registration = null,
                        schoolName = schoolName
                    )
                    _statusMessage.value = "आपका खाता प्राचार्य/एडमिन द्वारा निष्क्रिय किया गया है।"
                    refreshWorkspaceAccess()
                }
            }
        }
    }

    val effectiveRole: StateFlow<StaffRole> = combine(
        currentStaffRole,
        _previewRoleOverride
    ) { authoritative, preview ->
        FirestoreStudentRepository.resolveEffectiveRole(authoritative, preview)
    }.stateIn(viewModelScope, SharingStarted.Lazily, StaffRole.TEACHER)

    val isActualPrincipal: StateFlow<Boolean> = combine(
        workspaceAccessState,
        currentStaffRole
    ) { access, role ->
        access is WorkspaceAccessState.Approved &&
            (role.isAdminOrPrincipal || access.centralOwnerId == currentUserId)
    }.stateIn(viewModelScope, SharingStarted.Lazily, false)

    private val _extraLocationCheckIns = MutableStateFlow<List<LocationCheckIn>>(emptyList())
    private val _hasMoreLocationCheckIns = MutableStateFlow(true)
    val hasMoreLocationCheckIns: StateFlow<Boolean> = _hasMoreLocationCheckIns.asStateFlow()
    private val _isLoadingMoreLocationCheckIns = MutableStateFlow(false)
    val isLoadingMoreLocationCheckIns: StateFlow<Boolean> = _isLoadingMoreLocationCheckIns.asStateFlow()
    private var locationCheckInsCursor: DocumentSnapshot? = null

    @OptIn(ExperimentalCoroutinesApi::class)
    val locationCheckInsState: StateFlow<UiState<List<LocationCheckIn>>> =
        combine(_centralSchoolOwnerId, isActualPrincipal) { ownerId, isAdmin ->
            ownerId to isAdmin
        }
            .flatMapLatest { (ownerId, isAdmin) ->
                _extraLocationCheckIns.value = emptyList()
                locationCheckInsCursor = null
                _hasMoreLocationCheckIns.value = true
                if (ownerId.isNullOrBlank()) {
                    flowOf<UiState<List<LocationCheckIn>>>(UiState.Success(emptyList()))
                } else {
                    combine(
                        repository.observeLocationCheckIns(
                            userId = currentUserId,
                            schoolOwnerId = ownerId,
                            isAdminOrPrincipal = isAdmin
                        ),
                        _extraLocationCheckIns
                    ) { base, extra ->
                        if (extra.isEmpty() && base.size < 80) {
                            _hasMoreLocationCheckIns.value = false
                        }
                        val merged = (base + extra)
                            .distinctBy { it.id }
                            .sortedByDescending { it.capturedAtMillis }
                        UiState.Success(merged) as UiState<List<LocationCheckIn>>
                    }.catch { emit(handleStreamError("location_checkins", it)) }
                }
            }
            .stateIn(viewModelScope, SharingStarted.Lazily, UiState.Loading)

    fun loadMoreLocationCheckIns() {
        val ownerId = _centralSchoolOwnerId.value?.trim().orEmpty()
        if (ownerId.isBlank() || _isLoadingMoreLocationCheckIns.value || !_hasMoreLocationCheckIns.value) return
        viewModelScope.launch {
            _isLoadingMoreLocationCheckIns.value = true
            try {
                val existingIds = ((locationCheckInsState.value as? UiState.Success)?.data.orEmpty())
                    .mapTo(mutableSetOf()) { it.id }
                var cursor = locationCheckInsCursor
                var page = repository.loadLocationCheckInsPage(
                    userId = currentUserId,
                    schoolOwnerId = ownerId,
                    isAdminOrPrincipal = isActualPrincipal.value,
                    pageSize = if (cursor == null) 80 else 40,
                    startAfterCursor = cursor
                ).getOrNull()
                if (page != null && cursor == null && page.hasMore && page.lastCursor != null &&
                    page.items.all { it.id in existingIds }
                ) {
                    cursor = page.lastCursor
                    page = repository.loadLocationCheckInsPage(
                        userId = currentUserId,
                        schoolOwnerId = ownerId,
                        isAdminOrPrincipal = isActualPrincipal.value,
                        pageSize = 40,
                        startAfterCursor = cursor
                    ).getOrNull()
                }
                if (page != null) {
                    locationCheckInsCursor = page.lastCursor
                    _hasMoreLocationCheckIns.value = page.hasMore
                    if (page.items.isNotEmpty()) {
                        _extraLocationCheckIns.value = (_extraLocationCheckIns.value + page.items)
                            .distinctBy { it.id }
                    }
                }
            } finally {
                _isLoadingMoreLocationCheckIns.value = false
            }
        }
    }

    val isVerifiedSuperAdminOwner: StateFlow<Boolean> = combine(
        currentStaffRole,
        _previewRoleOverride
    ) { role, _ ->
        val email = auth.currentUser?.email.orEmpty()
        com.example.util.DynamicRbacEngine.isVerifiedSuperAdmin(role, email)
    }.stateIn(viewModelScope, SharingStarted.Lazily, false)

    private val baseEffectivePermissions: StateFlow<EffectivePermissions> =
        combine(
            settingsState,
            effectiveRole,
            staffProfileState,
            _initializedProfile,
            _previewRoleOverride
        ) { setState, role, profState, initProf, previewOverride ->
            val settings = (setState as? UiState.Success)?.data ?: SchoolSettings()
            val profile = (profState as? UiState.Success)?.data ?: initProf
            val activeEmail = if (previewOverride != null) "" else (auth.currentUser?.email ?: profile?.email.orEmpty())
            val activeUid = if (previewOverride != null) "" else currentUserId
            EffectivePermissions.from(
                settings = settings,
                role = role,
                staffProfile = profile,
                userUid = activeUid,
                userEmail = activeEmail
            )
        }.stateIn(
            viewModelScope,
            SharingStarted.Lazily,
            EffectivePermissions.from(SchoolSettings(), StaffRole.TEACHER)
        )

    val effectivePermissions: StateFlow<EffectivePermissions> =
        combine(
            baseEffectivePermissions,
            settingsState,
            effectiveRole,
            ownUserPermissionOverrideState,
            _previewRoleOverride
        ) { base, setState, role, ownOverride, previewOverride ->
            if (previewOverride != null) {
                base
            } else {
                val settings = (setState as? UiState.Success)?.data ?: SchoolSettings()
                val email = auth.currentUser?.email ?: _initializedProfile.value?.email.orEmpty()
                com.example.util.ModulePermissionResolver.applyUserOverridesToEffectivePermissions(
                    base = base,
                    role = role,
                    settings = settings,
                    overrideDoc = ownOverride,
                    staffProfile = _initializedProfile.value,
                    userUid = currentUserId,
                    userEmail = email
                )
            }
        }.stateIn(
            viewModelScope,
            SharingStarted.Lazily,
            EffectivePermissions.from(SchoolSettings(), StaffRole.TEACHER)
        )

    val accessibleDocuments: StateFlow<List<StudentDocument>> =
        combine(documentsState, effectivePermissions) { docState, perms ->
            if (!perms.canViewDocuments) {
                emptyList()
            } else {
                (docState as? UiState.Success)?.data.orEmpty()
                    .filter { perms.canAccessDocType(it.docType) }
            }
        }.stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val accessibleBusRoutes: StateFlow<List<BusRoute>> =
        combine(busRoutesState, effectiveRole, isActualPrincipal, staffProfileState) { routeState, role, actualPrincipal, profState ->
            val allRoutes = (routeState as? UiState.Success)?.data.orEmpty()
            val prof = (profState as? UiState.Success)?.data
            val staffUniqueId = prof?.resolvedUniqueId.orEmpty()
            val assignedBusKeys = prof?.assignedBusRoutes.orEmpty().map { it.trim().lowercase() }.toSet()
            fun matchesCrewOrIncharge(r: BusRoute): Boolean =
                r.isAssignedCrew(currentUserId, staffUniqueId) ||
                    r.isInchargeTeacher(currentUserId, staffUniqueId) ||
                    r.id.trim().lowercase() in assignedBusKeys ||
                    r.routeNo.trim().lowercase() in assignedBusKeys

            if (role.isTransportCrew && !actualPrincipal) {
                // Bus In-Charge, Driver & Conductor strictly see only routes assigned to them
                allRoutes.filter(::matchesCrewOrIncharge)
            } else if (role.isTransportCrew && actualPrincipal) {
                // Principal previewing Transport Crew mode sees assigned routes or all routes for testing
                val assigned = allRoutes.filter(::matchesCrewOrIncharge)
                assigned.ifEmpty { allRoutes }
            } else {
                allRoutes
            }
        }.stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val transportAttendanceState: StateFlow<UiState<List<TransportAttendanceRecord>>> =
        combine(_centralSchoolOwnerId, effectiveRole, isActualPrincipal, accessibleBusRoutes) { ownerId, role, actualPrincipal, routes ->
            Triple(
                ownerId,
                when {
                    role.isStudentOrParent -> "FAMILY_BLOCKED"
                    role.isTransportCrew && !actualPrincipal -> "CREW_SCOPED"
                    else -> "SCHOOL_ALL"
                },
                routes.map { it.id }.filter { it.isNotBlank() }.distinct()
            )
        }
            .flatMapLatest { (ownerId, mode, assignedRouteIds) ->
                if (ownerId.isNullOrBlank() || mode == "FAMILY_BLOCKED") {
                    flowOf<UiState<List<TransportAttendanceRecord>>>(UiState.Success(emptyList()))
                } else if (mode == "CREW_SCOPED") {
                    repository.observeTransportAttendanceForRoutes(currentUserId, ownerId, assignedRouteIds)
                        .map<List<TransportAttendanceRecord>, UiState<List<TransportAttendanceRecord>>> { UiState.Success(it) }
                        .catch { emit(handleStreamError("transport_attendance", it)) }
                } else {
                    repository.observeTransportAttendance(currentUserId, ownerId)
                        .map<List<TransportAttendanceRecord>, UiState<List<TransportAttendanceRecord>>> { UiState.Success(it) }
                        .catch { emit(handleStreamError("transport_attendance", it)) }
                }
            }
            .stateIn(viewModelScope, SharingStarted.Lazily, UiState.Loading)

    val overallAttendanceSummary: StateFlow<OverallAttendanceSummary> =
        combine(
            studentsState,
            attendanceState,
            transportAttendanceState,
            _selectedDateIso
        ) { stuState, attState, transState, dateIso ->
            val students = (stuState as? UiState.Success)?.data.orEmpty()
            val records = (attState as? UiState.Success)?.data.orEmpty()
                .filter { it.dateIso == dateIso }
            val transRecords = (transState as? UiState.Success)?.data.orEmpty()
                .filter { it.dateIso == dateIso }
            com.example.util.ClassAccessAndTimetableHelper.buildMergedOverallAttendanceSummary(
                dateIso = dateIso,
                students = students,
                classRecordsForDate = records,
                transportRecordsForDate = transRecords
            )
        }.stateIn(
            viewModelScope,
            SharingStarted.Lazily,
            OverallAttendanceSummary(todayIso(), 0, 0, 0, 0, 0, 0, 0, emptyList())
        )

    val principalDashboardAnalytics: StateFlow<PrincipalDashboardAnalytics> =
        combine(studentsState, attendanceState, _selectedDateIso) { stuState, attState, dateIso ->
            val students = (stuState as? UiState.Success)?.data.orEmpty()
            val allRecords = (attState as? UiState.Success)?.data.orEmpty()
            PrincipalAttendanceAggregator.aggregate(
                dateIso = dateIso,
                students = students,
                allAttendanceRecords = allRecords
            )
        }.stateIn(
            viewModelScope,
            SharingStarted.Lazily,
            PrincipalDashboardAnalytics(dateIso = todayIso())
        )

    val missingInfoReport: StateFlow<MissingInfoScanReport> =
        combine(studentsState, _lastFirestoreScanReport) { state, explicitScan ->
            val students = (state as? UiState.Success)?.data
            if (students != null) {
                val scannedAt = explicitScan?.scannedAtMillis?.takeIf { it > 0L }
                    ?: System.currentTimeMillis()
                StudentMissingInfoScanner.analyze(students, scannedAtMillis = scannedAt)
            } else {
                explicitScan ?: MissingInfoScanReport()
            }
        }.stateIn(
            viewModelScope,
            SharingStarted.Lazily,
            MissingInfoScanReport()
        )

    val missingDataCounts: StateFlow<Map<MissingFieldFilter, Int>> =
        missingInfoReport.map { it.fieldCounts }
            .stateIn(viewModelScope, SharingStarted.Lazily, emptyMap())

    val filteredStudents: StateFlow<List<Student>> = combine(
        studentsState,
        _studentSearchQuery,
        _selectedStudentClassFilter,
        _selectedStudentSectionFilter
    ) { stuState, query, classFilter, sectionFilter ->
        val students = (stuState as? UiState.Success)?.data.orEmpty()
        students.filter { student ->
            FirestoreStudentRepository.matchesSearchCriteria(
                student = student,
                query = query,
                className = classFilter,
                section = sectionFilter
            )
        }
    }.stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    init {
        initializeWorkspace()
        observeRealtimeRoleAndAccessChanges()
        observeAndCleanDuplicateBusRoutes()
    }

    private fun observeAndCleanDuplicateBusRoutes() {
        viewModelScope.launch {
            combine(
                _centralSchoolOwnerId,
                isActualPrincipal,
                _rawBusRouteDuplicateCount
            ) { ownerId, actualAdmin, dupCount ->
                Triple(ownerId, actualAdmin, dupCount)
            }.collect { (ownerId, actualAdmin, dupCount) ->
                if (!ownerId.isNullOrBlank() && actualAdmin && dupCount > 0 && autoCleanedBusRouteOwners.add(ownerId)) {
                    val settings = (settingsState.value as? UiState.Success)?.data
                    val authUids = settings?.authorizedUids?.ifEmpty { listOf(ownerId) } ?: listOf(ownerId)
                    repository.deduplicateBusRoutesInFirestore(ownerId, authUids)
                        .onFailure { err ->
                            autoCleanedBusRouteOwners.remove(ownerId)
                            Log.w(TAG, "Background bus_routes deduplication skipped", err)
                        }
                }
            }
        }
    }

    fun updateStudentSearchQuery(query: String) {
        _studentSearchQuery.value = query
    }

    fun selectStudentClassFilter(className: String) {
        _selectedStudentClassFilter.value = className
        // Reset section filter when switching class if current section might not apply
        if (className == "ALL") {
            _selectedStudentSectionFilter.value = "ALL"
        }
    }

    fun selectStudentSectionFilter(section: String) {
        _selectedStudentSectionFilter.value = section
    }

    fun clearStudentFilters() {
        _studentSearchQuery.value = ""
        _selectedStudentClassFilter.value = "ALL"
        _selectedStudentSectionFilter.value = "ALL"
    }

    fun setSelectedDate(dateIso: String) {
        _selectedDateIso.value = dateIso
    }

    fun shiftSelectedDate(deltaDays: Int) {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val cal = Calendar.getInstance()
        runCatching { sdf.parse(_selectedDateIso.value) }.getOrNull()?.let { cal.time = it }
        cal.add(Calendar.DAY_OF_MONTH, deltaDays)
        _selectedDateIso.value = sdf.format(cal.time)
    }

    fun setTodayDate() {
        _selectedDateIso.value = todayIso()
    }

    fun setPreviewRole(role: StaffRole?) {
        _previewRoleOverride.value = role
    }

    fun toggleTeacherPreview(enabled: Boolean) {
        _previewRoleOverride.value = if (enabled) StaffRole.TEACHER else null
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun showMessage(msg: String) {
        _statusMessage.value = msg
    }

    /**
     * Explicitly scans the Firestore `students` collection for missing critical information
     * (Aadhaar number, mobile number, Samagra ID, etc.) and reports the live scan summary.
     */
    fun scanMissingInfoFromFirestore() {
        viewModelScope.launch {
            _isScanningMissingInfo.value = true
            val res = repository.scanStudentsMissingInfo(
                userId = currentUserId,
                schoolOwnerId = _centralSchoolOwnerId.value
            )
            _isScanningMissingInfo.value = false
            res.onSuccess { report ->
                _lastFirestoreScanReport.value = report
                _statusMessage.value = if (report.totalScanned == 0) {
                    "Firestore स्कैन पूर्ण: अभी कोई विद्यार्थी रिकॉर्ड दर्ज नहीं है।"
                } else if (report.studentsWithCriticalMissing == 0) {
                    "Firestore स्कैन पूर्ण (${report.totalScanned} विद्यार्थी): सभी ज़रूरी जानकारी पूर्ण हैं!"
                } else {
                    "Firestore स्कैन पूर्ण: ${report.totalScanned} में से ${report.studentsWithCriticalMissing} विद्यार्थियों में ज़रूरी जानकारी अधूरी है।"
                }
            }.onFailure { err ->
                _statusMessage.value = "Firestore स्कैन विफल: ${err.localizedMessage ?: "कृपया नेटवर्क जांचें"}"
            }
        }
    }

    // --- ACTIONS ---

    fun createStudent(
        student: Student,
        pendingDocuments: List<PendingDocumentUpload> = emptyList(),
        onComplete: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            val perms = effectivePermissions.value
            if (!perms.canAddStudent) {
                _statusMessage.value = "प्रिंसिपल द्वारा नया विद्यार्थी जोड़ने की अनुमति बंद है।"
                onComplete(false)
                return@launch
            }
            val settings = (settingsState.value as? UiState.Success)?.data
                ?: SchoolSettings(ownerId = currentUserId, authorizedUids = listOf(currentUserId))
            _isBusy.value = true
            try {
                val cacheRepo = offlineCacheRepository
                val res = withTimeoutOrNull(12_000L) {
                    repository.createStudent(student, settings.ownerId, settings.authorizedUids)
                }
                if (res == null && cacheRepo != null) {
                    val offlineStudent = student.copy(
                        id = newOfflineStudentId(),
                        ownerId = settings.ownerId,
                        authorizedUids = (settings.authorizedUids + settings.ownerId + currentUserId).distinct()
                    )
                    _optimisticDeletedStudentIds.value = _optimisticDeletedStudentIds.value - offlineStudent.id
                    _optimisticStudentUpserts.value = _optimisticStudentUpserts.value + (offlineStudent.id to offlineStudent)
                    cacheRepo.upsertStudentLocally(offlineStudent, syncPending = true)
                    _statusMessage.value = FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST
                    onOfflineSavedNotify("विद्यार्थी '${student.name}'")
                    onComplete(true)
                    return@launch
                }
                val effectiveRes = res ?: Result.failure(IllegalStateException("नेटवर्क टाइमआउट"))
                effectiveRes.onSuccess { newId ->
                    val createdStudent = student.copy(
                        id = newId,
                        ownerId = settings.ownerId,
                        authorizedUids = (settings.authorizedUids + settings.ownerId + currentUserId).distinct()
                    )
                    _optimisticDeletedStudentIds.value = _optimisticDeletedStudentIds.value - newId
                    _optimisticStudentUpserts.value = _optimisticStudentUpserts.value + (newId to createdStudent)
                    cacheRepo?.upsertStudentLocally(createdStudent, syncPending = false)
                    var docFailures = 0
                    if (perms.canUploadDocuments && isOnlineProvider()) {
                        pendingDocuments.forEach { doc ->
                            if (perms.canAccessDocType(doc.docType)) {
                                val docRes = repository.uploadStudentDocument(
                                    student = createdStudent,
                                    docType = doc.docType,
                                    title = doc.title,
                                    fileName = doc.fileName,
                                    mimeType = doc.mimeType,
                                    fileSizeBytes = doc.fileSizeBytes,
                                    contentBase64 = doc.base64Content
                                )
                                if (docRes.isFailure) docFailures++
                            } else {
                                docFailures++
                            }
                        }
                    }
                    if (!isOnlineProvider() || !FirestoreCacheConfigurator.isOnlineNow()) {
                        _statusMessage.value = FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST
                        onOfflineSavedNotify("विद्यार्थी '${student.name}'")
                    } else {
                        _statusMessage.value = if (docFailures == 0) {
                            if (pendingDocuments.isNotEmpty())
                                "विद्यार्थी '${student.name}' एवं ${pendingDocuments.size} दस्तावेज़ सुरक्षित सेव किए गए।"
                            else
                                "विद्यार्थी '${student.name}' सफलतापूर्वक जोड़ा गया।"
                        } else {
                            "विद्यार्थी सेव हुआ, परंतु $docFailures दस्तावेज़ अपलोड नहीं हो सके।"
                        }
                    }
                    onComplete(true)
                }.onFailure { err ->
                    if (cacheRepo != null && (FirestoreCacheConfigurator.isOfflineThrowable(err) || !isOnlineProvider())) {
                        val offlineStudent = student.copy(
                            id = newOfflineStudentId(),
                            ownerId = settings.ownerId,
                            authorizedUids = (settings.authorizedUids + settings.ownerId + currentUserId).distinct()
                        )
                        _optimisticDeletedStudentIds.value = _optimisticDeletedStudentIds.value - offlineStudent.id
                        _optimisticStudentUpserts.value = _optimisticStudentUpserts.value + (offlineStudent.id to offlineStudent)
                        cacheRepo.upsertStudentLocally(offlineStudent, syncPending = true)
                        _statusMessage.value = FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST
                        onOfflineSavedNotify("विद्यार्थी '${student.name}'")
                        onComplete(true)
                    } else {
                        val safeMsg = FirestoreCacheConfigurator.formatOfflineSafeError(
                            error = err,
                            fallback = "विद्यार्थी सेव नहीं हो सका",
                            isWriteOperation = true
                        )
                        _statusMessage.value = if (safeMsg == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) safeMsg else "त्रुटि: $safeMsg"
                        onComplete(safeMsg == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST)
                    }
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun importStudentsBatch(
        students: List<Student>,
        onComplete: (Boolean, Int) -> Unit = { _, _ -> }
    ) {
        viewModelScope.launch {
            val perms = effectivePermissions.value
            if (!perms.canAddStudent) {
                _statusMessage.value = "प्रिंसिपल द्वारा नए विद्यार्थी इम्पोर्ट करने की अनुमति बंद है।"
                onComplete(false, 0)
                return@launch
            }
            if (students.isEmpty()) {
                _statusMessage.value = "इम्पोर्ट करने के लिए कोई मान्य विद्यार्थी रिकॉर्ड नहीं है।"
                onComplete(false, 0)
                return@launch
            }
            val settings = (settingsState.value as? UiState.Success)?.data
                ?: SchoolSettings(ownerId = currentUserId, authorizedUids = listOf(currentUserId))
            _isBusy.value = true
            try {
                val res = repository.importStudentsBatch(students, settings.ownerId, settings.authorizedUids)
                res.onSuccess { count ->
                    _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(
                        "सफलतापूर्वक $count विद्यार्थी Firestore में इम्पोर्ट किए गए।"
                    )
                    onComplete(true, count)
                }.onFailure { err ->
                    val safeMsg = FirestoreCacheConfigurator.formatOfflineSafeError(
                        error = err,
                        fallback = "बल्क इम्पोर्ट विफल",
                        isWriteOperation = true
                    )
                    _statusMessage.value = if (safeMsg == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) safeMsg else "बल्क इम्पोर्ट विफल: $safeMsg"
                    onComplete(false, 0)
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun updateStudent(
        existing: Student,
        updated: Student,
        pendingDocuments: List<PendingDocumentUpload> = emptyList(),
        onComplete: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            if (!effectivePermissions.value.canEditAnyStudentField) {
                _statusMessage.value = "प्रिंसिपल / एडमिन द्वारा आपकी भूमिका के लिए विद्यार्थी रिकॉर्ड एडिट करने की अनुमति बंद है।"
                onComplete(false)
                return@launch
            }
            val roleOverride = _previewRoleOverride.value
            _isBusy.value = true
            try {
                val cacheRepo = offlineCacheRepository
                val mergedUpdated = updated.copy(id = existing.id, ownerId = existing.ownerId)
                val isTempOfflineId = existing.id.startsWith("offline_stu_")
                _optimisticDeletedStudentIds.value = _optimisticDeletedStudentIds.value - existing.id
                _optimisticStudentUpserts.value = _optimisticStudentUpserts.value + (existing.id to mergedUpdated)
                cacheRepo?.upsertStudentLocally(mergedUpdated, syncPending = isTempOfflineId)

                if (isTempOfflineId) {
                    _statusMessage.value = FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST
                    onOfflineSavedNotify("विद्यार्थी '${mergedUpdated.name}' अपडेट")
                    onComplete(true)
                    return@launch
                }

                val res = withTimeoutOrNull(12_000L) {
                    repository.updateStudent(existing, updated, roleOverride)
                }
                if (res == null) {
                    cacheRepo?.upsertStudentLocally(mergedUpdated, syncPending = true)
                    _statusMessage.value = FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST
                    onOfflineSavedNotify("विद्यार्थी '${mergedUpdated.name}' अपडेट")
                    onComplete(true)
                    return@launch
                }
                res.onSuccess {
                    var docFailures = 0
                    val currentPerms = effectivePermissions.value
                    if (currentPerms.canUploadDocuments && isOnlineProvider()) {
                        pendingDocuments.forEach { doc ->
                            if (currentPerms.canAccessDocType(doc.docType)) {
                                val docRes = repository.uploadStudentDocument(
                                    student = existing,
                                    docType = doc.docType,
                                    title = doc.title,
                                    fileName = doc.fileName,
                                    mimeType = doc.mimeType,
                                    fileSizeBytes = doc.fileSizeBytes,
                                    contentBase64 = doc.base64Content
                                )
                                if (docRes.isFailure) docFailures++
                            } else {
                                docFailures++
                            }
                        }
                    }
                    if (!isOnlineProvider() || !FirestoreCacheConfigurator.isOnlineNow()) {
                        _statusMessage.value = FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST
                        onOfflineSavedNotify("विद्यार्थी '${mergedUpdated.name}' अपडेट")
                    } else {
                        _statusMessage.value = if (docFailures == 0) {
                            if (pendingDocuments.isNotEmpty())
                                "विद्यार्थी जानकारी एवं ${pendingDocuments.size} नए दस्तावेज़ अपडेट किए गए।"
                            else
                                "विद्यार्थी जानकारी अपडेट की गई।"
                        } else {
                            "प्रोफ़ाइल अपडेट हुई, परंतु $docFailures दस्तावेज़ अपलोड विफल रहे।"
                        }
                    }
                    onComplete(true)
                }.onFailure { err ->
                    if (FirestoreCacheConfigurator.isOfflineThrowable(err) || !isOnlineProvider()) {
                        cacheRepo?.upsertStudentLocally(mergedUpdated, syncPending = true)
                        _statusMessage.value = FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST
                        onOfflineSavedNotify("विद्यार्थी '${mergedUpdated.name}' अपडेट")
                        onComplete(true)
                    } else {
                        _optimisticStudentUpserts.value = _optimisticStudentUpserts.value - existing.id
                        _statusMessage.value = "अपडेट विफल: ${FirestoreCacheConfigurator.formatOfflineSafeError(err, "विद्यार्थी एडिट करने की अनुमति नहीं है", isWriteOperation = true)}"
                        onComplete(false)
                    }
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    /**
     * Safely reconciles existing students against the original uploaded student file:
     * 1. Creates a recoverable local backup snapshot before modifying any records.
     * 2. Matches students by unique ID / Scholar No / Samagra / PEN / Aadhaar (and unambiguous
     *    Name+Father+DOB/Class), flagging ambiguous rows for manual admin review.
     * 3. Updates existing records IN-PLACE preserving Firestore student IDs (so Attendance,
     *    Dakshata & Exam links remain intact) and never overwrites non-blank fields with blanks.
     * 4. Auto-creates missing class-specific sections (such as Class 6-E, Class 7-E) in `school_settings`.
     * 5. Records an immutable audit trail entry and exposes a full Class 1–8 Verification Report.
     */
    fun reconcileStudentsFromImport(
        context: android.content.Context,
        importedStudents: List<Student>,
        sourceFileName: String,
        attendanceRecords: List<AttendanceRecord> = emptyList(),
        dakshataMarksSheets: List<com.example.data.model.DakshataMarksSheet> = emptyList(),
        dakshataCompetencyRecords: List<com.example.data.model.DakshataCompetencyRecord> = emptyList(),
        dakshataRemedialPlans: List<com.example.data.model.DakshataRemedialPlan> = emptyList(),
        onComplete: (com.example.util.StudentVerificationReport?) -> Unit = {}
    ) {
        viewModelScope.launch {
            val perms = effectivePermissions.value
            if (!perms.actingAsPrincipal && !perms.canEditAnyStudentField) {
                _statusMessage.value = "विद्यार्थी डेटा सुधार व मिलान केवल प्राचार्य / एडमिन द्वारा किया जा सकता है।"
                onComplete(null)
                return@launch
            }
            val settings = (settingsState.value as? UiState.Success)?.data
                ?: SchoolSettings(ownerId = currentUserId, authorizedUids = listOf(currentUserId))
            val existingStudents = (studentsState.value as? UiState.Success)?.data.orEmpty()

            _isBusy.value = true

            // Step 1: Create recoverable backup snapshot before bulk reconciliation
            val snapshotMeta = com.example.util.StudentBackupSnapshotStore.createSnapshot(
                context = context,
                students = existingStudents,
                sourceLabel = "Pre-reconcile ($sourceFileName)"
            ).getOrNull()

            // Step 2: Compute deterministic reconciliation plan & verification report
            val plan = com.example.util.StudentReconciliationEngine.reconcile(
                existingStudents = existingStudents,
                importedStudents = importedStudents,
                existingClassSectionsMap = settings.classSectionsMap,
                sourceFileName = sourceFileName,
                authoritativeMaster = true
            )

            // Step 3: Apply in-place updates & genuinely new additions to Firestore
            val batchRes = repository.reconcileStudentsBatch(
                updates = plan.updatesToApply,
                additions = plan.newStudentsToAdd,
                ownerId = settings.ownerId,
                authorizedUids = settings.authorizedUids,
                effectiveRoleOverride = _previewRoleOverride.value
            )

            if (batchRes.isFailure) {
                _isBusy.value = false
                _statusMessage.value = "सुधार लागू करने में त्रुटि: ${batchRes.exceptionOrNull()?.localizedMessage ?: "अज्ञात त्रुटि"}"
                onComplete(null)
                return@launch
            }

            // Step 4: Auto-create missing class-specific sections & classes in school_settings
            repository.saveClassSectionsMap(
                ownerId = settings.ownerId,
                classSectionsMap = plan.discoveredClassSections,
                customSections = settings.effectiveSections,
                customClasses = settings.customClasses
            )

            // Step 5: Enrich verification report with preserved Attendance & Exam Marks link counts
            val (updatedApplied, addedApplied) = batchRes.getOrDefault(0 to 0)
            val enrichedReport = com.example.util.StudentSectionEAnalyzer.enrichReportWithDataIntegrityCounts(
                report = plan.report,
                updatedStudentIds = plan.updatesToApply.map { it.first.id },
                attendanceRecords = attendanceRecords,
                dakshataMarksSheets = dakshataMarksSheets,
                dakshataCompetencyRecords = dakshataCompetencyRecords,
                dakshataRemedialPlans = dakshataRemedialPlans
            )

            // Step 6: Write immutable audit log entry
            val secESummary = enrichedReport.sectionEVerification
            val auditDetails = buildString {
                append("Source: $sourceFileName | Updated: $updatedApplied (Class/Section fixed: ${enrichedReport.classOrSectionCorrectedCount}) | ")
                append("Added: $addedApplied | Duplicates skipped: ${enrichedReport.duplicateRecordsDetectedCount} | ")
                append("Manual review: ${enrichedReport.manualReviewRequiredCount} | ")
                append("Section E total: ${secESummary.totalAssignedToSectionE} (corrected into E: ${secESummary.totalCorrectedToSectionE}) | ")
                append("Preserved IDs: ${enrichedReport.preservedStudentIdsCount}, Attendance links: ${enrichedReport.preservedAttendanceLinksCount}, Exam marks links: ${enrichedReport.preservedExamMarksLinksCount}")
                if (snapshotMeta != null) append(" | Backup: ${snapshotMeta.fileName}")
            }
            repository.writeAuditEntry(
                ownerId = settings.ownerId,
                action = AuditLogAction.STUDENT_RECONCILIATION,
                actorRole = effectiveRole.value,
                targetUid = settings.ownerId,
                targetName = sourceFileName.take(120),
                details = auditDetails
            )

            val finalReport = enrichedReport.copy(
                backupSnapshotFileName = snapshotMeta?.fileName.orEmpty(),
                studentsCorrectedCount = updatedApplied,
                studentsNewlyAddedCount = addedApplied
            )
            _lastStudentVerificationReport.value = finalReport
            _isBusy.value = false
            _statusMessage.value =
                "विद्यार्थी मिलान पूर्ण: $updatedApplied सुधारे गए (${finalReport.classOrSectionCorrectedCount} कक्षा/सेक्शन सही), $addedApplied नए जुड़े, ${finalReport.duplicateRecordsDetectedCount} डुप्लिकेट रोके गए।"
            onComplete(finalReport)
        }
    }

    /**
     * Syncs all 2,399 verified students from the bundled official master CSV
     * (`sandipani_master_students_2026.csv`), updating every field (gender, class LKG–12,
     * section A–F, DOB, category, blood group, parents, address, Samagra, UDISE) and adding
     * any missing students without creating duplicates or erasing unmasked contact/ID numbers.
     */
    fun syncBundledMasterStudents(
        context: android.content.Context,
        attendanceRecords: List<AttendanceRecord> = emptyList(),
        dakshataMarksSheets: List<com.example.data.model.DakshataMarksSheet> = emptyList(),
        dakshataCompetencyRecords: List<com.example.data.model.DakshataCompetencyRecord> = emptyList(),
        dakshataRemedialPlans: List<com.example.data.model.DakshataRemedialPlan> = emptyList(),
        silentIfNoChanges: Boolean = false,
        onComplete: (com.example.util.StudentVerificationReport?) -> Unit = {}
    ) {
        viewModelScope.launch {
            val perms = effectivePermissions.value
            if (!perms.actingAsPrincipal && !perms.canEditAnyStudentField) {
                if (!silentIfNoChanges) {
                    _statusMessage.value = "मास्टर छात्र सिंक केवल प्राचार्य / एडमिन द्वारा किया जा सकता है।"
                }
                onComplete(null)
                return@launch
            }
            val settings = (settingsState.value as? UiState.Success)?.data
                ?: SchoolSettings(ownerId = currentUserId, authorizedUids = listOf(currentUserId))
            val existingStudents = (studentsState.value as? UiState.Success)?.data.orEmpty()

            if (!silentIfNoChanges) _isBusy.value = true
            val res = com.example.util.BundledStudentMasterProvisioner.syncBundledMasterStudents(
                context = context,
                repository = repository,
                currentUserId = currentUserId,
                settings = settings,
                actorRole = effectiveRole.value,
                effectiveRoleOverride = _previewRoleOverride.value,
                existingStudentsFallback = existingStudents,
                attendanceRecords = attendanceRecords,
                dakshataMarksSheets = dakshataMarksSheets,
                dakshataCompetencyRecords = dakshataCompetencyRecords,
                dakshataRemedialPlans = dakshataRemedialPlans
            )
            if (!silentIfNoChanges) _isBusy.value = false

            res.onSuccess { report ->
                _lastStudentVerificationReport.value = report
                val hasChanges = report.studentsCorrectedCount > 0 || report.studentsNewlyAddedCount > 0
                if (hasChanges || !silentIfNoChanges) {
                    _statusMessage.value =
                        "मास्टर छात्र सूची सिंक पूर्ण (${report.totalDatabaseStudentsAfter} कुल विद्यार्थी): ${report.studentsCorrectedCount} अपडेट, ${report.studentsNewlyAddedCount} नए जुड़े।"
                }
                onComplete(report)
            }.onFailure { err ->
                if (!silentIfNoChanges) {
                    _statusMessage.value = "मास्टर छात्र सिंक त्रुटि: ${err.localizedMessage ?: "अज्ञात त्रुटि"}"
                }
                onComplete(null)
            }
        }
    }

    /**
     * Safely updates already-existing student records in Cloud Firestore with verified ID card
     * details (unmasked 10-digit mobile numbers, DOB, village/address) and cropped passport photos
     * (`student_id_card_updates.json` + `student_id_photos/`), preserving all existing IDs,
     * promoted class/section assignments, and historical records.
     */
    fun syncBundledStudentIdCardsAndPhotos(
        context: android.content.Context,
        silentIfNoChanges: Boolean = false,
        onComplete: (com.example.util.StudentIdCardSyncResult?) -> Unit = {}
    ) {
        viewModelScope.launch {
            val perms = effectivePermissions.value
            if (!perms.actingAsPrincipal && !perms.canEditAnyStudentField) {
                if (!silentIfNoChanges) {
                    _statusMessage.value = "ID कार्ड डेटा व फोटो सिंक केवल प्राचार्य / एडमिन द्वारा किया जा सकता है।"
                }
                onComplete(null)
                return@launch
            }
            val settings = (settingsState.value as? UiState.Success)?.data
                ?: SchoolSettings(ownerId = currentUserId, authorizedUids = listOf(currentUserId))
            val existingStudents = (studentsState.value as? UiState.Success)?.data.orEmpty()

            if (!silentIfNoChanges) _isBusy.value = true
            val res = com.example.util.BundledStudentIdCardUpdater.syncIdCardDataAndPhotosToExistingStudents(
                context = context,
                repository = repository,
                currentUserId = currentUserId,
                settings = settings,
                actorRole = effectiveRole.value,
                effectiveRoleOverride = _previewRoleOverride.value,
                existingStudentsFallback = existingStudents
            )
            if (!silentIfNoChanges) _isBusy.value = false

            res.onSuccess { report ->
                _lastIdCardSyncResult.value = report
                val hasChanges = report.updatedStudentsCount > 0
                if (hasChanges || !silentIfNoChanges) {
                    _statusMessage.value =
                        "ID कार्ड डेटा व फोटो सिंक पूर्ण: ${report.matchedExistingStudents}/${report.totalCards} मौजूदा छात्रों का मिलान, ${report.updatedStudentsCount} अपडेट (${report.photosAttachedCount} फोटो, ${report.mobilesUpdatedCount} मोबाइल)।"
                }
                onComplete(report)
            }.onFailure { err ->
                if (!silentIfNoChanges) {
                    _statusMessage.value = "ID कार्ड फोटो सिंक त्रुटि: ${err.localizedMessage ?: "अज्ञात त्रुटि"}"
                }
                onComplete(null)
            }
        }
    }

    /**
     * Safely applies direct live-database Section E corrections across Classes 1–8:
     * 1. Creates a recoverable local backup snapshot before modifying any student.
     * 2. Updates only the `section` field IN-PLACE preserving Firestore `student.id` and every
     *    linked Attendance, Exam Marks, Competency, and Remedial record.
     * 3. Auto-creates missing class-specific sections (e.g., Class 6-E, Class 7-E) in `school_settings`.
     * 4. Logs an immutable audit entry and emits a complete Class 1–8 Verification Report.
     */
    fun applyDirectSectionCorrections(
        context: android.content.Context,
        targetSectionByStudentId: Map<String, String>,
        attendanceRecords: List<AttendanceRecord> = emptyList(),
        dakshataMarksSheets: List<com.example.data.model.DakshataMarksSheet> = emptyList(),
        dakshataCompetencyRecords: List<com.example.data.model.DakshataCompetencyRecord> = emptyList(),
        dakshataRemedialPlans: List<com.example.data.model.DakshataRemedialPlan> = emptyList(),
        sourceLabel: String = "Live DB Section E Audit (Classes 1–8)",
        onComplete: (com.example.util.StudentVerificationReport?) -> Unit = {}
    ) {
        viewModelScope.launch {
            val perms = effectivePermissions.value
            if (!perms.actingAsPrincipal && !perms.canEditAnyStudentField) {
                _statusMessage.value = "सेक्शन सुधार केवल प्राचार्य / एडमिन द्वारा किया जा सकता है।"
                onComplete(null)
                return@launch
            }
            if (targetSectionByStudentId.isEmpty()) {
                _statusMessage.value = "सुधार के लिए कम से कम एक विद्यार्थी चुनें।"
                onComplete(null)
                return@launch
            }
            val settings = (settingsState.value as? UiState.Success)?.data
                ?: SchoolSettings(ownerId = currentUserId, authorizedUids = listOf(currentUserId))
            val existingStudents = (studentsState.value as? UiState.Success)?.data.orEmpty()

            _isBusy.value = true

            val snapshotMeta = com.example.util.StudentBackupSnapshotStore.createSnapshot(
                context = context,
                students = existingStudents,
                sourceLabel = "Pre-Section-E-Audit ($sourceLabel)"
            ).getOrNull()

            val plan = com.example.util.StudentSectionEAnalyzer.buildDirectCorrectionPlan(
                allStudents = existingStudents,
                targetSectionByStudentId = targetSectionByStudentId,
                existingClassSectionsMap = settings.classSectionsMap,
                attendanceRecords = attendanceRecords,
                dakshataMarksSheets = dakshataMarksSheets,
                dakshataCompetencyRecords = dakshataCompetencyRecords,
                dakshataRemedialPlans = dakshataRemedialPlans,
                sourceLabel = sourceLabel
            )

            if (plan.updatesToApply.isEmpty()) {
                _isBusy.value = false
                _statusMessage.value = "चयनित विद्यार्थी पहले से ही सही सेक्शन में हैं — कोई परिवर्तन आवश्यक नहीं।"
                onComplete(plan.report)
                return@launch
            }

            val batchRes = repository.reconcileStudentsBatch(
                updates = plan.updatesToApply,
                additions = emptyList(),
                ownerId = settings.ownerId,
                authorizedUids = settings.authorizedUids,
                effectiveRoleOverride = _previewRoleOverride.value
            )

            if (batchRes.isFailure) {
                _isBusy.value = false
                _statusMessage.value = "Section E सुधार विफल: ${batchRes.exceptionOrNull()?.localizedMessage ?: "अज्ञात त्रुटि"}"
                onComplete(null)
                return@launch
            }

            repository.saveClassSectionsMap(
                ownerId = settings.ownerId,
                classSectionsMap = plan.discoveredClassSections,
                customSections = settings.effectiveSections
            )

            val (updatedApplied, _) = batchRes.getOrDefault(0 to 0)
            val secE = plan.report.sectionEVerification
            val auditDetails = buildString {
                append("Live Section E Fix | Corrected: $updatedApplied students in-place | ")
                append("Section E Total (1-8): ${secE.totalAssignedToSectionE} (+${secE.totalCorrectedToSectionE} moved to E) | ")
                append("Preserved IDs: ${plan.report.preservedStudentIdsCount}, Attendance links: ${plan.report.preservedAttendanceLinksCount}, Exam marks links: ${plan.report.preservedExamMarksLinksCount}")
                if (snapshotMeta != null) append(" | Backup: ${snapshotMeta.fileName}")
            }
            repository.writeAuditEntry(
                ownerId = settings.ownerId,
                action = AuditLogAction.STUDENT_RECONCILIATION,
                actorRole = effectiveRole.value,
                targetUid = settings.ownerId,
                targetName = sourceLabel.take(120),
                details = auditDetails
            )

            val finalReport = plan.report.copy(
                backupSnapshotFileName = snapshotMeta?.fileName.orEmpty(),
                studentsCorrectedCount = updatedApplied,
                classOrSectionCorrectedCount = updatedApplied,
                preservedStudentIdsCount = updatedApplied
            )
            _lastStudentVerificationReport.value = finalReport
            _isBusy.value = false
            _statusMessage.value =
                "Section E सुधार पूर्ण: $updatedApplied विद्यार्थी सुरक्षित रूप से अपडेट हुए (0 ID बदली, ${finalReport.preservedAttendanceLinksCount} उपस्थिति व ${finalReport.preservedExamMarksLinksCount} परीक्षा अंक सुरक्षित)।"
            onComplete(finalReport)
        }
    }

    /**
     * Moves bulk-selected students from their current class/section to [targetClassName] & [targetSection]:
     * 1. Creates a recoverable local backup snapshot before modifying any records.
     * 2. Updates `className` and `section` IN-PLACE preserving exact `student.id`, attendance,
     *    exam marks, competency, and remedial records.
     * 3. Auto-registers `(targetClassName, targetSection)` in `school_settings.classSectionsMap`.
     * 4. Logs an immutable audit entry and emits a verification report.
     */
    /**
     * Atomically updates ONLY `isMinority` and `minorityCommunity` (plus audit metadata)
     * for a reviewed batch of existing students without touching Social Category, attendance,
     * marks, or any other field.
     */
    fun bulkUpdateMinorityStatus(
        updates: List<Triple<String, Boolean, String>>,
        onProgress: (processed: Int, total: Int) -> Unit = { _, _ -> },
        onComplete: (success: Boolean, updatedCount: Int) -> Unit = { _, _ -> }
    ) {
        viewModelScope.launch {
            val perms = effectivePermissions.value
            if (!perms.actingAsPrincipal && !perms.canEditAnyStudentField) {
                _statusMessage.value = "अल्पसंख्यक वर्ग बल्क अपडेट केवल प्राचार्य / एडमिन द्वारा किया जा सकता है।"
                onComplete(false, 0)
                return@launch
            }
            if (updates.isEmpty()) {
                _statusMessage.value = "कृपया अपडेट करने हेतु कम से कम एक विद्यार्थी चुनें।"
                onComplete(false, 0)
                return@launch
            }
            val settings = (settingsState.value as? UiState.Success)?.data
                ?: SchoolSettings(ownerId = currentUserId, authorizedUids = listOf(currentUserId))
            _isBusy.value = true
            val authUser = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser
            val actorName = authUser?.displayName?.takeIf { it.isNotBlank() } ?: "Principal/Admin"
            val actorEmail = authUser?.email.orEmpty()
            val primaryCommunity = updates.firstOrNull()?.third?.ifBlank { "MUSLIM" } ?: "MUSLIM"
            val result = repository.bulkUpdateMinorityStatus(
                ownerId = settings.ownerId,
                actorRole = effectiveRole.value,
                actorName = actorName,
                actorEmail = actorEmail,
                updates = updates,
                summaryDetails = "Bulk Minority Update -> ${updates.size} students tagged ($primaryCommunity)",
                effectiveRoleOverride = _previewRoleOverride.value,
                onProgress = onProgress
            )
            _isBusy.value = false
            result.onSuccess { count ->
                _statusMessage.value = "✅ $count विद्यार्थियों का अल्पसंख्यक वर्ग सफलतापूर्वक अपडेट किया गया!"
                onComplete(true, count)
            }.onFailure { err ->
                _statusMessage.value = "अल्पसंख्यक अपडेट विफल: ${err.localizedMessage ?: "अज्ञात त्रुटि"}"
                onComplete(false, 0)
            }
        }
    }

    fun bulkMoveStudentsToClassSection(
        context: android.content.Context,
        studentIds: Set<String>,
        targetClassName: String,
        targetSection: String,
        attendanceRecords: List<AttendanceRecord> = emptyList(),
        dakshataMarksSheets: List<com.example.data.model.DakshataMarksSheet> = emptyList(),
        dakshataCompetencyRecords: List<com.example.data.model.DakshataCompetencyRecord> = emptyList(),
        dakshataRemedialPlans: List<com.example.data.model.DakshataRemedialPlan> = emptyList(),
        onComplete: (com.example.util.StudentVerificationReport?) -> Unit = {}
    ) {
        viewModelScope.launch {
            val perms = effectivePermissions.value
            if (!perms.actingAsPrincipal && !perms.canEditAnyStudentField) {
                _statusMessage.value = "बल्क विद्यार्थी ट्रांसफर केवल प्राचार्य / एडमिन द्वारा किया जा सकता है।"
                onComplete(null)
                return@launch
            }
            val cleanClass = targetClassName.trim()
            val cleanSection = targetSection.trim().ifBlank { "A" }.uppercase()
            if (studentIds.isEmpty() || cleanClass.isBlank()) {
                _statusMessage.value = "कृपया स्थानांतरण हेतु कम से कम एक विद्यार्थी तथा लक्ष्य कक्षा/सेक्शन चुनें।"
                onComplete(null)
                return@launch
            }
            val settings = (settingsState.value as? UiState.Success)?.data
                ?: SchoolSettings(ownerId = currentUserId, authorizedUids = listOf(currentUserId))
            val existingStudents = (studentsState.value as? UiState.Success)?.data.orEmpty()

            _isBusy.value = true

            val snapshotMeta = com.example.util.StudentBackupSnapshotStore.createSnapshot(
                context = context,
                students = existingStudents,
                sourceLabel = "Pre-BulkMove-to-$cleanClass-$cleanSection"
            ).getOrNull()

            val plan = com.example.util.StudentSectionEAnalyzer.buildBulkClassSectionMovePlan(
                allStudents = existingStudents,
                selectedStudentIds = studentIds,
                targetClassName = cleanClass,
                targetSection = cleanSection,
                existingClassSectionsMap = settings.classSectionsMap,
                attendanceRecords = attendanceRecords,
                dakshataMarksSheets = dakshataMarksSheets,
                dakshataCompetencyRecords = dakshataCompetencyRecords,
                dakshataRemedialPlans = dakshataRemedialPlans
            )

            if (plan.updatesToApply.isEmpty()) {
                _isBusy.value = false
                _statusMessage.value = "चयनित विद्यार्थी पहले से ही कक्षा $cleanClass-$cleanSection में हैं।"
                onComplete(plan.report)
                return@launch
            }

            val batchRes = repository.reconcileStudentsBatch(
                updates = plan.updatesToApply,
                additions = emptyList(),
                ownerId = settings.ownerId,
                authorizedUids = settings.authorizedUids,
                effectiveRoleOverride = _previewRoleOverride.value
            )

            if (batchRes.isFailure) {
                _isBusy.value = false
                _statusMessage.value = "बल्क मूव विफल: ${batchRes.exceptionOrNull()?.localizedMessage ?: "अज्ञात त्रुटि"}"
                onComplete(null)
                return@launch
            }

            repository.saveClassSectionsMap(
                ownerId = settings.ownerId,
                classSectionsMap = plan.discoveredClassSections,
                customSections = settings.effectiveSections
            )

            val (movedCount, _) = batchRes.getOrDefault(0 to 0)
            val auditDetails = buildString {
                append("Bulk Student Move -> Class $cleanClass-$cleanSection | Moved: $movedCount students in-place | ")
                append("Preserved IDs: $movedCount, Attendance links: ${plan.report.preservedAttendanceLinksCount}, Exam marks links: ${plan.report.preservedExamMarksLinksCount}")
                if (snapshotMeta != null) append(" | Backup: ${snapshotMeta.fileName}")
            }
            repository.writeAuditEntry(
                ownerId = settings.ownerId,
                action = AuditLogAction.STUDENT_RECONCILIATION,
                actorRole = effectiveRole.value,
                targetUid = settings.ownerId,
                targetName = "Bulk Move -> Class $cleanClass-$cleanSection",
                details = auditDetails
            )

            val finalReport = plan.report.copy(
                backupSnapshotFileName = snapshotMeta?.fileName.orEmpty(),
                studentsCorrectedCount = movedCount,
                classOrSectionCorrectedCount = movedCount,
                preservedStudentIdsCount = movedCount
            )
            _lastStudentVerificationReport.value = finalReport
            _isBusy.value = false
            _statusMessage.value =
                "बल्क मूव पूर्ण: $movedCount विद्यार्थी कक्षा $cleanClass-$cleanSection में सुरक्षित ट्रांसफर हुए (सभी ID, उपस्थिति व परीक्षा अंक सुरक्षित)।"
            onComplete(finalReport)
        }
    }

    /**
     * Restores matched existing students from a previously captured backup snapshot file
     * without deleting any records.
     */
    fun restoreStudentsFromBackup(
        context: android.content.Context,
        snapshotFileName: String,
        onComplete: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            if (!effectivePermissions.value.actingAsPrincipal) {
                _statusMessage.value = "बैकअप रीस्टोर केवल प्राचार्य / एडमिन कर सकते हैं।"
                onComplete(false)
                return@launch
            }
            val settings = (settingsState.value as? UiState.Success)?.data
                ?: SchoolSettings(ownerId = currentUserId, authorizedUids = listOf(currentUserId))
            val currentStudents = (studentsState.value as? UiState.Success)?.data.orEmpty()
            val backupRes = com.example.util.StudentBackupSnapshotStore.readSnapshotStudents(context, snapshotFileName)
            if (backupRes.isFailure) {
                _statusMessage.value = backupRes.exceptionOrNull()?.localizedMessage ?: "बैकअप पढ़ने में त्रुटि।"
                onComplete(false)
                return@launch
            }
            val backupStudents = backupRes.getOrDefault(emptyList())
            val currentById = currentStudents.associateBy { it.id }
            val restoreUpdates = backupStudents.mapNotNull { snapStu ->
                val cur = currentById[snapStu.id] ?: return@mapNotNull null
                cur to cur.copy(
                    className = snapStu.className,
                    section = snapStu.section,
                    name = snapStu.name,
                    rollNo = snapStu.rollNo,
                    scholarNo = snapStu.scholarNo,
                    fatherName = snapStu.fatherName,
                    motherName = snapStu.motherName,
                    mobileNumber = snapStu.mobileNumber
                )
            }
            _isBusy.value = true
            val res = repository.reconcileStudentsBatch(
                updates = restoreUpdates,
                additions = emptyList(),
                ownerId = settings.ownerId,
                authorizedUids = settings.authorizedUids,
                effectiveRoleOverride = _previewRoleOverride.value
            )
            _isBusy.value = false
            res.onSuccess { (restoredCount, _) ->
                repository.writeAuditEntry(
                    ownerId = settings.ownerId,
                    action = AuditLogAction.STUDENT_RECONCILIATION,
                    actorRole = effectiveRole.value,
                    targetUid = settings.ownerId,
                    targetName = snapshotFileName,
                    details = "Restored $restoredCount student records from backup snapshot $snapshotFileName"
                )
                _statusMessage.value = "बैकअप '$snapshotFileName' से $restoredCount विद्यार्थी रिकॉर्ड पुनः स्थापित किए गए।"
                onComplete(true)
            }.onFailure { err ->
                _statusMessage.value = "रीस्टोर विफल: ${err.localizedMessage ?: "त्रुटि"}"
                onComplete(false)
            }
        }
    }

    /**
     * Adds a missing section (e.g., Section E) specifically to [className] in `school_settings.classSectionsMap`,
     * keeping each class's sections independent (Class 6-E vs Class 7-E).
     */
    fun addSectionToClass(
        className: String,
        newSectionRaw: String,
        onComplete: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            if (!effectivePermissions.value.actingAsPrincipal) {
                _statusMessage.value = "सेक्शन जोड़ने का अधिकार केवल प्राचार्य / एडमिन को है।"
                onComplete(false)
                return@launch
            }
            val cleanClass = className.trim()
            val cleanSection = com.example.util.StudentImportHelper.normalizeSection(newSectionRaw, "")
            if (cleanClass.isBlank() || cleanSection.isBlank()) {
                _statusMessage.value = "मान्य कक्षा और सेक्शन दर्ज करें (उदा. E)।"
                onComplete(false)
                return@launch
            }
            val settings = (settingsState.value as? UiState.Success)?.data
                ?: SchoolSettings(ownerId = currentUserId, authorizedUids = listOf(currentUserId))
            val currentStudents = (studentsState.value as? UiState.Success)?.data.orEmpty()
            val existingForClass = settings.effectiveSectionsForClass(cleanClass, currentStudents)
            val updatedMap = settings.classSectionsMap.toMutableMap()
            updatedMap[cleanClass] = (existingForClass + cleanSection).distinct().sorted()
            _isBusy.value = true
            val res = repository.saveClassSectionsMap(
                ownerId = settings.ownerId,
                classSectionsMap = updatedMap,
                customSections = (settings.effectiveSections + cleanSection).distinct()
            )
            _isBusy.value = false
            res.onSuccess {
                _statusMessage.value = "कक्षा $cleanClass में सेक्शन '$cleanSection' सफलतापूर्वक जोड़ा गया।"
                onComplete(true)
            }.onFailure { err ->
                _statusMessage.value = "सेक्शन जोड़ने में त्रुटि: ${err.localizedMessage ?: "अज्ञात"}"
                onComplete(false)
            }
        }
    }

    fun clearStudentVerificationReport() {
        _lastStudentVerificationReport.value = null
    }

    fun deleteStudent(student: Student, onComplete: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            if (!effectivePermissions.value.canDeleteStudent) {
                _statusMessage.value = "प्रिंसिपल / एडमिन द्वारा आपकी भूमिका के लिए विद्यार्थी रिकॉर्ड हटाने की अनुमति बंद है।"
                onComplete(false)
                return@launch
            }
            val roleOverride = _previewRoleOverride.value
            _isBusy.value = true
            try {
                _optimisticDeletedStudentIds.value = _optimisticDeletedStudentIds.value + student.id
                _optimisticStudentUpserts.value = _optimisticStudentUpserts.value - student.id
                runCatching { offlineCacheRepository?.deleteStudentLocally(student.id) }

                if (student.id.startsWith("offline_stu_")) {
                    _statusMessage.value = FirestoreCacheConfigurator.writeFeedback("'${student.name}' का रिकॉर्ड हटाया गया।")
                    onComplete(true)
                    return@launch
                }

                val res = repository.deleteStudent(student.id, roleOverride)
                res.onSuccess {
                    _statusMessage.value = FirestoreCacheConfigurator.writeFeedback("'${student.name}' का रिकॉर्ड हटाया गया।")
                    onComplete(true)
                }.onFailure { err ->
                    val safeMsg = FirestoreCacheConfigurator.formatOfflineSafeError(
                        error = err,
                        fallback = "रिकॉर्ड हटाने की अनुमति नहीं है",
                        isWriteOperation = true
                    )
                    if (safeMsg == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) {
                        _statusMessage.value = safeMsg
                        onComplete(true)
                    } else {
                        _optimisticDeletedStudentIds.value = _optimisticDeletedStudentIds.value - student.id
                        _statusMessage.value = "हटाने में त्रुटि: ${safeMsg ?: "रिकॉर्ड हटाने की अनुमति नहीं है"}"
                        onComplete(false)
                    }
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun uploadDocument(
        student: Student,
        docType: String,
        title: String,
        fileName: String,
        mimeType: String,
        fileSizeBytes: Long,
        base64Content: String,
        onComplete: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            val perms = effectivePermissions.value
            if (!perms.canUploadDocuments) {
                _statusMessage.value = "Firestore सुरक्षा नीति: आपकी भूमिका (${perms.activeRole.englishLabel}) के लिए दस्तावेज़ अपलोड की अनुमति बंद है।"
                onComplete(false)
                return@launch
            }
            if (!perms.canAccessDocType(docType)) {
                _statusMessage.value = "Firestore सुरक्षा नीति: इस दस्तावेज़ श्रेणी के लिए आपकी भूमिका प्रतिबंधित है।"
                onComplete(false)
                return@launch
            }
            _isBusy.value = true
            try {
                val res = repository.uploadStudentDocument(
                    student = student,
                    docType = docType,
                    title = title,
                    fileName = fileName,
                    mimeType = mimeType,
                    fileSizeBytes = fileSizeBytes,
                    contentBase64 = base64Content
                )
                res.onSuccess {
                    _statusMessage.value = FirestoreCacheConfigurator.writeFeedback("दस्तावेज़ '$title' सुरक्षित रूप से स्टोर किया गया।")
                    onComplete(true)
                }.onFailure { err ->
                    val safeMsg = FirestoreCacheConfigurator.formatOfflineSafeError(err, "त्रुटि", isWriteOperation = true)
                    _statusMessage.value = if (safeMsg == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) safeMsg else "अपलोड विफल: $safeMsg"
                    onComplete(safeMsg == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST)
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun deleteDocument(doc: StudentDocument) {
        viewModelScope.launch {
            val perms = effectivePermissions.value
            if (!perms.canDeleteDocuments || !perms.canAccessDocType(doc.docType)) {
                _statusMessage.value = "Firestore सुरक्षा नीति: आपकी भूमिका (${perms.activeRole.englishLabel}) को यह दस्तावेज़ हटाने की अनुमति नहीं है।"
                return@launch
            }
            _isBusy.value = true
            try {
                val res = repository.deleteStudentDocument(doc)
                res.onSuccess {
                    _statusMessage.value = FirestoreCacheConfigurator.writeFeedback("दस्तावेज़ हटाया गया।")
                }.onFailure { err ->
                    val safeMsg = FirestoreCacheConfigurator.formatOfflineSafeError(err, "दस्तावेज़ नहीं हटाया जा सका", isWriteOperation = true)
                    _statusMessage.value = if (safeMsg == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) safeMsg else "त्रुटि: $safeMsg"
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    /**
     * Fetches the full base64 document payload on demand from `student_document_blobs/{docId}`
     * only when the user actually opens/previews a split-media document.
     */
    suspend fun loadStudentDocumentContent(document: StudentDocument): Result<StudentDocument> {
        if (document.contentBase64.isNotBlank()) return Result.success(document)
        return repository.getStudentDocumentContent(document).map { content ->
            document.copy(contentBase64 = content)
        }
    }

    /**
     * Fetches full-resolution student & parents photos on demand from `student_media/{studentId}`
     * when opening detail zoom or editing a student record.
     */
    suspend fun loadStudentFullMedia(studentId: String): Result<Pair<String, String>> =
        repository.getStudentFullMedia(studentId)

    fun saveAttendance(
        dateIso: String,
        className: String,
        section: String,
        entries: Map<String, AttendanceStatus>,
        holidayDatesIso: Set<String> = emptySet(),
        onComplete: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            val perms = effectivePermissions.value
            if (!perms.canMarkAttendance) {
                _statusMessage.value = "प्रिंसिपल द्वारा उपस्थिति दर्ज करने की अनुमति बंद है।"
                onComplete(false)
                return@launch
            }
            val settings = (settingsState.value as? UiState.Success)?.data
                ?: SchoolSettings(ownerId = currentUserId, authorizedUids = listOf(currentUserId))
            val effectiveHolidays = holidayDatesIso + settings.holidayDatesIso
            com.example.util.SchoolHolidayCalendarHelper.validateAttendanceDateAllowed(dateIso, effectiveHolidays)?.let { blockedMsg ->
                _statusMessage.value = blockedMsg
                onComplete(false)
                return@launch
            }
            val role = currentStaffRole.value
            _isBusy.value = true
            try {
                val stringEntries = entries.mapValues { it.value.name }
                val res = repository.saveAttendance(
                    ownerId = settings.ownerId,
                    authorizedUids = settings.authorizedUids,
                    dateIso = dateIso,
                    className = className,
                    section = section,
                    entries = stringEntries,
                    markedByRole = role,
                    canApproveAttendance = perms.canApproveAttendance
                )
                res.onSuccess {
                    val key = "${dateIso.trim()}|${className.trim().lowercase(Locale.ROOT)}|${section.trim().ifBlank { "A" }.lowercase(Locale.ROOT)}"
                    val counts = com.example.data.repository.FirestoreAttendanceRepository.summarizeCounts(stringEntries)
                    val recordId = com.example.data.repository.FirestoreAttendanceRepository.buildRecordId(settings.ownerId, dateIso, className, section)
                    _optimisticAttendanceOverrides.value = _optimisticAttendanceOverrides.value + (
                        key to AttendanceRecord(
                            id = recordId,
                            ownerId = settings.ownerId,
                            dateIso = dateIso.trim(),
                            className = className.trim(),
                            section = section.trim().ifBlank { "A" },
                            totalStudents = counts.totalStudents,
                            presentCount = counts.presentCount,
                            absentCount = counts.absentCount,
                            leaveCount = counts.leaveCount,
                            entries = stringEntries,
                            markedByUid = currentUserId,
                            markedByRole = role.name,
                            submittedAtMillis = System.currentTimeMillis()
                        )
                    )
                    val isAutoApproved = com.example.util.AttendanceApprovalEngine.shouldAutoApprove(
                        role = role,
                        rawRole = role.name,
                        canApproveAttendance = perms.canApproveAttendance
                    )
                    com.example.data.migration.HostingerSyncManager.recordLocalAttendanceChange(
                        sessionId = recordId,
                        dateIso = dateIso,
                        className = className,
                        section = section,
                        entries = stringEntries,
                        markedByUid = currentUserId,
                        markedByName = "Staff",
                        markedByRole = role.name,
                        lockStatus = if (isAutoApproved) "LOCKED" else "DRAFT",
                        approvalStatus = if (isAutoApproved) "APPROVED" else "PENDING_APPROVAL",
                        recomputeCountsFromRecords = false
                    )
                    _statusMessage.value = FirestoreCacheConfigurator.writeFeedback("कक्षा $className-$section की उपस्थिति ($dateIso) सेव की गई।")
                    onComplete(true)
                }.onFailure { err ->
                    val safeMsg = FirestoreCacheConfigurator.formatOfflineSafeError(err, "त्रुटि", isWriteOperation = true)
                    if (safeMsg == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) {
                        val isAutoApproved = com.example.util.AttendanceApprovalEngine.shouldAutoApprove(
                            role = role,
                            rawRole = role.name,
                            canApproveAttendance = perms.canApproveAttendance
                        )
                        com.example.data.migration.HostingerSyncManager.recordLocalAttendanceChange(
                            sessionId = com.example.data.repository.FirestoreAttendanceRepository.buildRecordId(settings.ownerId, dateIso, className, section),
                            dateIso = dateIso,
                            className = className,
                            section = section,
                            entries = stringEntries,
                            markedByUid = currentUserId,
                            markedByName = "Staff",
                            markedByRole = role.name,
                            lockStatus = if (isAutoApproved) "LOCKED" else "DRAFT",
                            approvalStatus = if (isAutoApproved) "APPROVED" else "PENDING_APPROVAL",
                            recomputeCountsFromRecords = false
                        )
                    }
                    _statusMessage.value = if (safeMsg == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) safeMsg else "उपस्थिति सेव विफल: $safeMsg"
                    onComplete(safeMsg == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST)
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun saveSingleStudentAttendance(
        student: Student,
        dateIso: String,
        status: AttendanceStatus,
        holidayDatesIso: Set<String> = emptySet(),
        onComplete: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            val perms = effectivePermissions.value
            if (!perms.canMarkAttendance) {
                _statusMessage.value = "प्रिंसिपल द्वारा उपस्थिति दर्ज करने की अनुमति बंद है।"
                onComplete(false)
                return@launch
            }
            val settings = (settingsState.value as? UiState.Success)?.data
                ?: SchoolSettings(ownerId = currentUserId, authorizedUids = listOf(currentUserId))
            val effectiveHolidays = holidayDatesIso + settings.holidayDatesIso
            com.example.util.SchoolHolidayCalendarHelper.validateAttendanceDateAllowed(dateIso, effectiveHolidays)?.let { blockedMsg ->
                _statusMessage.value = blockedMsg
                onComplete(false)
                return@launch
            }
            val role = currentStaffRole.value
            _isBusy.value = true
            try {
                val res = repository.saveSingleStudentAttendance(
                    ownerId = settings.ownerId,
                    authorizedUids = settings.authorizedUids,
                    student = student,
                    dateIso = dateIso,
                    status = status,
                    markedByRole = role,
                    canApproveAttendance = perms.canApproveAttendance
                )
                res.onSuccess {
                    _selectedDateIso.value = dateIso
                    val isAutoApproved = com.example.util.AttendanceApprovalEngine.shouldAutoApprove(
                        role = role,
                        rawRole = role.name,
                        canApproveAttendance = perms.canApproveAttendance
                    )
                    com.example.data.migration.HostingerSyncManager.recordLocalAttendanceChange(
                        sessionId = com.example.data.repository.FirestoreAttendanceRepository.buildRecordId(settings.ownerId, dateIso, student.className, student.section),
                        dateIso = dateIso,
                        className = student.className,
                        section = student.section,
                        entries = mapOf(student.id to status.name),
                        markedByUid = currentUserId,
                        markedByName = "Staff",
                        markedByRole = role.name,
                        lockStatus = if (isAutoApproved) "LOCKED" else "DRAFT",
                        approvalStatus = if (isAutoApproved) "APPROVED" else "PENDING_APPROVAL",
                        recomputeCountsFromRecords = true
                    )
                    _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(
                        "${student.name} (${student.className}-${student.section}) की उपस्थिति ($dateIso: ${status.hindiLabel}) Firestore में सेव की गई।"
                    )
                    onComplete(true)
                }.onFailure { err ->
                    val safeMsg = FirestoreCacheConfigurator.formatOfflineSafeError(err, "त्रुटि", isWriteOperation = true)
                    if (safeMsg == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) {
                        val isAutoApproved = com.example.util.AttendanceApprovalEngine.shouldAutoApprove(
                            role = role,
                            rawRole = role.name,
                            canApproveAttendance = perms.canApproveAttendance
                        )
                        com.example.data.migration.HostingerSyncManager.recordLocalAttendanceChange(
                            sessionId = com.example.data.repository.FirestoreAttendanceRepository.buildRecordId(settings.ownerId, dateIso, student.className, student.section),
                            dateIso = dateIso,
                            className = student.className,
                            section = student.section,
                            entries = mapOf(student.id to status.name),
                            markedByUid = currentUserId,
                            markedByName = "Staff",
                            markedByRole = role.name,
                            lockStatus = if (isAutoApproved) "LOCKED" else "DRAFT",
                            approvalStatus = if (isAutoApproved) "APPROVED" else "PENDING_APPROVAL",
                            recomputeCountsFromRecords = true
                        )
                    }
                    _statusMessage.value = if (safeMsg == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) safeMsg else "उपस्थिति सेव विफल: $safeMsg"
                    onComplete(safeMsg == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST)
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun updatePermissions(
        updatedSettings: SchoolSettings,
        onResult: (Boolean, String?) -> Unit = { _, _ -> }
    ) {
        viewModelScope.launch {
            if (!isActualPrincipal.value) {
                val msg = "केवल प्रिंसिपल / एडमिन परमिशन बदल सकते हैं।"
                _statusMessage.value = msg
                onResult(false, msg)
                return@launch
            }
            _isBusy.value = true
            try {
                val res = repository.updateSchoolPermissions(updatedSettings)
                res.onSuccess {
                    _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(
                        "अनुमतियाँ सफलतापूर्वक सेव की गईं (Permissions saved successfully)।"
                    )
                    onResult(true, null)
                }.onFailure { err ->
                    val msg = FirestoreCacheConfigurator.formatOfflineSafeError(
                        err,
                        "सेटिंग्स अपडेट विफल हुई।",
                        isWriteOperation = true
                    ) ?: "सेटिंग्स अपडेट विफल हुई।"
                    _statusMessage.value = msg
                    onResult(msg == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST, msg)
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun addAuthorizedMember(
        memberUid: String,
        assignedRole: StaffRole = StaffRole.TEACHER,
        onComplete: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            val settings = (settingsState.value as? UiState.Success)?.data ?: return@launch
            _isBusy.value = true
            try {
                val res = repository.authorizeTeacherUid(
                    ownerId = settings.ownerId,
                    teacherUidRaw = memberUid,
                    assignedRole = assignedRole,
                    existingRoleMap = settings.roleByUid,
                    actorRole = currentStaffRole.value,
                    actorEmail = auth.currentUser?.email.orEmpty(),
                    actorName = auth.currentUser?.displayName.orEmpty()
                )
                res.onSuccess {
                    _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(
                        "${assignedRole.hindiLabel} एक्सेस सफलतापूर्वक जोड़ा गया।"
                    )
                    onComplete(true)
                }.onFailure { err ->
                    val msg = FirestoreCacheConfigurator.formatOfflineSafeError(
                        err,
                        "एक्सेस नहीं जोड़ा जा सका",
                        isWriteOperation = true
                    ) ?: "एक्सेस नहीं जोड़ा जा सका"
                    _statusMessage.value = msg
                    onComplete(msg == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST)
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun updateMemberRole(memberUid: String, newRole: StaffRole) {
        viewModelScope.launch {
            if (!isActualPrincipal.value) {
                _statusMessage.value = "केवल अधिकृत एडमिन / सुपर एडमिन यूज़र भूमिका बदल सकते हैं।"
                return@launch
            }
            val settings = (settingsState.value as? UiState.Success)?.data ?: return@launch
            _isBusy.value = true
            try {
                val res = repository.updateMemberRole(
                    ownerId = settings.ownerId,
                    memberUidRaw = memberUid,
                    newRole = newRole,
                    existingRoleMap = settings.roleByUid,
                    actorRole = currentStaffRole.value,
                    actorEmail = auth.currentUser?.email.orEmpty(),
                    actorName = auth.currentUser?.displayName.orEmpty()
                )
                res.onSuccess {
                    _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(
                        "यूज़र की भूमिका '${newRole.hindiLabel}' अपडेट की गई (Firestore में लागू)।"
                    )
                }.onFailure { err ->
                    _statusMessage.value = FirestoreCacheConfigurator.formatOfflineSafeError(
                        err,
                        "भूमिका अपडेट विफल",
                        isWriteOperation = true
                    ) ?: "भूमिका अपडेट विफल"
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun saveDynamicPermissionMatrix(
        roleMatrix: Map<String, Map<String, Boolean>>,
        userOverrides: Map<String, Map<String, Boolean>>,
        changeSummary: String,
        notifyUsers: Boolean? = null,
        broadcastToAllUsers: Boolean = false,
        affectedUserUids: List<String> = emptyList(),
        onComplete: (Boolean) -> Unit = {},
        onDetailedResult: ((Boolean, String?) -> Unit)? = null
    ) {
        viewModelScope.launch {
            val settings = (settingsState.value as? UiState.Success)?.data
            if (settings == null) {
                val msg = "विद्यालय सेटिंग्स लोड नहीं हुईं — कृपया पुनः प्रयास करें।"
                _statusMessage.value = msg
                onComplete(false)
                onDetailedResult?.invoke(false, msg)
                return@launch
            }
            val effectiveNotify = notifyUsers ?: settings.superAdminNotificationsEnabled
            _isBusy.value = true
            try {
                val res = repository.saveDynamicPermissionMatrix(
                    ownerId = settings.ownerId,
                    actorRole = currentStaffRole.value,
                    actorEmail = auth.currentUser?.email.orEmpty(),
                    actorName = auth.currentUser?.displayName.orEmpty().ifBlank { com.example.util.OWNER_DISPLAY_NAME },
                    roleMatrix = roleMatrix,
                    userOverrides = userOverrides,
                    changeSummary = changeSummary,
                    notifyUsers = effectiveNotify,
                    broadcastToAllUsers = broadcastToAllUsers,
                    affectedUserUids = affectedUserUids
                )
                res.onSuccess {
                    val onlineMsg = if (effectiveNotify) {
                        "अनुमतियाँ सेव की गईं और प्रभावित यूज़र्स को सूचित किया गया।"
                    } else {
                        "अनुमतियाँ साइलेंट रूप से सेव की गईं (यूज़र नोटिफिकेशन OFF)।"
                    }
                    _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(onlineMsg)
                    onComplete(true)
                    onDetailedResult?.invoke(true, null)
                }.onFailure { err ->
                    val msg = FirestoreCacheConfigurator.formatOfflineSafeError(
                        err,
                        "अनुमति अपडेट विफल।",
                        isWriteOperation = true
                    ) ?: "अनुमति अपडेट विफल।"
                    _statusMessage.value = msg
                    val savedOffline = msg == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST
                    onComplete(savedOffline)
                    onDetailedResult?.invoke(savedOffline, if (savedOffline) null else msg)
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun saveUserPermissionOverride(
        targetProfile: StaffProfile,
        modules: Map<AppModuleKey, Map<ModuleActionKey, TriStateOverride>>,
        dataScope: AcademicDataScopeOverride,
        note: String,
        expiresAtMillis: Long,
        onComplete: (Boolean, String?) -> Unit = { _, _ -> }
    ) {
        viewModelScope.launch {
            val settings = (settingsState.value as? UiState.Success)?.data
            val ownerId = settings?.ownerId ?: _centralSchoolOwnerId.value.orEmpty()
            if (ownerId.isBlank()) {
                val msg = "विद्यालय कार्यक्षेत्र उपलब्ध नहीं है।"
                _statusMessage.value = msg
                onComplete(false, msg)
                return@launch
            }
            val actorRole = currentStaffRole.value
            val actorEmail = auth.currentUser?.email.orEmpty()
            val canManage = com.example.util.ModulePermissionResolver.canEditTargetUserPermissions(
                actorRole = actorRole,
                actorEmail = actorEmail,
                actorPermissions = effectivePermissions.value,
                targetRole = targetProfile.roleEnum,
                targetEmail = targetProfile.email
            )
            if (!canManage) {
                val msg = "इस उपयोगकर्ता की अनुमतियाँ बदलने का अधिकार नहीं है (Super Admin खाता सुरक्षित है)।"
                _statusMessage.value = msg
                onComplete(false, msg)
                return@launch
            }
            _isBusy.value = true
            try {
                val targetUid = targetProfile.userId.ifBlank { targetProfile.id }.trim()
                val previous = allUserPermissionOverridesState.value.firstOrNull {
                    it.userId == targetUid || it.id == targetUid
                }
                val res = repository.saveUserPermissionOverride(
                    ownerId = ownerId,
                    targetProfile = targetProfile,
                    modules = modules,
                    dataScope = dataScope,
                    note = note,
                    expiresAtMillis = expiresAtMillis,
                    actorRole = actorRole,
                    actorEmail = actorEmail,
                    actorName = auth.currentUser?.displayName.orEmpty().ifBlank { targetProfile.displayName },
                    previousDoc = previous,
                    isReset = false
                )
                res.onSuccess {
                    val feedback = FirestoreCacheConfigurator.writeFeedback(
                        "${targetProfile.displayName} की व्यक्तिगत अनुमतियाँ सफलतापूर्वक सहेजी गईं।"
                    )
                    _statusMessage.value = feedback
                    onComplete(true, null)
                }.onFailure { err ->
                    val msg = FirestoreCacheConfigurator.formatOfflineSafeError(
                        err,
                        "व्यक्तिगत अनुमति सहेजना विफल।",
                        isWriteOperation = true
                    ) ?: "व्यक्तिगत अनुमति सहेजना विफल।"
                    _statusMessage.value = msg
                    val savedOffline = msg == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST
                    onComplete(savedOffline, if (savedOffline) null else msg)
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun resetUserPermissionOverride(
        targetProfile: StaffProfile,
        note: String = "भूमिका डिफ़ॉल्ट पर रीसेट किया गया",
        onComplete: (Boolean, String?) -> Unit = { _, _ -> }
    ) {
        viewModelScope.launch {
            val settings = (settingsState.value as? UiState.Success)?.data
            val ownerId = settings?.ownerId ?: _centralSchoolOwnerId.value.orEmpty()
            if (ownerId.isBlank()) {
                onComplete(false, "विद्यालय कार्यक्षेत्र उपलब्ध नहीं है।")
                return@launch
            }
            val actorRole = currentStaffRole.value
            val actorEmail = auth.currentUser?.email.orEmpty()
            if (!com.example.util.ModulePermissionResolver.canEditTargetUserPermissions(
                    actorRole = actorRole,
                    actorEmail = actorEmail,
                    actorPermissions = effectivePermissions.value,
                    targetRole = targetProfile.roleEnum,
                    targetEmail = targetProfile.email
                )
            ) {
                val msg = "इस उपयोगकर्ता की अनुमतियाँ रीसेट करने का अधिकार नहीं है।"
                _statusMessage.value = msg
                onComplete(false, msg)
                return@launch
            }
            _isBusy.value = true
            try {
                val targetUid = targetProfile.userId.ifBlank { targetProfile.id }.trim()
                val previous = allUserPermissionOverridesState.value.firstOrNull {
                    it.userId == targetUid || it.id == targetUid
                }
                val res = repository.saveUserPermissionOverride(
                    ownerId = ownerId,
                    targetProfile = targetProfile,
                    modules = emptyMap(),
                    dataScope = AcademicDataScopeOverride.INHERIT,
                    note = note,
                    expiresAtMillis = 0L,
                    actorRole = actorRole,
                    actorEmail = actorEmail,
                    actorName = auth.currentUser?.displayName.orEmpty(),
                    previousDoc = previous,
                    isReset = true
                )
                res.onSuccess {
                    _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(
                        "${targetProfile.displayName} के सभी ओवरराइड रीसेट कर भूमिका डिफ़ॉल्ट लागू किया गया।"
                    )
                    onComplete(true, null)
                }.onFailure { err ->
                    val msg = FirestoreCacheConfigurator.formatOfflineSafeError(
                        err,
                        "ओवरराइड रीसेट विफल।",
                        isWriteOperation = true
                    ) ?: "ओवरराइड रीसेट विफल।"
                    _statusMessage.value = msg
                    onComplete(msg == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST, msg)
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun appointPrincipalByOwner(
        targetUid: String,
        targetName: String,
        targetEmail: String,
        employeeId: String,
        designation: String,
        effectiveFromDate: String,
        effectiveToDate: String,
        remarks: String,
        notifyUsers: Boolean? = null,
        onComplete: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            val settings = (settingsState.value as? UiState.Success)?.data ?: return@launch
            val effectiveNotify = notifyUsers ?: settings.superAdminNotificationsEnabled
            _isBusy.value = true
            try {
                val res = repository.appointPrincipalByOwner(
                    ownerId = settings.ownerId,
                    actorRole = currentStaffRole.value,
                    actorEmail = auth.currentUser?.email.orEmpty(),
                    actorName = auth.currentUser?.displayName.orEmpty().ifBlank { com.example.util.OWNER_DISPLAY_NAME },
                    targetUid = targetUid,
                    targetName = targetName,
                    targetEmail = targetEmail,
                    employeeId = employeeId,
                    designation = designation,
                    effectiveFromDate = effectiveFromDate,
                    effectiveToDate = effectiveToDate,
                    remarks = remarks,
                    notifyUsers = effectiveNotify
                )
                res.onSuccess {
                    val onlineMsg = if (effectiveNotify) {
                        "'$targetName' को प्राचार्य (Principal) नियुक्त किया गया व सूचित किया गया।"
                    } else {
                        "'$targetName' को प्राचार्य (Principal) नियुक्त किया गया (साइलेंट — ऑडिट लॉग दर्ज)।"
                    }
                    _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(onlineMsg)
                    onComplete(true)
                }.onFailure { err ->
                    val msg = FirestoreCacheConfigurator.formatOfflineSafeError(
                        err,
                        "प्राचार्य नियुक्ति विफल।",
                        isWriteOperation = true
                    ) ?: "प्राचार्य नियुक्ति विफल।"
                    _statusMessage.value = msg
                    onComplete(msg == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST)
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun updatePrincipalAppointmentStatus(
        appointmentId: String,
        targetUid: String,
        newStatus: com.example.util.PrincipalAppointmentStatus,
        fallbackRoleOnRevoke: StaffRole = StaffRole.TEACHER,
        remarks: String,
        notifyUsers: Boolean? = null,
        onComplete: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            val settings = (settingsState.value as? UiState.Success)?.data ?: return@launch
            val effectiveNotify = notifyUsers ?: settings.superAdminNotificationsEnabled
            _isBusy.value = true
            try {
                val res = repository.updatePrincipalAppointmentStatus(
                    ownerId = settings.ownerId,
                    actorRole = currentStaffRole.value,
                    actorEmail = auth.currentUser?.email.orEmpty(),
                    actorName = auth.currentUser?.displayName.orEmpty().ifBlank { com.example.util.OWNER_DISPLAY_NAME },
                    appointmentId = appointmentId,
                    targetUid = targetUid,
                    newStatus = newStatus,
                    fallbackRoleOnRevoke = fallbackRoleOnRevoke,
                    remarks = remarks,
                    notifyUsers = effectiveNotify
                )
                res.onSuccess {
                    _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(
                        "प्राचार्य नियुक्ति स्थिति '${newStatus.labelHi}' अपडेट की गई।"
                    )
                    onComplete(true)
                }.onFailure { err ->
                    val msg = FirestoreCacheConfigurator.formatOfflineSafeError(
                        err,
                        "प्राचार्य स्थिति अपडेट विफल।",
                        isWriteOperation = true
                    ) ?: "प्राचार्य स्थिति अपडेट विफल।"
                    _statusMessage.value = msg
                    onComplete(msg == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST)
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun appointVicePrincipalByOwner(
        targetUid: String,
        targetName: String,
        targetEmail: String,
        employeeId: String,
        designation: String,
        wingScope: com.example.util.VicePrincipalWingScope,
        effectiveFromDate: String,
        effectiveToDate: String,
        remarks: String,
        notifyUsers: Boolean? = null,
        onComplete: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            val settings = (settingsState.value as? UiState.Success)?.data ?: return@launch
            val effectiveNotify = notifyUsers ?: settings.superAdminNotificationsEnabled
            _isBusy.value = true
            try {
                val res = repository.appointVicePrincipalByOwner(
                    ownerId = settings.ownerId,
                    actorRole = currentStaffRole.value,
                    actorEmail = auth.currentUser?.email.orEmpty(),
                    actorName = auth.currentUser?.displayName.orEmpty().ifBlank { com.example.util.OWNER_DISPLAY_NAME },
                    targetUid = targetUid,
                    targetName = targetName,
                    targetEmail = targetEmail,
                    employeeId = employeeId,
                    designation = designation,
                    wingScope = wingScope,
                    effectiveFromDate = effectiveFromDate,
                    effectiveToDate = effectiveToDate,
                    remarks = remarks,
                    notifyUsers = effectiveNotify
                )
                res.onSuccess {
                    val onlineMsg = if (effectiveNotify) {
                        "'$targetName' को उप-प्राचार्य (${wingScope.labelHi}) नियुक्त किया गया व सूचित किया गया।"
                    } else {
                        "'$targetName' को उप-प्राचार्य (${wingScope.labelHi}) नियुक्त किया गया (साइलेंट — ऑडिट लॉग दर्ज)।"
                    }
                    _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(onlineMsg)
                    onComplete(true)
                }.onFailure { err ->
                    val msg = FirestoreCacheConfigurator.formatOfflineSafeError(
                        err,
                        "उप-प्राचार्य नियुक्ति विफल।",
                        isWriteOperation = true
                    ) ?: "उप-प्राचार्य नियुक्ति विफल।"
                    _statusMessage.value = msg
                    onComplete(msg == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST)
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun updateVicePrincipalAppointmentStatus(
        appointmentId: String,
        targetUid: String,
        newStatus: com.example.util.PrincipalAppointmentStatus,
        fallbackRoleOnRevoke: StaffRole = StaffRole.TEACHER,
        remarks: String,
        notifyUsers: Boolean? = null,
        onComplete: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            val settings = (settingsState.value as? UiState.Success)?.data ?: return@launch
            val effectiveNotify = notifyUsers ?: settings.superAdminNotificationsEnabled
            _isBusy.value = true
            try {
                val res = repository.updateVicePrincipalAppointmentStatus(
                    ownerId = settings.ownerId,
                    actorRole = currentStaffRole.value,
                    actorEmail = auth.currentUser?.email.orEmpty(),
                    actorName = auth.currentUser?.displayName.orEmpty().ifBlank { com.example.util.OWNER_DISPLAY_NAME },
                    appointmentId = appointmentId,
                    targetUid = targetUid,
                    newStatus = newStatus,
                    fallbackRoleOnRevoke = fallbackRoleOnRevoke,
                    remarks = remarks,
                    notifyUsers = effectiveNotify
                )
                res.onSuccess {
                    _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(
                        "उप-प्राचार्य नियुक्ति स्थिति '${newStatus.labelHi}' अपडेट की गई।"
                    )
                    onComplete(true)
                }.onFailure { err ->
                    val msg = FirestoreCacheConfigurator.formatOfflineSafeError(
                        err,
                        "उप-प्राचार्य स्थिति अपडेट विफल।",
                        isWriteOperation = true
                    ) ?: "उप-प्राचार्य स्थिति अपडेट विफल।"
                    _statusMessage.value = msg
                    onComplete(msg == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST)
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun saveUserPreferredTheme(themeOption: com.example.util.AppThemeOption) {
        viewModelScope.launch {
            repository.saveUserPreferredTheme(themeOption)
        }
    }

    fun saveUserPreferredZoomScale(zoomScale: Float) {
        viewModelScope.launch {
            repository.saveUserPreferredZoomScale(zoomScale)
        }
    }

    fun updateSuperAdminGovernanceSettings(
        defaultSchoolTheme: com.example.util.AppThemeOption? = null,
        superAdminNotificationsEnabled: Boolean? = null,
        notifyAllUsers: Boolean = false,
        onComplete: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            val settings = (settingsState.value as? UiState.Success)?.data
            if (settings == null) {
                onComplete(false)
                return@launch
            }
            _isBusy.value = true
            try {
                val res = repository.updateSuperAdminGovernanceSettings(
                    ownerId = settings.ownerId,
                    actorRole = currentStaffRole.value,
                    actorEmail = auth.currentUser?.email.orEmpty(),
                    actorName = auth.currentUser?.displayName.orEmpty().ifBlank { com.example.util.OWNER_DISPLAY_NAME },
                    defaultSchoolTheme = defaultSchoolTheme?.name,
                    superAdminNotificationsEnabled = superAdminNotificationsEnabled,
                    notifyAllUsers = notifyAllUsers
                )
                res.onSuccess {
                    val onlineMsg = when {
                        defaultSchoolTheme != null && superAdminNotificationsEnabled != null ->
                            "विद्यालय डिफ़ॉल्ट थीम व नोटिफिकेशन सेटिंग सेव की गई।"
                        defaultSchoolTheme != null ->
                            "विद्यालय की डिफ़ॉल्ट थीम '${defaultSchoolTheme.titleHi}' सेट की गई।"
                        superAdminNotificationsEnabled == true ->
                            "Super Admin कार्य नोटिफिकेशन चालू (ON) किया गया।"
                        superAdminNotificationsEnabled == false ->
                            "Super Admin कार्य नोटिफिकेशन बंद (OFF / साइलेंट मोड) किया गया।"
                        else -> "सेटिंग्स अपडेट की गईं।"
                    }
                    _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(onlineMsg)
                    onComplete(true)
                }.onFailure { err ->
                    val msg = FirestoreCacheConfigurator.formatOfflineSafeError(
                        err,
                        "सेटिंग अपडेट विफल।",
                        isWriteOperation = true
                    ) ?: "सेटिंग अपडेट विफल।"
                    _statusMessage.value = msg
                    onComplete(msg == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST)
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun saveOwnProfilePhoto(
        photoBase64: String,
        thumbnailBase64: String,
        onComplete: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            val settings = (settingsState.value as? UiState.Success)?.data
            _isBusy.value = true
            try {
                val res = repository.saveOwnProfilePhoto(
                    photoBase64 = photoBase64,
                    thumbnailBase64 = thumbnailBase64,
                    ownerId = settings?.ownerId.orEmpty(),
                    email = auth.currentUser?.email.orEmpty()
                )
                res.onSuccess {
                    val onlineMsg = if (photoBase64.isBlank()) {
                        "प्रोफ़ाइल फोटो हटा दी गई।"
                    } else {
                        "प्रोफ़ाइल फोटो सफलतापूर्वक अपडेट की गई।"
                    }
                    _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(onlineMsg)
                    onComplete(true)
                }.onFailure { err ->
                    val msg = FirestoreCacheConfigurator.formatOfflineSafeError(
                        err,
                        "प्रोफ़ाइल फोटो सेव विफल",
                        isWriteOperation = true
                    ) ?: "प्रोफ़ाइल फोटो सेव विफल"
                    _statusMessage.value = msg
                    onComplete(msg == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST)
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun logReportExportDenied(actionLabel: String, reportTitle: String) {
        viewModelScope.launch {
            val settings = (settingsState.value as? UiState.Success)?.data ?: return@launch
            repository.recordSecurityAuditLog(
                ownerId = settings.ownerId,
                action = com.example.data.model.AuditLogAction.REPORT_EXPORT_DENIED,
                actorRole = effectiveRole.value,
                actorName = auth.currentUser?.displayName.orEmpty().ifBlank { currentUserId },
                targetUid = currentUserId,
                targetName = reportTitle.take(120),
                targetEmail = auth.currentUser?.email.orEmpty(),
                details = "Denied $actionLabel for report '$reportTitle' (dynamic permission disabled)"
            )
        }
    }

    fun addAuthorizedTeacher(teacherUid: String, onComplete: (Boolean) -> Unit = {}) {
        addAuthorizedMember(teacherUid, StaffRole.TEACHER, onComplete)
    }

    fun removeAuthorizedTeacher(teacherUid: String) {
        viewModelScope.launch {
            val settings = (settingsState.value as? UiState.Success)?.data ?: return@launch
            _isBusy.value = true
            try {
                val res = repository.revokeTeacherUid(settings.ownerId, teacherUid, settings.roleByUid)
                res.onSuccess {
                    _statusMessage.value = FirestoreCacheConfigurator.writeFeedback("यूज़र एक्सेस हटाया गया।")
                }.onFailure { err ->
                    _statusMessage.value = FirestoreCacheConfigurator.formatOfflineSafeError(
                        err,
                        "एक्सेस नहीं हटाया जा सका",
                        isWriteOperation = true
                    ) ?: "एक्सेस नहीं हटाया जा सका"
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun recordLocationCheckIn(
        subjectName: String,
        subjectRole: StaffRole,
        className: String,
        section: String,
        latitude: Double,
        longitude: Double,
        accuracyMeters: Double,
        addressNote: String
    ) {
        viewModelScope.launch {
            val perms = effectivePermissions.value
            if (!perms.canShareOwnLocation && !perms.actingAsPrincipal) {
                _statusMessage.value = "प्रिंसिपल द्वारा आपकी भूमिका के लिए GPS लोकेशन शेयरिंग बंद की गई है।"
                return@launch
            }
            val settings = (settingsState.value as? UiState.Success)?.data
                ?: SchoolSettings(ownerId = currentUserId, authorizedUids = listOf(currentUserId))
            _isBusy.value = true
            try {
                val res = repository.saveLocationCheckIn(
                    ownerId = settings.ownerId,
                    authorizedUids = settings.authorizedUids,
                    subjectName = subjectName,
                    subjectRole = subjectRole,
                    className = className,
                    section = section,
                    latitude = latitude,
                    longitude = longitude,
                    accuracyMeters = accuracyMeters,
                    addressNote = addressNote,
                    capturedAtMillis = System.currentTimeMillis()
                )
                res.onSuccess {
                    _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(
                        "लाइव GPS लोकेशन चेक-इन सफलतापूर्वक सेव किया गया।"
                    )
                }.onFailure { err ->
                    _statusMessage.value = FirestoreCacheConfigurator.formatOfflineSafeError(
                        err,
                        "लोकेशन सेव विफल",
                        isWriteOperation = true
                    ) ?: "लोकेशन सेव विफल"
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun saveClassWhatsAppGroup(classKey: String, groupUrl: String) {
        viewModelScope.launch {
            val perms = effectivePermissions.value
            if (!perms.actingAsPrincipal && !perms.canSendWhatsApp) {
                _statusMessage.value = "कक्षा WhatsApp ग्रुप लिंक जोड़ने की अनुमति नहीं है।"
                return@launch
            }
            val settings = (settingsState.value as? UiState.Success)?.data
                ?: SchoolSettings(ownerId = currentUserId, authorizedUids = listOf(currentUserId))
            _isBusy.value = true
            try {
                val res = repository.saveClassWhatsAppGroup(
                    ownerId = settings.ownerId,
                    classKey = classKey,
                    groupUrl = groupUrl,
                    existingGroups = settings.classWhatsAppGroups
                )
                res.onSuccess {
                    val onlineMsg = if (groupUrl.isBlank()) {
                        "कक्षा $classKey का WhatsApp ग्रुप लिंक हटाया गया।"
                    } else {
                        "कक्षा $classKey का WhatsApp ग्रुप लिंक सुरक्षित सेव किया गया।"
                    }
                    _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(onlineMsg)
                }.onFailure { err ->
                    _statusMessage.value = FirestoreCacheConfigurator.formatOfflineSafeError(
                        err,
                        "WhatsApp ग्रुप लिंक सेव विफल",
                        isWriteOperation = true
                    ) ?: "WhatsApp ग्रुप लिंक सेव विफल"
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun updateOwnStaffProfile(
        displayName: String,
        designation: String,
        dateOfBirth: String,
        mobileNumber: String
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val res = repository.updateOwnStaffProfile(
                    displayName = displayName,
                    designation = designation,
                    dateOfBirth = dateOfBirth,
                    mobileNumber = mobileNumber
                )
                res.onSuccess {
                    _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(
                        "आपकी प्रोफ़ाइल और जन्मदिन जानकारी सुरक्षित सेव की गई।"
                    )
                }.onFailure { err ->
                    _statusMessage.value = FirestoreCacheConfigurator.formatOfflineSafeError(
                        err,
                        "प्रोफ़ाइल अपडेट विफल",
                        isWriteOperation = true
                    ) ?: "प्रोफ़ाइल अपडेट विफल"
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    // --- BUS TRANSPORTATION & CLASSES/SECTIONS MASTER ACTIONS ---

    fun saveBusRoute(
        route: BusRoute,
        onComplete: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            if (!effectivePermissions.value.canManageBusRoutes) {
                _statusMessage.value = "केवल प्रिंसिपल / एडमिन बस रूट व बस प्रभारी शिक्षक सेट कर सकते हैं।"
                onComplete(false)
                return@launch
            }
            val settings = (settingsState.value as? UiState.Success)?.data
                ?: SchoolSettings(ownerId = currentUserId, authorizedUids = listOf(currentUserId))
            _isBusy.value = true
            try {
                val res = repository.saveBusRoute(route, settings.ownerId, settings.authorizedUids)
                res.onSuccess {
                    com.example.data.migration.HostingerSyncManager.recordLocalBusRouteChange(route)
                    _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(
                        "बस रूट '${route.routeNo} (${route.busNumber})' सुरक्षित सेव किया गया।"
                    )
                    onComplete(true)
                }.onFailure { err ->
                    val msg = FirestoreCacheConfigurator.formatOfflineSafeError(
                        err,
                        "बस रूट सेव विफल",
                        isWriteOperation = true
                    ) ?: "बस रूट सेव विफल"
                    _statusMessage.value = msg
                    onComplete(msg == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST)
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun deleteBusRoute(route: BusRoute) {
        viewModelScope.launch {
            if (!effectivePermissions.value.canManageBusRoutes) {
                _statusMessage.value = "केवल प्रिंसिपल / एडमिन बस रूट हटा सकते हैं।"
                return@launch
            }
            _isBusy.value = true
            try {
                val res = repository.deleteBusRoute(route.id)
                res.onSuccess {
                    _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(
                        "बस रूट '${route.routeNo}' हटाया गया।"
                    )
                }.onFailure { err ->
                    _statusMessage.value = FirestoreCacheConfigurator.formatOfflineSafeError(
                        err,
                        "बस रूट हटाने में त्रुटि",
                        isWriteOperation = true
                    ) ?: "बस रूट हटाने में त्रुटि"
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun updateBusRouteWaypoints(
        route: BusRoute,
        waypoints: List<String>,
        onComplete: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            if (!effectivePermissions.value.canManageBusRoutes) {
                _statusMessage.value = "केवल प्रिंसिपल / एडमिन रूट मैप पथ अपडेट कर सकते हैं।"
                onComplete(false)
                return@launch
            }
            _isBusy.value = true
            try {
                val res = repository.updateBusRouteWaypoints(route.id, waypoints)
                res.onSuccess {
                    _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(
                        "रूट '${route.routeNo}' का GPS मार्ग (${waypoints.size} स्टॉप) सुरक्षित सेव हुआ।"
                    )
                    onComplete(true)
                }.onFailure { err ->
                    val msg = FirestoreCacheConfigurator.formatOfflineSafeError(
                        err,
                        "रूट मार्ग सेव विफल",
                        isWriteOperation = true
                    ) ?: "रूट मार्ग सेव विफल"
                    _statusMessage.value = msg
                    onComplete(msg == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST)
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun publishBusLiveLocation(
        route: BusRoute,
        latitude: Double,
        longitude: Double,
        speedKmh: Double,
        bearing: Double,
        accuracyMeters: Double,
        statusNote: String,
        onComplete: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            val perms = effectivePermissions.value
            val role = effectiveRole.value
            val myStaffId = (staffProfileState.value as? UiState.Success)?.data?.resolvedUniqueId.orEmpty()
            val allowed = perms.actingAsPrincipal ||
                role.isTransportCrew ||
                ((role == StaffRole.TEACHER || role == StaffRole.CLASS_TEACHER) && (route.isInchargeTeacher(currentUserId, myStaffId) || perms.canMarkTransportAttendance))
            if (!allowed) {
                _statusMessage.value = "लाइव बस लोकेशन ब्रॉडकास्ट करने की अनुमति नहीं है।"
                onComplete(false)
                return@launch
            }
            val settings = (settingsState.value as? UiState.Success)?.data
                ?: SchoolSettings(ownerId = currentUserId, authorizedUids = listOf(currentUserId))
            _isBusy.value = true
            try {
                val res = repository.publishBusLiveLocation(
                    ownerId = settings.ownerId,
                    authorizedUids = settings.authorizedUids,
                    route = route,
                    latitude = latitude,
                    longitude = longitude,
                    speedKmh = speedKmh,
                    bearing = bearing,
                    accuracyMeters = accuracyMeters,
                    statusNote = statusNote,
                    updatedByRole = role,
                    capturedAtMillis = System.currentTimeMillis()
                )
                res.onSuccess {
                    _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(
                        "बस ${route.busNumber} (${route.routeNo}) की लाइव GPS लोकेशन अपडेट हुई।"
                    )
                    onComplete(true)
                }.onFailure { err ->
                    val msg = FirestoreCacheConfigurator.formatOfflineSafeError(
                        err,
                        "लाइव लोकेशन अपडेट विफल",
                        isWriteOperation = true
                    ) ?: "लाइव लोकेशन अपडेट विफल"
                    _statusMessage.value = msg
                    onComplete(msg == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST)
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun saveAndVerifyBusGpsDevice(
        route: BusRoute,
        deviceIdOrImei: String,
        simOrProvider: String,
        trackingMode: GpsTrackingMode,
        webhookOrApiEndpoint: String,
        active: Boolean,
        verifiedLatitude: Double,
        verifiedLongitude: Double,
        accuracyMeters: Double,
        onComplete: (BusGpsDevice?) -> Unit = {}
    ) {
        viewModelScope.launch {
            val perms = effectivePermissions.value
            val role = effectiveRole.value
            val allowed = perms.actingAsPrincipal || perms.canManageBusRoutes || role == StaffRole.BUS_INCHARGE
            if (!allowed) {
                _statusMessage.value = "केवल सुपर एडमिन, प्राचार्य या परिवहन प्रभारी ही बस GPS डिवाइस जोड़ सकते हैं।"
                onComplete(null)
                return@launch
            }
            val settings = (settingsState.value as? UiState.Success)?.data
                ?: SchoolSettings(ownerId = currentUserId, authorizedUids = listOf(currentUserId))
            _isBusy.value = true
            try {
                val res = repository.saveAndVerifyBusGpsDevice(
                    ownerId = settings.ownerId,
                    authorizedUids = settings.authorizedUids,
                    route = route,
                    deviceIdOrImei = deviceIdOrImei,
                    simOrProvider = simOrProvider,
                    trackingMode = trackingMode,
                    webhookOrApiEndpoint = webhookOrApiEndpoint,
                    active = active,
                    verifiedLatitude = verifiedLatitude,
                    verifiedLongitude = verifiedLongitude,
                    accuracyMeters = accuracyMeters,
                    updatedByRole = role
                )
                res.onSuccess { device ->
                    _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(
                        "🎉 बधाई हो! बस ${device.busNumber} का GPS डिवाइस (${device.deviceIdOrImei}) सफलतापूर्वक जुड़ा और लाइव है।"
                    )
                    onComplete(device)
                }.onFailure { err ->
                    _statusMessage.value = FirestoreCacheConfigurator.formatOfflineSafeError(
                        err,
                        "GPS डिवाइस कनेक्शन विफल",
                        isWriteOperation = true
                    ) ?: "GPS डिवाइस कनेक्शन विफल"
                    onComplete(null)
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun saveTransportAttendance(
        dateIso: String,
        route: BusRoute,
        tripType: BusTripType,
        entries: Map<String, BusBoardingStatus>,
        entryTimestamps: Map<String, String>,
        onComplete: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            val perms = effectivePermissions.value
            val role = effectiveRole.value
            val prof = (staffProfileState.value as? UiState.Success)?.data
            val myStaffId = prof?.resolvedUniqueId.orEmpty()
            val assignedRoutes = prof?.assignedBusRoutes.orEmpty()
            val isMappedIncharge = route.isInchargeTeacher(currentUserId, myStaffId)
            val isMappedCrew = route.isAssignedCrew(currentUserId, myStaffId) ||
                assignedRoutes.any { it.equals(route.id, ignoreCase = true) || it.equals(route.routeNo, ignoreCase = true) }
            val allowed = perms.actingAsPrincipal ||
                (role.isTransportCrew && (isMappedCrew || isMappedIncharge || isActualPrincipal.value)) ||
                ((role == StaffRole.TEACHER || role == StaffRole.CLASS_TEACHER) && isMappedIncharge)
            if (!allowed) {
                _statusMessage.value = "इस बस रूट की उपस्थिति दर्ज करने की अनुमति नहीं है।"
                onComplete(false)
                return@launch
            }
            val settings = (settingsState.value as? UiState.Success)?.data
                ?: SchoolSettings(ownerId = currentUserId, authorizedUids = listOf(currentUserId))
            val allStudents = (studentsState.value as? UiState.Success)?.data.orEmpty()
            val affectedClasses = allStudents
                .filter { it.id in entries && it.className.isNotBlank() }
                .map { it.className.trim() to it.section.trim() }
                .toSet()
            _isBusy.value = true
            try {
                val res = repository.saveTransportAttendance(
                    ownerId = settings.ownerId,
                    authorizedUids = settings.authorizedUids,
                    dateIso = dateIso,
                    route = route,
                    tripType = tripType,
                    entries = entries.mapValues { it.value.name },
                    entryTimestamps = entryTimestamps,
                    markedByRole = role,
                    affectedClasses = affectedClasses
                )
                res.onSuccess {
                    _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(
                        "बस ${route.busNumber} (${route.routeNo}) — ${tripType.hindiLabel} उपस्थिति सेव की गई।"
                    )
                    onComplete(true)
                }.onFailure { err ->
                    val msg = FirestoreCacheConfigurator.formatOfflineSafeError(
                        err,
                        "बस उपस्थिति सेव विफल",
                        isWriteOperation = true
                    ) ?: "बस उपस्थिति सेव विफल"
                    _statusMessage.value = msg
                    onComplete(msg == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST)
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun assignStudentsToBusRoute(
        studentIdsToAssign: List<String>,
        studentIdsToUnassign: List<String>,
        routeNo: String,
        onComplete: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            if (!effectivePermissions.value.canAssignStudentRoutes) {
                _statusMessage.value = "आपको विद्यार्थियों को बस रूट आवंटित करने की अनुमति नहीं है।"
                onComplete(false)
                return@launch
            }
            _isBusy.value = true
            try {
                val res = repository.assignStudentsToBusRoute(studentIdsToAssign, studentIdsToUnassign, routeNo)
                res.onSuccess { count ->
                    _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(
                        "रूट '$routeNo' हेतु $count विद्यार्थियों का बस असाइनमेंट अपडेट हुआ।"
                    )
                    onComplete(true)
                }.onFailure { err ->
                    val msg = FirestoreCacheConfigurator.formatOfflineSafeError(
                        err,
                        "रूट असाइनमेंट विफल",
                        isWriteOperation = true
                    ) ?: "रूट असाइनमेंट विफल"
                    _statusMessage.value = msg
                    onComplete(msg == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST)
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    suspend fun bulkUpsertBusRoutesAndStudentsSuspend(
        routesToUpsert: List<BusRoute>,
        studentAllocations: List<Triple<String, String, String>>,
        optionalVillageByStudentId: Map<String, String>,
        datasetLabel: String,
        sourceFileName: String = "",
        plannedStaffCount: Int = 0,
        skippedCount: Int = 0
    ): Result<Triple<Int, Int, Int>> {
        if (!effectivePermissions.value.canManageBusRoutes) {
            val msg = "परिवहन डेटा बल्क इम्पोर्ट का अधिकार केवल Admin / Principal को है।"
            _statusMessage.value = msg
            return Result.failure(SecurityException(msg))
        }
        val settings = (settingsState.value as? UiState.Success)?.data
            ?: SchoolSettings(ownerId = currentUserId, authorizedUids = listOf(currentUserId))
        _isBusy.value = true
        return try {
            var createdRoutes = 0
            var updatedRoutes = 0
            if (routesToUpsert.isNotEmpty()) {
                val rRes = repository.bulkUpsertBusRoutes(
                    routes = routesToUpsert,
                    ownerId = settings.ownerId,
                    authorizedUids = settings.authorizedUids
                )
                val (c, u) = rRes.getOrThrow()
                createdRoutes = c
                updatedRoutes = u
            }
            var updatedStudents = 0
            if (studentAllocations.isNotEmpty()) {
                updatedStudents = repository.bulkAssignStudentsToBusRoutes(
                    allocations = studentAllocations,
                    optionalVillageByStudentId = optionalVillageByStudentId
                ).getOrThrow()
            }
            repository.recordTransportImportAuditLog(
                ownerId = settings.ownerId,
                actorRole = effectiveRole.value,
                fileName = sourceFileName.ifBlank { datasetLabel },
                datasetLabel = datasetLabel,
                createdRoutes = createdRoutes,
                updatedRoutes = updatedRoutes,
                staffUpserted = plannedStaffCount,
                studentsMapped = updatedStudents,
                skippedCount = skippedCount
            )
            val onlineMsg = buildString {
                append("$datasetLabel इम्पोर्ट पूर्ण: ")
                val parts = mutableListOf<String>()
                if (createdRoutes > 0) parts.add("$createdRoutes नए रूट")
                if (updatedRoutes > 0) parts.add("$updatedRoutes रूट अपडेट")
                if (updatedStudents > 0) parts.add("$updatedStudents विद्यार्थी रूट मैप्ड")
                append(if (parts.isNotEmpty()) parts.joinToString(" • ") else "डेटा सिंक हुआ")
            }
            _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(onlineMsg)
            Result.success(Triple(createdRoutes, updatedRoutes, updatedStudents))
        } catch (e: Exception) {
            _statusMessage.value = FirestoreCacheConfigurator.formatOfflineSafeError(
                e,
                "परिवहन डेटा इम्पोर्ट विफल",
                isWriteOperation = true
            ) ?: "परिवहन डेटा इम्पोर्ट विफल"
            Result.failure(e)
        } finally {
            _isBusy.value = false
        }
    }

    fun updateCustomClassesAndSections(
        classes: List<String>,
        sections: List<String>
    ) {
        viewModelScope.launch {
            if (!effectivePermissions.value.canManageBusRoutes) {
                _statusMessage.value = "केवल प्रिंसिपल / एडमिन कक्षा व सेक्शन जोड़/बदल/हटा सकते हैं।"
                return@launch
            }
            val settings = (settingsState.value as? UiState.Success)?.data
                ?: SchoolSettings(ownerId = currentUserId, authorizedUids = listOf(currentUserId))
            _isBusy.value = true
            try {
                val res = repository.updateCustomClassesAndSections(settings.ownerId, classes, sections)
                res.onSuccess {
                    _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(
                        "कक्षा एवं सेक्शन सूची सफलतापूर्वक अपडेट की गई।"
                    )
                }.onFailure { err ->
                    _statusMessage.value = FirestoreCacheConfigurator.formatOfflineSafeError(
                        err,
                        "अपडेट विफल",
                        isWriteOperation = true
                    ) ?: "अपडेट विफल"
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    // --- SECURE USER & TEACHER REGISTRATION (UNIQUE USER ID + SALTED PBKDF2-SHA256 CREDENTIALS) ---

    fun registerNewUser(
        uniqueUserId: String,
        fullName: String,
        email: String,
        mobileNumber: String,
        role: StaffRole,
        designation: String,
        assignedClass: String,
        assignedSection: String,
        busRouteNo: String,
        plainPassword: String,
        onComplete: (Boolean, RegisteredUser?) -> Unit = { _, _ -> }
    ) {
        if (!isActualPrincipal.value) {
            _statusMessage.value = "केवल प्राचार्य / एडमिन नए शिक्षक या यूज़र पंजीकृत कर सकते हैं।"
            onComplete(false, null)
            return
        }
        val settings = (settingsState.value as? UiState.Success)?.data
            ?: SchoolSettings(ownerId = currentUserId, authorizedUids = listOf(currentUserId))
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val result = repository.userRegistrationRepository.registerUser(
                    ownerId = settings.ownerId.ifBlank { currentUserId },
                    uniqueUserIdRaw = uniqueUserId,
                    fullNameRaw = fullName,
                    emailRaw = email,
                    mobileRaw = mobileNumber,
                    role = role,
                    designationRaw = designation,
                    assignedClassRaw = assignedClass,
                    assignedSectionRaw = assignedSection,
                    busRouteNoRaw = busRouteNo,
                    plainPassword = plainPassword,
                    existingRoleByEmail = settings.roleByEmail
                )
                result.onSuccess { created ->
                    _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(
                        "सुरक्षित पंजीकरण पूर्ण: ${created.fullName} (${created.userId})"
                    )
                    onComplete(true, created)
                }.onFailure { err ->
                    _statusMessage.value = FirestoreCacheConfigurator.formatOfflineSafeError(
                        err,
                        "पंजीकरण विफल रहा।",
                        isWriteOperation = true
                    ) ?: "पंजीकरण विफल रहा।"
                    onComplete(false, null)
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun bulkRegisterSchoolUsers(
        candidates: List<com.example.util.ImportedStaffCandidate>,
        onComplete: (com.example.util.BulkStaffImportOutcome?) -> Unit = {}
    ) {
        if (!isActualPrincipal.value) {
            _statusMessage.value = "केवल प्राचार्य / एडमिन शिक्षक एवं स्टाफ बल्क इम्पोर्ट कर सकते हैं।"
            onComplete(null)
            return
        }
        if (candidates.isEmpty()) {
            _statusMessage.value = "इम्पोर्ट करने के लिए कोई शिक्षक/स्टाफ चयनित नहीं है।"
            onComplete(null)
            return
        }
        val settings = (settingsState.value as? UiState.Success)?.data
            ?: SchoolSettings(ownerId = currentUserId, authorizedUids = listOf(currentUserId))
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val result = repository.userRegistrationRepository.bulkRegisterUsers(
                    ownerId = settings.ownerId.ifBlank { currentUserId },
                    candidates = candidates,
                    existingRoleByEmail = settings.roleByEmail
                )
                result.onSuccess { outcome ->
                    val msg = buildString {
                        append("${outcome.importedCandidates.size} शिक्षक/स्टाफ सफलतापूर्वक इम्पोर्ट हुए")
                        if (outcome.skippedDuplicatesCount > 0) append(" • ${outcome.skippedDuplicatesCount} डुप्लिकेट छोड़े गए")
                        if (outcome.failedRows.isNotEmpty()) append(" • ${outcome.failedRows.size} त्रुटियाँ")
                    }
                    _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(msg)
                    onComplete(outcome)
                }.onFailure { err ->
                    _statusMessage.value = FirestoreCacheConfigurator.formatOfflineSafeError(
                        err,
                        "स्टाफ बल्क इम्पोर्ट विफल रहा।",
                        isWriteOperation = true
                    ) ?: "स्टाफ बल्क इम्पोर्ट विफल रहा।"
                    onComplete(null)
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun updateRegisteredUserDetails(
        existing: RegisteredUser,
        fullName: String,
        email: String,
        mobileNumber: String,
        role: StaffRole,
        designation: String,
        assignedClass: String,
        assignedSection: String,
        busRouteNo: String,
        active: Boolean,
        onComplete: (Boolean) -> Unit = {}
    ) {
        if (!isActualPrincipal.value) {
            _statusMessage.value = "केवल प्राचार्य / एडमिन यूज़र विवरण अपडेट कर सकते हैं।"
            onComplete(false)
            return
        }
        val settings = (settingsState.value as? UiState.Success)?.data
            ?: SchoolSettings(ownerId = currentUserId, authorizedUids = listOf(currentUserId))
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val result = repository.userRegistrationRepository.updateRegisteredUserDetails(
                    existing = existing,
                    fullNameRaw = fullName,
                    emailRaw = email,
                    mobileRaw = mobileNumber,
                    role = role,
                    designationRaw = designation,
                    assignedClassRaw = assignedClass,
                    assignedSectionRaw = assignedSection,
                    busRouteNoRaw = busRouteNo,
                    active = active,
                    existingRoleByEmail = settings.roleByEmail
                )
                result.onSuccess {
                    _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(
                        "'${existing.userId}' का विवरण अपडेट किया गया।"
                    )
                    onComplete(true)
                }.onFailure { err ->
                    val msg = FirestoreCacheConfigurator.formatOfflineSafeError(
                        err,
                        "अपडेट विफल रहा।",
                        isWriteOperation = true
                    ) ?: "अपडेट विफल रहा।"
                    _statusMessage.value = msg
                    onComplete(msg == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST)
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun resetRegisteredUserPassword(
        registeredUser: RegisteredUser,
        newPlainPassword: String,
        onComplete: (Boolean) -> Unit = {}
    ) {
        if (!isActualPrincipal.value) {
            _statusMessage.value = "केवल प्राचार्य / एडमिन पासवर्ड रीसेट कर सकते हैं।"
            onComplete(false)
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val result = repository.userRegistrationRepository.resetUserPassword(
                    registeredUser = registeredUser,
                    newPlainPassword = newPlainPassword
                )
                result.onSuccess {
                    _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(
                        "'${registeredUser.userId}' का पासवर्ड सुरक्षित रूप से रीसेट किया गया।"
                    )
                    onComplete(true)
                }.onFailure { err ->
                    val msg = FirestoreCacheConfigurator.formatOfflineSafeError(
                        err,
                        "पासवर्ड रीसेट विफल रहा।",
                        isWriteOperation = true
                    ) ?: "पासवर्ड रीसेट विफल रहा।"
                    _statusMessage.value = msg
                    onComplete(msg == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST)
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun deleteRegisteredUser(registeredUser: RegisteredUser) {
        if (!isActualPrincipal.value) {
            _statusMessage.value = "केवल प्राचार्य / एडमिन यूज़र हटा सकते हैं।"
            return
        }
        val settings = (settingsState.value as? UiState.Success)?.data
            ?: SchoolSettings(ownerId = currentUserId, authorizedUids = listOf(currentUserId))
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val result = repository.userRegistrationRepository.deleteRegisteredUser(
                    registeredUser = registeredUser,
                    existingRoleByEmail = settings.roleByEmail
                )
                result.onSuccess {
                    if (_activeRegisteredSession.value?.userId == registeredUser.userId) {
                        _activeRegisteredSession.value = null
                    }
                    _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(
                        "'${registeredUser.userId}' पंजीकरण हटाया गया।"
                    )
                }.onFailure { err ->
                    _statusMessage.value = FirestoreCacheConfigurator.formatOfflineSafeError(
                        err,
                        "यूज़र हटाने में त्रुटि।",
                        isWriteOperation = true
                    ) ?: "यूज़र हटाने में त्रुटि।"
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun verifyAndSwitchRegisteredSession(
        identifier: String,
        plainPassword: String,
        onResult: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        val settings = (settingsState.value as? UiState.Success)?.data
        val ownerId = settings?.ownerId?.ifBlank { currentUserId } ?: currentUserId
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val result = repository.verifyRegisteredUserCredentials(
                    ownerId = ownerId,
                    identifier = identifier,
                    plainPassword = plainPassword
                )
                result.onSuccess { regUser ->
                    val targetRole = regUser.staffRole
                    // Never allow a non-principal Firebase session to escalate into Principal/Admin
                    if (targetRole.isAdminOrPrincipal && !isActualPrincipal.value) {
                        val denied = "प्रवेश प्रतिबंधित: एडमिन / प्राचार्य सत्र केवल अधिकृत Google खाते से सक्रिय होता है।"
                        _statusMessage.value = denied
                        onResult(false, denied)
                    } else {
                        _activeRegisteredSession.value = regUser
                        _previewRoleOverride.value = if (targetRole.isAdminOrPrincipal) null else targetRole
                        _roleAccessNotice.value = null
                        val msg = "सत्र सक्रिय: ${regUser.fullName} (${regUser.userId} • ${targetRole.hindiLabel})"
                        _statusMessage.value = msg
                        onResult(true, msg)
                    }
                }.onFailure { err ->
                    val msg = if (FirestoreCacheConfigurator.isOfflineThrowable(err)) {
                        "लॉगिन सत्यापन ऑफ़लाइन कैश से उपलब्ध नहीं है — कृपया इंटरनेट कनेक्ट कर पुनः प्रयास करें।"
                    } else {
                        err.localizedMessage ?: "लॉगिन सत्यापन विफल।"
                    }
                    _statusMessage.value = msg
                    onResult(false, msg)
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun clearRegisteredSession() {
        _activeRegisteredSession.value = null
        if (isActualPrincipal.value) {
            _previewRoleOverride.value = null
            _statusMessage.value = "प्राचार्य / एडमिन मुख्य सत्र पुनः सक्रिय।"
        }
    }

    fun publishAppRelease(
        latestVersionCode: Int,
        latestVersionName: String,
        minSupportedVersionCode: Int,
        releaseTitle: String,
        releaseNotes: String,
        updateUrl: String,
        forceUpdate: Boolean,
        onComplete: (Boolean) -> Unit = {}
    ) {
        if (!isActualPrincipal.value) {
            _statusMessage.value = "केवल प्राचार्य / एडमिन नया ऐप अपडेट नोटिफिकेशन जारी कर सकते हैं।"
            onComplete(false)
            return
        }
        val settings = (settingsState.value as? UiState.Success)?.data
        val ownerId = settings?.ownerId?.ifBlank { currentUserId } ?: currentUserId
        val publisherName = (staffProfileState.value as? UiState.Success)?.data?.displayName
            ?.takeIf { it.isNotBlank() } ?: "प्राचार्य / एडमिन"
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val result = repository.publishAppRelease(
                    ownerId = ownerId,
                    latestVersionCode = latestVersionCode,
                    latestVersionName = latestVersionName,
                    minSupportedVersionCode = minSupportedVersionCode,
                    releaseTitle = releaseTitle,
                    releaseNotes = releaseNotes,
                    updateUrl = updateUrl,
                    forceUpdate = forceUpdate,
                    publisherName = publisherName
                )
                result.onSuccess { published ->
                    _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(
                        "ऐप अपडेट v${published.latestVersionName} (Code ${published.latestVersionCode}) सभी यूज़र्स के लिए प्रसारित किया गया!"
                    )
                    onComplete(true)
                }.onFailure { err ->
                    val msg = FirestoreCacheConfigurator.formatOfflineSafeError(
                        err,
                        "ऐप अपडेट नोटिफिकेशन सेव करने में त्रुटि हुई।",
                        isWriteOperation = true
                    ) ?: "ऐप अपडेट नोटिफिकेशन सेव करने में त्रुटि हुई।"
                    _statusMessage.value = msg
                    onComplete(msg == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST)
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    private fun computeAttendanceSummary(
        dateIso: String,
        students: List<Student>,
        recordsForDate: List<AttendanceRecord>
    ): OverallAttendanceSummary {
        val groupedStudents = students.groupBy { it.className to it.section }
        val recordByClassSec = recordsForDate.associateBy { it.className to it.section }
        val allKeys = (groupedStudents.keys + recordByClassSec.keys)
            .sortedWith(compareBy({ it.first.toIntOrNull() ?: 99 }, { it.first }, { it.second }))

        val summaries = allKeys.map { (cls, sec) ->
            val enrolled = groupedStudents[cls to sec]?.size ?: 0
            val rec = recordByClassSec[cls to sec]
            val total = if (rec != null) maxOf(enrolled, rec.totalStudents.toInt()) else enrolled
            ClassSectionAttendanceSummary(
                className = cls,
                section = sec,
                totalStudents = total,
                presentCount = rec?.presentCount?.toInt() ?: 0,
                absentCount = rec?.absentCount?.toInt() ?: 0,
                leaveCount = rec?.leaveCount?.toInt() ?: 0,
                attendanceMarked = rec != null,
                markedByName = rec?.markedByName ?: "",
                markedByRole = rec?.markedByRole ?: "",
                record = rec
            )
        }

        val totalEnrolled = summaries.sumOf { it.totalStudents }
        val markedSummaries = summaries.filter { it.attendanceMarked }
        val totalMarkedStudents = markedSummaries.sumOf { it.totalStudents }
        val totalPresent = markedSummaries.sumOf { it.presentCount }
        val totalAbsent = markedSummaries.sumOf { it.absentCount }
        val totalLeave = markedSummaries.sumOf { it.leaveCount }

        return OverallAttendanceSummary(
            dateIso = dateIso,
            totalEnrolled = totalEnrolled,
            totalMarkedStudents = totalMarkedStudents,
            totalPresent = totalPresent,
            totalAbsent = totalAbsent,
            totalLeave = totalLeave,
            markedSectionsCount = markedSummaries.size,
            totalSectionsCount = summaries.size,
            classSummaries = summaries
        )
    }

    private fun handleStreamError(streamName: String, error: Throwable): UiState<Nothing> {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, "Error observing $streamName", rootError)
        val safeMsg = FirestoreCacheConfigurator.formatOfflineSafeError(
            error = rootError,
            fallback = "डेटा लोड करने में त्रुटि",
            isWriteOperation = false
        )
        return UiState.Error(safeMsg ?: "ऑफ़लाइन मोड • कैश्ड डेटा उपयोग हो रहा है")
    }

    companion object {
        private const val TAG = "SchoolViewModel"
        private const val STOP_TIMEOUT_MS = 5000L

        fun todayIso(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    }
}
