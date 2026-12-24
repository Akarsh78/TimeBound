package com.example.data.security

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Patterns
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.UUID
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

object SecurityUtils {

    private const val MAX_FILE_SIZE_BYTES = 5L * 1024L * 1024L // 5 MB
    private const val PBKDF2_PREFIX = "pbkdf2_sha256$"
    private const val PBKDF2_ITERATIONS = 10_000
    private const val PBKDF2_KEY_BITS = 256
    private val ALLOWED_MIME_TYPES = setOf("image/jpeg", "image/jpg", "image/png", "image/webp")
    private val VEHICLE_REG_REGEX = Regex("^[A-Z]{2}[0-9]{1,2}[A-Z]{0,3}[0-9]{4}$")
    private val INDIAN_MOBILE_REGEX = Regex("^[6-9][0-9]{9}$")
    private val GST_NUMBER_REGEX = Regex("^[0-9]{2}[A-Z]{5}[0-9]{4}[A-Z]{1}[1-9A-Z]{1}Z[0-9A-Z]{1}$")
    private val SAFE_PREFIX_REGEX = Regex("[^a-z0-9_]")

    fun generateSalt(): String {
        val salt = ByteArray(16)
        SecureRandom().nextBytes(salt)
        return salt.joinToString("") { "%02x".format(it) }
    }

    fun generateRandomSecret(): String {
        val bytes = ByteArray(24)
        SecureRandom().nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun hashPassword(password: String, salt: String): String {
        val spec = PBEKeySpec(
            password.toCharArray(),
            salt.toByteArray(Charsets.UTF_8),
            PBKDF2_ITERATIONS,
            PBKDF2_KEY_BITS
        )
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val derived = factory.generateSecret(spec).encoded
        spec.clearPassword()
        return PBKDF2_PREFIX + derived.joinToString("") { "%02x".format(it) }
    }

    private fun legacySha256(password: String, salt: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val bytes = digest.digest("$salt:$password".toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun verifyPassword(password: String, salt: String, expectedHash: String): Boolean {
        val actualHash = if (expectedHash.startsWith(PBKDF2_PREFIX)) {
            hashPassword(password, salt)
        } else {
            legacySha256(password, salt)
        }
        return MessageDigest.isEqual(
            actualHash.toByteArray(Charsets.UTF_8),
            expectedHash.toByteArray(Charsets.UTF_8)
        )
    }

    fun isValidMobile(mobile: String): Boolean = INDIAN_MOBILE_REGEX.matches(mobile.trim())

    fun isValidEmail(email: String): Boolean =
        email.isNotBlank() && Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches()

    fun normalizeGst(gst: String): String =
        gst.replace(Regex("[\\s-]"), "").uppercase()

    fun isValidGstNumber(gst: String): Boolean =
        GST_NUMBER_REGEX.matches(normalizeGst(gst))

    fun isValidVehicleNumber(regNo: String): Boolean {
        val normalized = regNo.replace(Regex("[\\s-]"), "").uppercase()
        return VEHICLE_REG_REGEX.matches(normalized)
    }

    fun normalizeVehicleNumber(regNo: String): String =
        regNo.replace(Regex("[\\s-]"), "").uppercase()

    fun maskMobile(mobile: String): String {
        val clean = mobile.trim()
        return if (clean.length >= 10) "XXXXXX${clean.takeLast(4)}" else clean
    }

    fun copyToPrivateStorage(
        context: Context,
        uri: Uri,
        docType: String
    ): Result<SavedDocumentFile> {
        return runCatching {
            val resolver = context.contentResolver
            val mimeType = resolver.getType(uri)?.lowercase() ?: "image/jpeg"
            if (mimeType !in ALLOWED_MIME_TYPES) {
                throw IllegalArgumentException("Unsupported format. Upload JPG, PNG, or WEBP only.")
            }

            val privateDir = File(context.filesDir, "private_docs").apply {
                if (!exists()) mkdirs()
            }
            val extension = when (mimeType) {
                "image/png" -> "png"
                "image/webp" -> "webp"
                else -> "jpg"
            }
            val safeDocType = docType.lowercase().replace(SAFE_PREFIX_REGEX, "_").ifBlank { "doc" }
            val fileName = "${safeDocType}_${UUID.randomUUID().toString().take(8)}.$extension"
            val destFile = File(privateDir, fileName)
            val privateRoot = privateDir.canonicalPath + File.separator
            if (!destFile.canonicalPath.startsWith(privateRoot)) {
                throw SecurityException("Invalid destination file path.")
            }

            var totalBytes = 0L
            resolver.openInputStream(uri)?.use { input ->
                FileOutputStream(destFile).use { output ->
                    val buffer = ByteArray(8192)
                    var read: Int
                    while (input.read(buffer).also { read = it } != -1) {
                        totalBytes += read
                        if (totalBytes > MAX_FILE_SIZE_BYTES) {
                            destFile.delete()
                            throw IllegalArgumentException("File exceeds 5 MB limit. Please upload a smaller image.")
                        }
                        output.write(buffer, 0, read)
                    }
                }
            } ?: throw IllegalStateException("Unable to read selected image file.")

            if (totalBytes <= 0L) {
                destFile.delete()
                throw IllegalArgumentException("Selected file is empty. Please choose a valid image.")
            }

            // Reject spoofed non-image files by checking image header dimensions
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(destFile.absolutePath, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                destFile.delete()
                throw IllegalArgumentException("File is not a valid image. Upload JPG, PNG, or WEBP only.")
            }

            SavedDocumentFile(
                localPath = destFile.absolutePath,
                fileName = fileName,
                mimeType = mimeType,
                sizeBytes = totalBytes
            )
        }
    }

    fun createCameraTempFile(context: Context, prefix: String): File {
        val dir = File(context.cacheDir, "camera").apply {
            if (!exists()) mkdirs()
        }
        return File(dir, "${prefix}_${System.currentTimeMillis()}.jpg")
    }

    fun generateApplicationReference(): String {
        val randomPart = UUID.randomUUID().toString().replace("-", "").take(6).uppercase()
        return "TB-DRV-$randomPart"
    }

    fun generateBookingReference(): String {
        val randomPart = UUID.randomUUID().toString().replace("-", "").take(6).uppercase()
        return "TB-FTL-$randomPart"
    }
}

data class SavedDocumentFile(
    val localPath: String,
    val fileName: String,
    val mimeType: String,
    val sizeBytes: Long
)
