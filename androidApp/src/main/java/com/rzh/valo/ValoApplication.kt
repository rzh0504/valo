package com.rzh.valo

import android.app.Application
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import com.rzh.valo.data.AppContainer
import com.rzh.valo.data.buildValoImageLoader

class ValoApplication : Application(), SingletonImageLoader.Factory {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(filesDir.absolutePath)
        container.warmUpHome()
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader = buildValoImageLoader(context)
}
