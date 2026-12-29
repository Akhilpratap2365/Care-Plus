package com.careplus.wellness

import android.app.Application
import com.careplus.wellness.alarm.AlarmScheduler
import com.careplus.wellness.alarm.NotificationHelper
import com.careplus.wellness.data.AppPreferences
import com.careplus.wellness.data.CarePlusDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class CarePlusApp : Application() {
    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    lateinit var database: CarePlusDatabase
        private set
    lateinit var preferences: AppPreferences
        private set

    override fun onCreate() {
        super.onCreate()
        database = CarePlusDatabase.getInstance(this)
        preferences = AppPreferences(this)
        NotificationHelper.createChannels(this)
        applicationScope.launch {
            AlarmScheduler.rescheduleAll(this@CarePlusApp)
        }
    }
}
