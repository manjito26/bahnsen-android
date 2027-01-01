package com.bahnseninstitute.android.ui.brand

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bahnseninstitute.android.BahnsenApplication
import com.bahnseninstitute.android.R
import com.bahnseninstitute.android.data.brand.BrandMedia
import com.bahnseninstitute.android.data.brand.BrandSnapshot
import kotlin.math.abs

@Composable
fun rememberBrandSnapshot(): BrandSnapshot {
    val app = LocalContext.current.applicationContext as? BahnsenApplication
    val repo = app?.container?.brandRepository ?: return BrandSnapshot.BUNDLED
    return repo.brand.collectAsStateWithLifecycle().value
}

@Composable
fun BrandEmblem(
    snapshot: BrandSnapshot,
    height: Dp,
    modifier: Modifier = Modifier,
    contentDescription: String? = stringResource(R.string.brand_title),
) {
    val cached = remember(snapshot.version, snapshot.logoFile?.path, snapshot.logoFile?.length()) {
        val file = snapshot.logoFile
        if (file != null && file.exists() && file.length() > 0) {
            BitmapFactory.decodeFile(file.absolutePath)?.let { cropToVisibleShield(it) }?.asImageBitmap()
        } else {
            null
        }
    }
    val bundled = painterResource(R.drawable.logo_shield_gold)
    val cappedHeight = minOf(height, BrandMedia.DEFAULT_HEIGHT_DP.dp)
    val aspect = when {
        cached != null && cached.height > 0 -> cached.width.toFloat() / cached.height
        else -> {
            val size = bundled.intrinsicSize
            if (size.width.isFinite() && size.height.isFinite() && size.height > 0f) {
                size.width / size.height
            } else {
                BrandMedia.SHIELD_ASPECT
            }
        }
    }.coerceAtMost(BrandMedia.SHIELD_ASPECT)
    val sizeMod = modifier.size(width = cappedHeight * aspect, height = cappedHeight)
    if (cached != null) {
        Image(
            bitmap = cached,
            contentDescription = contentDescription,
            contentScale = ContentScale.Fit,
            modifier = sizeMod,
        )
    } else {
        Image(
            painter = bundled,
            contentDescription = contentDescription,
            contentScale = ContentScale.Fit,
            modifier = sizeMod,
        )
    }
}

/**
 * logo-512 is a square charcoal canvas; the gold shield is only ~80% of the
 * height. Crop to the non-charcoal content so [logo_height] is the visible shield.
 */
internal fun cropToVisibleShield(src: Bitmap): Bitmap {
    val w = src.width
    val h = src.height
    if (w <= 2 || h <= 2) return src
    var minX = w
    var minY = h
    var maxX = 0
    var maxY = 0
    val row = IntArray(w)
    for (y in 0 until h) {
        src.getPixels(row, 0, w, 0, y, w, 1)
        for (x in 0 until w) {
            val c = row[x]
            val a = c ushr 24
            if (a < 16) continue
            val r = (c shr 16) and 0xFF
            val g = (c shr 8) and 0xFF
            val b = c and 0xFF
            if (abs(r - 20) + abs(g - 22) + abs(b - 23) < 40) continue
            if (x < minX) minX = x
            if (y < minY) minY = y
            if (x > maxX) maxX = x
            if (y > maxY) maxY = y
        }
    }
    if (maxX <= minX || maxY <= minY) return src
    val pad = (0.01f * maxOf(w, h)).toInt().coerceAtLeast(1)
    val left = (minX - pad).coerceAtLeast(0)
    val top = (minY - pad).coerceAtLeast(0)
    val right = (maxX + pad).coerceAtMost(w - 1)
    val bottom = (maxY + pad).coerceAtMost(h - 1)
    val cw = right - left + 1
    val ch = bottom - top + 1
    if (cw >= (w * 0.98f).toInt() && ch >= (h * 0.98f).toInt()) return src
    return Bitmap.createBitmap(src, left, top, cw, ch)
}
