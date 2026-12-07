package com.kelsuita.starswish

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import com.kelsuita.starswish.data.tr
import com.kelsuita.starswish.ui.AppCardRadius
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** The secondary page holding the open-source and sentence-service acknowledgements. */
@Composable
internal fun CreditsPage() {
    Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius) {
        CreditRow(
            title = "Miuix",
            summary = tr("about.credits_miuix"),
            endLabel = "GitHub",
            url = "https://github.com/compose-miuix-ui/miuix",
        )
        CreditRow(
            title = "AndroidLiquidGlass",
            summary = tr("about.credits_liquid_glass"),
            endLabel = "GitHub",
            url = "https://github.com/Kyant0/AndroidLiquidGlass",
        )
        CreditRow(
            title = "Jetpack Compose",
            summary = tr("about.credits_compose"),
            endLabel = "Android",
            url = "https://developer.android.com/jetpack/compose",
        )
        CreditRow(
            title = "kotlinx.serialization",
            summary = tr("about.credits_serialization"),
            endLabel = "GitHub",
            url = "https://github.com/Kotlin/kotlinx.serialization",
        )
        CreditRow(
            title = "OkHttp",
            summary = tr("about.credits_okhttp"),
            endLabel = "GitHub",
            url = "https://github.com/square/okhttp",
        )
        CreditRow(
            title = "Zip4j",
            summary = tr("about.credits_zip4j"),
            endLabel = "GitHub",
            url = "https://github.com/srikanth-lingala/zip4j",
        )
        CreditRow(
            title = "Hitokoto",
            summary = tr("about.credits_hitokoto"),
            endLabel = "Web",
            url = "https://hitokoto.cn/",
        )
        CreditRow(
            title = "inBox Card",
            summary = tr("about.credits_inbox_card"),
            endLabel = "Web",
            url = "https://card.gudong.site/#/developer",
        )
        CreditRow(
            title = "词霸每日一句",
            summary = tr("about.credits_iciba"),
            endLabel = "API",
            url = "https://api.timelessq.com/docs/api-284508262",
        )
        CreditRow(
            title = "Behind the Quotes",
            summary = tr("about.credits_behind_the_quotes"),
            endLabel = "API",
            url = "https://behindthequotes.com/en/developers",
        )
    }
}

@Composable
private fun CreditRow(title: String, summary: String, endLabel: String, url: String) {
    val uriHandler = LocalUriHandler.current
    ArrowPreference(
        title = title,
        summary = summary,
        endActions = { EndLabel(endLabel) },
        onClick = { uriHandler.openUri(url) },
    )
}

@Composable
private fun EndLabel(text: String) {
    Text(
        text = text,
        color = MiuixTheme.colorScheme.onSurfaceVariantActions,
        fontSize = MiuixTheme.textStyles.body2.fontSize,
    )
}