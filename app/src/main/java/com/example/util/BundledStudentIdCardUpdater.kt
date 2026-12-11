package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import com.example.data.model.AuditLogAction
import com.example.data.model.SchoolSettings
import com.example.data.model.StaffRole
import com.example.data.model.Student
import com.example.data.repository.SchoolRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

/**
 * Single verified student entry extracted from the school's official ID card sheet
 * (`app/src/main/assets/student_id_card_updates.json` + cropped portraits in `student_id_photos/`).
 */
data class BundledIdCardEntry(
    val cardId: String = "",
    val name: String = "",
    val fatherName: String = "",
    val idCardClass: String = "",
    val idCardSection: String = "",
    val dateOfBirth: String = "",
    val mobileNumber: String = "",
    val address: String = "",
    val photoAssetPath: String = ""
)

/** Match pairing a bundled ID card record to an already-existing [Student] document. */
data class StudentIdCardMatch(
    val card: BundledIdCardEntry,
    val existingStudent: Student,
    val confidenceScore: Int
)

/** Summary returned after syncing bundled student ID card details & photos into existing records. */
data class StudentIdCardSyncResult(
    val totalCards: Int,
    val matchedExistingStudents: Int,
    val updatedStudentsCount: Int,
    val photosAttachedCount: Int,
    val mobilesUpdatedCount: Int,
    val dobUpdatedCount: Int,
    val addressUpdatedCount: Int,
    val unmatchedCardIds: List<String> = emptyList(),
    val backupSnapshotFileName: String = ""
)

/**
 * Safely matches and applies the 170 verified Student ID Card records and cropped passport photos
 * (`app/src/main/assets/student_id_card_updates.json` & `student_id_photos/`) to **already existing**
 * student documents in Cloud Firestore — strictly preserving existing document IDs, promoted
 * class/section assignments, roll/scholar/Samagra/Aadhaar numbers, and attendance/exam history.
 */
object BundledStudentIdCardUpdater {

    const val MANIFEST_ASSET_PATH = "student_id_card_updates.json"
    const val ID_CARD_SYNC_VERSION = "2026_v1_170_id_cards_photos"
    private const val PREFS_NAME = "sandipani_student_id_card_sync_prefs"
    private const val KEY_PREFIX_SYNCED_VERSION = "id_card_synced_version_"
    private const val MIN_MATCH_SCORE = 72
    private const val PHOTO_BATCH_CHUNK_SIZE = 25

    private val LEADING_HONORIFICS = setOf(
        "ku", "km", "kumari", "mr", "ms", "miss", "shri", "smt",
        "mo", "mohd", "md", "mohammad", "mohammed", "muhammad"
    )

    private val GENERIC_CITY_ADDRESSES = setOf(
        "shajapur",
        "shajapur mp",
        "shajapur (m p)",
        "shajapur (m.p.)",
        "shajapur m p"
    )

