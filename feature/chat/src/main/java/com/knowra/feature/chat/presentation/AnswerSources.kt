package com.knowra.feature.chat.presentation

import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.knowra.core.ai.contract.ResearchCitation
import com.knowra.core.designsystem.components.CitationChip

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AnswerSources(citations: List<ResearchCitation>, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Sources", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            citations.forEach { citation ->
                CitationChip(
                    citationIndex = citation.index,
                    publisher = citation.title,
                    onClick = citation.url?.let { url -> { openLink(context, Uri.parse(url)) } }
                )
            }
        }
        if (citations.all { it.url == null }) {
            Text(
                "Links aren't saved with the chat. Ask again to get them.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** Google's own search suggestions. They must be shown unchanged with every answer that used Google Search. */
@Composable
internal fun SearchSuggestions(html: String, modifier: Modifier = Modifier) {
    var attempt by remember(html) { mutableIntStateOf(0) }
    if (attempt > MAX_RETRIES) return

    // A new key replaces the web view, because a crashed one can't be used again.
    key(attempt) { SuggestionsWebView(html, onCrash = { attempt++ }, modifier) }
}

private const val MAX_RETRIES = 1

@SuppressLint("ClickableViewAccessibility")
@Composable
private fun SuggestionsWebView(html: String, onCrash: () -> Unit, modifier: Modifier) {
    AndroidView(
        modifier = modifier.fillMaxWidth().height(56.dp),
        factory = { context ->
            WebView(context).apply {
                setBackgroundColor(Color.TRANSPARENT)
                // The suggestions are only text and links, so they get no scripts and no access to files.
                settings.javaScriptEnabled = false
                settings.allowFileAccess = false
                settings.allowContentAccess = false
                isVerticalScrollBarEnabled = false
                isHorizontalScrollBarEnabled = false
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                        openLink(view.context, request.url)
                        return true
                    }

                    // Android closes the whole app if this isn't handled.
                    override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
                        onCrash()
                        return true
                    }
                }
                // Lets the row scroll sideways inside the chat.
                setOnTouchListener { view, _ ->
                    view.parent?.requestDisallowInterceptTouchEvent(true)
                    false
                }
            }
        },
        update = { view ->
            if (view.tag != html) {
                view.tag = html
                view.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
            }
        },
        onRelease = WebView::destroy
    )
}

private fun openLink(context: Context, link: Uri) {
    if (link.scheme != "https" && link.scheme != "http") return
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, link))
    } catch (e: ActivityNotFoundException) {
        Toast.makeText(context, "No browser found to open this link.", Toast.LENGTH_LONG).show()
    }
}
