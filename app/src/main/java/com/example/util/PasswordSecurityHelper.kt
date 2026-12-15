package com.example.util

import com.example.data.model.StaffRole
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

data class PasswordHashResult(
    val saltHex: String,
    val hashHex: String
)

enum class PasswordStrengthLevel(val hindiLabel: String, val englishLabel: String) {
    WEAK("कमज़ोर (Weak)", "Weak"),
    MEDIUM("मध्यम (Medium)", "Medium"),
    STRONG("मजबूत (Strong)", "Strong")
}

data class PasswordValidationResult(
    val isValid: Boolean,
    val level: PasswordStrengthLevel,
    val message: String
)

/**
 * Cryptographic password hashing & verification utility using PBKDF2-HMAC-SHA256
 * with cryptographically random 128-bit salts and constant-time comparison.
 * Passwords are NEVER stored or logged in plaintext in Firestore.
 */
object PasswordSecurityHelper {

    private const val ALGORITHM = "PBKDF2WithHmacSHA256"
    private const val ITERATIONS = 100_000
    private const val KEY_LENGTH_BITS = 256
    private const val SALT_BYTES = 16
    private const val MIN_PASSWORD_LENGTH = 8
    private const val MAX_PASSWORD_LENGTH = 72

    private val secureRandom = SecureRandom()

    private const val UPPER = "ABCDEFGHJKLMNPQRSTUVWXYZ"
    private const val LOWER = "abcdefghjkmnpqrstuvwxyz"
    private const val DIGITS = "23456789"
    private const val SYMBOLS = "@#\$%&*!"
    private const val ALL_CHARS = UPPER + LOWER + DIGITS + SYMBOLS

    fun hashPassword(plainPassword: String): PasswordHashResult {
        require(plainPassword.length in MIN_PASSWORD_LENGTH..MAX_PASSWORD_LENGTH) {
            "पासवर्ड कम से कम $MIN_PASSWORD_LENGTH अक्षरों का होना चाहिए।"
        }
        val salt = ByteArray(SALT_BYTES).also { secureRandom.nextBytes(it) }
        val derived = deriveKey(plainPassword.toCharArray(), salt)
        return PasswordHashResult(
            saltHex = bytesToHex(salt),
            hashHex = bytesToHex(derived)
        )
    }

    fun verifyPassword(
        plainPassword: String,
        saltHex: String,
        expectedHashHex: String
    ): Boolean {
        if (plainPassword.isEmpty() || saltHex.isBlank() || expectedHashHex.isBlank()) return false
        val salt = hexToBytes(saltHex) ?: return false
        val expectedHash = hexToBytes(expectedHashHex) ?: return false
        if (salt.size < 8 || expectedHash.size < 16) return false
        val computedHash = deriveKey(plainPassword.toCharArray(), salt)
        return MessageDigest.isEqual(computedHash, expectedHash)
    }

    fun validatePasswordStrength(password: String): PasswordValidationResult {
        if (password.length < MIN_PASSWORD_LENGTH) {
            return PasswordValidationResult(
                isValid = false,
                level = PasswordStrengthLevel.WEAK,
                message = "पासवर्ड कम से कम $MIN_PASSWORD_LENGTH अक्षरों का होना चाहिए।"
            )
        }
        if (password.length > MAX_PASSWORD_LENGTH) {
            return PasswordValidationResult(
                isValid = false,
                level = PasswordStrengthLevel.WEAK,
                message = "पासवर्ड अधिकतम $MAX_PASSWORD_LENGTH अक्षरों का हो सकता है।"
            )
        }
        val hasLetter = password.any { it.isLetter() }
        val hasDigit = password.any { it.isDigit() }
        val hasUpper = password.any { it.isUpperCase() }
        val hasLower = password.any { it.isLowerCase() }
        val hasSpecial = password.any { !it.isLetterOrDigit() }

        if (!hasLetter || !hasDigit) {
            return PasswordValidationResult(
                isValid = false,
                level = PasswordStrengthLevel.WEAK,
                message = "पासवर्ड में कम से कम एक अक्षर (A-Z / a-z) और एक अंक (0-9) आवश्यक है।"
            )
        }

        val score = listOf(
            password.length >= 10,
            hasUpper && hasLower,
            hasDigit,
            hasSpecial
        ).count { it }

        return if (score >= 3) {
            PasswordValidationResult(
                isValid = true,
                level = PasswordStrengthLevel.STRONG,
                message = "मजबूत पासवर्ड — PBKDF2-SHA256 एन्क्रिप्शन के साथ सुरक्षित होगा।"
            )
        } else {
            PasswordValidationResult(
                isValid = true,
                level = PasswordStrengthLevel.MEDIUM,
                message = "मान्य पासवर्ड — और मजबूती के लिए बड़ा अक्षर व चिह्न (@#\$) जोड़ सकते हैं।"
            )
        }
    }