    private val JSON_OBJECT_REGEX = Regex("\\{([^{}]*)\\}")
    private val JSON_KV_REGEX = Regex("\"([^\"]+)\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"")

    fun parseManifestJson(jsonText: String): List<BundledIdCardEntry> {
        if (jsonText.isBlank()) return emptyList()
        val results = ArrayList<BundledIdCardEntry>(180)
        for (objMatch in JSON_OBJECT_REGEX.findAll(jsonText)) {
            val fields = HashMap<String, String>(12)
            for (kv in JSON_KV_REGEX.findAll(objMatch.groupValues[1])) {
                val key = kv.groupValues[1]
                val rawVal = kv.groupValues[2]
                    .replace("\\\"", "\"")
                    .replace("\\\\", "\\")
                    .replace("\\/", "/")
                    .replace("\\n", "\n")
                    .replace("\\t", "\t")
                fields[key] = rawVal
            }
            val cardId = fields["cardId"].orEmpty()
            val name = fields["name"].orEmpty()
            if (cardId.isNotBlank() && name.isNotBlank()) {
                results.add(
                    BundledIdCardEntry(
                        cardId = cardId,
                        name = name,
                        fatherName = fields["fatherName"].orEmpty(),
                        idCardClass = fields["idCardClass"].orEmpty(),
                        idCardSection = fields["idCardSection"].orEmpty(),
                        dateOfBirth = fields["dateOfBirth"].orEmpty(),
                        mobileNumber = fields["mobileNumber"].orEmpty(),
                        address = fields["address"].orEmpty(),
                        photoAssetPath = fields["photoAssetPath"].orEmpty()
                    )
                )
            }
        }
        return results
    }

    fun loadManifest(context: Context): Result<List<BundledIdCardEntry>> = runCatching {
        context.assets.open(MANIFEST_ASSET_PATH).bufferedReader(Charsets.UTF_8).use { reader ->
            val entries = parseManifestJson(reader.readText())
            if (entries.isEmpty()) {
                error("बंडल की गई छात्र ID कार्ड फ़ाइल में कोई रिकॉर्ड नहीं मिला।")
            }
            entries
        }
    }

    fun hasCompletedAutoSync(context: Context, ownerId: String): Boolean {
        if (ownerId.isBlank()) return false
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString("$KEY_PREFIX_SYNCED_VERSION$ownerId", null) == ID_CARD_SYNC_VERSION
    }

    fun markAutoSyncCompleted(context: Context, ownerId: String) {
        if (ownerId.isBlank()) return
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString("$KEY_PREFIX_SYNCED_VERSION$ownerId", ID_CARD_SYNC_VERSION).apply()
    }

    /**
     * Loads the cropped passport JPEG from APK assets and returns Pair(photoBase64, photoThumbnailBase64).
     * Each asset JPEG is pre-cropped to 180x200 (~7 KB -> ~9.3 KB Base64), well within Firestore limits.
     */
    fun loadEncodedPhotoPair(context: Context, assetPath: String): Pair<String, String> {
        if (assetPath.isBlank()) return "" to ""
        return runCatching {
            val bytes = context.assets.open(assetPath).use { it.readBytes() }
            if (bytes.isEmpty()) return@runCatching "" to ""
            val fullBase64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
            val thumbBase64 = createCompactThumbnailBase64(bytes) ?: fullBase64
            fullBase64 to thumbBase64
        }.getOrDefault("" to "")
    }

    private fun createCompactThumbnailBase64(jpegBytes: ByteArray): String? = runCatching {
        val decoded = BitmapFactory.decodeByteArray(jpegBytes, 0, jpegBytes.size) ?: return null
        val thumbW = 96
        val thumbH = 108
        val scaled = Bitmap.createScaledBitmap(decoded, thumbW, thumbH, true)
        val out = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 70, out)
        if (scaled !== decoded) scaled.recycle()
        decoded.recycle()
        Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }.getOrNull()

    /**
     * Optimal greedy 1-to-1 matching between bundled ID card entries and existing [Student] records.
     * Handles Indian English transliteration differences, honorific prefixes (KU./MO./MOHD.),
     * space-collapsed names, masked mobiles (`97******07`), DOBs, and +1 session class promotion.
     */
    fun matchCardsToExistingStudents(
        cards: List<BundledIdCardEntry>,
        existingStudents: List<Student>
    ): Pair<List<StudentIdCardMatch>, List<BundledIdCardEntry>> {
        if (cards.isEmpty() || existingStudents.isEmpty()) {
            return emptyList<StudentIdCardMatch>() to cards
        }

        data class CandidateEdge(val score: Int, val cardIndex: Int, val studentIndex: Int)

        val candidates = ArrayList<CandidateEdge>(cards.size * 2)
        for (ci in cards.indices) {
            val card = cards[ci]
            for (si in existingStudents.indices) {
                val score = scoreMatch(card, existingStudents[si])
                if (score >= MIN_MATCH_SCORE) {
                    candidates.add(CandidateEdge(score, ci, si))
                }
            }
        }

        candidates.sortByDescending { it.score }

        val usedCards = HashSet<Int>(cards.size)
        val usedStudents = HashSet<Int>(cards.size)
        val matches = ArrayList<StudentIdCardMatch>(cards.size)

        for (edge in candidates) {
            if (edge.cardIndex !in usedCards && edge.studentIndex !in usedStudents) {
                usedCards.add(edge.cardIndex)
                usedStudents.add(edge.studentIndex)
                matches.add(
                    StudentIdCardMatch(
                        card = cards[edge.cardIndex],
                        existingStudent = existingStudents[edge.studentIndex],
                        confidenceScore = edge.score
                    )
                )
            }
        }

        val unmatched = cards.indices
            .filter { it !in usedCards }
            .map { cards[it] }

        return matches to unmatched
    }

