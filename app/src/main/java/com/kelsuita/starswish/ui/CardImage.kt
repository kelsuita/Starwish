package com.kelsuita.starswish.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.kelsuita.starswish.data.AccountCardImages
import com.kelsuita.starswish.data.BankAccount

/**
 * A physical ID-1 card (ISO/IEC 7810) rounds its corners at 3.18 mm on a 53.98 mm short edge, so
 * the radius is about 5.9% of the card height. Scaled to the 44dp tile that is ~2.6dp, and the
 * corners are plain circular arcs rather than a squircle: a photographed card face should keep the
 * corners the real card has, not the generic bank tile's much softer 15dp squircle.
 */
private val CardFaceCornerRadius = 44.dp * (3.18f / 53.98f)

/**
 * Loads the card face for [url] and returns null until it is decoded. The loader caches both the
 * decoded bitmap and an app-private copy, so scrolling back up does not decode again.
 */
@Composable
fun rememberAccountCardImage(url: String, persist: Boolean = true): ImageBitmap? {
    val context = LocalContext.current
    var image by remember(url, persist) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(url, persist) {
        image = if (url.isBlank()) null
        else AccountCardImages.load(context, url, persist)?.asImageBitmap()
    }
    return image
}

/**
 * The account card's leading block: the downloaded card face when the user set one, the generic
 * bank tile otherwise. The image keeps a fixed 44dp height and its width follows the bitmap's own
 * aspect ratio (clamped to 0.6–2.5) so bank cards read wider without shifting the row height.
 */
@Composable
fun AccountIconTile(account: BankAccount) {
    val image = rememberAccountCardImage(account.cardImageUrl)
    if (image == null) {
        IconTile("bank")
    } else {
        val ratio = (image.width.toFloat() / image.height.toFloat()).coerceIn(0.6f, 2.5f)
        Box(Modifier.height(44.dp).width(44.dp * ratio).clip(RoundedCornerShape(CardFaceCornerRadius))) {
            Image(
                bitmap = image,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        }
    }
}
