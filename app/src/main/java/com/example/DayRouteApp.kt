package com.example

import android.app.Application
import com.example.reminders.DepartureReminderReceiver
import com.example.ui.map.MapTileEngine

class DayRouteApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        MapTileEngine.init(this)
        container = AppContainer(this)
        DepartureReminderReceiver.ensureChannel(this)
    }
}
