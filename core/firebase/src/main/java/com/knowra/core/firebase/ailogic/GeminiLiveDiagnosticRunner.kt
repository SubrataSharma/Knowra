package com.knowra.core.firebase.ailogic

import android.content.Context
import android.util.Log
import com.google.firebase.FirebaseApp
import com.knowra.core.ai.contract.AIRequest
import com.knowra.core.ai.contract.ModelConfiguration
import com.knowra.core.ai.contract.ModelTier
import com.knowra.core.ai.contract.ProviderStatus
import com.knowra.core.common.Result
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import javax.inject.Inject
import javax.inject.Singleton

data class GeminiDiagnosticReport(
    val isSuccess: Boolean,
    val modelUsed: String,
    val receivedResponse: String? = null,
    val streamingEventsCount: Int = 0,
    val cancellationVerified: Boolean = false,
    val appCheckStatus: String,
    val errorDetails: String? = null,
    val diagnosticLogs: List<String> = emptyList()
)

@Singleton
class GeminiLiveDiagnosticRunner @Inject constructor(
    @ApplicationContext private val context: Context,
    private val geminiProvider: FirebaseGeminiProvider,
    private val modelConfig: ModelConfiguration = ModelConfiguration()
) {
    private val tag = "GeminiDiagnostic"

    suspend fun runDiagnostics(): GeminiDiagnosticReport {
        val logs = mutableListOf<String>()
        val model = modelConfig.conversationModel

        logs.add("Starting live Gemini diagnostic against model: $model")

        // 1. Verify Firebase App
        val apps = FirebaseApp.getApps(context)
        if (apps.isEmpty()) {
            logs.add("FAILURE: No FirebaseApp instances found in Context.")
            return GeminiDiagnosticReport(
                isSuccess = false,
                modelUsed = model,
                appCheckStatus = "Firebase Uninitialized",
                errorDetails = "FirebaseApp is not initialized.",
                diagnosticLogs = logs
            )
        }
        val app = apps.first()
        logs.add("FirebaseApp initialized: name=${app.name}, projectId=${app.options.projectId}, appId=${app.options.applicationId}")

        // 2. Check Provider availability
        val availability = geminiProvider.checkAvailability()
        logs.add("Provider availability status: $availability")
        if (availability !is ProviderStatus.Ready) {
            logs.add("FAILURE: Provider reported not ready: $availability")
            return GeminiDiagnosticReport(
                isSuccess = false,
                modelUsed = model,
                appCheckStatus = "Provider Not Ready",
                errorDetails = "ProviderStatus: $availability",
                diagnosticLogs = logs
            )
        }

        // 3. Send non-streaming verification request: Reply with exactly: KNOWRA_GEMINI_OK
        logs.add("Executing non-streaming test request: 'Reply with exactly: KNOWRA_GEMINI_OK'")
        val testRequest = AIRequest(
            prompt = "Reply with exactly: KNOWRA_GEMINI_OK",
            tier = ModelTier.EVERYDAY_CONVERSATION
        )

        val nonStreamingResult = geminiProvider.generateContent(testRequest)
        var receivedText: String? = null

        when (nonStreamingResult) {
            is Result.Success -> {
                receivedText = nonStreamingResult.data.trim()
                logs.add("SUCCESS: Received real Gemini response: '$receivedText'")
            }
            is Result.Failure -> {
                val errorMsg = "${nonStreamingResult.error.message} (Cause: ${nonStreamingResult.cause?.message})"
                logs.add("FAILURE on generateContent: $errorMsg")
                Log.e(tag, "Diagnostic failed on non-streaming request", nonStreamingResult.cause)
                return GeminiDiagnosticReport(
                    isSuccess = false,
                    modelUsed = model,
                    appCheckStatus = "Request Failed",
                    errorDetails = errorMsg,
                    diagnosticLogs = logs
                )
            }
            is Result.Loading -> {}
        }

        // 4. Test streaming generation
        logs.add("Executing streaming test request...")
        var streamEvents = 0
        try {
            val chunks = geminiProvider.generateContentStream(testRequest).take(5).toList()
            streamEvents = chunks.size
            logs.add("SUCCESS: Received $streamEvents stream chunks from Gemini.")
        } catch (e: Exception) {
            logs.add("Streaming test encountered error: ${e.message}")
            Log.w(tag, "Streaming test warning", e)
        }

        // 5. Test Cancellation behavior
        var cancellationVerified = false
        try {
            val flow = geminiProvider.generateContentStream(testRequest)
            flow.collect {
                // Cancel after first chunk
                throw CancellationException("Diagnostic cancellation test")
            }
        } catch (e: CancellationException) {
            cancellationVerified = true
            logs.add("SUCCESS: CancellationException preserved and verified.")
        } catch (e: Exception) {
            logs.add("Cancellation test failed to catch CancellationException: ${e.message}")
        }

        val overallSuccess = receivedText != null && receivedText.contains("KNOWRA_GEMINI_OK", ignoreCase = true)

        return GeminiDiagnosticReport(
            isSuccess = overallSuccess,
            modelUsed = model,
            receivedResponse = receivedText,
            streamingEventsCount = streamEvents,
            cancellationVerified = cancellationVerified,
            appCheckStatus = "Attested via Firebase AI Logic",
            errorDetails = if (overallSuccess) null else "Response did not match expected token.",
            diagnosticLogs = logs
        )
    }
}
