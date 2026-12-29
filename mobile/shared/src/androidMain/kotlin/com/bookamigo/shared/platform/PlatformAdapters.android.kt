package com.bookamigo.shared.platform

import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.MarkerState
import com.google.maps.android.compose.rememberCameraPositionState
import android.content.Intent
import android.net.Uri
import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.encodeToString
import java.net.HttpURLConnection
import java.net.URL
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import java.security.KeyStore
import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.sinh
import kotlin.math.tan

actual fun platformName(): String = "Android"

private class AndroidKeystoreSessionStorage(private val context: Context) : SecureTokenStorage {
    private val prefs = context.getSharedPreferences("bookamigo_secure_session", Context.MODE_PRIVATE)
    private val alias = "bookamigo.session.v1"
    private val json = Json { ignoreUnknownKeys = true }

    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        if (!store.containsAlias(alias)) {
            KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply {
                init(KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setUserAuthenticationRequired(false)
                    .build())
                generateKey()
            }
        }
        return (store.getEntry(alias, null) as KeyStore.SecretKeyEntry).secretKey
    }

    override suspend fun saveSession(token: String, user: com.bookamigo.shared.model.AuthUser, refreshToken: String?) {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, key()) }
        val payload = json.encodeToString(StoredAuthSession(token, user, refreshToken)).toByteArray(Charsets.UTF_8)
        val value = Base64.encodeToString(cipher.iv, Base64.NO_WRAP) + ":" + Base64.encodeToString(cipher.doFinal(payload), Base64.NO_WRAP)
        check(prefs.edit().putString("session", value).commit()) { "Unable to persist secure session." }
    }

    override suspend fun getSession(): StoredAuthSession? = runCatching {
        val parts = prefs.getString("session", null)?.split(":", limit = 2) ?: return null
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, Base64.decode(parts[0], Base64.DEFAULT)))
        }
        json.decodeFromString<StoredAuthSession>(cipher.doFinal(Base64.decode(parts[1], Base64.DEFAULT)).toString(Charsets.UTF_8))
    }.getOrNull()

    override suspend fun clearSession() { prefs.edit().remove("session").commit() }
}

object AndroidAppContext {
    var applicationContext: Context? = null
}


actual fun createPlatformTokenStorage(): SecureTokenStorage =
    AndroidAppContext.applicationContext?.let(::AndroidKeystoreSessionStorage)
        ?: InMemoryTokenStorage()

/**
 * Native Android Firebase bridge populated by `mobile/android` MainActivity/Application
 * using `com.google.firebase.auth.FirebaseAuth` and `FirebaseMessaging`.
 */
object AndroidFirebaseBridge {
    var authAdapter: FirebaseAuthAdapter? = null
    var pushAdapter: PushNotificationAdapter? = null
}

object AndroidLocationBridge { var provider: LocationProvider? = null }

private class DefaultAndroidLocationProvider : LocationProvider {
    override fun isConfigured() = AndroidLocationBridge.provider?.isConfigured() ?: false
    override suspend fun requestPermission() = AndroidLocationBridge.provider?.requestPermission() ?: false
    override suspend fun getCurrentLocation() = AndroidLocationBridge.provider?.getCurrentLocation()
    override suspend fun reverseGeocode(latitude: Double, longitude: Double) = AndroidLocationBridge.provider?.reverseGeocode(latitude, longitude)
    override fun startUpdates(intervalMillis: Long, onUpdate: (LocationSample) -> Unit) = AndroidLocationBridge.provider?.startUpdates(intervalMillis, onUpdate) ?: Unit
    override fun stopUpdates() { AndroidLocationBridge.provider?.stopUpdates() }
}

actual fun createLocationProvider(): LocationProvider = DefaultAndroidLocationProvider()

private object OsmTileCache {
    private val tiles = LinkedHashMap<String, Bitmap>(64, 0.75f, true)

    @Synchronized
    fun get(key: String): Bitmap? = tiles[key]

