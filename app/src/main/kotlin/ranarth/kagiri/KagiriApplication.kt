package ranarth.kagiri

import android.app.Application
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import ranarth.kagiri.core.AppBootstrapState
import ranarth.kagiri.core.scheduleUpdatesCheck
import ranarth.kagiri.data.db.KagiriDatabase
import ranarth.kagiri.images.KagiriImageLane
import ranarth.kagiri.images.buildKagiriImageLoader
import ranarth.kagiri.images.trimKagiriImageMemory

class KagiriApplication : Application(),
    coil3.SingletonImageLoader.Factory {
    override fun newImageLoader(
        context: android.content.Context,
    ): coil3.ImageLoader = buildKagiriImageLoader(context)

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        trimKagiriImageMemory(this, level)
        ranarth.kagiri.ui.screens.trimPageTileCache(level)
    }

    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val bootstrap = AppBootstrapState()

    @Volatile
    var database: KagiriDatabase? = null
        private set

    override fun onCreate() {
        super.onCreate()
        KagiriImageLane.init(this)
        runCatching {
            ranarth.kagiri.ui.KagiriLocale.setLanguage(
                getSharedPreferences("kagiri_settings", MODE_PRIVATE).getString("app_language", "en") ?: "en",
            )
        }
        runCatching { scheduleUpdatesCheck(this) }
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
