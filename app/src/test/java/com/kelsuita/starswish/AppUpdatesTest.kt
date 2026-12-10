package com.kelsuita.starswish

import com.kelsuita.starswish.data.AppLanguage
import com.kelsuita.starswish.data.AppUpdates
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdatesTest {
    @Test fun simplifiedChineseQueriesGiteeBeforeGitHub() {
        assertEquals(
            listOf(
                AppUpdates.GiteeLatestReleaseUrl to AppUpdates.GiteeReleasesBaseUrl,
                AppUpdates.GitHubLatestReleaseUrl to AppUpdates.GitHubReleasesBaseUrl,
            ),
            AppUpdates.releaseSources(AppLanguage.SimplifiedChinese),
        )
        for (language in listOf(
            AppLanguage.TraditionalChinese,
            AppLanguage.English,
            AppLanguage.Japanese,
        )) {
            assertEquals(
                listOf(
                    AppUpdates.GitHubLatestReleaseUrl to AppUpdates.GitHubReleasesBaseUrl,
                    AppUpdates.GiteeLatestReleaseUrl to AppUpdates.GiteeReleasesBaseUrl,
                ),
                AppUpdates.releaseSources(language),
            )
        }
    }

    @Test fun comparesSemanticVersionsAcrossCharacterPrefixes() {
        assertFalse(AppUpdates.isNewerVersion("Rappa 2.6.5", "v2.6.5", "Rappa 2.6.5"))
        assertFalse(AppUpdates.isNewerVersion("Rappa 2.6.5", "v2.5.2", "Lingsha 2.5.2"))
        assertTrue(AppUpdates.isNewerVersion("Rappa 2.6.5", "v2.6.6", "Rappa 2.6.6"))
        assertTrue(AppUpdates.isNewerVersion("Rappa 2.6.5", "v2.10.0", "Sunday 2.10.0"))
        assertTrue(AppUpdates.isNewerVersion("Rappa 2.6.5", "v3.0.0"))
        assertTrue(AppUpdates.isNewerVersion("Rappa 2.6.5", "v2.6.5.1"))
    }

    @Test fun selectsExactAbiWithoutConfusingX86AndX86_64() {
        val assets = listOf(
            AppUpdates.ReleaseAsset("v2.6.6.zip", "https://gitee.com/r/v2.6.6.zip"),
            AppUpdates.ReleaseAsset("app-x86_64-release.apk", "https://gitee.com/r/app-x86_64-release.apk"),
            AppUpdates.ReleaseAsset("app-x86-release.apk", "https://gitee.com/r/app-x86-release.apk"),
            AppUpdates.ReleaseAsset("app-armeabi-v7a-release.apk", "https://gitee.com/r/app-armeabi-v7a-release.apk"),
            AppUpdates.ReleaseAsset("app-arm64-v8a-release.apk", "https://gitee.com/r/app-arm64-v8a-release.apk"),
            AppUpdates.ReleaseAsset("app-universal-release.apk", "https://gitee.com/r/app-universal-release.apk"),
        )
        assertEquals(
            "https://gitee.com/r/app-arm64-v8a-release.apk",
            AppUpdates.selectApkUrl(assets, listOf("arm64-v8a", "armeabi-v7a"), "https://gitee.com/page"),
        )
        assertEquals(
            "https://gitee.com/r/app-x86-release.apk",
            AppUpdates.selectApkUrl(assets, listOf("x86"), "https://gitee.com/page"),
        )
        assertEquals(
            "https://gitee.com/r/app-universal-release.apk",
            AppUpdates.selectApkUrl(assets, listOf("riscv64"), "https://gitee.com/page"),
        )
        assertEquals(
            "https://gitee.com/page",
            AppUpdates.selectApkUrl(
                listOf(AppUpdates.ReleaseAsset("v2.6.6.tar.gz", "https://gitee.com/r/v2.6.6.tar.gz")),
                listOf("arm64-v8a"),
                "https://gitee.com/page",
            ),
        )
    }

    @Test fun parsesGiteeAndGitHubJsonAndSkipsPrereleases() {
        val giteeJson = """
            {
              "id": 1432190,
              "tag_name": "v2.6.6",
              "prerelease": false,
              "name": "Rappa 2.6.6",
              "body": null,
              "assets": [
                {"name": "v2.6.6.zip", "browser_download_url": "https://gitee.com/kelsuita/Starwish/archive/v2.6.6.zip"},
                {"name": "app-arm64-v8a-release.apk", "browser_download_url": "https://gitee.com/kelsuita/Starwish/releases/download/v2.6.6/app-arm64-v8a-release.apk"}
              ]
            }
        """.trimIndent()
        val parsed = AppUpdates.parseReleaseJson(
            giteeJson,
            supportedAbis = listOf("arm64-v8a"),
            fallbackPageBaseUrl = AppUpdates.GiteeReleasesBaseUrl,
        )
        assertNotNull(parsed)
        assertEquals("v2.6.6", parsed!!.tagName)
        assertEquals("Rappa 2.6.6", parsed.versionName)
        assertEquals("", parsed.body)
        assertEquals(
            "https://gitee.com/kelsuita/Starwish/releases/download/v2.6.6/app-arm64-v8a-release.apk",
            parsed.downloadUrl,
        )

        val prereleaseJson = """{"tag_name":"v2.7.0-rc1","prerelease":true,"name":"2.7.0-rc1"}"""
        assertNull(AppUpdates.parseReleaseJson(prereleaseJson, listOf("arm64-v8a"), AppUpdates.GitHubReleasesBaseUrl))
    }

    @Test fun inAppDownloadNeedsAnApkAssetAndNamesTheFileAfterTheTag() {
        val apk = AppUpdates.ReleaseInfo("v2.7.1", "Fugue 2.7.1", "", "https://gitee.com/r/app-arm64-v8a-release.apk")
        val page = apk.copy(downloadUrl = "https://gitee.com/kelsuita/Starwish/releases/tag/v2.7.1")
        assertTrue(apk.canDownloadInApp)
        assertFalse(page.canDownloadInApp)
        assertEquals("starwish-v2.7.1.apk", AppUpdates.updateFileName(apk))
        assertEquals("starwish-v2.7.1_x_y.apk", AppUpdates.updateFileName(apk.copy(tagName = "v2.7.1/x y")))
    }

    @Test fun extractsChineseAndEnglishSectionsWithoutCommitsFooter() {
        val bilingualBody = """
            ## Rappa 2.6.6 · English
            # Direct font downloads and in-app update checks

            1. Simplified Chinese downloads Dream Han Serif directly from Gitee.
            2. The About page adds a Gitee link and an update check card.

            ## Rappa 2.6.6 · 简体中文
            # 字体直连下载与应用内检查更新

            1. 简体中文下直接从 Gitee 下载梦源宋体，不再测速与经过镜像站。
            2. 关于页新增 Gitee 链接与检查更新卡片。

            ## Commits since Rappa 2.6.5
            ### Updates
            - [`94b427b`](https://github.com/kelsuita/Starwish/commit/94b427b) Download Dream Han Serif directly from Gitee and GitHub

            **Full changelog:** https://github.com/kelsuita/Starwish/compare/v2.6.5...v2.6.6
        """.trimIndent()

        val zh = AppUpdates.extractChangelog(bilingualBody, chinese = true)
        assertEquals("字体直连下载与应用内检查更新", zh.headline)
        assertEquals(
            listOf(
                "1. 简体中文下直接从 Gitee 下载梦源宋体，不再测速与经过镜像站。",
                "2. 关于页新增 Gitee 链接与检查更新卡片。",
            ),
            zh.paragraphs,
        )

        val en = AppUpdates.extractChangelog(bilingualBody, chinese = false)
        assertEquals("Direct font downloads and in-app update checks", en.headline)
        assertEquals(
            listOf(
                "1. Simplified Chinese downloads Dream Han Serif directly from Gitee.",
                "2. The About page adds a Gitee link and an update check card.",
            ),
            en.paragraphs,
        )
    }
}