    @Synchronized
    fun put(key: String, bmp: Bitmap) {
        tiles[key] = bmp
        if (tiles.size > 48) {
            val firstKey = tiles.keys.firstOrNull()
            if (firstKey != null) tiles.remove(firstKey)
        }
    }
}

private suspend fun fetchOsmTileBitmap(z: Int, x: Int, y: Int): Bitmap? = withContext(Dispatchers.IO) {
    val maxTile = 1 shl z
    if (y < 0 || y >= maxTile) return@withContext null
    val wrappedX = ((x % maxTile) + maxTile) % maxTile
    val cacheKey = "$z/$wrappedX/$y"
    OsmTileCache.get(cacheKey)?.let { return@withContext it }
    runCatching {
        val conn = (URL("https://tile.openstreetmap.org/$z/$wrappedX/$y.png").openConnection() as HttpURLConnection).apply {
            connectTimeout = 6000
            readTimeout = 6000
            setRequestProperty("User-Agent", "BookAmigo-Android/1.0 (https://bookamigo.in)")
        }
        try {
            if (conn.responseCode in 200..299) {
                conn.inputStream.use { input ->
                    BitmapFactory.decodeStream(input)?.also { bmp ->
                        OsmTileCache.put(cacheKey, bmp)
                    }
                }
            } else {
                null
            }
        } finally {
            conn.disconnect()
        }
    }.getOrNull()
}

