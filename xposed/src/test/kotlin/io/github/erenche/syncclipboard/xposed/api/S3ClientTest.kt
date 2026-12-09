package io.github.erenche.syncclipboard.xposed.api

import io.github.erenche.syncclipboard.common.model.ClipboardContentType
import io.github.erenche.syncclipboard.common.model.ProfileDto
import io.github.erenche.syncclipboard.common.util.Logger
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class S3ClientTest {
    @Before
    fun disableAndroidLogging() {
        Logger.enabled = false
    }

    @Test
    fun virtualHostedRequestsUseBucketHostAndListFromBucketRoot() = runBlocking {
        val requests = mutableListOf<Pair<HttpMethod, String>>()
        val transport = HttpClient(MockEngine { request ->
            assertEquals("bucket.cos.example.test", request.url.host)
            assertTrue(request.headers[HttpHeaders.Authorization].orEmpty().startsWith("AWS4-HMAC-SHA256 "))
            requests += request.method to request.url.encodedPath
            if (request.url.parameters["list-type"] == "2") {
                assertEquals("clips/", request.url.parameters["prefix"])
                assertEquals("1", request.url.parameters["max-keys"])
            }
            val body = if (request.url.encodedPath.endsWith("SyncClipboard.json")) {
                """{"type":"Text","text":"clipboard","hasData":false}"""
            } else {
                "<ListBucketResult/>"
            }
            respond(body, HttpStatusCode.OK)
        })

        S3Client(
            serviceUrl = "https://cos.example.test",
            region = "ap-example",
            bucketName = "bucket",
            objectPrefix = "clips",
            forcePathStyle = false,
            accessKeyId = "test-access-key",
            secretAccessKey = "test-secret-key",
            httpClient = transport
        ).use { client ->
            assertEquals("clipboard", client.getClipboard()?.text)
            client.putClipboard(ProfileDto(type = ClipboardContentType.Text, text = "new", hasData = false))
            client.testConnection()
        }
        assertEquals(
            listOf(
                HttpMethod.Get to "/clips/SyncClipboard.json",
                HttpMethod.Put to "/clips/SyncClipboard.json",
                HttpMethod.Get to "/"
            ),
            requests
        )
    }

    @Test
    fun customEndpointDefaultsToPathStyleAndListsAtTheBucketRoot() = runBlocking {
        val transport = HttpClient(MockEngine { request ->
            assertEquals("storage.example.test", request.url.host)
            assertEquals("/bucket/", request.url.encodedPath)
            assertEquals("2", request.url.parameters["list-type"])
            assertNull(request.url.parameters["prefix"])
            respond("<ListBucketResult/>", HttpStatusCode.OK)
        })

        S3Client(
            serviceUrl = "https://storage.example.test",
            region = "us-east-1",
            bucketName = "bucket",
            accessKeyId = "test-access-key",
            secretAccessKey = "test-secret-key",
            httpClient = transport
        ).use { client -> client.testConnection() }
    }
}
