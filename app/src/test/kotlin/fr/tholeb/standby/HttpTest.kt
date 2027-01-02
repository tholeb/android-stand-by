package fr.tholeb.standby

import fr.tholeb.standby.data.fetch
import java.net.InetAddress
import java.net.ServerSocket
import kotlin.concurrent.thread
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Against a real server on this machine, which answers once. */
@RunWith(RobolectricTestRunner::class)
class HttpTest {
    private var request = emptyList<String>()

    private fun ask(status: String, body: String): String? = ServerSocket(0, 1, InetAddress.getLoopbackAddress()).use { server ->
        val answering = thread {
            server.accept().use { client ->
                request = client.getInputStream().bufferedReader().lineSequence().takeWhile { it.isNotEmpty() }.toList()
                client.getOutputStream().write("HTTP/1.1 $status\r\nContent-Length: ${body.length}\r\nConnection: close\r\n\r\n$body".toByteArray())
            }
        }
        runBlocking { fetch("http://127.0.0.1:${server.localPort}/") { JSONObject(it).getString("name") } }.also { answering.join(5_000) }
    }

    @Test fun `reads the answer without telling the phone's model`() {
        assertEquals("v1", ask("200 OK", """{"name": "v1"}"""))
        assertEquals(listOf("User-Agent: StandBy"), request.filter { it.startsWith("User-Agent") })
    }

    @Test fun `an error or nonsense is no answer`() {
        assertNull(ask("403 Forbidden", """{"name": "v1"}"""))
        assertNull(ask("200 OK", "<html>"))
    }
}
