package com.micontabilidad.android

import android.app.Application
import com.micontabilidad.app.di.initKoin
import com.micontabilidad.assistant.litert.liteRtAssistantModule
import org.koin.android.ext.koin.androidContext

class AccountingApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        initKoin(platformModules = listOf(liteRtAssistantModule)) { androidContext(this@AccountingApplication) }
        ReminderWorker.schedule(this)
    }
}