    /**
     * Non-destructively merges verified ID card data + passport photo into an already-existing [Student].
     * Never deletes fields or downgrades a promoted student's class/section or fuller name.
     */
    fun mergeIdCardIntoStudent(
        existing: Student,
        card: BundledIdCardEntry,
        photoBase64: String,
        photoThumbnailBase64: String
    ): Student {
        val validCardMobile = sanitizeIndianMobile(card.mobileNumber)
        val existingMobileClean = existing.mobileNumber.trim()
        val existingMobileIsMissingOrMasked = existingMobileClean.isBlank() ||
            existingMobileClean.contains('*') ||
            existingMobileClean.count { it.isDigit() } < 10

        val mergedMobile: String
        val mergedAltMobile: String
        if (validCardMobile.isNotEmpty()) {
            if (existingMobileIsMissingOrMasked) {
                mergedMobile = validCardMobile
                mergedAltMobile = existing.alternateMobile
            } else {
                mergedMobile = existing.mobileNumber
                val existingDigits = existingMobileClean.filter { it.isDigit() }.takeLast(10)
                val altBlankOrMasked = existing.alternateMobile.isBlank() || existing.alternateMobile.contains('*')
                mergedAltMobile = if (existingDigits != validCardMobile && altBlankOrMasked) {
                    validCardMobile
                } else {
                    existing.alternateMobile
                }
            }
        } else {
            mergedMobile = existing.mobileNumber
            mergedAltMobile = existing.alternateMobile
        }

        val cardAddressClean = card.address.trim()
        val isSpecificVillage = cardAddressClean.isNotBlank() &&
            cardAddressClean.lowercase().replace(Regex("[^a-z0-9 ]"), " ")
                .replace(Regex("\\s+"), " ").trim() !in GENERIC_CITY_ADDRESSES

        val mergedVillage = if (existing.villageName.isBlank() && isSpecificVillage) {
            cardAddressClean
        } else {
            existing.villageName
        }

        val mergedAddress = if (existing.address.isBlank() && cardAddressClean.isNotBlank()) {
            cardAddressClean
        } else {
            existing.address
        }

        val mergedDob = if (existing.dateOfBirth.isBlank() && card.dateOfBirth.isNotBlank()) {
            card.dateOfBirth.trim()
        } else {
            existing.dateOfBirth
        }

        val mergedName = existing.name.ifBlank { card.name.trim() }
        val mergedFather = existing.fatherName.ifBlank { card.fatherName.trim() }
        val mergedClass = existing.className.ifBlank { card.idCardClass.trim() }
        val mergedSection = existing.section.ifBlank { card.idCardSection.trim().ifBlank { "A" } }

        val mergedPhoto = if (photoBase64.isNotBlank()) photoBase64 else existing.photoBase64
        val mergedThumb = if (photoThumbnailBase64.isNotBlank()) {
            photoThumbnailBase64
        } else if (photoBase64.isNotBlank()) {
            photoBase64
        } else {
            existing.photoThumbnailBase64
        }

        return existing.copy(
            name = mergedName,
            fatherName = mergedFather,
            className = mergedClass,
            section = mergedSection,
            dateOfBirth = mergedDob,
            mobileNumber = mergedMobile,
            alternateMobile = mergedAltMobile,
            villageName = mergedVillage,
            address = mergedAddress,
            photoBase64 = mergedPhoto,
            photoThumbnailBase64 = mergedThumb
        )
    }

