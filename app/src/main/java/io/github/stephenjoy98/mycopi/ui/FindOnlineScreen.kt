package io.github.stephenjoy98.mycopi.ui

import io.github.stephenjoy98.common.ui.*
import io.github.stephenjoy98.common.ui.SearchField
import io.github.stephenjoy98.common.haptics.*
import io.github.stephenjoy98.common.crop.CropShape
import io.github.stephenjoy98.common.crop.CropWords
import io.github.stephenjoy98.common.crop.PictureCropSheet
import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.Message
import android.util.Base64
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import io.github.stephenjoy98.mycopi.R
import io.github.stephenjoy98.mycopi.contacts.Assign
import io.github.stephenjoy98.mycopi.contacts.ContactsRepo
import io.github.stephenjoy98.mycopi.contacts.ContactsStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** A message (with an optional Undo) for the contact page to show once the user is back on it. */
object PendingSnack {
    class Snack(val contactId: Long, val message: String, val undo: (suspend () -> String)?)

    var next by mutableStateOf<Snack?>(null)
}

/** A picture picked on the web, downloaded and decoded. */
private class WebPicture(val bitmap: Bitmap, val source: String)

private const val MAX_DOWNLOAD = 25 * 1024 * 1024
private const val MAX_SIDE = 1440

private fun searchUrl(query: String) = "https://www.google.com/search?tbm=isch&q=" + Uri.encode(query)

