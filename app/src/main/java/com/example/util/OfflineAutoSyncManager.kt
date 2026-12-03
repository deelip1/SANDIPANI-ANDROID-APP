package com.example.util

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.local.entities.StudentEntity
import com.example.data.local.entities.TeacherEntity
import com.example.data.local.entities.toDakshataSubjectConfigs
import com.example.data.local.entities.toDomainModel
import com.example.data.model.DakshataExamConfig
import com.example.data.model.StaffRecord
import com.example.data.model.Student
import com.example.data.repository.DakshataRepository
import com.example.data.repository.OfflineSchoolCacheRepository
import com.example.data.repository.SchoolRepository
import com.example.data.repository.StaffManagementRepository
import com.example.data.repository.StaffRecordDeduplicator
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.UnknownHostException
import java.util.UUID

const val OFFLINE_STUDENT_ID_PREFIX = "offline_stu_"
const val OFFLINE_TEACHER_ID_PREFIX = "offline_tch_"

fun newOfflineStudentId(): String =
    "$OFFLINE_STUDENT_ID_PREFIX${UUID.randomUUID().toString().replace("-", "").take(14)}"

fun newOfflineTeacherId(): String =
    "$OFFLINE_TEACHER_ID_PREFIX${UUID.randomUUID().toString().replace("-", "").take(14)}"

fun isOfflineTempId(id: String): Boolean =
    id.startsWith(OFFLINE_STUDENT_ID_PREFIX) || id.startsWith(OFFLINE_TEACHER_ID_PREFIX)

fun isLikelyOfflineError(error: Throwable?): Boolean {
    if (error == null) return false
    val chain = generateSequence(error) { it.cause }.toList()
    return chain.any { err ->
        err is IOException ||
            err is UnknownHostException ||
            (err is FirebaseFirestoreException && (
                err.code == FirebaseFirestoreException.Code.UNAVAILABLE ||
                    err.code == FirebaseFirestoreException.Code.DEADLINE_EXCEEDED
                )) ||
            err.message.orEmpty().contains("offline", ignoreCase = true) ||
            err.message.orEmpty().contains("unable to resolve host", ignoreCase = true) ||
            err.message.orEmpty().contains("network", ignoreCase = true)
    }
}

/**
 * Merges Firestore student list with locally pending offline edits/additions from Room
 * so newly saved offline records appear immediately in the UI without duplication.
 */
fun mergeCloudAndPendingOfflineStudents(
    cloudStudents: List<Student>,
    pendingLocalEntities: List<StudentEntity>
): List<Student> {
    if (pendingLocalEntities.isEmpty()) return cloudStudents
    val pendingById = pendingLocalEntities.associate { it.id to it.toDomainModel() }
    val updatedCloud = cloudStudents.map { cloud -> pendingById[cloud.id] ?: cloud }
    val existingIds = updatedCloud.map { it.id }.toSet()
    val newOfflineOnly = pendingById.values.filter { it.id !in existingIds }
    return (newOfflineOnly + updatedCloud).sortedWith(
        compareBy<Student> { it.className.toIntOrNull() ?: 99 }
            .thenBy { it.section }
            .thenBy { it.rollNo.toIntOrNull() ?: Int.MAX_VALUE }
            .thenBy { it.name.lowercase() }
    )
}

/**
 * Merges Firestore staff directory records with locally pending offline edits/additions from Room.
 */
