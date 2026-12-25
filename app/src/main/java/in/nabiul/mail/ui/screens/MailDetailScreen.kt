package `in`.nabiul.mail.ui.screens

import android.content.Intent
import android.net.Uri
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import `in`.nabiul.mail.model.EmailMessage
import `in`.nabiul.mail.ui.components.OtpPillButton
import `in`.nabiul.mail.ui.theme.RoseDanger

private enum class ReaderViewMode {
    DESKTOP,
    MOBILE_FIT,
    PLAIN_TEXT
}

private const val DESKTOP_USER_AGENT =
    "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MailDetailScreen(
    mail: EmailMessage,
    onBack: () -> Unit,
    onReply: (EmailMessage) -> Unit,
    onCopyOtp: (String) -> Unit,
    onCopyBody: (String) -> Unit,
    onDelete: (EmailMessage) -> Unit
) {
    val context = LocalContext.current
    var viewMode by remember(mail.id) { mutableStateOf(ReaderViewMode.DESKTOP) }

    val desktopWrappedHtml = remember(mail.id, viewMode) {
        val rawHtml = mail.htmlBody ?: "<pre>${mail.textBody}</pre>"
        val viewportMeta = if (viewMode == ReaderViewMode.DESKTOP) {
            """<meta name="viewport" content="width=1024, initial-scale=0.35, user-scalable=yes">"""
        } else {
            """<meta name="viewport" content="width=device-width, initial-scale=1.0, user-scalable=yes">"""
        }
        val baseCss = """
            <style>
              html, body {
                margin: 0;
                padding: 12px;
                background: #ffffff;
                color: #0f172a;
                font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, Arial, sans-serif;
              }
              img { max-width: 100%; height: auto; }
              a { color: #4F46E5; }
            </style>
        """.trimIndent()
        if (rawHtml.contains("<head", ignoreCase = true)) {
            rawHtml.replaceFirst(
                Regex("<head[^>]*>", RegexOption.IGNORE_CASE),
                "$0$viewportMeta$baseCss"
            )
        } else {
            "<!DOCTYPE html><html><head>$viewportMeta$baseCss</head><body>$rawHtml</body></html>"
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = mail.subject,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { onReply(mail) }) {
                        Icon(Icons.AutoMirrored.Rounded.Reply, contentDescription = "Reply")
                    }
                    IconButton(onClick = { onCopyBody(mail.textBody) }) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy Text")
                    }
                    IconButton(onClick = {
                        onDelete(mail)
                        onBack()
                    }) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete",
                            tint = RoseDanger
                        )
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = "From: ${mail.source}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "To: ${mail.address}${if (mail.createdAt.isNotBlank()) " • ${mail.createdAt}" else ""}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (mail.otpCodes.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            mail.otpCodes.forEach { code ->
                                OtpPillButton(otpCode = code, onCopyOtp = onCopyOtp)
                            }
                        }
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                FilterChip(
                    selected = viewMode == ReaderViewMode.DESKTOP,
                    onClick = { viewMode = ReaderViewMode.DESKTOP },
                    leadingIcon = { Icon(Icons.Rounded.DesktopWindows, contentDescription = null) },
                    label = { Text("Desktop") }
                )
                FilterChip(
                    selected = viewMode == ReaderViewMode.MOBILE_FIT,
                    onClick = { viewMode = ReaderViewMode.MOBILE_FIT },
                    leadingIcon = { Icon(Icons.Rounded.Smartphone, contentDescription = null) },
                    label = { Text("Mobile") }
                )
                FilterChip(
                    selected = viewMode == ReaderViewMode.PLAIN_TEXT,
                    onClick = { viewMode = ReaderViewMode.PLAIN_TEXT },
                    leadingIcon = { Icon(Icons.Rounded.Code, contentDescription = null) },
                    label = { Text("Text") }
                )
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                if (viewMode == ReaderViewMode.PLAIN_TEXT) {
                    Text(
                        text = mail.textBody,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(14.dp)
                    )
                } else {
                    AndroidView(
                        factory = { ctx ->
                            WebView(ctx).apply {
                                webViewClient = object : WebViewClient() {
                                    override fun shouldOverrideUrlLoading(
                                        view: WebView?,
                                        request: WebResourceRequest?
                                    ): Boolean {
                                        val url = request?.url ?: return false
                                        if (url.scheme == "http" || url.scheme == "https") {
                                            runCatching {
                                                context.startActivity(Intent(Intent.ACTION_VIEW, url))
                                            }
                                            return true
                                        }
                                        return false
                                    }
                                }
                                settings.apply {
                                    userAgentString = DESKTOP_USER_AGENT
                                    javaScriptEnabled = false
                                    loadsImagesAutomatically = true
                                    blockNetworkImage = false
                                    mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                                    builtInZoomControls = true
                                    displayZoomControls = false
                                    setSupportZoom(true)
                                    useWideViewPort = true
                                    loadWithOverviewMode = true
                                    layoutAlgorithm = WebSettings.LayoutAlgorithm.TEXT_AUTOSIZING
                                }
                            }
                        },
                        update = { webView ->
                            webView.settings.useWideViewPort = (viewMode == ReaderViewMode.DESKTOP)
                            webView.settings.loadWithOverviewMode = (viewMode == ReaderViewMode.DESKTOP)
                            webView.loadDataWithBaseURL(
                                "https://nabiul.in/",
                                desktopWrappedHtml,
                                "text/html",
                                "UTF-8",
                                null
                            )
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            Spacer(Modifier.height(6.dp))
        }
    }
}
