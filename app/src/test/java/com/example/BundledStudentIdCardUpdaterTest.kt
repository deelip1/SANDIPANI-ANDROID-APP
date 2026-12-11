package com.example

import com.example.data.model.Student
import com.example.util.BundledIdCardEntry
import com.example.util.BundledStudentIdCardUpdater
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class BundledStudentIdCardUpdaterTest {

    private fun resolveAssetsDir(): File {
        val candidates = listOf(
            File("src/main/assets"),
            File("app/src/main/assets")
        )
        return candidates.first { it.exists() && it.isDirectory }
    }

    @Test
    fun manifestContainsAll170UniqueEntriesWithExistingCompactPhotoAssets() {
        val assetsDir = resolveAssetsDir()
        val manifestFile = File(assetsDir, BundledStudentIdCardUpdater.MANIFEST_ASSET_PATH)
        assertTrue("Manifest JSON must exist", manifestFile.exists())

        val entries = BundledStudentIdCardUpdater.parseManifestJson(manifestFile.readText(Charsets.UTF_8))
        assertEquals("Expected exactly 170 unique canonical ID card entries", 170, entries.size)
        assertEquals("All cardIds must be unique", 170, entries.map { it.cardId }.distinct().size)

        for (entry in entries) {
            assertTrue("Name blank for ${entry.cardId}", entry.name.isNotBlank())
            assertTrue("Photo asset path blank for ${entry.cardId}", entry.photoAssetPath.isNotBlank())
            val photoFile = File(assetsDir, entry.photoAssetPath)
            assertTrue("Photo JPEG missing for ${entry.cardId}: ${photoFile.path}", photoFile.exists())
            assertTrue("Photo JPEG empty for ${entry.cardId}", photoFile.length() > 1_000L)
            assertTrue("Photo JPEG too large for Firestore doc safety (${entry.cardId}): ${photoFile.length()}", photoFile.length() < 30_000L)
        }
    }

    @Test
    fun matcherDisambiguatesDuplicateFirstNamesAndHandlesTransliteration() {
        val cards = listOf(
            BundledIdCardEntry(
                cardId = "P01-R1-L",
                name = "TANVEE SONI",
                fatherName = "CHETAN SONI",
                idCardClass = "8",
                dateOfBirth = "19-09-2012",
                mobileNumber = "9731775407",
                address = "SHAJAPUR (M.P.)",
                photoAssetPath = "student_id_photos/p01_r1_l.jpg"
            ),
            BundledIdCardEntry(
                cardId = "P01-R4-R",
                name = "DISHA",
                fatherName = "GANESH",
                idCardClass = "8",
                dateOfBirth = "23-08-2010",
                mobileNumber = "97521051552",
                address = "SHAJAPUR (M.P.)",
                photoAssetPath = "student_id_photos/p01_r4_r.jpg"
            ),
            BundledIdCardEntry(
                cardId = "P01-R5-R",
                name = "DISHA",
                fatherName = "JAGDISH",
                idCardClass = "8",
                dateOfBirth = "12-04-2013",
                mobileNumber = "8641031822",
                address = "SHAJAPUR (M.P.)",
                photoAssetPath = "student_id_photos/p01_r5_r.jpg"
            ),
            BundledIdCardEntry(
                cardId = "P06-R1-L",
                name = "MAHAK SONI",
                fatherName = "BRAJESH SONI",
                idCardClass = "7",
                dateOfBirth = "25-02-2013",
                mobileNumber = "9926565887",
                address = "SHAJAPUR (M.P.)",
                photoAssetPath = "student_id_photos/p06_r1_l.jpg"
            ),
            BundledIdCardEntry(
                cardId = "P14-R5-L",
                name = "VEDIKA GAWALI",
                fatherName = "CHANDAN GAWALI",
                idCardClass = "7",
                idCardSection = "A",
                dateOfBirth = "23-07-2014",
                mobileNumber = "8109762313",
                address = "SHAJAPUR (M.P.)",
                photoAssetPath = "student_id_photos/p14_r5_l.jpg"
            ),
            BundledIdCardEntry(
                cardId = "P16-R5-L",
                name = "MO UMAR FARUKH",
                fatherName = "AASIF ALI",
                idCardClass = "7",
                idCardSection = "A",
                dateOfBirth = "02-06-2014",
                mobileNumber = "9343604537",
                address = "SHAJAPUR (M.P.)",
                photoAssetPath = "student_id_photos/p16_r5_l.jpg"
            )
        )

        val existing = listOf(
            Student(id = "stu_tanvi", name = "TANVI SONI", fatherName = "CHETAN SONI", className = "9", section = "B", dateOfBirth = "19-09-2012", mobileNumber = "97******07"),
            Student(id = "stu_disha_g", name = "DISHA GAWALI", fatherName = "GANESH GAWALI", className = "9", section = "B", dateOfBirth = "23-08-2010", mobileNumber = "97******52"),
            Student(id = "stu_disha_j", name = "DISHA GAWALI", fatherName = "JAGDISH GAWLI", className = "9", section = "C", dateOfBirth = "12-04-2013", mobileNumber = "86******22"),
            Student(id = "stu_mahak", name = "KU. MAHAK SONI", fatherName = "BRAJESH SONI", className = "8", section = "A", dateOfBirth = "25-02-2013", mobileNumber = "99******87"),
            Student(id = "stu_vedika", name = "VAIDIKA GAWLI", fatherName = "CHANDAN GAVALI", className = "7", section = "A", dateOfBirth = "23-07-2014", mobileNumber = "62******52"),
            Student(id = "stu_umar", name = "MOHAMMAD UMAR FARUKH ALI", fatherName = "AASIF ALI", className = "7", section = "A", dateOfBirth = "20-06-2014", mobileNumber = "96******66"),
            // Sibling trap: same father & mobile as Tanvi, different child
            Student(id = "stu_sibling", name = "ROHAN SONI", fatherName = "CHETAN SONI", className = "6", section = "A", dateOfBirth = "11-02-2015", mobileNumber = "97******07")
        )

        val (matches, unmatched) = BundledStudentIdCardUpdater.matchCardsToExistingStudents(cards, existing)
        assertEquals(6, matches.size)
        assertTrue(unmatched.isEmpty())

        val mapByCard = matches.associate { it.card.cardId to it.existingStudent.id }
        assertEquals("stu_tanvi", mapByCard["P01-R1-L"])
        assertEquals("stu_disha_g", mapByCard["P01-R4-R"])
        assertEquals("stu_disha_j", mapByCard["P01-R5-R"])
        assertEquals("stu_mahak", mapByCard["P06-R1-L"])
        assertEquals("stu_vedika", mapByCard["P14-R5-L"])
        assertEquals("stu_umar", mapByCard["P16-R5-L"])
    }

    @Test
    fun mergePreservesPromotedClassAndUpgradesMaskedMobileAndPhoto() {
        val existing = Student(
            id = "doc_101",
            ownerId = "school_owner",
            scholarNo = "1234/26",
            rollNo = "14",
            name = "TANVI SONI",
            fatherName = "CHETAN SONI",
            className = "9",
            section = "B",
            dateOfBirth = "",
            mobileNumber = "97******07",
            villageName = "",
            address = "",
            samagraId = "102938475"
        )
        val card = BundledIdCardEntry(
            cardId = "P01-R1-L",
            name = "TANVEE SONI",
            fatherName = "CHETAN SONI",
            idCardClass = "8",
            dateOfBirth = "19-09-2012",
            mobileNumber = "9731775407",
            address = "PANVADI",
            photoAssetPath = "student_id_photos/p01_r1_l.jpg"
        )

        val merged = BundledStudentIdCardUpdater.mergeIdCardIntoStudent(
            existing = existing,
            card = card,
            photoBase64 = "FAKE_FULL_PHOTO_B64",
            photoThumbnailBase64 = "FAKE_THUMB_B64"
        )

        assertEquals("doc_101", merged.id)
        assertEquals("9", merged.className) // Never downgraded back to 8!
        assertEquals("B", merged.section)
        assertEquals("TANVI SONI", merged.name) // Preserves fuller/canonical existing name
        assertEquals("102938475", merged.samagraId)
        assertEquals("19-09-2012", merged.dateOfBirth) // Filled blank DOB
        assertEquals("9731775407", merged.mobileNumber) // Upgraded masked mobile to real 10-digit mobile
        assertEquals("PANVADI", merged.villageName) // Filled village from card
        assertEquals("PANVADI", merged.address) // Filled blank address
        assertEquals("FAKE_FULL_PHOTO_B64", merged.photoBase64)
        assertEquals("FAKE_THUMB_B64", merged.photoThumbnailBase64)
    }
}
