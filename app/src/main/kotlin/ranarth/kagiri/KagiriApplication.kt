package ranarth.kagiri

import android.app.Application
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import ranarth.kagiri.core.AppBootstrapState
import ranarth.kagiri.data.db.KagiriDatabase

/**
 * Application entry point performing non-blocking async bootstrap on an app scope.
 * Never calls `runBlocking` on the main thread.
 */
class KagiriApplication : Application() {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val bootstrap = AppBootstrapState()

    @Volatile
    var database: KagiriDatabase? = null
        private set

    override fun onCreate() {
        super.onCreate()
        appScope.launch(Dispatchers.IO) {
            runCatching {
                database = KagiriDatabase.create(this@KagiriApplication)
            }.onSuccess {
                bootstrap.markReady()
            }.onFailure { error ->
                bootstrap.markFailed(error)
            }
        }
    }
}
