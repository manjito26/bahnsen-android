package com.bahnseninstitute.android.ui.brand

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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bahnseninstitute.android.BahnsenApplication
import com.bahnseninstitute.android.R
import com.bahnseninstitute.android.data.brand.BrandSnapshot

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
            BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap()
        } else {
            null
        }
    }
    val sizeMod = modifier.size(height)
    if (cached != null) {
        Image(
            bitmap = cached,
            contentDescription = contentDescription,
            contentScale = ContentScale.Fit,
            modifier = sizeMod,
        )
    } else {
        Image(
            painter = painterResource(R.drawable.logo_shield_gold),
            contentDescription = contentDescription,
            contentScale = ContentScale.Fit,
            modifier = sizeMod,
        )
    }
}