fun mergeCloudAndPendingOfflineTeachers(
    cloudTeachers: List<StaffRecord>,
    pendingLocalEntities: List<TeacherEntity>
): List<StaffRecord> {
    val uniqueCloud = StaffRecordDeduplicator.deduplicate(cloudTeachers)
    if (pendingLocalEntities.isEmpty()) return uniqueCloud
    val pendingById = pendingLocalEntities.associate { it.id to it.toDomainModel() }
    val pendingByKey = pendingLocalEntities.associate {
        val domain = it.toDomainModel()
        StaffRecordDeduplicator.uniqueKey(domain) to domain
    }
    val updatedCloud = uniqueCloud.map { cloud ->
        pendingById[cloud.id]
            ?: pendingByKey[StaffRecordDeduplicator.uniqueKey(cloud)]
            ?: cloud
    }
    val existingKeys = updatedCloud.map { StaffRecordDeduplicator.uniqueKey(it) }.toSet()
    val newOfflineOnly = pendingById.values.filter {
        StaffRecordDeduplicator.uniqueKey(it) !in existingKeys
    }
    return StaffRecordDeduplicator.deduplicate(newOfflineOnly + updatedCloud)
}

data class OfflineSyncResult(
    val studentsSynced: Int = 0,
    val teachersSynced: Int = 0,
    val subjectsSynced: Int = 0,
    val failedCount: Int = 0,
    val errorDetails: List<String> = emptyList()
) {
    val totalSynced: Int
        get() = studentsSynced + teachersSynced + subjectsSynced

    val hasAnySynced: Boolean
        get() = totalSynced > 0

    fun buildBilingualSummaryMessage(): String {
        if (!hasAnySynced && failedCount == 0) {
            return "सभी लोकल रिकॉर्ड पहले से क्लाउड से सिंक हैं। (All local records are up to date.)"
        }
        val partsHi = buildList {
            if (studentsSynced > 0) add("$studentsSynced विद्यार्थी")
            if (teachersSynced > 0) add("$teachersSynced शिक्षक/स्टाफ")
            if (subjectsSynced > 0) add("$subjectsSynced विषय सेटिंग")
        }
        val partsEn = buildList {
            if (studentsSynced > 0) add("$studentsSynced student${if (studentsSynced > 1) "s" else ""}")
            if (teachersSynced > 0) add("$teachersSynced teacher${if (teachersSynced > 1) "s" else ""}")
            if (subjectsSynced > 0) add("subject config")
        }
        val syncedHi = if (partsHi.isNotEmpty()) "${partsHi.joinToString(", ")} ऑटो-सिंक हुए" else ""
        val syncedEn = if (partsEn.isNotEmpty()) "${partsEn.joinToString(", ")} auto-synced" else ""
        return when {
            hasAnySynced && failedCount == 0 ->
                "ऑफ़लाइन डेटा ऑटो-सिंक पूर्ण: $syncedHi ($syncedEn)।"
            hasAnySynced && failedCount > 0 ->
                "आंशिक सिंक पूर्ण: $syncedHi, $failedCount रिकॉर्ड लंबित ($syncedEn; $failedCount pending)."
            else ->
                "$failedCount ऑफ़लाइन रिकॉर्ड अभी सिंक नहीं हो सके — नेटवर्क स्थिर होने पर पुनः प्रयास होगा।"
        }
    }
}

/**
 * Observes real-time Android internet connectivity using [ConnectivityManager.NetworkCallback].
 */
object NetworkConnectivityMonitor {

    fun isOnlineNow(context: Context): Boolean {
        val cm = context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val activeNetwork = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(activeNetwork) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    fun observeIsOnline(context: Context): Flow<Boolean> = callbackFlow {
        val appContext = context.applicationContext
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        if (cm == null) {
            trySend(false)
            close()
            return@callbackFlow
        }

        fun emitCurrent() {
            trySend(isOnlineNow(appContext))
        }

        emitCurrent()

        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                emitCurrent()
            }

            override fun onLost(network: Network) {
                emitCurrent()
            }

            override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                emitCurrent()
            }

            override fun onUnavailable() {
                trySend(false)
            }
        }

        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()

        runCatching { cm.registerNetworkCallback(request, callback) }
            .onFailure { Log.w("NetworkMonitor", "Unable to register NetworkCallback", it) }

        awaitClose {
            runCatching { cm.unregisterNetworkCallback(callback) }
        }
    }.distinctUntilChanged()
}

