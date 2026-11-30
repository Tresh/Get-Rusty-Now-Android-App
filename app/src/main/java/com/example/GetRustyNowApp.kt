package com.example

import android.app.Application
import android.util.Log
import androidx.work.Configuration
import com.example.data.assets.BundledCatalogLoader
import com.example.data.local.AppDatabase
import com.example.data.local.PreferencesManager
import com.example.data.network.BatteryMonitor
import com.example.data.network.NetworkMonitor
import com.example.data.network.RustPlaygroundClient
import com.example.data.repository.LearningRepository

class GetRustyNowApp : Application(), Configuration.Provider {
    lateinit var repository: LearningRepository
        private set

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setMinimumLoggingLevel(Log.INFO)
            .build()

    override fun onCreate() {
        super.onCreate()
        val db = AppDatabase.getInstance(this)
        val networkMonitor = NetworkMonitor(this)
        val batteryMonitor = BatteryMonitor(this)
        repository = LearningRepository(
            context = this,
            dao = db.appDao(),
            loader = BundledCatalogLoader(this),
            prefs = PreferencesManager(this),
            playground = RustPlaygroundClient(this, networkMonitor),
            networkMonitor = networkMonitor,
            batteryMonitor = batteryMonitor,
        )
    }
}
