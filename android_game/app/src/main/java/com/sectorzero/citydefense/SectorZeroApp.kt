package com.sectorzero.citydefense

import android.app.Application
import com.sectorzero.citydefense.di.AppContainer

class SectorZeroApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(applicationContext)
    }
}