    /**
     * Executes the end-to-end safe sync against live Cloud Firestore student records:
     * 1. Loads all 170 verified ID card records from `student_id_card_updates.json`.
     * 2. Fetches live existing students from Firestore.
     * 3. Matches cards 1-to-1 against existing students ONLY (never creates duplicate students).
     * 4. Encodes cropped passport portraits from `student_id_photos/` and merges non-destructively.
     * 5. Commits changed students in fast 25-document Firestore write batches.
     */
    suspend fun syncIdCardDataAndPhotosToExistingStudents(
        context: Context,
        repository: SchoolRepository,
        currentUserId: String,
        settings: SchoolSettings,
        actorRole: StaffRole,
        effectiveRoleOverride: StaffRole? = null,
        existingStudentsFallback: List<Student> = emptyList()
    ): Result<StudentIdCardSyncResult> = withContext(Dispatchers.IO) {
        runCatching {
            val ownerId = settings.ownerId.ifBlank { currentUserId }
            require(ownerId.isNotBlank()) { "स्कूल आईडी उपलब्ध नहीं है।" }

            val cards = loadManifest(context).getOrThrow()
            val liveStudents = repository.getStudentsForSchool(currentUserId, ownerId)
                .getOrElse { existingStudentsFallback }

            if (liveStudents.isEmpty()) {
                return@runCatching StudentIdCardSyncResult(
                    totalCards = cards.size,
                    matchedExistingStudents = 0,
                    updatedStudentsCount = 0,
                    photosAttachedCount = 0,
                    mobilesUpdatedCount = 0,
                    dobUpdatedCount = 0,
                    addressUpdatedCount = 0,
                    unmatchedCardIds = cards.map { it.cardId }
                )
            }

            val (matches, unmatched) = matchCardsToExistingStudents(cards, liveStudents)

            val updatesToApply = ArrayList<Pair<Student, Student>>(matches.size)
            var photosAttached = 0
            var mobilesUpdated = 0
            var dobUpdated = 0
            var addressUpdated = 0

            for (match in matches) {
                val (photoB64, thumbB64) = loadEncodedPhotoPair(context, match.card.photoAssetPath)
                val merged = mergeIdCardIntoStudent(
                    existing = match.existingStudent,
                    card = match.card,
                    photoBase64 = photoB64,
                    photoThumbnailBase64 = thumbB64
                )
                if (merged != match.existingStudent) {
                    updatesToApply.add(match.existingStudent to merged)
                    if (merged.photoBase64 != match.existingStudent.photoBase64 && merged.photoBase64.isNotBlank()) {
                        photosAttached++
                    }
                    if (merged.mobileNumber != match.existingStudent.mobileNumber ||
                        merged.alternateMobile != match.existingStudent.alternateMobile
                    ) {
                        mobilesUpdated++
                    }
                    if (merged.dateOfBirth != match.existingStudent.dateOfBirth) {
                        dobUpdated++
                    }
                    if (merged.address != match.existingStudent.address ||
                        merged.villageName != match.existingStudent.villageName
                    ) {
                        addressUpdated++
                    }
                }
            }

            val snapshotMeta = if (updatesToApply.isNotEmpty()) {
                StudentBackupSnapshotStore.createSnapshot(
                    context = context,
                    students = liveStudents,
                    sourceLabel = "Pre-IDCard-Photo-Sync ($MANIFEST_ASSET_PATH)"
                ).getOrNull()
            } else {
                null
            }

            // Commit in compact 25-student chunks so photo Base64 payloads stay tiny (~320 KB/batch)
            var totalUpdatedApplied = 0
            for (chunk in updatesToApply.chunked(PHOTO_BATCH_CHUNK_SIZE)) {
                val (applied, _) = repository.reconcileStudentsBatch(
                    updates = chunk,
                    additions = emptyList(),
                    ownerId = ownerId,
                    authorizedUids = settings.authorizedUids,
                    effectiveRoleOverride = effectiveRoleOverride
                ).getOrThrow()
                totalUpdatedApplied += applied
            }

            if (totalUpdatedApplied > 0) {
                val details = "Student ID Card Data & Photo Sync ($MANIFEST_ASSET_PATH): " +
                    "Matched=${matches.size}/${cards.size}, Updated=$totalUpdatedApplied, " +
                    "Photos=$photosAttached, Mobiles=$mobilesUpdated, DOB=$dobUpdated, Address=$addressUpdated" +
                    if (snapshotMeta != null) " | Backup=${snapshotMeta.fileName}" else ""
                repository.writeAuditEntry(
                    ownerId = ownerId,
                    action = AuditLogAction.STUDENT_RECONCILIATION,
                    actorRole = actorRole,
                    targetUid = ownerId,
                    targetName = MANIFEST_ASSET_PATH,
                    details = details
                )
            }

            markAutoSyncCompleted(context, ownerId)

            StudentIdCardSyncResult(
                totalCards = cards.size,
                matchedExistingStudents = matches.size,
                updatedStudentsCount = totalUpdatedApplied,
                photosAttachedCount = photosAttached,
                mobilesUpdatedCount = mobilesUpdated,
                dobUpdatedCount = dobUpdated,
                addressUpdatedCount = addressUpdated,
                unmatchedCardIds = unmatched.map { it.cardId },
                backupSnapshotFileName = snapshotMeta?.fileName.orEmpty()
            )
        }
    }

