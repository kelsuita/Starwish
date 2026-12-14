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

    private val releaseWithManifest = """
        {
          "tag_name": "v2.7.7.5",
          "name": "Sunday_hotfix 2.7.7.5",
          "body": "notes",
          "draft": false,
          "prerelease": false,
          "assets": [
            {"name": "update.json", "browser_download_url": "https://github.com/kelsuita/Starwish/releases/download/v2.7.7.5/update.json"},
            {"name": "app-arm64-v8a-release.apk", "browser_download_url": "https://github.com/kelsuita/Starwish/releases/download/v2.7.7.5/app-arm64-v8a-release.apk"},
            {"name": "app-universal-release.apk", "browser_download_url": "https://github.com/kelsuita/Starwish/releases/download/v2.7.7.5/app-universal-release.apk"}
          ]
        }
    """.trimIndent()

    private val manifestJson = """
        {
          "format": "starswish-update",
          "version": 1,
          "versionCode": 43,
          "versionName": "Sunday_hotfix 2.7.7.5",
          "tagName": "v2.7.7.5",
          "buildCommit": "abc1234",
          "apks": [
            {"name": "app-arm64-v8a-release.apk", "abi": "arm64-v8a", "size": 12345, "sha256": "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef"},
            {"name": "app-universal-release.apk", "abi": "universal", "size": 23456, "sha256": "sha256:fedcba9876543210fedcba9876543210fedcba9876543210fedcba9876543210"}
          ]
        }
    """.trimIndent()

    @Test fun findsTheUpdateManifestAssetInReleaseAssets() {
        assertEquals(
            "https://github.com/kelsuita/Starwish/releases/download/v2.7.7.5/update.json",
            AppUpdates.releaseManifestUrl(releaseWithManifest),
        )
        assertNull(AppUpdates.releaseManifestUrl("""{"tag_name":"v2.7.7.5","assets":[]}"""))
    }

    @Test fun manifestVersionCodeDetectsReplacedReleaseWithTheSameName() {
        val parsed = AppUpdates.parseReleaseJson(
            releaseWithManifest,
            supportedAbis = listOf("arm64-v8a"),
            fallbackPageBaseUrl = AppUpdates.GitHubReleasesBaseUrl,
            manifestJson = manifestJson,
        )
        assertNotNull(parsed)
        assertEquals(43L, parsed!!.versionCode)
        assertEquals("abc1234", parsed.buildCommit)
        assertEquals("Sunday_hotfix 2.7.7.5", parsed.versionName)
        assertEquals(
            "https://github.com/kelsuita/Starwish/releases/download/v2.7.7.5/app-arm64-v8a-release.apk",
            parsed.downloadUrl,
        )
        assertEquals(12345L, parsed.downloadSize)
        assertEquals("0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef", parsed.downloadSha256)

        // Same tag/name: the bumped versionCode still reports an update.
        assertTrue(AppUpdates.isUpdateAvailable("Sunday_hotfix 2.7.7.5", 42L, parsed))
        assertFalse(AppUpdates.isUpdateAvailable("Sunday_hotfix 2.7.7.5", 43L, parsed))
        assertFalse(AppUpdates.isUpdateAvailable("Sunday_hotfix 2.7.7.5", 44L, parsed))
        // A different release key when only the versionCode changes.
        assertFalse(
            AppUpdates.releaseKey(parsed) ==
                AppUpdates.releaseKey(parsed.copy(versionCode = 42L)),
        )
    }

    @Test fun manifestPicksUniversalForAnUnmatchedAbiAndNormalizesGithubDigest() {
        val parsed = AppUpdates.parseReleaseJson(
            releaseWithManifest,
            supportedAbis = listOf("riscv64"),
            fallbackPageBaseUrl = AppUpdates.GitHubReleasesBaseUrl,
            manifestJson = manifestJson,
        )
        assertNotNull(parsed)
        assertEquals(
            "https://github.com/kelsuita/Starwish/releases/download/v2.7.7.5/app-universal-release.apk",
            parsed!!.downloadUrl,
        )
        assertEquals("fedcba9876543210fedcba9876543210fedcba9876543210fedcba9876543210", parsed.downloadSha256)
    }

    @Test fun invalidOrMissingManifestFallsBackToSemanticVersionAndApkSelection() {
        assertNull(AppUpdates.parseUpdateManifest("""{"versionCode":0}"""))
        assertNull(AppUpdates.parseUpdateManifest("not json"))
        val release = AppUpdates.parseReleaseJson(
            releaseWithManifest,
            supportedAbis = listOf("arm64-v8a"),
            fallbackPageBaseUrl = AppUpdates.GitHubReleasesBaseUrl,
            manifestJson = """{"versionCode":0}""",
        )
        assertNotNull(release)
        assertNull(release!!.versionCode)
        assertNull(release.downloadSha256)
        assertFalse(AppUpdates.isUpdateAvailable("Sunday_hotfix 2.7.7.5", 42L, release))
        assertTrue(AppUpdates.isUpdateAvailable("Sunday_hotfix 2.7.7.5", 42L, release.copy(tagName = "v2.7.7.6")))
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
