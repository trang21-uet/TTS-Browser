package com.trangnx.ttsbrowser.tts.vieneu

import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test

class VieneuPairingTest {
    private val server = MockWebServer()

    @Before fun setUp() = server.start()

    @After fun tearDown() = server.close()

    private fun client() = VieneuPairingClient(
        requireNotNull(VieneuTtsClient.parseBaseUrl(server.url("/").toString())),
        VieneuTtsClient.defaultHttp(),
    )

    private fun json(code: Int, body: String) = MockResponse.Builder()
        .code(code).addHeader("Content-Type", "application/json").body(body).build()

    private fun ticket() = json(200, """{"pair_id":"abc_-1","code":"042137","expires_in":120}""")

    private suspend fun failure(block: suspend () -> Unit): VieneuException = try {
        block()
        fail("expected an error")
        throw AssertionError()
    } catch (e: VieneuException) {
        e
    }

    @Test fun `pairing shows the code, waits, and returns the approved token`() = runBlocking {
        server.enqueue(ticket())
        server.enqueue(json(200, """{"status":"pending"}"""))
        server.enqueue(json(524, "<html>timeout</html>"))
        server.enqueue(json(200, """{"status":"approved","token":"tgw_new"}"""))
        var shown: String? = null

        val token = client().pair("Xiaomi 13") { shown = it }

        assertEquals("tgw_new", token)
        assertEquals("042137", shown)
        val start = server.takeRequest()
        assertEquals("POST", start.method)
        assertEquals("/pair", start.url.encodedPath)
        assertNull(start.headers["Authorization"])
        assertEquals("Xiaomi 13", JSONObject(start.body!!.utf8()).getString("name"))
        val poll = server.takeRequest()
        assertEquals("/pair/abc_-1", poll.url.encodedPath)
        assertEquals("25", poll.url.queryParameter("wait"))
    }

    @Test fun `closed pairing keeps the gateway code`() = runBlocking {
        server.enqueue(json(403, """{"code":"pairing_closed","message":"Máy tính chưa mở ghép nối"}"""))
        val e = failure { client().pair("P") {} }
        assertEquals(VieneuPairingClient.PAIRING_CLOSED, e.code)
    }

    @Test fun `gateway without pairing is reported as outdated`() = runBlocking {
        server.enqueue(json(404, """{"detail":"Not Found"}"""))
        assertEquals(VieneuPairingClient.PAIR_UNSUPPORTED, failure { client().pair("P") {} }.code)
    }

    @Test fun `denied and expired requests end the wait`() = runBlocking {
        server.enqueue(ticket())
        server.enqueue(json(200, """{"status":"denied"}"""))
        assertEquals(VieneuPairingClient.PAIR_DENIED, failure { client().pair("P") {} }.code)

        server.enqueue(ticket())
        server.enqueue(json(404, """{"code":"pair_not_found","message":"x"}"""))
        assertEquals(VieneuPairingClient.PAIR_EXPIRED, failure { client().pair("P") {} }.code)
    }

    @Test fun `stops asking once the request has run out`() = runBlocking {
        server.enqueue(json(200, """{"pair_id":"a","code":"111111","expires_in":0}"""))
        assertEquals(VieneuPairingClient.PAIR_EXPIRED, failure { client().pair("P") {} }.code)
        assertEquals(1, server.requestCount)
    }

    @Test fun `phone name skips a repeated brand and fits the limit`() {
        assertEquals("Xiaomi 2211133G", VieneuPairingClient.phoneName("Xiaomi", "2211133G"))
        assertEquals("Samsung SM-S918B", VieneuPairingClient.phoneName("samsung", "SM-S918B"))
        assertEquals("Google Pixel 8", VieneuPairingClient.phoneName("google", "Google Pixel 8"))
        assertEquals(40, VieneuPairingClient.phoneName("A", "x".repeat(60)).length)
    }
}