    internal fun scoreMatch(card: BundledIdCardEntry, student: Student): Int {
        val cToks = cleanNameTokens(card.name)
        val sToks = cleanNameTokens(student.name)
        val cFull = cToks.joinToString(" ")
        val sFull = sToks.joinToString(" ")
        val cPh = phoneticNormalize(cFull)
        val sPh = phoneticNormalize(sFull)
        val cNs = cPh.replace(" ", "")
        val sNs = sPh.replace(" ", "")
        val cFn = if (cToks.isNotEmpty()) phoneticNormalize(cToks[0]) else ""
        val sFn = if (sToks.isNotEmpty()) phoneticNormalize(sToks[0]) else ""

        val nameScore = when {
            cFull.isNotEmpty() && cFull == sFull -> 52
            cPh.isNotEmpty() && cPh == sPh -> 48
            cNs.length >= 4 && cNs == sNs -> 46
            cNs.length >= 5 && sNs.length >= 5 && (sNs.startsWith(cNs) || cNs.startsWith(sNs)) -> 42
            cFn.length >= 3 && cFn == sFn -> 34
            cFn.length >= 4 && sFn.length >= 4 && levenshtein(cFn, sFn) <= 1 -> 26
            cPh.length >= 5 && sPh.length >= 5 && levenshtein(cPh, sPh) <= 2 -> 24
            else -> 0
        }
        if (nameScore < 24) return -1

        val cfToks = cleanNameTokens(card.fatherName)
        val sfToks = cleanNameTokens(student.fatherName)
        val cfPh = phoneticNormalize(cfToks.joinToString(" "))
        val sfPh = phoneticNormalize(sfToks.joinToString(" "))
        val cfNs = cfPh.replace(" ", "")
        val sfNs = sfPh.replace(" ", "")
        val cfFn = if (cfToks.isNotEmpty()) phoneticNormalize(cfToks[0]) else ""
        val sfFn = if (sfToks.isNotEmpty()) phoneticNormalize(sfToks[0]) else ""

        val fatherScore = when {
            cfPh.isNotEmpty() && cfPh == sfPh -> 42
            cfNs.isNotEmpty() && cfNs == sfNs -> 40
            cfNs.length >= 5 && sfNs.length >= 5 && (sfNs.startsWith(cfNs) || cfNs.startsWith(sfNs)) -> 34
            cfFn.length >= 3 && cfFn == sfFn -> 28
            cfFn.length >= 4 && sfFn.length >= 4 && levenshtein(cfFn, sfFn) <= 1 -> 20
            else -> 0
        }

        val cDob = normalizeDob(card.dateOfBirth)
        val sDob = normalizeDob(student.dateOfBirth)
        val dobScore = when {
            cDob.isNotEmpty() && sDob.isNotEmpty() && cDob == sDob -> 36
            cDob.length == 10 && sDob.length == 10 &&
                cDob.takeLast(4) == sDob.takeLast(4) &&
                (cDob.take(2) == sDob.take(2) || cDob.substring(3, 5) == sDob.substring(3, 5)) -> 12
            else -> 0
        }

        val mobScore = if (
            mobileMatches(card.mobileNumber, student.mobileNumber) ||
            mobileMatches(card.mobileNumber, student.alternateMobile)
        ) 26 else 0

        val cCls = card.idCardClass.trim().toIntOrNull()
        val sCls = student.className.trim().toIntOrNull()
        val classScore = if (cCls != null && sCls != null) {
            val diff = sCls - cCls
            when {
                diff == 0 || diff == 1 -> 14
                diff == -1 -> 4
                else -> -20
            }
        } else {
            0
        }

        val secondaryConfirmations =
            (if (fatherScore >= 20) 1 else 0) +
                (if (dobScore >= 36) 1 else 0) +
                (if (mobScore >= 26) 1 else 0)
        if (secondaryConfirmations == 0) return -1

        // Sibling confusion guard: same father & mobile, but different first name and different DOB
        if (fatherScore >= 20 && nameScore < 26 && dobScore < 36) return -1

        return nameScore + fatherScore + dobScore + mobScore + classScore
    }

