package co.optable.sdk.core

import android.util.Log
import androidx.core.net.toUri
import co.optable.sdk.OptableIdentifier
import java.security.MessageDigest
import java.util.*
import kotlin.math.abs

/**
 * Utility object responsible for encoding raw identifiers into Optable EIDs.
 */
internal class IdentifiersEncoder {

    companion object {
        private const val EMAIL = "e"
        private const val PHONE = "p"
        private const val POSTAL = "z"
        private const val IPV4 = "i4"
        private const val IPV6 = "i6"
        private const val IDFA = "a"
        private const val GAID = "g"
        private const val RIDA = "r"
        private const val TIFA = "s"
        private const val AFAI = "f"
        private const val NETID = "n"
        private const val ID5 = "id5"
        private const val UTIQ = "utiq"
        private const val VID = "v"
        private const val CUSTOM = "c"
    }


    /**
     * @param googleAdId The device's GAID, added first when not null.
     */
    fun encode(identifiers: List<OptableIdentifier>, googleAdId: String? = null): List<String> {
        val result = mutableListOf<String>()

        if (googleAdId != null) {
            result.addIfNotNull(GAID, googleAdId, ::normalizeDeviceId)
        }

        for (identifier in identifiers) {
            result.addEncoded(identifier, googleAdId)
        }


        return result
    }

    private fun MutableList<String>.addEncoded(identifier: OptableIdentifier, googleAdId: String?) {
        when (identifier) {
            is OptableIdentifier.Email -> addHashed(EMAIL, identifier.value)
            is OptableIdentifier.PhoneNumber -> addHashed(PHONE, identifier.value)
            is OptableIdentifier.Hem -> addIfValidHash(EMAIL, identifier.value)
            is OptableIdentifier.HashedPhoneNumber -> addIfValidHash(PHONE, identifier.value)
            is OptableIdentifier.PostalCode -> addIfNotNull(POSTAL, identifier.value, ::normalize)
            is OptableIdentifier.IPv4 -> addIfNotNull(IPV4, identifier.value, ::removeWhitespaces)
            is OptableIdentifier.IPv6 -> addIfNotNull(IPV6, identifier.value, ::normalize)
            is OptableIdentifier.AppleIdfa -> addIfNotNull(IDFA, identifier.value, ::normalizeDeviceId)
            is OptableIdentifier.RokuRida -> addIfNotNull(RIDA, identifier.value, ::normalizeDeviceId)
            is OptableIdentifier.SamsungTifa -> addIfNotNull(TIFA, identifier.value, ::normalizeDeviceId)
            is OptableIdentifier.AmazonFireAfai -> addIfNotNull(AFAI, identifier.value, ::normalizeDeviceId)
            is OptableIdentifier.NetId -> addIfNotNull(NETID, identifier.value, ::removeWhitespaces)
            is OptableIdentifier.ID5 -> addIfNotNull(ID5, identifier.value, ::removeWhitespaces)
            is OptableIdentifier.Utiq -> addIfNotNull(UTIQ, identifier.value, ::normalize)
            is OptableIdentifier.OptableVID -> addIfNotNull(VID, identifier.value, ::removeWhitespaces)

            is OptableIdentifier.GoogleGaid -> {
                if (normalize(googleAdId ?: "") == normalize(identifier.value)) {
                    return
                }
                addIfNotNull(GAID, identifier.value, ::normalizeDeviceId)
            }

            is OptableIdentifier.Custom -> {
                val index = identifier.index
                val key = if (index == null || index == 0) CUSTOM else "$CUSTOM${abs(index)}"
                addIfNotNull(key, identifier.value, ::trim)
            }

            is OptableIdentifier.Raw -> {
                if (!isWellFormedRaw(identifier.value)) return

                val type = identifier.value.substringBefore(':').trim().lowercase(Locale.ROOT)
                val value = identifier.value.substringAfter(':')
                val known = knownIdentifier(type, value)
                if (known != null) {
                    addEncoded(known, googleAdId)
                } else {
                    add("$type:$value")
                }
            }
        }
    }

    /**
     * Returns the typed identifier for a known Raw type, so that it is encoded exactly like that type. "e" and "p" map
     * to Hem and HashedPhoneNumber, so a plaintext Email or Phone number is dropped rather than sent. Custom types are
     * "c" and "c<number>". Returns null for an unknown type. Matches the iOS SDK's
     * OptableIdentifier(extendedIdentifier:).
     */
    private fun knownIdentifier(type: String, value: String): OptableIdentifier? {
        return when (type) {
            EMAIL -> OptableIdentifier.Hem(value)
            PHONE -> OptableIdentifier.HashedPhoneNumber(value)
            POSTAL -> OptableIdentifier.PostalCode(value)
            IPV4 -> OptableIdentifier.IPv4(value)
            IPV6 -> OptableIdentifier.IPv6(value)
            IDFA -> OptableIdentifier.AppleIdfa(value)
            GAID -> OptableIdentifier.GoogleGaid(value)
            RIDA -> OptableIdentifier.RokuRida(value)
            TIFA -> OptableIdentifier.SamsungTifa(value)
            AFAI -> OptableIdentifier.AmazonFireAfai(value)
            NETID -> OptableIdentifier.NetId(value)
            ID5 -> OptableIdentifier.ID5(value)
            UTIQ -> OptableIdentifier.Utiq(value)
            VID -> OptableIdentifier.OptableVID(value)
            else -> customIndex(type)?.let { OptableIdentifier.Custom(it, value) }
        }
    }

