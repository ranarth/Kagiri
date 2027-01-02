package ranarth.kagiri.ui.screens

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import ranarth.kagiri.sources.exportWebViewCookies
import ranarth.kagiri.sources.seedWebViewCookies
import ranarth.kagiri.ui.components.KagiriGlassSurface
import ranarth.kagiri.ui.components.KagiriIcons
import ranarth.kagiri.ui.theme.LocalKagiriColors
import ranarth.kagiri.ui.tr

data class WebPageRequest(
    val url: String,
    val title: String,
    val sourceId: String? = null,
)

internal fun normalizeWebAddress(raw: String): String? {
    val value = raw.trim()
    if (value.isEmpty() || value.any { it.isWhitespace() }) return null
    val withScheme = when {
        value.startsWith("https://", true) || value.startsWith("http://", true) -> value
        value.contains("://") -> return null
        else -> "https://$value"
    }
    val host = withScheme.substringAfter("://").substringBefore('/')
        .substringBefore('?').substringBefore('#').substringAfter('@')
        .substringBefore(':')
    return withScheme.takeIf { host.isNotBlank() && host.contains('.') }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun KagiriWebPageScreen(
    request: WebPageRequest,
    userAgent: String,
    onClose: () -> Unit,
    embedded: Boolean = false,
    onPageFinished: ((url: String, title: String) -> Unit)? = null,
) {
    val colors = LocalKagiriColors.current
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    var liveUrl by remember(request) { mutableStateOf(request.url) }
    var pageTitle by remember(request) { mutableStateOf("") }
    var loading by remember(request) { mutableStateOf(true) }
    var progress by remember(request) { mutableIntStateOf(0) }
    var canGoBack by remember(request) { mutableStateOf(false) }
    var canGoForward by remember(request) { mutableStateOf(false) }
    var errorMessage by remember(request) { mutableStateOf<String?>(null) }
    var address by remember(request) {
        mutableStateOf(TextFieldValue(request.url, TextRange(request.url.length)))
    }
    var addressFocused by remember(request) { mutableStateOf(false) }
    var menuOpen by remember(request) { mutableStateOf(false) }
    var notice by remember(request) { mutableStateOf<String?>(null) }

    val webView = remember(request) {
        seedWebViewCookies(context, request.sourceId, request.url)
        WebView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.databaseEnabled = true
            settings.loadsImagesAutomatically = true
            settings.mediaPlaybackRequiresUserGesture = true
            settings.setSupportMultipleWindows(false)
            if (userAgent.isNotBlank()) settings.userAgentString = userAgent
            CookieManager.getInstance().setAcceptCookie(true)
            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
            webChromeClient = object : WebChromeClient() {
                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                    progress = newProgress
                    loading = newProgress in 1..99
                }

                override fun onReceivedTitle(view: WebView?, title: String?) {
                    if (!title.isNullOrBlank()) pageTitle = title
                }
            }
            webViewClient = object : WebViewClient() {
                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                    loading = true
                    errorMessage = null
                    if (!url.isNullOrBlank()) {
                        liveUrl = url
                        if (!addressFocused) {
                            address = TextFieldValue(url, TextRange(url.length))
                        }
                    }
                    canGoBack = view?.canGoBack() == true
                    canGoForward = view?.canGoForward() == true
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    loading = false
                    progress = 100
                    if (!url.isNullOrBlank()) {
                        liveUrl = url
                        if (!addressFocused) {
                            address = TextFieldValue(url, TextRange(url.length))
                        }
                    }
                    if (!view?.title.isNullOrBlank()) pageTitle = view?.title.orEmpty()
                    canGoBack = view?.canGoBack() == true
                    canGoForward = view?.canGoForward() == true
                    exportWebViewCookies(context, request.sourceId, url)
                    onPageFinished?.invoke(url ?: liveUrl, view?.title.orEmpty())
                }

                override fun doUpdateVisitedHistory(
                    view: WebView?,
                    url: String?,
                    isReload: Boolean,
                ) {
                    if (!url.isNullOrBlank()) {
                        liveUrl = url
                        if (!addressFocused) {
                            address = TextFieldValue(url, TextRange(url.length))
                        }
                    }
                    canGoBack = view?.canGoBack() == true
                    canGoForward = view?.canGoForward() == true
                }

                override fun onReceivedError(
                    view: WebView?,
                    req: WebResourceRequest?,
                    error: WebResourceError?,
                ) {
                    if (req?.isForMainFrame != true) return
                    loading = false
                    errorMessage = error?.description?.toString()?.takeIf { it.isNotBlank() }
                        ?: tr("This page could not be loaded.")
                }

                override fun shouldOverrideUrlLoading(
                    view: WebView?,
                    req: WebResourceRequest?,
                ): Boolean {
                    val uri = req?.url ?: return false
                    val scheme = uri.scheme?.lowercase()
                    if (scheme == "http" || scheme == "https" || scheme == "about") {
                        return false
                    }
                    runCatching {
                        context.startActivity(Intent(Intent.ACTION_VIEW, uri))
                    }.onFailure {
                        notice = tr("No app could open this link.")
                    }
                    return true
                }
            }
            loadUrl(request.url)
        }
    }

    fun close() {
        exportWebViewCookies(context, request.sourceId, liveUrl)
        onClose()
    }

    BackHandler {
        if (webView.canGoBack()) {
            webView.goBack()
        } else {
            close()
        }
    }

    DisposableEffect(webView) {
        onDispose {
            exportWebViewCookies(context, request.sourceId, webView.url ?: liveUrl)
            CookieManager.getInstance().flush()
            webView.stopLoading()
            webView.webViewClient = WebViewClient()
            webView.webChromeClient = WebChromeClient()
            (webView.parent as? ViewGroup)?.removeView(webView)
            webView.destroy()
        }
    }

    fun openAddress(raw: String) {
        val target = normalizeWebAddress(raw)
        if (target == null) {
            notice = tr("That address is not valid.")
            return
        }
        notice = null
        errorMessage = null
        focusManager.clearFocus()
        webView.loadUrl(target)
    }

    val host = Uri.parse(liveUrl).host.orEmpty()
    val secure = liveUrl.startsWith("https://", true)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.backgroundDeep)
            .then(if (embedded) Modifier else Modifier.statusBarsPadding())
            .navigationBarsPadding(),
    ) {
        if (!embedded) Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
        ) {
            WebIconButton(KagiriIcons.ArrowBack, tr("Back"), true) { close() }
            Column(modifier = Modifier.weight(1f).padding(horizontal = 4.dp)) {
                Text(
                    text = request.title.ifBlank { host },
                    color = colors.onSurface,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (host.isNotBlank()) {
                    Text(
                        text = host,
                        color = colors.onSurfaceVariant,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        KagiriGlassSurface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            shape = RoundedCornerShape(20.dp),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(10.dp),
        ) {
            Column {
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    singleLine = true,
                    leadingIcon = {
                        Icon(
                            KagiriIcons.Globe,
                            contentDescription = null,
                            tint = if (secure) colors.cyan else colors.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                    placeholder = {
                        Text(tr("Enter address"), color = colors.onSurfaceVariant, fontSize = 13.sp)
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Uri,
                        imeAction = ImeAction.Go,
                    ),
                    keyboardActions = KeyboardActions(onGo = { openAddress(address.text) }),
                    shape = RoundedCornerShape(999.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = colors.activeBorder,
                        unfocusedBorderColor = Color.Transparent,
                        focusedTextColor = colors.onSurface,
                        unfocusedTextColor = colors.onSurface,
                        focusedContainerColor = colors.glassSurface,
                        unfocusedContainerColor = colors.glassSurface,
                        cursorColor = colors.cyan,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { state ->
                            if (state.isFocused) {
                                if (!addressFocused) {
                                    address = address.copy(
                                        selection = TextRange(0, address.text.length),
                                    )
                                }
                                addressFocused = true
                            } else if (addressFocused) {
                                addressFocused = false
                                address = TextFieldValue(liveUrl, TextRange(liveUrl.length))
                            }
                        },
                )
                Spacer(Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    WebIconButton(KagiriIcons.ArrowBack, tr("Back"), canGoBack) {
                        focusManager.clearFocus()
                        if (webView.canGoBack()) webView.goBack()
                    }
                    WebIconButton(KagiriIcons.ArrowRight, tr("Forward"), canGoForward) {
                        focusManager.clearFocus()
                        if (webView.canGoForward()) webView.goForward()
                    }
                    WebIconButton(
                        if (loading) KagiriIcons.Close else KagiriIcons.Refresh,
                        if (loading) tr("Stop loading") else tr("Reload"),
                        true,
                    ) {
                        focusManager.clearFocus()
                        if (loading) {
                            webView.stopLoading()
                            loading = false
                        } else {
                            errorMessage = null
                            if (webView.url.isNullOrBlank()) {
                                webView.loadUrl(liveUrl)
                            } else {
                                webView.reload()
                            }
                        }
                    }
                    WebIconButton(KagiriIcons.Close, tr("Close"), true) { close() }
                    Text(
                        text = pageTitle.ifBlank { host },
                        color = colors.onSurfaceVariant,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 4.dp),
                    )
                    Box {
                        WebIconButton(KagiriIcons.MoreVertical, tr("More actions"), true) {
                            menuOpen = true
                        }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            DropdownMenuItem(
                                text = { Text(tr("Reload")) },
                                onClick = {
                                    menuOpen = false
                                    errorMessage = null
                                    webView.reload()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(tr("Copy link")) },
                                onClick = {
                                    menuOpen = false
                                    val clipboard = context.getSystemService(
                                        Context.CLIPBOARD_SERVICE,
                                    ) as ClipboardManager
                                    clipboard.setPrimaryClip(
                                        ClipData.newPlainText("url", liveUrl),
                                    )
                                    notice = tr("Link copied.")
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(tr("Open in external browser")) },
                                onClick = {
                                    menuOpen = false
                                    runCatching {
                                        context.startActivity(
                                            Intent(Intent.ACTION_VIEW, Uri.parse(liveUrl)),
                                        )
                                    }.onFailure {
                                        notice = tr("No browser could open this page.")
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .padding(top = 6.dp),
        ) {
            if (loading) {
                LinearProgressIndicator(
                    progress = { (progress.coerceIn(0, 100)) / 100f },
                    color = colors.cyan,
                    trackColor = colors.cyan.copy(alpha = 0.16f),
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        notice?.let {
            Text(
                text = it,
                color = colors.onSurfaceVariant,
                fontSize = 12.sp,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            AndroidView(factory = { webView }, modifier = Modifier.fillMaxSize())
            errorMessage?.let { message ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .background(colors.backgroundDeep.copy(alpha = 0.94f))
                        .padding(24.dp),
                ) {
                    Icon(
                        KagiriIcons.Globe,
                        contentDescription = null,
                        tint = colors.onSurfaceVariant,
                        modifier = Modifier.size(36.dp),
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = tr("This page could not be loaded."),
                        color = colors.onSurface,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = message,
                        color = colors.onSurfaceVariant,
                        fontSize = 13.sp,
                    )
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = tr("Retry"),
                        color = colors.cyan,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(colors.glassSurface)
                            .clickable {
                                errorMessage = null
                                webView.loadUrl(liveUrl)
                            }
                            .padding(horizontal = 22.dp, vertical = 10.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun WebIconButton(
    icon: ImageVector,
    description: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val colors = LocalKagiriColors.current
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            contentDescription = description,
            tint = if (enabled) colors.onSurface else colors.onSurfaceVariant.copy(alpha = 0.35f),
            modifier = Modifier.size(20.dp),
        )
    }
}
