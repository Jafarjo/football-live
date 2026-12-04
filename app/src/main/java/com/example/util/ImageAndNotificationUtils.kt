package com.example.util

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.util.Base64
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.R
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object ImageLogoHelper {
  private const val MAX_DIMENSION_PX = 128
  private const val MAX_BASE64_LENGTH = 50_000

  private data class CacheKey(
    val length: Int,
    val hash: Int,
    val head: String,
    val tail: String,
  )

  private val bitmapCache = object : LruCache<CacheKey, ImageBitmap>(180) {}

  private fun cacheKeyFor(base64: String): CacheKey =
    CacheKey(
      length = base64.length,
      hash = base64.hashCode(),
      head = base64.take(16),
      tail = base64.takeLast(16),
    )

  fun getCachedBitmap(base64: String?): ImageBitmap? {
    if (base64.isNullOrBlank()) return null
    val key = cacheKeyFor(base64)
    return synchronized(bitmapCache) { bitmapCache.get(key) }
  }

  suspend fun encodeUriToBase64Async(context: Context, uri: Uri): String? =
    withContext(Dispatchers.IO) { encodeUriToBase64(context, uri) }

  suspend fun decodeBase64Async(base64: String?): ImageBitmap? {
    if (base64.isNullOrBlank()) return null
    getCachedBitmap(base64)?.let { return it }
    return withContext(Dispatchers.Default) { decodeBase64ToImageBitmap(base64) }
  }

  fun encodeUriToBase64(context: Context, uri: Uri): String? {
    return try {
      val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
      context.contentResolver.openInputStream(uri)?.use { stream ->
        BitmapFactory.decodeStream(stream, null, boundsOptions)
      }
      val origWidth = boundsOptions.outWidth
      val origHeight = boundsOptions.outHeight
      if (origWidth <= 0 || origHeight <= 0) return null

      var sampleSize = 1
      while (origWidth / sampleSize > MAX_DIMENSION_PX * 2 || origHeight / sampleSize > MAX_DIMENSION_PX * 2) {
        sampleSize *= 2
      }

      val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
      val decoded =
        context.contentResolver.openInputStream(uri)?.use { stream ->
          BitmapFactory.decodeStream(stream, null, decodeOptions)
        } ?: return null

      val scale = MAX_DIMENSION_PX.toFloat() / max(decoded.width, decoded.height).toFloat()
      val scaled =
        if (scale < 1f) {
          Bitmap.createScaledBitmap(
            decoded,
            (decoded.width * scale).roundToInt().coerceAtLeast(1),
            (decoded.height * scale).roundToInt().coerceAtLeast(1),
            true,
          )
        } else {
          decoded
        }

      var quality = 76
      var encoded = ""
      while (quality >= 35) {
        val baos = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, quality, baos)
        encoded = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
        if (encoded.length <= MAX_BASE64_LENGTH) break
        quality -= 15
      }
      if (scaled !== decoded) scaled.recycle()
      decoded.recycle()
      encoded.takeIf { it.length <= MAX_BASE64_LENGTH }
    } catch (_: Exception) {
      null
    }
  }

  fun decodeBase64ToImageBitmap(base64: String?): ImageBitmap? {
    if (base64.isNullOrBlank()) return null
    val key = cacheKeyFor(base64)
    synchronized(bitmapCache) { bitmapCache.get(key) }?.let { return it }
    return try {
      val bytes = Base64.decode(base64, Base64.DEFAULT)
      val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
      val img = bmp.asImageBitmap()
      synchronized(bitmapCache) { bitmapCache.put(key, img) }
      img
    } catch (_: Exception) {
      null
    }
  }
}

object MatchNotificationHelper {
  private const val CHANNEL_ID = "live_matches_channel"

  fun ensureChannel(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
      val channel =
        NotificationChannel(
          CHANNEL_ID,
          "Онлайн-матчи и голы",
          NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
          description = "Уведомления о начале матчей и событиях на поле"
        }
      manager?.createNotificationChannel(channel)
    }
  }

  fun hasNotificationPermission(context: Context): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED
    } else {
      true
    }
  }

  fun notifyMatchUpdate(context: Context, notificationId: Int, title: String, message: String) {
    if (!hasNotificationPermission(context)) return
    ensureChannel(context)
    val notification =
      NotificationCompat.Builder(context, CHANNEL_ID)
        .setSmallIcon(R.mipmap.ic_launcher)
        .setContentTitle(title)
        .setContentText(message)
        .setPriority(NotificationCompat.PRIORITY_DEFAULT)
        .setAutoCancel(true)
        .build()
    try {
      NotificationManagerCompat.from(context).notify(notificationId, notification)
    } catch (_: SecurityException) {
      // Gracefully ignore if notification permission was revoked
    }
  }
}
