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
        assertTrue(searchSettings("自动锁定", closed).isEmpty())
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
        assertTrue(searchSettings("自动锁定", opened).flatMap { it.second }.any { it.targetPage == 21 })
    }

    @Test
    fun `search respects reader app enabled flag for account reading mode`() {
        val zh = pack("zh-CN")
        val noneIndex = settingsSearchIndex(SettingsSearchScope(readerAppEnabled = false, webDavReadMode = true), label = zh)
        val readAppHits = searchSettings("读取应用", noneIndex).flatMap { it.second }
        assertTrue(readAppHits.any { it.targetPage == 22 && it.title == zh("settings.read_app") })
        assertTrue(searchSettings("账户读取方式", noneIndex).isEmpty())
        assertTrue(searchSettings("配置读取用的 WebDAV", noneIndex).isEmpty())

        val xiaoxingIndex = settingsSearchIndex(SettingsSearchScope(readerAppEnabled = true, webDavReadMode = true), label = zh)
        assertTrue(searchSettings("账户读取方式", xiaoxingIndex).flatMap { it.second }.any { it.targetPage == 22 })
        assertTrue(searchSettings("配置读取用的 WebDAV", xiaoxingIndex).flatMap { it.second }.any { it.targetPage == 22 })
        assertTrue(searchSettings("自动同步星程", xiaoxingIndex).isEmpty())

        val starroadIndex = settingsSearchIndex(
            SettingsSearchScope(readerAppEnabled = true, webDavReadMode = false, starroadReaderMode = true),
            label = zh,
        )
        assertTrue(searchSettings("账户读取方式", starroadIndex).flatMap { it.second }.any { it.targetPage == 22 })
        assertTrue(searchSettings("自动同步星程", starroadIndex).flatMap { it.second }.any { it.targetPage == 22 })
        assertTrue(searchSettings("配置读取用的 WebDAV", starroadIndex).isEmpty())
    }

    @Test
    fun `search prioritizes title hits over summary hits and formats breadcrumbs`() {
        val en = pack("en")
        val index = settingsSearchIndex(SettingsSearchScope(readerAppEnabled = true, webDavReadMode = true), label = en)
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

    @Test
    fun `tablet settings route helpers map roots and tertiary stacks correctly`() {
        val secondaryRoots = listOf(4, 13, 5, 22, 17, 21, 16, 8)
        for (root in secondaryRoots) {
            assertTrue("Expected $root to be a settings route", isSettingsRoute(root))
            assertEquals(root, settingsRootFor(root))
            assertEquals(listOf(root), settingsStackForTarget(root))
        }

        val tertiaryToParent = mapOf(
            11 to 4,
            12 to 4,
            15 to 13,
            19 to 22,
            23 to 22,
            14 to 16,
        )
        for ((tertiary, parent) in tertiaryToParent) {
            assertTrue("Expected $tertiary to be a settings route", isSettingsRoute(tertiary))
            assertEquals(parent, settingsRootFor(tertiary))
            assertEquals(listOf(parent, tertiary), settingsStackForTarget(tertiary))
        }

        for (nonSettings in listOf(0, 1, 2, 3, 6, 7, 9, 10, 18, 20)) {
            assertFalse("Expected $nonSettings not to be a settings detail route", isSettingsRoute(nonSettings))
            assertEquals(4, settingsRootFor(nonSettings))
            assertEquals(listOf(4), settingsStackForTarget(nonSettings))
        }
    }
}
