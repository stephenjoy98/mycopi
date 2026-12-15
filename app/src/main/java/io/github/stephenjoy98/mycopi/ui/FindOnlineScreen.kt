package io.github.stephenjoy98.mycopi.ui

import io.github.stephenjoy98.common.haptics.*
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.text.input.ImeAction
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
            TextField(
                value = query.orEmpty(),
                onValueChange = { query = it },
                singleLine = true,
                leadingIcon = { MaterialIcon(R.drawable.ic_search, null) },
                placeholder = { Text("Search for a picture") },
                shape = RoundedCornerShape(28.dp),
                colors = TextFieldDefaults.colors(
                    focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                ),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { query?.takeIf { it.isNotBlank() }?.let { web?.loadUrl(searchUrl(it)) } }),
                modifier = Modifier.weight(1f),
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
        }
        val start = query
        if (start == null) {
            Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }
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
        CropSheet(
            pic, c?.name ?: "this contact",
            onDismiss = { picked = null },
            onUse = { square ->
                picked = null
                if (c == null) return@CropSheet
                scope.launch {
                    val (failed, previous) = withContext(Dispatchers.IO) { Assign.setPhoto(context, c, square) }
                    ContactsStore.refresh(context, 200)
                    if (failed != null) {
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

/** Shows the picture under a circle; drag and pinch to fit, then [onUse] gets the square around the circle. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CropSheet(pic: WebPicture, name: String, onDismiss: () -> Unit, onUse: (Bitmap) -> Unit) {
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val image = remember(pic) { pic.bitmap.asImageBitmap() }
    var zoom by remember(pic) { mutableFloatStateOf(1f) }
    var offset by remember(pic) { mutableStateOf(Offset.Zero) }
    var boxPx by remember { mutableFloatStateOf(1f) }
    val w = pic.bitmap.width.toFloat()
    val h = pic.bitmap.height.toFloat()

    // Pixels on screen per picture pixel, and the clamped offset that keeps the square covered.
    fun scale(box: Float) = max(box / w, box / h) * zoom
    fun clamp(o: Offset, box: Float): Offset {
        val k = scale(box)
        val mx = max(0f, (w * k - box) / 2)
        val my = max(0f, (h * k - box) / 2)
        return Offset(o.x.coerceIn(-mx, mx), o.y.coerceIn(-my, my))
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet, containerColor = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Column(Modifier.padding(horizontal = 24.dp).navigationBarsPadding().padding(bottom = 16.dp)) {
            Text("Use this picture for $name?", style = MaterialTheme.typography.titleLarge)
            Text("Drag and pinch to fit the circle", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(16.dp))
            BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                val side = min(maxWidth.value, 320f).dp
                val density = LocalDensity.current
                boxPx = with(density) { side.toPx() }
                Canvas(
                    Modifier.size(side).clipToBounds().pointerInput(pic) {
                        detectTransformGestures { _, pan, gestureZoom, _ ->
                            zoom = (zoom * gestureZoom).coerceIn(1f, 6f)
                            offset = clamp(offset + pan, size.width.toFloat())
                        }
                    },
                ) {
                    val box = size.width
                    val k = scale(box)
                    val o = clamp(offset, box)
                    val dw = w * k
                    val dh = h * k
                    drawImage(
                        image,
                        dstOffset = IntOffset((box / 2 - dw / 2 + o.x).roundToInt(), (box / 2 - dh / 2 + o.y).roundToInt()),
                        dstSize = IntSize(dw.roundToInt(), dh.roundToInt()),
                    )
                    val hole = Path().apply {
                        fillType = PathFillType.EvenOdd
                        addRect(Rect(0f, 0f, box, box))
                        addOval(Rect(4f, 4f, box - 4f, box - 4f))
                    }
                    drawPath(hole, Color.Black.copy(alpha = 0.55f))
                    drawCircle(Color.White, radius = box / 2 - 4f, style = Stroke(width = 2.dp.toPx()))
                }
            }
            Text(
                "From ${pic.source}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 12.dp),
            )
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth().widthIn(max = 480.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onClick = tapped(onClick = onDismiss), modifier = Modifier.weight(1f).height(48.dp)) { Text("Cancel") }
                Button(
                    onClick = tapped {
                        val box = boxPx
                        val k = scale(box)
                        val o = clamp(offset, box)
                        val left = ((w * k / 2 - box / 2 - o.x) / k).coerceAtLeast(0f)
                        val top = ((h * k / 2 - box / 2 - o.y) / k).coerceAtLeast(0f)
                        val sidePx = min(box / k, min(w - left, h - top)).toInt().coerceAtLeast(1)
                        val square = Bitmap.createBitmap(pic.bitmap, left.toInt(), top.toInt(), sidePx, sidePx)
                        onUse(if (sidePx > MAX_SIDE) Bitmap.createScaledBitmap(square, MAX_SIDE, MAX_SIDE, true) else square)
                    },
                    modifier = Modifier.weight(1f).height(48.dp),
                ) { Text("Set as picture") }
            }
        }
    }
}
