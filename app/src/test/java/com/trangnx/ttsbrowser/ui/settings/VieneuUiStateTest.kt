package com.trangnx.ttsbrowser.ui.settings

import com.trangnx.ttsbrowser.R
import com.trangnx.ttsbrowser.tts.vieneu.VieneuException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.net.UnknownServiceException

class VieneuUiStateTest {
    @Test fun `start time accepts seconds, minutes and hours`() {
        assertNull(parseStartSeconds("  "))
        assertEquals(90.0, parseStartSeconds("90")!!, 0.0)
        assertEquals(90.0, parseStartSeconds("1:30")!!, 0.0)
        assertEquals(3723.0, parseStartSeconds("1:02:03")!!, 0.0)
        assertEquals(1797.5, parseStartSeconds("29:57.5")!!, 0.0)
    }

    @Test fun `start time rejects malformed and out of range input`() {
        listOf("abc", "1:", ":30", "1:60", "-5", "1:2:3:4", "NaN", "7:00:00").forEach {
            assertEquals(it, INVALID_TIME, parseStartSeconds(it)!!, 0.0)
        }
    }

    @Test fun `gateway messages are shown as sent, network errors get actionable text`() {
        assertEquals(
            VieneuMessage(R.string.vieneu_error_server, "Token không đúng"),
            vieneuMessage(VieneuException(401, "unauthorized", "Token không đúng")),
        )
        assertEquals(R.string.vieneu_error_cleartext, vieneuMessage(UnknownServiceException("CLEARTEXT")).res)
        assertEquals(R.string.vieneu_error_timeout, vieneuMessage(SocketTimeoutException()).res)
        assertEquals(R.string.vieneu_error_unreachable, vieneuMessage(UnknownHostException()).res)
        assertEquals(R.string.vieneu_error_unreachable, vieneuMessage(ConnectException()).res)
        assertEquals(R.string.vieneu_error_generic, vieneuMessage(IOException()).res)
    }
}
