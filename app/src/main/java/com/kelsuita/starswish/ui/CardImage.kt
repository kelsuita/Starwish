package com.kelsuita.starswish.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.kelsuita.starswish.data.AccountCardImages
import com.kelsuita.starswish.data.BankAccount
import top.yukonga.miuix.kmp.squircle.squircleClip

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
 * bank tile otherwise. Both keep Miuix's 44dp / 15dp squircle so rows never shift.
 */
@Composable
fun AccountIconTile(account: BankAccount) {
    val image = rememberAccountCardImage(account.cardImageUrl)
    if (image == null) {
        IconTile("bank")
    } else {
        Box(Modifier.size(44.dp).squircleClip(15.dp)) {
            Image(
                bitmap = image,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        }
    }
}
