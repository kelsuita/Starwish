package com.kelsuita.starswish

import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsSearchTest {
    private val assetDir: File = generateSequence(File("").absoluteFile) { it.parentFile }
        .map { File(it, "app/src/main/assets/i18n") }
        .firstOrNull { it.isDirectory }
        ?: error("assets/i18n not found")

    private fun pack(code: String): (String) -> String {
        val text = File(assetDir, "$code.json").readText().removePrefix("\uFEFF")
        val map = Json.parseToJsonElement(text).jsonObject
            .mapValues { (_, value) -> value.jsonPrimitive.content }
        return { key -> map[key] ?: key }
    }

    @Test
    fun `search respects dynamic scope for developer options and app lock`() {
        val zh = pack("zh-CN")
        val closed = settingsSearchIndex(
            SettingsSearchScope(developerMode = false, appLockEnabled = false),
            label = zh,
        )
        assertTrue(searchSettings("开发者", closed).isEmpty())
        assertTrue(searchSettings("生物识别", closed).isEmpty())
        // Relocated items remain searchable under their new destinations.
        val languageHits = searchSettings("语言", closed).flatMap { it.second }
        assertTrue(languageHits.any { it.targetPage == 16 && it.title == zh("settings.language") })
        val screenshotHits = searchSettings("屏幕截图", closed).flatMap { it.second }
        assertTrue(screenshotHits.any { it.targetPage == 21 && it.title == zh("app_lock.allow_screenshots") })

        val opened = settingsSearchIndex(
            SettingsSearchScope(developerMode = true, appLockEnabled = true, biometricEnabled = true),
            label = zh,
        )
        assertTrue(searchSettings("开发者", opened).flatMap { it.second }.any { it.targetPage == 8 })
        assertTrue(searchSettings("生物识别", opened).flatMap { it.second }.any { it.targetPage == 21 })
    }

    @Test
    fun `search prioritizes title hits over summary hits and formats breadcrumbs`() {
        val en = pack("en")
        val index = settingsSearchIndex(SettingsSearchScope(webDavReadMode = true), label = en)
        val groups = searchSettings("WebDAV", index)
        assertFalse(groups.isEmpty())
        val syncEntries = groups.first { it.first == SettingsSearchGroup.BackupSync }.second
        assertTrue(syncEntries.all { it.breadcrumb.contains("Backup & sync") })
        val firstSummaryOnlyIndex = syncEntries.indexOfFirst { !it.title.contains("WebDAV", ignoreCase = true) }
        if (firstSummaryOnlyIndex >= 0) {
            assertTrue(
                syncEntries.drop(firstSummaryOnlyIndex).none { it.title.contains("WebDAV", ignoreCase = true) },
            )
        }
    }
}
