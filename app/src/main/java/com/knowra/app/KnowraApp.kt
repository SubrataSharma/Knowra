package com.knowra.app

import android.app.Application
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.appCheck
import com.knowra.app.reminder.BriefingReminder
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

@HiltAndroidApp
class KnowraApp : Application() {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        initFirebaseAppCheck()
        appScope.launch { BriefingReminder.followSetting(this@KnowraApp) }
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
