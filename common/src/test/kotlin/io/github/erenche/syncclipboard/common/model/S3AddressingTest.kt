package io.github.erenche.syncclipboard.common.model

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class S3AddressingTest {
    private val custom = ServerConfig(type = ServerType.s3, url = "https://s3.example.test")

    @Test
    fun missingSettingPreservesCustomEndpointAndAwsDefaults() {
        val legacy = Json.decodeFromString<ServerConfig>(
            """{"type":"s3","url":"https://s3.example.test"}"""
        )

        assertNull(legacy.forcePathStyle)
        assertTrue(legacy.usesS3PathStyle())
        assertFalse(legacy.copy(url = "").usesS3PathStyle())
    }

    @Test
    fun explicitVirtualHostingSurvivesSerializationWithCustomEndpoint() {
        val virtual = custom.copy(forcePathStyle = false)
        val restored = Json.decodeFromString<ServerConfig>(Json.encodeToString(virtual))

        assertEquals(false, restored.forcePathStyle)
        assertFalse(restored.usesS3PathStyle())
    }

    @Test
    fun explicitPathStyleAppliesToAwsEndpoint() {
        assertTrue(custom.copy(url = "", forcePathStyle = true).usesS3PathStyle())
    }
}
