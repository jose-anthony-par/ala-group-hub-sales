package org.flexidev.alasales

import android.app.Application
import org.flexidev.alasales.di.initKoin
import org.koin.android.ext.koin.androidContext

class AlaSalesApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        initKoin {
            androidContext(this@AlaSalesApplication)
        }
    }
}
