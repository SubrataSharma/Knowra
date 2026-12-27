package com.knowra.app

import android.app.Application
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.appCheck
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class KnowraApp : Application() {

    override fun onCreate() {
        super.onCreate()
        initFirebaseAppCheck()
        scheduleBackgroundWorkers()
    }

    private fun scheduleBackgroundWorkers() {
        runCatching {
            com.knowra.core.common.notifications.DailyBriefingWorker.scheduleDailyBriefing(this)
        }.onFailure { Log.w("KnowraApp", "Failed to schedule DailyBriefingWorker", it) }
    }

    private fun initFirebaseAppCheck() {
        runCatching {
            if (FirebaseApp.getApps(this).isNotEmpty()) {
                val factory = createAppCheckProviderFactory()
                Firebase.appCheck.installAppCheckProviderFactory(factory)
                Log.i("KnowraApp", "Firebase App Check initialized with ${factory.javaClass.simpleName}.")
            }
        }.onFailure { e ->
            Log.w("KnowraApp", "Failed to initialize Firebase App Check (check google-services.json)", e)
        }
    }
}
