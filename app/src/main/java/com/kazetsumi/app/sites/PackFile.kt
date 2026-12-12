package com.kazetsumi.app.sites

import com.google.gson.JsonParseException
import com.google.gson.JsonParser
import com.kazetsumi.source.api.MIN_SOURCE_API_VERSION
import com.kazetsumi.source.api.SOURCE_API_VERSION
import java.io.ByteArrayInputStream
import java.io.IOException
import java.security.GeneralSecurityException
import java.security.KeyFactory
import java.security.PublicKey
import java.security.Signature
import java.security.spec.X509EncodedKeySpec
import java.util.Base64
import java.util.zip.ZipInputStream

/** What a source pack's manifest.json says. */
data class PackManifest(
    val version: String,
    val api: Int,
    /** Class implementing SourcePack. */
    val entry: String,
)

/**
 * Reads and checks a .kzs source pack: a zip with manifest.json, classes.dex and signature
 * (ECDSA P-256 over the manifest bytes followed by the dex bytes, made by
 * tools/build-source-pack.sh). A pack that fails any check is never loaded.
 */
object PackFile {
    /** Public half of the key in ~/kazetsumi-sources-private.pem (kept outside the repo). */
    private const val PUBLIC_KEY =
        "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAEvlgvrBcOEE67t3XIT7KmL3+i7ROvp/SnoPB5x0TVJ1OnvDNMalPVlk5q0aNVdX6/0NKZT0mESzBLQbTVoEKJvA=="

    private const val MANIFEST = "manifest.json"
    private const val DEX = "classes.dex"
    private const val SIGNATURE = "signature"
    private val ENTRIES = setOf(MANIFEST, DEX, SIGNATURE)
    private const val MAX_ENTRY_BYTES = 32 * 1024 * 1024

    val publicKey: PublicKey by lazy { decodeKey(PUBLIC_KEY) }

    fun decodeKey(base64: String): PublicKey =
        KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(Base64.getDecoder().decode(base64)))

    /** Checks [bytes] and returns its manifest; throws IOException with a reason the user can read. */
    fun verify(
        bytes: ByteArray,
        key: PublicKey = publicKey,
    ): PackManifest {
        val entries = unzip(bytes)
        val manifestBytes = entries[MANIFEST] ?: throw IOException("Source pack has no manifest")
        val dex = entries[DEX] ?: throw IOException("Source pack has no code")
        val signature = entries[SIGNATURE] ?: throw IOException("Source pack is not signed")
        val valid =
            try {
                Signature.getInstance("SHA256withECDSA").run {
                    initVerify(key)
                    update(manifestBytes)
                    update(dex)
                    verify(signature)
                }
            } catch (e: GeneralSecurityException) {
                throw IOException("Source pack signature could not be checked", e)
            }
        if (!valid) throw IOException("Source pack signature does not match; it was not made for Kazetsumi")
        val manifest = parseManifest(String(manifestBytes, Charsets.UTF_8))
        if (manifest.api !in MIN_SOURCE_API_VERSION..SOURCE_API_VERSION) {
            val which = if (manifest.api > SOURCE_API_VERSION) "a newer app" else "an older app"
            throw IOException("Source pack ${manifest.version} needs $which (pack API ${manifest.api}, app API $SOURCE_API_VERSION)")
        }
        return manifest
    }

    fun parseManifest(json: String): PackManifest {
        try {
            val root = JsonParser.parseString(json).asJsonObject
            return PackManifest(root.get("version").asString, root.get("api").asInt, root.get("entry").asString)
        } catch (e: JsonParseException) {
            throw IOException("Source pack manifest is not readable", e)
        } catch (e: IllegalStateException) {
            throw IOException("Source pack manifest is not readable", e)
        } catch (e: NullPointerException) {
            // A missing field: Gson's get() returns null.
            throw IOException("Source pack manifest is missing a field", e)
        }
    }

    private fun unzip(bytes: ByteArray): Map<String, ByteArray> {
        val entries = mutableMapOf<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                if (entry.isDirectory || entry.name !in ENTRIES) continue
                val data = zip.readBytes()
                if (data.size > MAX_ENTRY_BYTES) throw IOException("Source pack entry ${entry.name} is too large")
                entries[entry.name] = data
            }
        }
        if (entries.isEmpty()) throw IOException("Not a source pack")
        return entries
    }
}
