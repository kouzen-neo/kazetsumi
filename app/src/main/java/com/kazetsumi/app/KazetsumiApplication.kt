package com.kazetsumi.app

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import com.kazetsumi.app.download.MediaIndex
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import okhttp3.Call

class KazetsumiApplication :
    Application(),
    ImageLoaderFactory {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.notifier.createChannels()
        Shortcuts.publish(this)
        container.appScope.launch(Dispatchers.IO) { MediaIndex.indexExistingOnce(this@KazetsumiApplication) }
    }

    /** Covers load through the same client as the API, so DNS-over-HTTPS applies to them too. */
    override fun newImageLoader(): ImageLoader =
        ImageLoader
            .Builder(this)
            .callFactory(Call.Factory { request -> container.httpClient.newCall(request) })
            .crossfade(true)
            .build()
}