    internal fun cleanNameTokens(raw: String): List<String> {
        val cleaned = raw.lowercase()
            .replace(Regex("[^a-z0-9 ]"), " ")
            .trim()
        val tokens = cleaned.split(Regex("\\s+")).filter { it.isNotBlank() }.toMutableList()
        while (tokens.size > 1 && tokens.first() in LEADING_HONORIFICS) {
            tokens.removeAt(0)
        }
        return tokens
    }

    internal fun phoneticNormalize(raw: String): String {
        var s = raw.lowercase()
            .replace(Regex("[^a-z0-9 ]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        val replacements = listOf(
            "ee" to "i", "oo" to "u", "aa" to "a",
            "ai" to "e", "ay" to "e", "ey" to "e",
            "ph" to "f", "w" to "v", "sh" to "s",
            "th" to "t", "dh" to "d", "bh" to "b",
            "gh" to "g", "kh" to "k", "chh" to "ch",
            "y" to "i", "z" to "j"
        )
        for ((from, to) in replacements) {
            s = s.replace(from, to)
        }
        val sb = StringBuilder(s.length)
        var prev = '\u0000'
        for (ch in s) {
            if (ch != prev) {
                sb.append(ch)
                prev = ch
            }
        }
        return sb.toString()
    }

    internal fun mobileMatches(cardMobile: String, studentMobile: String): Boolean {
        val digits = cardMobile.filter { it.isDigit() }
        val target = studentMobile.trim()
        if (digits.length < 9 || target.isBlank()) return false
        if (target.contains('*')) {
            val parts = target.split('*')
            val prefix = parts.firstOrNull().orEmpty().filter { it.isDigit() }
            val suffix = parts.lastOrNull().orEmpty().filter { it.isDigit() }
            if (prefix.isEmpty() && suffix.isEmpty()) return false
            return digits.length >= prefix.length + suffix.length &&
                digits.startsWith(prefix) &&
                digits.endsWith(suffix)
        }
        val targetDigits = target.filter { it.isDigit() }
        return targetDigits.length >= 9 && digits.takeLast(9) == targetDigits.takeLast(9)
    }

    internal fun sanitizeIndianMobile(raw: String): String {
        val digits = raw.filter { it.isDigit() }
        return if (digits.length == 10 && digits[0] in '6'..'9') digits else ""
    }

    private fun normalizeDob(raw: String): String {
        val cleaned = raw.trim().replace('/', '-').replace('.', '-')
        val parts = cleaned.split('-').filter { it.isNotBlank() }
        if (parts.size != 3) return cleaned
        // Support both DD-MM-YYYY and YYYY-MM-DD
        return if (parts[0].length == 4) {
            "${parts[2].padStart(2, '0')}-${parts[1].padStart(2, '0')}-${parts[0]}"
        } else {
            "${parts[0].padStart(2, '0')}-${parts[1].padStart(2, '0')}-${parts[2]}"
        }
    }

    private fun levenshtein(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length
        var prev = IntArray(b.length + 1) { it }
        var curr = IntArray(b.length + 1)
        for (i in 1..a.length) {
            curr[0] = i
            val ca = a[i - 1]
            for (j in 1..b.length) {
                val cost = if (ca == b[j - 1]) 0 else 1
                curr[j] = minOf(
                    prev[j] + 1,
                    curr[j - 1] + 1,
                    prev[j - 1] + cost
                )
            }
            val tmp = prev
            prev = curr
            curr = tmp
        }
        return prev[b.length]
    }
}