    /**
     * Returns the Custom index for "c" (null) or "c<number>", or null for any other type. Custom encodes the index,
     * so "c0" is sent as "c" and a negative number uses its absolute value.
     */
    private fun customIndex(type: String): Int? {
        if (!type.startsWith(CUSTOM)) return null

        val suffix = type.removePrefix(CUSTOM)
        if (suffix.isEmpty()) return 0

        return suffix.toIntOrNull()
    }

    /**
     * A raw identifier needs a type and a value, separated by the first ":", that are neither empty nor
     * whitespace-only.
     */
    private fun isWellFormedRaw(raw: String): Boolean {
        val separator = raw.indexOf(':')
        return separator > 0 && raw.substring(0, separator).isNotBlank() && raw.substring(separator + 1).isNotBlank()
    }

    /**
     * Adds the encoded value, skipping it when it is empty after encoding, so "key:" is never sent.
     */
    private fun MutableList<String>.addIfNotNull(key: String, value: String?, encoder: (String) -> String) {
        if (value == null) return

        val encodedValue = encoder(value)
        if (encodedValue.isEmpty()) return

        val result = "$key:$encodedValue"
        this.add(result)
    }

    /**
     * Adds the SHA-256 hash of the normalized value, skipping it when the normalized value is empty,
     * so the hash of an empty string is never sent as if it were an ID.
     */
    private fun MutableList<String>.addHashed(key: String, value: String?) {
        if (value == null) return

        val normalized = normalize(value)
        if (normalized.isEmpty()) return

        this.add("$key:${encrypt(normalized)}")
    }

    /**
     * Adds an already-hashed value, skipping it entirely unless it is a SHA-256
     * digest. This keeps a plaintext Email or Phone number off the wire.
     */
    private fun MutableList<String>.addIfValidHash(key: String, value: String?) {
        if (value == null) return

        val hash = normalize(value)
        if (hash.length != 64 || !hash.matches("^[a-f0-9]+$".toRegex())) return

        this.add("$key:$hash")
    }

    /**
     * Returns a type-prefixed ID based on the query string
     * oeid=sha256value parameters in the specified uri, if one is found.
     * Otherwise, it returns null.
     *
     * The use for this is when handling incoming deep links which might contain an "oeid" value
     * with the SHA256(downcase(email)) of a user, such as encoded links in newsletter Emails
     * sent by the application developer. Such hashed Email values can be used in calls to
     * identify().
     */
    fun prefixedIdFromUrl(urlString: String): String? {
        try {
            val uri = urlString.lowercase(Locale.ROOT).toUri()
            val id = uri.getQueryParameter("oeid")

            val wrongId = (id == null) || (id.length != 64) || (!id.matches("^[a-f0-9]+$".toRegex()))
            if (wrongId) return null

            return "e:$id"
        } catch (e: Exception) {
            Log.e("OptableSDK", "Can't get eid from $urlString", e)
        }
        return null
    }


    /**
     * Computes SHA-256 hash of the input string.
     */
    private fun encrypt(value: String): String {
        val encryptedBytes = MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
        val encryptedValue = encryptedBytes.joinToString("") { "%02x".format(it) }
        return encryptedValue
    }

    /**
     * Normalizes a device advertising ID like [normalize], returning an empty string (so it is dropped) for an
     * all-zero ID such as "00000000-0000-0000-0000-000000000000": the placeholder Android and iOS return when the
     * user has opted out or tracking isn't authorized, shared by every such device.
     */
    private fun normalizeDeviceId(value: String): String {
        val normalized = normalize(value)
        return if (normalized.all { it == '0' || it == '-' }) "" else normalized
    }

    /**
     * Normalizes an identifier string by removing all whitespace and lowercasing the result.
     * This is used for hash-based EIDs (email, phone).
     */
    private fun normalize(value: String): String {
        return value.replace("\\s+".toRegex(), "").lowercase(Locale.ROOT)
    }

    /**
     * Normalizes an identifier string by removing all whitespace.
     * This is used for raw EIDs (like IP addresses).
     */
    private fun removeWhitespaces(value: String): String {
        return value.replace("\\s+".toRegex(), "")
    }

    /**
     * Simple trim.
     */
    private fun trim(value: String): String {
        return value.trim()
    }
}
