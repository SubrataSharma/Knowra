package com.knowra.app

import android.app.Application
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.appCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory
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
                if (BuildConfig.DEBUG) {
                    Firebase.appCheck.installAppCheckProviderFactory(
                        DebugAppCheckProviderFactory.getInstance()
                    )
                    Log.i("KnowraApp", "Firebase App Check initialized with DebugAppCheckProviderFactory.")
                } else {
                    Firebase.appCheck.installAppCheckProviderFactory(
                        PlayIntegrityAppCheckProviderFactory.getInstance()
                    )
                    Log.i("KnowraApp", "Firebase App Check initialized with PlayIntegrityAppCheckProviderFactory.")
                }
            }
        }.onFailure { e ->
            Log.w("KnowraApp", "Failed to initialize Firebase App Check (check google-services.json)", e)
        }
    }
}
