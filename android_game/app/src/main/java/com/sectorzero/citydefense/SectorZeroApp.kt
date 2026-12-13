package com.sectorzero.citydefense

import android.app.Application
import com.sectorzero.citydefense.di.AppContainer
import org.osmdroid.config.Configuration
import java.io.File

class SectorZeroApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        // Point OsmDroid tile cache strictly to app-private cacheDir so Android 10-15 scoped storage
        // never blocks tile writes (fixes blank grey grid on modern Android devices).
        val osmdroidBase = File(cacheDir, "osmdroid").apply { mkdirs() }
        val osmdroidTiles = File(osmdroidBase, "tiles").apply { mkdirs() }
        Configuration.getInstance().apply {
            userAgentValue = "TerraDefendZombieCity/2.0 (Android)"
            osmdroidBasePath = osmdroidBase
            osmdroidTileCache = osmdroidTiles
            tileDownloadThreads = 4
            tileFileSystemCacheMaxBytes = 128L * 1024L * 1024L
        }
        container = AppContainer(applicationContext)
    }
}