    fun generateSecurePassword(length: Int = 10): String {
        val targetLen = length.coerceIn(8, 24)
        val chars = mutableListOf<Char>()
        chars.add(UPPER[secureRandom.nextInt(UPPER.length)])
        chars.add(LOWER[secureRandom.nextInt(LOWER.length)])
        chars.add(DIGITS[secureRandom.nextInt(DIGITS.length)])
        chars.add(SYMBOLS[secureRandom.nextInt(SYMBOLS.length)])
        while (chars.size < targetLen) {
            chars.add(ALL_CHARS[secureRandom.nextInt(ALL_CHARS.length)])
        }
        for (i in chars.lastIndex downTo 1) {
            val swapIdx = secureRandom.nextInt(i + 1)
            val tmp = chars[i]
            chars[i] = chars[swapIdx]
            chars[swapIdx] = tmp
        }
        return chars.joinToString("")
    }

    fun normalizeUserId(raw: String): String =
        raw.trim()
            .uppercase()
            .replace(Regex("[^A-Z0-9_\\-]"), "")
            .take(32)

    fun isValidUserId(raw: String): Boolean {
        val normalized = normalizeUserId(raw)
        return normalized.length in 4..32 && normalized.matches(Regex("^[A-Z0-9][A-Z0-9_\\-]{3,31}$"))
    }

    fun generateUniqueUserId(role: StaffRole, existingIds: Set<String>): String {
        val prefix = rolePrefix(role)
        val normalizedExisting = existingIds.map { it.trim().uppercase() }.toSet()
        // Try sequential readable IDs first (e.g. TCH-1001, TCH-1002...)
        for (seq in 1001..1999) {
            val candidate = "$prefix-$seq"
            if (candidate !in normalizedExisting) return candidate
        }
        // Fallback to cryptographically random 4-digit suffix
        repeat(50) {
            val randomNum = 2000 + secureRandom.nextInt(7999)
            val candidate = "$prefix-$randomNum"
            if (candidate !in normalizedExisting) return candidate
        }
        return "$prefix-${System.currentTimeMillis() % 100000}"
    }

    fun rolePrefix(role: StaffRole): String = when (role) {
        StaffRole.SUPER_ADMIN -> "SUP"
        StaffRole.PRINCIPAL -> "PRN"
        StaffRole.VICE_PRINCIPAL -> "VPN"
        StaffRole.WING_INCHARGE -> "WIC"
        StaffRole.COUNSELOR -> "CNS"
        StaffRole.ADMIN -> "ADM"
        StaffRole.CLASS_TEACHER -> "CTR"
        StaffRole.TEACHER -> "TCH"
        StaffRole.COMPUTER_OPERATOR -> "COP"
        StaffRole.REPORT_VIEWER -> "RPV"
        StaffRole.BUS_STAFF -> "BST"
        StaffRole.BUS_INCHARGE -> "BUS"
        StaffRole.DRIVER -> "DRV"
        StaffRole.CONDUCTOR -> "CND"
        StaffRole.STAFF -> "STF"
        StaffRole.STUDENT -> "STU"
        StaffRole.PARENT -> "PRT"
    }

    private fun deriveKey(password: CharArray, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(password, salt, ITERATIONS, KEY_LENGTH_BITS)
        return try {
            val factory = SecretKeyFactory.getInstance(ALGORITHM)
            factory.generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    private fun bytesToHex(bytes: ByteArray): String {
        val hexChars = "0123456789abcdef"
        val sb = StringBuilder(bytes.size * 2)
        for (b in bytes) {
            val v = b.toInt() and 0xFF
            sb.append(hexChars[v ushr 4])
            sb.append(hexChars[v and 0x0F])
        }
        return sb.toString()
    }

    private fun hexToBytes(hex: String): ByteArray? {
        val cleaned = hex.trim()
        if (cleaned.length % 2 != 0 || cleaned.isEmpty()) return null
        val out = ByteArray(cleaned.length / 2)
        for (i in out.indices) {
            val hi = Character.digit(cleaned[i * 2], 16)
            val lo = Character.digit(cleaned[i * 2 + 1], 16)
            if (hi == -1 || lo == -1) return null
            out[i] = ((hi shl 4) or lo).toByte()
        }
        return out
    }
}
