package com.kelsuita.starswish

import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import top.yukonga.miuix.kmp.basic.Card
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.squircle.squircleClip
import com.kelsuita.starswish.data.*
import top.yukonga.miuix.kmp.basic.*
import top.yukonga.miuix.kmp.theme.MiuixTheme
import com.kelsuita.starswish.ui.HelpStep
import com.kelsuita.starswish.ui.IconTile
import com.kelsuita.starswish.ui.Note
import com.kelsuita.starswish.ui.Panel
import com.kelsuita.starswish.ui.SectionTitlePadding

@Composable
internal fun AboutPage(
    versionName: String,
    onIconClick: () -> Unit,
    onManagePermission: () -> Unit,
) {
    val context = LocalContext.current
    Panel {
        Box(Modifier.squircleClip(cornerRadius = 15.dp).clickable(onClick = onIconClick)) { IconTile("star") }
        Text(tr("app.name_full"), style = MiuixTheme.textStyles.title2, fontWeight = FontWeight.Bold)
        Text("$versionName  /  ${tr("about.made_by_kelsuita")}",
            style = MiuixTheme.textStyles.footnote1, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
    }
    Card(Modifier.fillMaxWidth(), cornerRadius = 20.dp) {
        ArrowPreference(title = tr("about.github_link"), summary = tr("about.project_note"), onClick = {
            context.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://github.com/kelsuita/Starwish")))
        })
        ArrowPreference(title = tr("about.donate"), summary = tr("about.donate_summary"), onClick = {
            context.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://afdian.com/a/kelsuita")))
        })
    }
    SmallTitle(tr("accessibility.steps"), insideMargin = SectionTitlePadding)
    Panel {
        HelpStep("01", tr("account.add"), tr("account.name_must_match"))
        HelpStep("02", tr("goal.create_wish"), tr("goal.form_intro"))
        HelpStep("03", tr("accessibility.read_and_confirm"), tr("accessibility.read_help"))
    }
    SmallTitle(tr("about.data_stays_local"), insideMargin = SectionTitlePadding)
    Panel {
        Note(tr("about.privacy_note"))
        Note(tr("accessibility.read_privacy_note"))
        TextButton(text = tr("accessibility.manage_permission"), onClick = onManagePermission,
            modifier = Modifier.fillMaxWidth())
    }
    SmallTitle(tr("goal.how_progress_works"), insideMargin = SectionTitlePadding)
    Panel {
        Note(tr("goal.calc_help_balance"))
        Note(tr("goal.edit_help"))
    }
    Button(onClick = {
        context.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://cxincx.com/support/scheme.html")))
    }, modifier = Modifier.fillMaxWidth()) { Text(tr("about.xiaoxing_docs")) }
}
