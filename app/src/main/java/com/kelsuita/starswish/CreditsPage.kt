package com.kelsuita.starswish

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.kelsuita.starswish.data.tr
import com.kelsuita.starswish.ui.AppCardRadius
import com.kelsuita.starswish.ui.CardSection
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
/**
 * The secondary page holding the acknowledgements, grouped so the list stays readable as it grows:
 * interface libraries, storage and network libraries, the downloaded font, then the external
 * sentence and data services.
 */
@Composable
internal fun ContributorsPage() {
    val uriHandler = LocalUriHandler.current
    Card(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = AppCardRadius,
        insideMargin = PaddingValues(16.dp),
    ) {
        Text(
            text = tr("about.contributors_desc"),
            style = MiuixTheme.textStyles.body2,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
    }
    CardSection(title = tr("about.contributors_list_title")) {
        Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius) {
            ArrowPreference(
                title = "jyfyge",
                summary = tr("about.contributor_jyfyge_summary"),
                startAction = {
                    Image(
                        painter = painterResource(R.drawable.avatar_jyfyge),
                        contentDescription = "jyfyge",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape),
                    )
                },
                endActions = {
                    Text(
                        text = tr("about.platform_coolapk"),
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantActions,
                    )
                },
                onClick = { uriHandler.openUri("https://www.coolapk.com/u/3222917") },
            )
        }
    }
}

@Composable
internal fun CreditsPage() {
    CardSection(title = tr("about.credits_group_ui")) {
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
                title = "kyant0:backdrop",
                summary = tr("about.credits_backdrop"),
                endLabel = "GitHub",
                // Backdrop is published from the same repository as AndroidLiquidGlass, but it is
                // a separate artifact, so it gets its own row rather than folding into that one.
                url = "https://github.com/Kyant0/AndroidLiquidGlass",
            )
            CreditRow(
                title = "kyant0:shapes",
                summary = tr("about.credits_shapes"),
                endLabel = "GitHub",
                url = "https://github.com/Kyant0/Shapes",
            )
            CreditRow(
                title = "Jetpack Compose",
                summary = tr("about.credits_compose"),
                endLabel = "Android",
                url = "https://developer.android.com/jetpack/compose",
            )
            CreditRow(
                title = "HiddenApiBypass",
                summary = tr("about.credits_hiddenapi"),
                endLabel = "GitHub",
                url = "https://github.com/LSPosed/AndroidHiddenApiBypass",
            )
        }
    }
    CardSection(title = tr("about.credits_group_data")) {
        Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius) {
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
                title = "AndroidX WorkManager",
                summary = tr("about.credits_workmanager"),
                endLabel = "Android",
                url = "https://developer.android.com/topic/libraries/architecture/workmanager",
            )
        }
    }
    CardSection(title = tr("about.credits_group_font")) {
        Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius) {
            CreditRow(
                title = "Dream Han Serif VF",
                summary = tr("about.credits_dream_han"),
                endLabel = "GitHub",
                url = "https://github.com/kelsuita/dream-han-serif-vf",
            )
        }
    }
    CardSection(title = tr("about.credits_group_services")) {
        Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius) {
            CreditRow(
                title = "Exchange Rate API",
                summary = tr("about.credits_exchange_rates"),
                endLabel = "Web",
                url = "https://www.exchangerate-api.com",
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
            // Not a credit: an integration target that must not read as an endorsement.
            BasicComponent(
                title = "小星记账",
                summary = tr("about.credits_xiaoxing"),
            )
        }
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
        style = MiuixTheme.textStyles.body2,
        color = MiuixTheme.colorScheme.onSurfaceVariantActions,
    )
}