/**
 * Posts Android system notifications when offline-saved records are auto-synced to cloud
 * (and optional local save confirmation when offline). Respects Android 13+ POST_NOTIFICATIONS.
 */
object OfflineSyncNotificationHelper {
    private const val CHANNEL_ID = "sandipani_offline_sync"
    private const val CHANNEL_NAME = "ऑफ़लाइन डेटा ऑटो-सिंक (Offline Auto-Sync)"
    private const val NOTIFICATION_ID_AUTO_SYNC = 202651
    private const val NOTIFICATION_ID_SAVED_OFFLINE = 202652

    private fun hasNotificationPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return
            val channel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "इंटरनेट वापस आने पर लोकल सेव किए गए डेटा के ऑटो-सिंक की सूचनाएँ"
            }
            manager.createNotificationChannel(channel)
        }
    }

    private fun buildMainActivityIntent(context: Context, requestCode: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun postOfflineSavedNotificationIfPermitted(
        context: Context,
        recordLabel: String
    ) {
        if (!hasNotificationPermission(context)) return
        ensureChannel(context)
        val title = "ऑफ़लाइन लोकल सेव सुरक्षित (Saved Offline)"
        val body = "$recordLabel लोकल डेटाबेस में सेव किया गया है। ऑनलाइन आते ही यह अपने आप क्लाउड पर सिंक हो जाएगा।"
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(buildMainActivityIntent(context, NOTIFICATION_ID_SAVED_OFFLINE))
            .build()
        runCatching {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID_SAVED_OFFLINE, notification)
        }
    }

    fun postAutoSyncSuccessNotificationIfPermitted(
        context: Context,
        result: OfflineSyncResult
    ) {
        if (!result.hasAnySynced && result.failedCount == 0) return
        if (!hasNotificationPermission(context)) return
        ensureChannel(context)

        val title = if (result.failedCount == 0) {
            "ऑफ़लाइन डेटा ऑटो-सिंक पूर्ण (Auto-Sync Complete)"
        } else {
            "ऑफ़लाइन ऑटो-सिंक अपडेट (Sync Update)"
        }
        val body = result.buildBilingualSummaryMessage()

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(buildMainActivityIntent(context, NOTIFICATION_ID_AUTO_SYNC))
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID_AUTO_SYNC, notification)
        }
    }
}

/**
 * Coordinates serialized, idempotent synchronization of pending Room records
 * (Students, Teachers, and Subjects) to Firebase Firestore whenever connectivity returns.
 */
object OfflineAutoSyncEngine {
    private val syncMutex = Mutex()

