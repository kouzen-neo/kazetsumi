package com.kazetsumi.app.sites

import com.kazetsumi.source.api.MIN_SOURCE_API_VERSION
import com.kazetsumi.source.api.SOURCE_API_VERSION
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class PackFileTest {
    private val keys: KeyPair = KeyPairGenerator.getInstance("EC").apply { initialize(ECGenParameterSpec("secp256r1")) }.generateKeyPair()
    private val dex = "not really dex".toByteArray()

    private fun manifest(api: Int = SOURCE_API_VERSION) = """{"version":"1.2.0","api":$api,"entry":"com.example.Pack"}""".toByteArray()

    private fun sign(vararg parts: ByteArray): ByteArray =
        Signature.getInstance("SHA256withECDSA").run {
            initSign(keys.private)
            parts.forEach { update(it) }
            sign()
        }

    private fun pack(entries: Map<String, ByteArray>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            entries.forEach { (name, data) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(data)
                zip.closeEntry()
            }
        }
        return out.toByteArray()
    }

    private fun signedPack(manifest: ByteArray = manifest()) =
        pack(mapOf("manifest.json" to manifest, "classes.dex" to dex, "signature" to sign(manifest, dex)))

    @Test
    fun signedPackPasses() {
        val manifest = PackFile.verify(signedPack(), keys.public)
        assertEquals("1.2.0", manifest.version)
        assertEquals("com.example.Pack", manifest.entry)
    }

    @Test
    fun changedCodeFails() {
        val m = manifest()
        val tampered = pack(mapOf("manifest.json" to m, "classes.dex" to "other code".toByteArray(), "signature" to sign(m, dex)))
        val error = assertThrows(IOException::class.java) { PackFile.verify(tampered, keys.public) }
        assertTrue(error.message!!.contains("signature"))
    }

    @Test
    fun otherKeyFails() {
        val other = KeyPairGenerator.getInstance("EC").apply { initialize(ECGenParameterSpec("secp256r1")) }.generateKeyPair()
        assertThrows(IOException::class.java) { PackFile.verify(signedPack(), other.public) }
    }

    @Test
    fun minimumSupportedApiVersionPasses() {
        val manifest = PackFile.verify(signedPack(manifest(MIN_SOURCE_API_VERSION)), keys.public)
        assertEquals(MIN_SOURCE_API_VERSION, manifest.api)
    }

    @Test
    fun otherApiVersionIsRefusedWithAReason() {
        val tooNew = assertThrows(IOException::class.java) { PackFile.verify(signedPack(manifest(SOURCE_API_VERSION + 1)), keys.public) }
        assertTrue(tooNew.message!!.contains("newer app"))
        val tooOld =
            assertThrows(IOException::class.java) { PackFile.verify(signedPack(manifest(MIN_SOURCE_API_VERSION - 1)), keys.public) }
        assertTrue(tooOld.message!!.contains("older app"))
    }

    @Test
    fun notAPackFails() {
        assertThrows(IOException::class.java) { PackFile.verify("hello".toByteArray(), keys.public) }
        assertThrows(IOException::class.java) { PackFile.parseManifest("""{"version":"1"}""") }
    }
}
