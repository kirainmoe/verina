package lv.aki.verina.web.service

import android.content.Context
import java.io.IOException
import lv.aki.verina.data.db.AppDatabase
import lv.aki.verina.data.repository.RuleRepository
import lv.aki.verina.service.WebControlController
import lv.aki.verina.web.api.RepositoryRuleStore
import lv.aki.verina.web.api.RuleApiHandler
import lv.aki.verina.web.api.WebRequestRouter
import lv.aki.verina.web.http.AssetSource
import lv.aki.verina.web.http.StaticAssetHandler
import lv.aki.verina.web.http.WebControlServer

class WebControlRuntime(context: Context) : WebControlController {
    private val applicationContext = context.applicationContext
    private val lock = Any()
    private var server: WebControlServer? = null
    private var port: Int? = null

    override val running: Boolean
        get() = synchronized(lock) { server?.isRunning == true }

    override suspend fun start(): Int {
        synchronized(lock) { port?.takeIf { server?.isRunning == true } }?.let { return it }

        val candidate = createServer()
        return try {
            val selectedPort = candidate.start()
            synchronized(lock) {
                server?.stop()
                server = candidate
                port = selectedPort
            }
            selectedPort
        } catch (error: Exception) {
            candidate.stop()
            throw error
        }
    }

    override fun stop() {
        val owned = synchronized(lock) {
            server.also {
                server = null
                port = null
            }
        }
        owned?.stop()
    }

    private fun createServer(): WebControlServer {
        val repository = RuleRepository(AppDatabase.getInstance(applicationContext))
        val api = RuleApiHandler(RepositoryRuleStore(repository))
        val source = AssetSource { path ->
            try {
                applicationContext.assets.open("web/$path").use { it.readBytes() }
            } catch (_: IOException) {
                null
            }
        }
        return WebControlServer(WebRequestRouter(api, StaticAssetHandler(source)))
    }
}