    suspend fun syncAllPending(
        context: Context,
        offlineRepo: OfflineSchoolCacheRepository,
        schoolRepository: SchoolRepository,
        staffManagementRepository: StaffManagementRepository,
        dakshataRepository: DakshataRepository,
        ownerId: String,
        authorizedUids: List<String>,
        actorName: String,
        currentExamConfig: DakshataExamConfig
    ): OfflineSyncResult = syncMutex.withLock {
        withContext(Dispatchers.IO) {
            if (ownerId.isBlank() || !NetworkConnectivityMonitor.isOnlineNow(context)) {
                return@withContext OfflineSyncResult()
            }

            var studentsSynced = 0
            var teachersSynced = 0
            var subjectsSynced = 0
            var failedCount = 0
            val errors = mutableListOf<String>()

            // 1. Sync pending Students
            val pendingStudents = offlineRepo.getPendingSyncStudentsOnce()
            for (entity in pendingStudents) {
                val student = entity.toDomainModel()
                try {
                    if (isOfflineTempId(entity.id)) {
                        val createRes = schoolRepository.createStudent(
                            student = student.copy(id = "", ownerId = ownerId),
                            ownerId = ownerId,
                            authorizedUids = authorizedUids
                        )
                        createRes.onSuccess { cloudId ->
                            offlineRepo.replaceOfflineStudentWithSynced(
                                tempLocalId = entity.id,
                                syncedStudent = student.copy(id = cloudId, ownerId = ownerId),
                                academicSession = entity.academicSession
                            )
                            studentsSynced++
                        }.onFailure { err ->
                            failedCount++
                            errors += "Student ${student.name}: ${err.localizedMessage ?: "sync failed"}"
                        }
                    } else {
                        val updateRes = schoolRepository.updateStudent(
                            existing = student.copy(ownerId = student.ownerId.ifBlank { ownerId }),
                            updated = student.copy(ownerId = student.ownerId.ifBlank { ownerId })
                        )
                        updateRes.onSuccess {
                            offlineRepo.markStudentSynced(entity.id)
                            studentsSynced++
                        }.onFailure { err ->
                            failedCount++
                            errors += "Student ${student.name}: ${err.localizedMessage ?: "update failed"}"
                        }
                    }
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: Exception) {
                    failedCount++
                    errors += "Student ${student.name}: ${e.localizedMessage ?: "error"}"
                }
            }

            // 2. Sync pending Teachers / Staff
            val pendingTeachers = offlineRepo.getPendingSyncTeachersOnce()
            for (entity in pendingTeachers) {
                val record = entity.toDomainModel()
                try {
                    val isNewOffline = isOfflineTempId(entity.id)
                    val saveRes = staffManagementRepository.saveStaffRecord(
                        ownerId = ownerId,
                        record = if (isNewOffline) record.copy(id = "", ownerId = ownerId) else record.copy(ownerId = ownerId),
                        actorName = actorName
                    )
                    saveRes.onSuccess { cloudId ->
                        if (isNewOffline) {
                            offlineRepo.replaceOfflineTeacherWithSynced(
                                tempLocalId = entity.id,
                                syncedRecord = record.copy(id = cloudId, ownerId = ownerId)
                            )
                        } else {
                            offlineRepo.markTeacherSynced(entity.id)
                        }
                        teachersSynced++
                    }.onFailure { err ->
                        failedCount++
                        errors += "Teacher ${record.fullName}: ${err.localizedMessage ?: "sync failed"}"
                    }
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: Exception) {
                    failedCount++
                    errors += "Teacher ${record.fullName}: ${e.localizedMessage ?: "error"}"
                }
            }

            // 3. Sync pending Subjects configuration
            val pendingSubjects = offlineRepo.getPendingSyncSubjectsOnce()
            if (pendingSubjects.isNotEmpty()) {
                try {
                    val allLocalSubjects = offlineRepo.getAllSubjectsOnce()
                    val mergedSubjectConfigs = allLocalSubjects.toDakshataSubjectConfigs()
                    if (mergedSubjectConfigs.isNotEmpty()) {
                        val updatedConfig = currentExamConfig.copy(
                            ownerId = ownerId,
                            subjects = mergedSubjectConfigs.map { it.toFirestoreMap() }
                        )
                        val cfgRes = dakshataRepository.saveExamConfig(updatedConfig)
                        cfgRes.onSuccess {
                            offlineRepo.markAllSubjectsSynced()
                            subjectsSynced++
                        }.onFailure { err ->
                            failedCount++
                            errors += "Subjects config: ${err.localizedMessage ?: "sync failed"}"
                        }
                    }
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: Exception) {
                    failedCount++
                    errors += "Subjects config: ${e.localizedMessage ?: "error"}"
                }
            }

            val result = OfflineSyncResult(
                studentsSynced = studentsSynced,
                teachersSynced = teachersSynced,
                subjectsSynced = subjectsSynced,
                failedCount = failedCount,
                errorDetails = errors
            )
            if (result.hasAnySynced) {
                OfflineSyncNotificationHelper.postAutoSyncSuccessNotificationIfPermitted(context, result)
            }
            result
        }
    }
}
