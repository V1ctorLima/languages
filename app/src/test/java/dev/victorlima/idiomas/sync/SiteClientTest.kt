package dev.victorlima.idiomas.sync

import dev.victorlima.idiomas.data.Progress
import dev.victorlima.idiomas.data.SyncMeta
import dev.victorlima.idiomas.data.SyncState
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.net.ServerSocket

/** Dois aparelhos conversando com o servidor de verdade (web/server.py). */
class SiteClientTest {
    @get:Rule val tmp = TemporaryFolder()
    private lateinit var server: Process
    private lateinit var url: String

    private class Device(var state: SyncState = SyncState(Progress(), SyncMeta())) {
        fun study(minutes: Int) {
            state = state.copy(progress = state.progress.copy(minutes = mapOf("d" to (state.progress.minutes["d"] ?: 0) + minutes)))
        }
        fun sync(client: SiteClient) = runBlocking { client.exchange { change -> change(state).also { state = it } } }
    }

    @Before fun start() {
        val port = ServerSocket(0).use { it.localPort }
        url = "http://127.0.0.1:$port/estudar"
        server = ProcessBuilder("python3", File("../web/server.py").path)
            .apply { environment() += mapOf("PORT" to "$port", "DATA_DIR" to tmp.root.path, "BASE_PATH" to "/estudar") }
            .redirectErrorStream(true).redirectOutput(tmp.newFile("log")).start()
        repeat(100) {
            if (runCatching { java.net.Socket("127.0.0.1", port).close() }.isSuccess) return
            Thread.sleep(100)
        }
        error("o servidor não subiu: " + File(tmp.root, "log").readText())
    }

    @After fun stop() { server.destroy() }

    @Test fun twoDevicesEndUpEqual() {
        val client = SiteClient(url, File(tmp.root, "token").readText())
        val a = Device(); val b = Device()
        a.study(10); a.sync(client); b.sync(client)
        a.study(5); b.study(7)
        a.sync(client); b.sync(client); a.sync(client)
        assertEquals(22, a.state.progress.minutes["d"])
        assertEquals(a.state.progress, b.state.progress)
    }

    @Test fun wrongCodeIsRefused() {
        assertThrows(SiteClient.Problem::class.java) { Device().sync(SiteClient(url, "errado")) }
    }
}
