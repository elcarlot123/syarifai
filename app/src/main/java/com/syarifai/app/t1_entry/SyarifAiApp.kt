package com.syarifai.app.t1_entry

import android.app.Application
import android.provider.Settings

class SyarifAiApp : Application() {

    lateinit var deviceId: String
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this
        deviceId = Settings.Secure.getString(
            contentResolver,
            Settings.Secure.ANDROID_ID
        ) ?: "unknown-device"
    }

    companion object {
        @Volatile
        lateinit var instance: SyarifAiApp
            private set
    }
}