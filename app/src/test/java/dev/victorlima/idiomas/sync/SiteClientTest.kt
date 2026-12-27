package dev.victorlima.idiomas.sync

import dev.victorlima.idiomas.data.Progress
import dev.victorlima.idiomas.data.SyncMeta
import dev.victorlima.idiomas.data.SyncState
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
    private val processes = mutableListOf<Process>()
    private var port = 0
    private lateinit var url: String

    private class Device(var state: SyncState = SyncState(Progress(), SyncMeta())) {
        fun study(minutes: Int) {
            state = state.copy(progress = state.progress.copy(minutes = mapOf("d" to (state.progress.minutes["d"] ?: 0) + minutes)))
        }
        fun sync(client: SiteClient) = runBlocking { client.exchange { change -> change(state).also { state = it } } }
    }

    @Before fun start() {
        port = freePort()
        url = "http://127.0.0.1:$port/estudar"
        launch(port, listOf("../web/server.py"), mapOf("PORT" to "$port", "DATA_DIR" to tmp.root.path, "BASE_PATH" to "/estudar"))
    }

    private fun freePort() = ServerSocket(0).use { it.localPort }

    private fun launch(port: Int, command: List<String>, env: Map<String, String> = emptyMap()) {
        val log = tmp.newFile("log$port")
        processes += ProcessBuilder(listOf("python3") + command).apply { environment() += env }
            .redirectErrorStream(true).redirectOutput(log).start()
        repeat(100) {
            if (runCatching { java.net.Socket("127.0.0.1", port).close() }.isSuccess) return
            Thread.sleep(100)
        }
        error("o servidor não subiu: " + log.readText())
    }

    @After fun stop() { processes.forEach { it.destroy() } }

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
        val e = assertThrows(SiteClient.Problem::class.java) { Device().sync(SiteClient(url, "errado")) }
        assertFalse(e is SiteClient.LoginNeeded)
    }

    @Test fun passesTheLoginInFrontWithAnAppPassword() {
        val front = freePort()
        launch(front, listOf("../web/tests/login_proxy.py", "$front", "$port", "victor:senha"))
        val address = "http://127.0.0.1:$front/estudar"
        val code = File(tmp.root, "token").readText()
        val a = Device(); val b = Device()
        a.study(10)
        assertThrows(SiteClient.LoginNeeded::class.java) { a.sync(SiteClient(address, code)) }
        assertThrows(SiteClient.LoginNeeded::class.java) { a.sync(SiteClient(address, code, "victor:outra")) }
        // Com o login certo, quem recusa é o site, por causa do código.
        val e = assertThrows(SiteClient.Problem::class.java) { a.sync(SiteClient(address, "errado", "victor:senha")) }
        assertFalse(e is SiteClient.LoginNeeded)
        a.sync(SiteClient(address, code, "victor:senha"))
        b.sync(SiteClient(url, code))
        assertEquals(10, b.state.progress.minutes["d"])
    }
}
