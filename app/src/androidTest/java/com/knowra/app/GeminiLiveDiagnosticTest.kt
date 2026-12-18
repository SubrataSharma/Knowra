package com.knowra.app

import android.util.Log
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.appCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.knowra.core.ai.contract.ModelConfiguration
import com.knowra.core.firebase.ailogic.FirebaseGeminiProvider
import com.knowra.core.firebase.ailogic.GeminiLiveDiagnosticRunner
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GeminiLiveDiagnosticTest {

    private val tag = "GeminiLiveAppTest"

    @Before
    fun initAppCheck() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }
        runCatching {
            Firebase.appCheck.installAppCheckProviderFactory(
                DebugAppCheckProviderFactory.getInstance()
            )
        }
    }

    @Test
    fun executeLiveGeminiDiagnostic() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val modelConfig = ModelConfiguration()
        val provider = FirebaseGeminiProvider(context, modelConfig)
        val runner = GeminiLiveDiagnosticRunner(context, provider, modelConfig)

        val report = runner.runDiagnostics()

        Log.i(tag, "=== GEMINI LIVE DIAGNOSTIC REPORT (APP) ===")
        Log.i(tag, "Model: ${report.modelUsed}")
        Log.i(tag, "Success: ${report.isSuccess}")
        Log.i(tag, "Received: ${report.receivedResponse}")
        Log.i(tag, "Stream Chunks: ${report.streamingEventsCount}")
        Log.i(tag, "Cancellation Verified: ${report.cancellationVerified}")
        Log.i(tag, "AppCheck Status: ${report.appCheckStatus}")
        Log.i(tag, "Error Details: ${report.errorDetails}")
        for (logLine in report.diagnosticLogs) {
            Log.i(tag, "  > $logLine")
        }

        System.err.println("=== GEMINI LIVE DIAGNOSTIC REPORT (APP) ===")
        System.err.println("Model: ${report.modelUsed}")
        System.err.println("Success: ${report.isSuccess}")
        System.err.println("Received: ${report.receivedResponse}")
        System.err.println("Stream Chunks: ${report.streamingEventsCount}")
        System.err.println("Cancellation Verified: ${report.cancellationVerified}")
        System.err.println("Error Details: ${report.errorDetails}")
        for (logLine in report.diagnosticLogs) {
            System.err.println("  > $logLine")
        }
    }
}
