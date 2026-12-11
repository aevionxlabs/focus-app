package com.focus.app

import android.app.Application
import com.focus.app.alarm.AlarmScheduler
import com.focus.app.alarm.AlarmSettingsManager
import com.focus.app.data.local.FocusDatabase
import com.focus.app.data.repository.FocusRepository
import com.focus.app.focus.FocusStateManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class FocusApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        instance = this
        val database = FocusDatabase.getDatabase(this)
        repository = FocusRepository(database.focusDao())
        AlarmSettingsManager.load(this)
        FocusStateManager.restoreState()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val blocked = repository.getBlockedPackageNames()
                FocusStateManager.syncBlockedPackages(blocked)
                AlarmScheduler.rescheduleAllEnabled(this@FocusApplication)
            } catch (_: Exception) {}
        }
    }

    companion object {
        lateinit var instance: FocusApplication
            private set
        lateinit var repository: FocusRepository
            private set
    }
}