/**
 * Find online: Google Images in the app for the contact's name (the search can be changed). Long-press a picture
 * (best once it's opened, which shows it larger) to crop it to the contact's circle and set it as their picture.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun FindOnlineScreen(contactId: Long, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val contact by produceState<io.github.stephenjoy98.mycopi.contacts.ContactSummary?>(null, contactId) {
        value = withContext(Dispatchers.IO) { ContactsRepo.get(context, contactId) }
    }
    var query by rememberSaveable { mutableStateOf<String?>(null) }
    val name = contact?.name
    if (query == null && name != null) query = name
    var web by remember { mutableStateOf<WebView?>(null) }
    var canGoBack by remember { mutableStateOf(false) }
    var progress by remember { mutableIntStateOf(0) }
    var loading by remember { mutableStateOf(false) }
    var picked by remember { mutableStateOf<WebPicture?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    fun use(src: String?, pageUrl: String?) {
        if (src.isNullOrBlank()) return
        loading = true
        error = null
        scope.launch {
            val result = withContext(Dispatchers.IO) { runCatching { download(src, pageUrl) } }
            loading = false
            result.onSuccess { picked = it }.onFailure { error = "Couldn't get that picture (${it.message ?: it.javaClass.simpleName}). Try opening it first." }
        }
    }

    BackHandler(enabled = canGoBack) { web?.goBack() }

    Column(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            TipIconButton(R.drawable.ic_close, "Close", onBack)
            SearchField(
                query.orEmpty(), { query = it }, "Search for a picture", Modifier.weight(1f),
                onSearch = { query?.takeIf { it.isNotBlank() }?.let { web?.loadUrl(searchUrl(it)) } },
            )
            TipIconButton(R.drawable.ic_open_in_new, "Open in your browser", {
                val url = web?.url ?: query?.let(::searchUrl) ?: return@TipIconButton
                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
            })
        }
        Surface(
            color = MaterialTheme.colorScheme.secondaryContainer,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 8.dp),
        ) {
            Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                MaterialIcon(R.drawable.ic_touch_app, null, Modifier.size(22.dp), MaterialTheme.colorScheme.onSecondaryContainer)
                Spacer(Modifier.width(10.dp))
                Text(
                    error ?: "Open a picture, then long-press it to use it",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
        }
        if (progress in 1..99 || loading) {
            LinearProgressIndicator(
                progress = { if (loading) 0.5f else progress / 100f },
                modifier = Modifier.fillMaxWidth(),
            )
            // Downloading the picture has no amount: a steady tick. A page loading fills up: ticks that firm up.
            if (loading) IndeterminateHaptics() else ProgressHaptics(progress / 100f)
        }
        val start = query
        if (start == null) {
            Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator(); IndeterminateHaptics() }
        } else {
            AndroidView(
                modifier = Modifier.fillMaxSize().navigationBarsPadding(),
                factory = { ctx ->
                    WebView(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.loadWithOverviewMode = true
                        settings.useWideViewPort = true
                        webViewClient = object : WebViewClient() {
                            override fun doUpdateVisitedHistory(view: WebView, url: String?, isReload: Boolean) {
                                canGoBack = view.canGoBack()
                            }
                        }
                        webChromeClient = object : WebChromeClient() {
                            override fun onProgressChanged(view: WebView, newProgress: Int) {
                                progress = newProgress
                            }
                        }
                        setOnLongClickListener { v ->
                            val view = v as WebView
                            val hit = view.hitTestResult
                            when (hit.type) {
                                WebView.HitTestResult.IMAGE_TYPE -> {
                                    use(hit.extra, view.url)
                                    true
                                }
                                // An image inside a link: ask for the image itself, not the link.
                                WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE -> {
                                    val msg = Handler(Looper.getMainLooper()) { m: Message ->
                                        use(m.data.getString("src") ?: hit.extra, view.url)
                                        true
                                    }.obtainMessage()
                                    view.requestImageRef(msg)
                                    true
                                }
                                else -> false
                            }
                        }
                        loadUrl(searchUrl(start))
                        web = this
                    }
                },
                onRelease = { it.destroy() },
            )
        }
    }

    picked?.let { pic ->
        val c = contact
        // onUse sets the picture on the picker's background thread; onDone then reports it on the main one.
        val outcome = remember(pic) { java.util.concurrent.atomic.AtomicReference<Pair<String?, Assign.Previous?>?>(null) }
        PictureCropSheet(
            pic.bitmap,
            onDismiss = { picked = null },
            onUse = { square -> if (c != null) outcome.set(Assign.setPhoto(context, c, square)) },
            onDone = {
                picked = null
                val result = outcome.get()
                if (c != null && result != null) scope.launch {
                    val (failed, previous) = result
                    ContactsStore.refresh(context, 200)
                    if (failed != null) {
                        Haptics.play(context, Haptic.REJECT)
                        error = "Couldn't set the picture: $failed"
                    } else {
                        PendingSnack.next = PendingSnack.Snack(c.id, "Picture set for ${c.name}", previous?.let { p ->
                            {
                                val ok = withContext(Dispatchers.IO) { Assign.undo(context, c.id, p) }
                                ContactsStore.refresh(context, 200)
                                if (ok) "Put back as it was" else "Couldn't undo it"
                            }
                        })
                        onBack()
                    }
                }
            },
            // The result is the square around the circle; contacts apps round it off themselves.
            shape = CropShape.Circle,
            longSide = MAX_SIDE,
            words = CropWords(
                title = "Use this picture for ${c?.name ?: "this contact"}?",
                hint = "Drag and pinch to fit the circle",
                cancel = "Cancel",
                use = "Set as picture",
            ),
            source = pic.source,
            mayShrink = false,
        )
    }
}

/** Downloads [src] (an http(s) or data: URL) and decodes it, at most [MAX_SIDE] px. */
private fun download(src: String, pageUrl: String?): WebPicture {
    val bytes: ByteArray
    val source: String
    if (src.startsWith("data:")) {
        val comma = src.indexOf(',')
        require(comma > 0) { "not a picture" }
        val meta = src.substring(5, comma)
        val body = src.substring(comma + 1)
        bytes = if (meta.endsWith(";base64")) Base64.decode(body, Base64.DEFAULT) else Uri.decode(body).toByteArray()
        source = pageUrl?.let { Uri.parse(it).host }?.removePrefix("www.") ?: "the web"
    } else {
        val conn = URL(src).openConnection() as HttpURLConnection
        conn.connectTimeout = 15_000
        conn.readTimeout = 20_000
        conn.instanceFollowRedirects = true
        conn.setRequestProperty("User-Agent", runCatching { WebSettings.getDefaultUserAgent(null) }.getOrNull() ?: "Mozilla/5.0 (Linux; Android)")
        CookieManager.getInstance().getCookie(src)?.let { conn.setRequestProperty("Cookie", it) }
        pageUrl?.let { conn.setRequestProperty("Referer", it) }
        try {
            if (conn.responseCode !in 200..299) error("the site answered ${conn.responseCode}")
            val out = ByteArrayOutputStream()
            conn.inputStream.use { input ->
                val buf = ByteArray(64 * 1024)
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    out.write(buf, 0, n)
                    if (out.size() > MAX_DOWNLOAD) error("it's larger than 25 MB")
                }
            }
            bytes = out.toByteArray()
        } finally {
            conn.disconnect()
        }
        source = Uri.parse(src).host?.removePrefix("www.") ?: "the web"
    }
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    require(bounds.outWidth > 0 && bounds.outHeight > 0) { "not a picture Android can read" }
    var sample = 1
    while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX_SIDE) sample *= 2
    val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
        ?: error("not a picture Android can read")
    return WebPicture(bmp, "$source · ${bounds.outWidth} × ${bounds.outHeight}")
}

