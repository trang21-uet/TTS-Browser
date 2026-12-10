package com.trangnx.ttsbrowser.tts.vieneu

import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okio.Buffer
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import java.io.IOException

class VieneuTtsClientTest {
    private val server = MockWebServer()

    @Before fun setUp() = server.start()

    @After fun tearDown() = server.close()

    private fun client(token: String = "secret", path: String = "/") =
        VieneuTtsClient(requireNotNull(VieneuTtsClient.parseBaseUrl(server.url(path).toString())), token)

    private fun json(code: Int, body: String) = MockResponse.Builder()
        .code(code).addHeader("Content-Type", "application/json").body(body).build()

    @Test fun `synthesize posts pcm request with bearer token and wraps the reply in WAV`() = runBlocking {
        val pcm = ByteArray(480) { it.toByte() }
        server.enqueue(MockResponse.Builder().addHeader("Content-Type", "audio/pcm").body(Buffer().write(pcm)).build())

        val wav = client().synthesize("Chương 12: xin chào.", "Giong cua toi")

        val request = server.takeRequest()
        assertEquals("/v1/audio/speech", request.url.encodedPath)
        assertEquals("Bearer secret", request.headers["Authorization"])
        val body = JSONObject(request.body!!.utf8())
        assertEquals("Chương 12: xin chào.", body.getString("input"))
        assertEquals("Giong cua toi", body.getString("voice"))
        assertEquals("pcm", body.getString("response_format"))
        assertEquals(VieneuTtsClient.SAMPLE_RATE, body.getInt("sample_rate"))
        assertEquals(44 + pcm.size, wav.size)
        assertArrayEquals(pcm, wav.copyOfRange(44, wav.size))
    }

    @Test fun `blank token and voice are left out`() = runBlocking {
        server.enqueue(MockResponse.Builder().body(Buffer().write(ByteArray(4))).build())
        client(token = "").synthesize("a", "")
        val request = server.takeRequest()
        assertNull(request.headers["Authorization"])
        assertFalse(JSONObject(request.body!!.utf8()).has("voice"))
    }

    @Test fun `gateway error JSON becomes VieneuException with its message`() = runBlocking {
        server.enqueue(json(503, """{"code":"vieneu_offline","message":"Máy chủ VieNeu chưa chạy"}"""))
        try {
            client().synthesize("a", "v")
            fail("expected an error")
        } catch (e: VieneuException) {
            assertEquals(503, e.status)
            assertEquals("vieneu_offline", e.code)
            assertEquals("Máy chủ VieNeu chưa chạy", e.message)
        }
    }

    @Test fun `non JSON error still maps to a status code`() = runBlocking {
        server.enqueue(MockResponse.Builder().code(502).body("<html>Bad gateway</html>").build())
        val error = runCatching { client().health() }.exceptionOrNull() as VieneuException
        assertEquals(502, error.status)
        assertEquals("http_502", error.code)
    }

    @Test fun `JSON reply to a speech request is not played as audio`() = runBlocking {
        server.enqueue(json(200, """{"ok":true}"""))
        assertTrue(runCatching { client().synthesize("a", "v") }.exceptionOrNull() is IOException)
    }

    @Test fun `oversized reply is refused`() = runBlocking {
        server.enqueue(MockResponse.Builder().body(Buffer().write(ByteArray(600 * 1024))).build())
        val error = runCatching { client().voices() }.exceptionOrNull()
        assertTrue(error is IOException && error !is VieneuException)
    }

    @Test fun `voices are parsed with cloned voices first`() = runBlocking {
        server.enqueue(json(200, """{"object":"list","data":[
            {"id":"hai-dang","name":"Hải Đăng","description":"Nam miền Bắc","cloned":false},
            {"id":"me","name":"Giọng tôi","cloned":true},
            {"id":"","name":""}]}"""))
        val voices = client().voices()
        assertEquals(listOf(VieneuVoice("Giọng tôi", "", true), VieneuVoice("Hải Đăng", "Nam miền Bắc", false)), voices)
        assertEquals("/v1/voices", server.takeRequest().url.encodedPath)
    }

    @Test fun `clone sends consent and start time and returns the sample path`() = runBlocking {
        server.enqueue(json(200, """{"voice":"Tôi","sample_url":"/voices/abc/sample","sample_start":90.5,"sample_end":98.5}"""))
        val cloned = client().cloneFromYoutube("https://youtu.be/x", "Tôi", 90.5)
        assertEquals(ClonedVoice("Tôi", "/voices/abc/sample", 90.5, 98.5), cloned)
        val body = JSONObject(server.takeRequest().body!!.utf8())
        assertTrue(body.getBoolean("consent"))
        assertEquals(90.5, body.getDouble("start_seconds"), 0.0)
        assertEquals("https://youtu.be/x", body.getString("url"))
    }

    @Test fun `clone without start time lets the gateway choose`() = runBlocking {
        server.enqueue(json(200, """{"voice":"a","sample_url":"/s"}"""))
        client().cloneFromYoutube("https://youtu.be/x", "a", null)
        assertFalse(JSONObject(server.takeRequest().body!!.utf8()).has("start_seconds"))
    }

    @Test fun `paths resolve under a base path prefix`() = runBlocking {
        server.enqueue(json(200, """{"status":"ok","vieneu":{"status":"ok","backend":"pytorch"}}"""))
        server.enqueue(MockResponse.Builder().body("RIFF").build())
        val client = client(path = "/tts")
        assertEquals("pytorch", client.health())
        client.sample("/voices/abc/sample")
        assertEquals("/tts/health", server.takeRequest().url.encodedPath)
        assertEquals("/tts/voices/abc/sample", server.takeRequest().url.encodedPath)
    }

    @Test fun `demo asks for the voice by query and returns the WAV`() = runBlocking {
        val wav = ByteArray(64) { it.toByte() }
        server.enqueue(MockResponse.Builder().addHeader("Content-Type", "audio/wav").body(Buffer().write(wav)).build())

        assertArrayEquals(wav, client().demo("Giọng tôi & bạn"))

        val request = server.takeRequest()
        assertEquals("/v1/voices/demo", request.url.encodedPath)
        assertEquals("Giọng tôi & bạn", request.url.queryParameter("voice"))
        assertEquals("Bearer secret", request.headers["Authorization"])
    }
}