private suspend fun buildCenteredMapPreview(latitude: Double, longitude: Double, zoom: Int): ImageBitmap? = coroutineScope {
    val clampedLat = latitude.coerceIn(-85.0511, 85.0511)
    val n = (1 shl zoom).toDouble()
    val xExact = (longitude + 180.0) / 360.0 * n
    val latRad = clampedLat * PI / 180.0
    val yExact = (1.0 - ln(tan(latRad) + 1.0 / cos(latRad)) / PI) / 2.0 * n
    val cx = floor(xExact).toInt()
    val cy = floor(yExact).toInt()
    val fracX = ((xExact - cx) * 256.0).toInt().coerceIn(0, 255)
    val fracY = ((yExact - cy) * 256.0).toInt().coerceIn(0, 255)

    val jobs = (-1..1).flatMap { dy ->
        (-1..1).map { dx ->
            async { (dx to dy) to fetchOsmTileBitmap(zoom, cx + dx, cy + dy) }
        }
    }
    val results = jobs.awaitAll()
    if (results.none { it.second != null }) return@coroutineScope null

    withContext(Dispatchers.Default) {
        val composite = Bitmap.createBitmap(768, 768, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(composite)
        canvas.drawColor(android.graphics.Color.rgb(236, 232, 222))
        results.forEach { (offset, bmp) ->
            if (bmp != null) {
                val left = (offset.first + 1) * 256f
                val top = (offset.second + 1) * 256f
                canvas.drawBitmap(bmp, left, top, null)
            }
        }
        val cropLeft = fracX.coerceIn(0, 256)
        val cropTop = (86 + fracY).coerceIn(0, 428)
        Bitmap.createBitmap(composite, cropLeft, cropTop, 512, 340).asImageBitmap()
    }
}

private fun hasConfiguredGoogleMapsKey(context: Context): Boolean = runCatching {
    val info = context.packageManager.getApplicationInfo(context.packageName, PackageManager.GET_META_DATA)
    val key = info.metaData?.getString("com.google.android.geo.API_KEY")?.trim().orEmpty()
    key.isNotEmpty() && !key.startsWith("YOUR_", ignoreCase = true) && !key.startsWith("\${")
}.getOrDefault(false)

@Composable
actual fun AuthorizedMap(latitude: Double, longitude: Double, label: String) {
    val context = LocalContext.current
    val useGoogleSdk = remember(context) { hasConfiguredGoogleMapsKey(context) }

    if (useGoogleSdk) {
        val point = LatLng(latitude, longitude)
        val camera = rememberCameraPositionState {
            position = CameraPosition.fromLatLngZoom(point, 15f)
        }
        LaunchedEffect(latitude, longitude) {
            camera.position = CameraPosition.fromLatLngZoom(point, 15f)
        }
        GoogleMap(modifier = Modifier.fillMaxWidth().height(240.dp), cameraPositionState = camera) {
            Marker(state = MarkerState(point), title = label)
        }
    } else {
        var zoom by remember(latitude, longitude) { mutableStateOf(16) }
        var mapBitmap by remember(latitude, longitude) { mutableStateOf<ImageBitmap?>(null) }
        var loadingMap by remember(latitude, longitude) { mutableStateOf(true) }

        LaunchedEffect(latitude, longitude, zoom) {
            loadingMap = mapBitmap == null
            mapBitmap = buildCenteredMapPreview(latitude, longitude, zoom)
            loadingMap = false
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(230.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFFEAE6DA))
                .border(1.dp, Color(0xFFD0C9B8), RoundedCornerShape(12.dp))
                .clickable { openExternalDirections(latitude, longitude, null, label) },
        ) {
            val img = mapBitmap
            if (img != null) {
                Image(
                    bitmap = img,
                    contentDescription = "Customer Service Location Map",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Column(
                    modifier = Modifier.align(Alignment.Center).padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (loadingMap) {
                        CircularProgressIndicator(modifier = Modifier.size(26.dp), strokeWidth = 2.5.dp, color = Color(0xFF002248))
                        Text("Loading street map...", style = MaterialTheme.typography.labelMedium, color = Color(0xFF002248))
                    } else {
                        Icon(Icons.Default.LocationOn, contentDescription = null, tint = Color(0xFF002248), modifier = Modifier.size(36.dp))
                        Text("Tap to open exact pin in Google Maps", style = MaterialTheme.typography.labelMedium, color = Color(0xFF002248), fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            // Centered BookAmigo pinpoint marker
            if (img != null) {
                Column(
                    modifier = Modifier.align(Alignment.Center).offset(y = (-14).dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Surface(
                        color = Color(0xFF002248),
                        shape = RoundedCornerShape(8.dp),
                        shadowElevation = 3.dp,
                    ) {
                        Text(
                            text = label,
                            color = Color(0xFFFFD25A),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                    Spacer(Modifier.height(2.dp))
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFFFFFFF).copy(alpha = 0.9f))
                            .border(2.dp, Color(0xFF002248), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Default.LocationOn,
                            contentDescription = "Customer Pin",
                            tint = Color(0xFFD32F2F),
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
            }

            // Top-left coordinate & map attribution pill
            Surface(
                modifier = Modifier.align(Alignment.BottomStart).padding(8.dp),
                color = Color(0xEEFFFFFF),
                shape = RoundedCornerShape(6.dp),
            ) {
                Text(
                    text = "${String.format("%.4f", latitude)}, ${String.format("%.4f", longitude)} • Tap for Maps",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF002248),
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }

            // Working + / - Zoom controls on bottom-right
            Column(
                modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Surface(
                    onClick = { if (zoom < 18) zoom += 1 },
                    color = Color(0xEEFFFFFF),
                    shape = RoundedCornerShape(6.dp),
                    shadowElevation = 2.dp,
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Zoom in", tint = Color(0xFF002248), modifier = Modifier.padding(6.dp).size(18.dp))
                }
                Surface(
                    onClick = { if (zoom > 13) zoom -= 1 },
                    color = Color(0xEEFFFFFF),
                    shape = RoundedCornerShape(6.dp),
                    shadowElevation = 2.dp,
                ) {
                    Icon(Icons.Default.Remove, contentDescription = "Zoom out", tint = Color(0xFF002248), modifier = Modifier.padding(6.dp).size(18.dp))
                }
            }
        }
    }
}

private fun offsetMercatorCoordinates(
    latitude: Double,
    longitude: Double,
    zoom: Int,
    deltaMercatorPxX: Double,
    deltaMercatorPxY: Double,
): Pair<Double, Double> {
    val worldPx = (1 shl zoom).toDouble() * 256.0
    val clampedLat = latitude.coerceIn(-85.0511, 85.0511)
    val curX = ((longitude + 180.0) / 360.0) * worldPx
    val latRad = clampedLat * PI / 180.0
    val curY = ((1.0 - ln(tan(latRad) + 1.0 / cos(latRad)) / PI) / 2.0) * worldPx

    val nextX = ((curX + deltaMercatorPxX) % worldPx + worldPx) % worldPx
    val nextY = (curY + deltaMercatorPxY).coerceIn(1.0, worldPx - 1.0)
    val nextLng = (nextX / worldPx) * 360.0 - 180.0
    val latN = PI - 2.0 * PI * (nextY / worldPx)
    val nextLat = (180.0 / PI) * atan(sinh(latN))
    return nextLat to nextLng
}

@Composable
actual fun InteractiveLocationPickerMap(
    latitude: Double,
    longitude: Double,
    markerLabel: String,
    onLocationChanged: (Double, Double) -> Unit,
    modifier: Modifier,
) {
    val context = LocalContext.current
    val useGoogleSdk = remember(context) { hasConfiguredGoogleMapsKey(context) }

    if (useGoogleSdk) {
        val point = LatLng(latitude, longitude)
        val camera = rememberCameraPositionState {
            position = CameraPosition.fromLatLngZoom(point, 16f)
        }
        LaunchedEffect(latitude, longitude) {
            camera.position = CameraPosition.fromLatLngZoom(point, camera.position.zoom.coerceAtLeast(15f))
        }
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(176.dp)
                .clip(RoundedCornerShape(14.dp))
                .border(1.dp, Color(0xFFD0C9B8), RoundedCornerShape(14.dp)),
        ) {
            GoogleMap(
                modifier = Modifier.fillMaxSize(),
                cameraPositionState = camera,
                onMapClick = { tapped -> onLocationChanged(tapped.latitude, tapped.longitude) },
            ) {
                Marker(state = MarkerState(point), title = markerLabel)
            }
        }
    } else {
        var zoom by remember { mutableStateOf(16) }
        var mapBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
        var loadingMap by remember { mutableStateOf(true) }
        var boxSize by remember { mutableStateOf(IntSize(512, 340)) }
        var dragStartLatLng by remember { mutableStateOf(latitude to longitude) }
        var dragDeltaPx by remember { mutableStateOf(0f to 0f) }

        val currentLat by rememberUpdatedState(latitude)
        val currentLng by rememberUpdatedState(longitude)
        val currentZoom by rememberUpdatedState(zoom)
        val currentOnChanged by rememberUpdatedState(onLocationChanged)

        LaunchedEffect(latitude, longitude, zoom) {
            loadingMap = mapBitmap == null
            mapBitmap = buildCenteredMapPreview(latitude, longitude, zoom)
            loadingMap = false
        }

        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(176.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xFFEAE6DA))
                .border(1.dp, Color(0xFFD0C9B8), RoundedCornerShape(14.dp))
                .onSizeChanged { boxSize = it }
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        val w = boxSize.width.toFloat().coerceAtLeast(1f)
                        val h = boxSize.height.toFloat().coerceAtLeast(1f)
                        val scale = maxOf(w / 512f, h / 340f)
                        val dMx = (offset.x - w / 2f) / scale
                        val dMy = (offset.y - h / 2f) / scale
                        val (newLat, newLng) = offsetMercatorCoordinates(
                            currentLat,
                            currentLng,
                            currentZoom,
                            dMx.toDouble(),
                            dMy.toDouble(),
                        )
                        currentOnChanged(newLat, newLng)
                    }
                }
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = {
                            dragStartLatLng = currentLat to currentLng
                            dragDeltaPx = 0f to 0f
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            val nx = dragDeltaPx.first + dragAmount.x
                            val ny = dragDeltaPx.second + dragAmount.y
                            dragDeltaPx = nx to ny
                            val w = boxSize.width.toFloat().coerceAtLeast(1f)
                            val h = boxSize.height.toFloat().coerceAtLeast(1f)
                            val scale = maxOf(w / 512f, h / 340f)
                            val (previewLat, previewLng) = offsetMercatorCoordinates(
                                dragStartLatLng.first,
                                dragStartLatLng.second,
                                currentZoom,
                                (-nx / scale).toDouble(),
                                (-ny / scale).toDouble(),
                            )
                            currentOnChanged(previewLat, previewLng)
                        },
                    )
                },
        ) {
            val img = mapBitmap
            if (img != null) {
                Image(
                    bitmap = img,
                    contentDescription = "Interactive Street Pin Map",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Column(
                    modifier = Modifier.align(Alignment.Center).padding(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (loadingMap) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp, color = Color(0xFF002248))
                        Text("Loading street map...", style = MaterialTheme.typography.labelSmall, color = Color(0xFF002248))
                    } else {
                        Icon(Icons.Default.LocationOn, contentDescription = null, tint = Color(0xFF002248), modifier = Modifier.size(28.dp))
                        Text("Drag or tap map to adjust pin", style = MaterialTheme.typography.labelSmall, color = Color(0xFF002248))
                    }
                }
            }

            // Center cross-hair pin
            Column(
                modifier = Modifier.align(Alignment.Center).offset(y = (-12).dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Surface(
                    color = Color(0xFF002248),
                    shape = RoundedCornerShape(8.dp),
                    shadowElevation = 2.dp,
                ) {
                    Text(
                        text = markerLabel.ifBlank { "Tap or drag map" },
                        color = Color(0xFFFFD25A),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }
                Spacer(Modifier.height(2.dp))
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.92f))
                        .border(2.dp, Color(0xFF002248), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Default.LocationOn,
                        contentDescription = "Selected Location Pin",
                        tint = Color(0xFFD32F2F),
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            Surface(
                modifier = Modifier.align(Alignment.BottomStart).padding(8.dp),
                color = Color(0xEEFFFFFF),
                shape = RoundedCornerShape(6.dp),
            ) {
                Text(
                    text = "Tap or drag map to move pin (${String.format("%.4f", latitude)}, ${String.format("%.4f", longitude)})",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF002248),
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }

            Column(
                modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Surface(
                    onClick = { if (zoom < 18) zoom += 1 },
                    color = Color(0xEEFFFFFF),
                    shape = RoundedCornerShape(6.dp),
                    shadowElevation = 2.dp,
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Zoom in", tint = Color(0xFF002248), modifier = Modifier.padding(5.dp).size(16.dp))
                }
                Surface(
                    onClick = { if (zoom > 13) zoom -= 1 },
                    color = Color(0xEEFFFFFF),
                    shape = RoundedCornerShape(6.dp),
                    shadowElevation = 2.dp,
                ) {
                    Icon(Icons.Default.Remove, contentDescription = "Zoom out", tint = Color(0xFF002248), modifier = Modifier.padding(5.dp).size(16.dp))
                }
            }
        }
    }
}

actual fun openNavigation(latitude: Double, longitude: Double) {
    openExternalDirections(latitude, longitude, null, null)
}

actual fun openExternalDirections(
    latitude: Double?,
    longitude: Double?,
    formattedAddress: String?,
    label: String?,
): Boolean {
    AndroidDirectionsBridge.open?.let { handler ->
        return handler(latitude, longitude, formattedAddress, label)
    }
    if (isValidCoordinatePair(latitude, longitude) && AndroidNavigationBridge.open != null) {
        AndroidNavigationBridge.open?.invoke(latitude!!, longitude!!)
        return true
    }
    return false
}

object AndroidNavigationBridge { var open: ((Double, Double) -> Unit)? = null }

object AndroidDirectionsBridge {
    var open: ((Double?, Double?, String?, String?) -> Boolean)? = null
}

private class DefaultAndroidFirebaseAuthAdapter : FirebaseAuthAdapter {
    override fun isConfigured(): Boolean = AndroidFirebaseBridge.authAdapter?.isConfigured() ?: false

    override suspend fun sendOtp(phoneNumber: String): FirebasePhoneAuthResult =
        AndroidFirebaseBridge.authAdapter?.sendOtp(phoneNumber)
            ?: FirebasePhoneAuthResult.Unavailable(
                "Android FirebaseAuth bridge is not initialized."
            )

    override suspend fun verifyOtp(
        verificationId: String,
        code: String,
    ): FirebasePhoneAuthResult =
        AndroidFirebaseBridge.authAdapter?.verifyOtp(verificationId, code)
            ?: FirebasePhoneAuthResult.Unavailable(
                "Android FirebaseAuth bridge is not initialized."
            )

    override fun setAutoVerifiedListener(
        listener: ((verificationId: String, result: FirebasePhoneAuthResult) -> Unit)?,
    ) {
        AndroidFirebaseBridge.authAdapter?.setAutoVerifiedListener(listener)
    }
}

object AndroidRazorpayBridge {
    var adapter: RazorpayCheckoutAdapter? = null
}

actual fun createRazorpayCheckoutAdapter(): RazorpayCheckoutAdapter = object : RazorpayCheckoutAdapter {
    override fun isConfigured(): Boolean = AndroidRazorpayBridge.adapter?.isConfigured() ?: false
    override suspend fun openCheckout(
        keyId: String,
        orderId: String,
        amountPaise: Int,
        currency: String,
        description: String,
        customerName: String?,
        customerEmail: String?,
        customerPhone: String?,
    ): RazorpayCheckoutResult = AndroidRazorpayBridge.adapter?.openCheckout(
        keyId = keyId,
        orderId = orderId,
        amountPaise = amountPaise,
        currency = currency,
        description = description,
        customerName = customerName,
        customerEmail = customerEmail,
        customerPhone = customerPhone,
    ) ?: RazorpayCheckoutResult.Error(-1, "Razorpay checkout bridge is not initialized.")
}

private class DefaultAndroidPushNotificationAdapter : PushNotificationAdapter {
    override fun isConfigured(): Boolean = AndroidFirebaseBridge.pushAdapter?.isConfigured() ?: false
    override suspend fun requestPermission(): Boolean =
        AndroidFirebaseBridge.pushAdapter?.requestPermission() ?: false
    override suspend fun getFcmToken(): String? =
        AndroidFirebaseBridge.pushAdapter?.getFcmToken()
}

actual fun createFirebaseAuthAdapter(): FirebaseAuthAdapter = DefaultAndroidFirebaseAuthAdapter()

actual fun createPushNotificationAdapter(): PushNotificationAdapter =
    DefaultAndroidPushNotificationAdapter()

actual fun upcomingIstDates(days: Int): List<Pair<String, String>> {
    val zone = java.time.ZoneId.of("Asia/Kolkata")
    val today = java.time.LocalDate.now(zone)
    val fmtLabel = java.time.format.DateTimeFormatter.ofPattern("MMM d")
    return (0 until days).map { offset ->
        val d = today.plusDays(offset.toLong())
        d.format(fmtLabel) to d.toString()
    }
}

object AndroidFilePickerBridge {
    var pickerAdapter: FilePickerAdapter? = null
}

object AndroidBackBridge {
    var onBack: (() -> Boolean)? = null
}

actual fun registerBackHandler(onBack: (() -> Boolean)?) {
    AndroidBackBridge.onBack = onBack
}

actual fun createFilePickerAdapter(): FilePickerAdapter = object : FilePickerAdapter {
    override fun isConfigured(): Boolean = AndroidFilePickerBridge.pickerAdapter?.isConfigured() ?: false
    override suspend fun pickFile(allowedMimeTypes: List<String>): SelectedFile? =
        AndroidFilePickerBridge.pickerAdapter?.pickFile(allowedMimeTypes)
}

object AndroidMediaCaptureBridge {
    var captureAdapter: MediaCaptureAdapter? = null
}

actual fun createMediaCaptureAdapter(): MediaCaptureAdapter = object : MediaCaptureAdapter {
    override fun isCameraSupported(): Boolean =
        AndroidMediaCaptureBridge.captureAdapter?.isCameraSupported() ?: false

    override suspend fun capturePhoto(): MediaPickResult =
        AndroidMediaCaptureBridge.captureAdapter?.capturePhoto()
            ?: MediaPickResult.Error("Camera capture is unavailable on this device.")

    override suspend fun pickImageFromGallery(): MediaPickResult =
        AndroidMediaCaptureBridge.captureAdapter?.pickImageFromGallery()
            ?: MediaPickResult.Error("Gallery picker is unavailable on this device.")

    override suspend fun pickDocument(allowedMimeTypes: List<String>): MediaPickResult =
        AndroidMediaCaptureBridge.captureAdapter?.pickDocument(allowedMimeTypes)
            ?: MediaPickResult.Error("Document picker is unavailable on this device.")
}

object AndroidVoiceBioBridge {
    var adapter: VoiceBioAdapter? = null
}

actual fun createVoiceBioAdapter(): VoiceBioAdapter = object : VoiceBioAdapter {
    override fun isSpeechRecognitionSupported(): Boolean =
        AndroidVoiceBioBridge.adapter?.isSpeechRecognitionSupported() ?: false

    override fun isAudioRecordingSupported(): Boolean =
        AndroidVoiceBioBridge.adapter?.isAudioRecordingSupported() ?: false

    override suspend fun speakAndTranscribe(languageTag: String): VoiceCaptureResult =
        AndroidVoiceBioBridge.adapter?.speakAndTranscribe(languageTag)
            ?: VoiceCaptureResult.Error("Speech recognition is unavailable on this device.")

    override suspend fun startAudioRecording(): Result<Unit> =
        AndroidVoiceBioBridge.adapter?.startAudioRecording()
            ?: Result.failure(IllegalStateException("Voice recording is unavailable on this device."))

    override suspend fun stopAudioRecording(): VoiceCaptureResult =
        AndroidVoiceBioBridge.adapter?.stopAudioRecording()
            ?: VoiceCaptureResult.Error("Voice recording is unavailable on this device.")

    override suspend fun playAudio(bytes: ByteArray): Result<Unit> =
        AndroidVoiceBioBridge.adapter?.playAudio(bytes)
            ?: Result.failure(IllegalStateException("Audio playback is unavailable on this device."))

    override suspend fun playAudioUrl(url: String): Result<Unit> =
        AndroidVoiceBioBridge.adapter?.playAudioUrl(url)
            ?: Result.failure(IllegalStateException("Audio playback is unavailable on this device."))

    override fun stopPlayback() {
        AndroidVoiceBioBridge.adapter?.stopPlayback()
    }
}

actual fun decodeImageBitmap(bytes: ByteArray): ImageBitmap? = runCatching {
    android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
}.getOrNull()

actual fun currentUtcMillis(): Long = System.currentTimeMillis()

actual fun formatEpochMillisToDisplayDate(utcMillis: Long): String = runCatching {
    val instant = java.time.Instant.ofEpochMilli(utcMillis)
    val localDate = instant.atZone(java.time.ZoneOffset.UTC).toLocalDate()
    localDate.format(java.time.format.DateTimeFormatter.ofPattern("dd MMM yyyy"))
}.getOrElse { "" }

object AndroidNotificationSettingsBridge {
    var openSettings: (() -> Boolean)? = null
}

actual fun areNotificationsEnabled(): Boolean {
    val ctx = AndroidAppContext.applicationContext ?: return false
    return runCatching {
        androidx.core.app.NotificationManagerCompat.from(ctx).areNotificationsEnabled()
    }.getOrDefault(false)
}

actual fun openNotificationSettings(): Boolean {
    AndroidNotificationSettingsBridge.openSettings?.let { return it() }
    val ctx = AndroidAppContext.applicationContext ?: return false
    return runCatching {
        val intent = Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, ctx.packageName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        ctx.startActivity(intent)
        true
    }.getOrDefault(false)
}
