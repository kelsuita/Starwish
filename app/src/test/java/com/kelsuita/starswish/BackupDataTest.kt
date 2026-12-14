package com.kelsuita.starswish

import com.kelsuita.starswish.data.*
import org.junit.Assert.*
import org.junit.Test

class BackupDataTest {
    private fun backup() = BackupData(exportedAt = 1,
        accounts = listOf(BankAccount("account", "储蓄账户", 123456, 1)),
        goals = listOf(SavingGoal("goal", "旅行", 500000, setOf("account"), GoalMode.GROWTH, 100000, "2027-01-01",
            note = "记得带相机")),
        appearance = Appearance(themeMode = 2, featuredGoalId = "goal", pureBlackBackground = true,
            predictiveBackEnabled = false),
        hitokoto = "慢慢来，比较快。",
        language = 3,
        quoteEnabled = false)

    @Test fun roundTripPreservesDataAndMoney() {
        val original = backup().copy(
            accounts = backup().accounts.map {
                it.copy(history = listOf(BalancePoint(1L, 123456L), BalancePoint(2L, 234567L)))
            },
        )
        assertEquals(original, BackupData.fromJson(original.toJson()))
        assertEquals(original, BackupData.fromJson("\uFEFF" + original.toJson()))
    }

    @Test fun arbitraryFontWeightSurvivesBackup() {
        val original = backup().let { it.copy(appearance = it.appearance.copy(fontWeight = 437)) }
        assertEquals(original, BackupData.fromJson(original.toJson()))
    }

    @Test fun legacyGoalWithoutNoteLoadsWithEmptyNote() {
        val legacy = backup().toJson().replace(Regex(",\\s*\"note\":\\s*\"[^\"]*\""), "")
        assertEquals("", BackupData.fromJson(legacy).goals.single().note)
    }

    @Test fun goalNoteKeepsLineBreaksUpToFiveHundredCharacters() {
        val note = ("旅行前记得带相机、充电器和备用电池。\n").repeat(16).take(500)
        val original = backup().copy(goals = listOf(backup().goals.single().copy(note = note)))
        assertEquals(original, BackupData.fromJson(original.toJson()))
    }

    @Test fun accountNoteKeepsLineBreaksUpToFiveHundredCharacters() {
        val note = ("\u5de5\u8d44\u5361\u6bcf\u6708\u81ea\u52a8\u8f6c\u5165\u3002\n").repeat(40).take(500)
        val original = backup().copy(accounts = listOf(backup().accounts.single().copy(note = note)))
        assertEquals(original, BackupData.fromJson(original.toJson()))
    }

    @Test fun goalWithoutTargetRoundTrips() {
        val original = backup().copy(goals = listOf(backup().goals.single().copy(target = 0)))
        assertEquals(original, BackupData.fromJson(original.toJson()))
    }

    @Test fun legacyAccountWithoutNoteLoadsWithEmptyNote() {
        val withNote = backup().copy(accounts = listOf(backup().accounts.single().copy(note = "keep me")))
        val legacy = withNote.toJson().replace(Regex(",\\s*\"note\":\\s*\"[^\"]*\""), "")
        assertEquals("", BackupData.fromJson(legacy).accounts.single().note)
    }

    @Test fun favoriteQuotesRoundTrip() {
        val original = backup().copy(favorites = listOf(
            FavoriteQuote("睡起觉微寒", "李清照", "浣溪沙", "Waking from sleep", 4L),
            FavoriteQuote("梅花鬓上残", null, null, null, 2L),
        ))
        assertEquals(original, BackupData.fromJson(original.toJson()))
    }

    @Test fun legacyBackupWithoutFavoritesLeavesThemUntouched() {
        assertNull(BackupData.fromJson(backup().toJson()).favorites)
    }

    @Test fun notificationSettingsRoundTrip() {
        val original = backup().copy(
            notifyGoalMilestones = true,
            notifyMonthlyReminder = true,
            notifyMonthlyDay = 31,
            notifyAppUpdates = true,
        )
        assertEquals(original, BackupData.fromJson(original.toJson()))
        assertNull(BackupData.fromJson(backup().toJson()).notifyAppUpdates)
    }

    @Test fun legacyBackupWithoutNotificationSettingsLeavesThemNull() {
        val decoded = BackupData.fromJson(backup().toJson())
        assertNull(decoded.notifyGoalMilestones)
        assertNull(decoded.notifyMonthlyReminder)
        assertNull(decoded.notifyMonthlyDay)
    }

    @Test fun invalidNotificationDayIsRejected() {
        val original = backup().copy(notifyMonthlyDay = 32)
        assertThrows(IllegalArgumentException::class.java) {
            BackupData.fromJson(original.toJson())
        }
    }

    @Test fun duplicateFavoriteBodiesAreRejected() {
        val original = backup().copy(favorites = listOf(
            FavoriteQuote("睡起觉微寒", savedAt = 1L),
            FavoriteQuote("睡起觉微寒", savedAt = 2L),
        ))
        assertThrows(IllegalArgumentException::class.java) { BackupData.fromJson(original.toJson()) }
    }

    @Test fun favoriteBodiesThatCollideAfterTrimAreRejected() {
        // The store trims bodies on read, so these two would become one duplicate key.
        val original = backup().copy(favorites = listOf(
            FavoriteQuote("睡起觉微寒 ", savedAt = 1L),
            FavoriteQuote("睡起觉微寒", savedAt = 2L),
        ))
        assertThrows(IllegalArgumentException::class.java) { original.toJson() }
    }

    @Test fun emptyBackupIsValid() {
        val empty = BackupData(exportedAt = 0, accounts = emptyList(), goals = emptyList(), appearance = Appearance())
        assertEquals(empty, BackupData.fromJson(empty.toJson()))
    }

    @Test fun wishesWithoutLinkedAccountsSurviveBackup() {
        val active = backup().goals.single().copy(accountIds = emptySet(), baseline = 0)
        val archived = active.copy(id = "archived", archived = true, archivedAt = 1764200000000L,
            deletedLinkedAccounts = mapOf("deleted" to "储蓄账户"))
        val original = backup().copy(accounts = emptyList(), goals = listOf(active, archived))
        assertEquals(original, BackupData.fromJson(original.toJson()))
    }

    @Test fun legacyArchivedDanglingAccountIsMigratedBeforeValidation() {
        val original = backup()
        val archived = original.goals.single().copy(archived = true, archivedAt = 123L,
            links = listOf(GoalAccountLink("account", GoalMode.GROWTH, 100_000, 1)))
        val legacyJson = original.copy(goals = listOf(archived)).toJson()
            .replace(Regex(""""accounts":\s*\[[\s\S]*?\](?=,\s*"goals")"""), "\"accounts\": []")
        val imported = BackupData.fromJson(legacyJson)
        val migrated = imported.goals.single()
        assertTrue(migrated.archived)
        assertEquals(123L, migrated.archivedAt)
        assertTrue(migrated.accountIds.isEmpty())
        assertTrue(migrated.links.isEmpty())
        assertEquals(0L, migrated.baseline)
        assertEquals(setOf("account"), migrated.deletedLinkedAccounts.keys)
        assertEquals(imported, BackupData.fromJson(imported.toJson()))
    }

    @Test fun legacyVaultMigrationKeepsTheDeletedNameAndRemainingNegativeSnapshot() {
        val original = backup()
        val archived = original.goals.single().copy(archived = true, archivedAt = 123L,
            accountIds = setOf("account", "deleted"), baseline = 10_000L,
            links = listOf(GoalAccountLink("account", GoalMode.GROWTH, -20_000, 1),
                GoalAccountLink("deleted", GoalMode.GROWTH, 30_000, 1)))
        val repaired = migrateMissingGoalAccounts(archived, setOf("account"),
            mapOf("deleted" to "旧账户"), "Unknown account")
        assertEquals(mapOf("deleted" to "旧账户"), repaired.deletedLinkedAccounts)
        assertEquals(setOf("account"), repaired.accountIds)
        assertEquals(archived.links.take(1), repaired.links)
        assertEquals(-20_000L, repaired.baseline)
        val migrated = original.copy(goals = listOf(repaired))
        assertEquals(migrated, BackupData.fromJson(migrated.toJson()))
    }

    @Test fun caseDistinctAccountNamesCanBeBackedUp() {
        val original = backup().copy(accounts = listOf(
            BankAccount("account", "Savings", 100, 1),
            BankAccount("other", "savings", 200, 1)))
        assertEquals(original, BackupData.fromJson(original.toJson()))
    }

    @Test fun legacyBackupWithoutCreationDatesStillImports() {
        val old = backup().toJson().replace(Regex(""",\s*"createdAt"\s*:\s*0"""), "")
        assertFalse(old.contains("createdAt"))
        val decoded = BackupData.fromJson(old)
        assertEquals(0L, decoded.accounts.single().createdAt)
        assertEquals(0L, decoded.goals.single().createdAt)
    }

    @Test fun multiCurrencyBackupUsesVersionTwoAndRoundTrips() {
        val original = backup().copy(
            version = 2,
            accounts = listOf(BankAccount("usd", "美元", 1299, 1, currency = "USD")),
            goals = listOf(SavingGoal("goal", "旅程", 50000, setOf("usd"), currency = "JPY")))
        val json = original.toJson()
        assertTrue(json.contains("\"version\": 2"))
        assertEquals(original, BackupData.fromJson(json))
    }

    @Test fun legacyJsonWithoutCurrencyFieldsDefaultsToCny() {
        val legacy = backup().toJson()
            .replace(Regex(",\\s*\"currency\": \"CNY\""), "")
        val imported = BackupData.fromJson(legacy)
        assertEquals("CNY", imported.accounts.single().currency)
        assertEquals("CNY", imported.goals.single().currency)
    }

    @Test fun creationDatesSurviveExportAndImport() {
        val original = backup().copy(
            accounts = backup().accounts.map { it.copy(createdAt = 123L) },
            goals = backup().goals.map { it.copy(createdAt = 456L) },
        )
        assertEquals(original, BackupData.fromJson(original.toJson()))
        assertThrows(IllegalArgumentException::class.java) {
            original.copy(goals = original.goals.map { it.copy(createdAt = -1L) }).toJson()
        }
    }

    @Test fun quoteStyleAndAttributionSurviveExportAndImport() {
        val style = QuoteStyle(fontSizeSp = 22f, letterSpacingSp = 1.2f, lineHeightScale = 1.8f,
            attributionFontSizeSp = 18f,
            indentFirstLine = true, showAuthor = true, showSource = true, italicAttribution = true)
        val original = backup().copy(hitokotoAuthor = "寂落白", hitokotoSource = "被偷走的那五年", quoteStyle = style)
        val json = original.toJson()
        assertTrue(json.contains("\"quoteStyle\""))
        assertEquals(original, BackupData.fromJson(json))
    }

    @Test fun invalidQuoteStyleIsClampedOrResetWhenNormalized() {
        val normalized = QuoteStyle(
            fontSizeSp = Float.NaN,
            letterSpacingSp = 9f,
            lineHeightScale = 0.2f,
            attributionFontSizeSp = 40f,
        ).normalized()
        assertEquals(QuoteStyle.DEFAULT_FONT_SIZE_SP, normalized.fontSizeSp)
        assertEquals(QuoteStyle.MAX_LETTER_SPACING_SP, normalized.letterSpacingSp)
        assertEquals(QuoteStyle.MIN_LINE_HEIGHT_SCALE, normalized.lineHeightScale)
        assertEquals(QuoteStyle.MAX_ATTRIBUTION_FONT_SIZE_SP, normalized.attributionFontSizeSp)
    }

    @Test fun invalidQuoteStyleIsRejected() {
        val original = backup()
        listOf(
            QuoteStyle(fontSizeSp = 31f),
            QuoteStyle(fontSizeSp = 9f),
            QuoteStyle(letterSpacingSp = 2.1f),
            QuoteStyle(letterSpacingSp = -0.6f),
            QuoteStyle(lineHeightScale = 0.9f),
            QuoteStyle(lineHeightScale = 2.1f),
            QuoteStyle(attributionFontSizeSp = 7f),
            QuoteStyle(attributionFontSizeSp = 31f),
            QuoteStyle(fontSizeSp = Float.NaN),
        ).forEach { style ->
            assertThrows(IllegalArgumentException::class.java) {
                original.copy(quoteStyle = style).toJson()
            }
        }
    }

    @Test fun oldBackupWithoutQuoteStyleStillImports() {
        val json = backup().toJson().replace(Regex(""",\s*"quoteStyle"\s*:\s*(?:\{[^}]*\}|null)"""), "")
        assertFalse(json.contains("quoteStyle"))
        assertNull(BackupData.fromJson(json).quoteStyle)
    }

    @Test fun quoteInteractionSurvivesExportAndImport() {
        val original = backup().copy(
            quoteInteraction = QuoteInteraction(refreshOnLaunch = false, tapToRefresh = false),
        )
        val json = original.toJson()
        assertTrue(json.contains("\"quoteInteraction\""))
        assertEquals(original, BackupData.fromJson(json))
    }

    @Test fun oldBackupWithoutQuoteInteractionKeepsDeviceBehavior() {
        val json = backup().copy(quoteInteraction = QuoteInteraction(false, false)).toJson()
            .replace(Regex(""",\s*"quoteInteraction"\s*:\s*\{[^}]*\}"""), "")
        assertFalse(json.contains("quoteInteraction"))
        assertNull(BackupData.fromJson(json).quoteInteraction)
    }

    @Test fun quotePlacementSurvivesExportAndImport() {
        val original = backup().copy(
            quotePlacement = QuotePlacement(showOnHome = false, showOnSettingsTop = true),
        )
        val json = original.toJson()
        assertTrue(json.contains("\"quotePlacement\""))
        assertEquals(original, BackupData.fromJson(json))
    }

    @Test fun oldBackupWithoutQuotePlacementKeepsDeviceBehavior() {
        val json = backup().copy(
            quotePlacement = QuotePlacement(showOnHome = false, showOnSettingsTop = true),
        ).toJson().replace(Regex(""",\s*"quotePlacement"\s*:\s*\{[^}]*\}"""), "")
        assertFalse(json.contains("quotePlacement"))
        assertNull(BackupData.fromJson(json).quotePlacement)
    }

    @Test fun quotePlacementKeepsAtLeastOneSpot() {
        val placement = QuotePlacement(showOnHome = false, showOnSettingsTop = false).normalized()
        assertEquals(QuotePlacement(showOnHome = true, showOnSettingsTop = false), placement)
    }

    @Test fun legacyQuoteServiceStillSerializes() {
        QuoteService.entries.forEach { service ->
            val original = backup().copy(quoteService = service)
            val json = original.toJson()
            assertTrue(json.contains("\"quoteService\": \"${service.name}\""))
            assertEquals(original, BackupData.fromJson(json))
        }
    }

    @Test fun quoteServicesSurviveExportAndImport() {
        val original = backup().copy(
            quoteServices = QuoteServiceSelection(
                all = false,
                selected = setOf(QuoteService.HITOKOTO, QuoteService.BEHIND_THE_QUOTES),
            ),
        )
        val json = original.toJson()
        assertTrue(json.contains("\"quoteServices\""))
        assertEquals(original, BackupData.fromJson(json))
    }

    @Test fun allQuoteServicesSurviveExportAndImport() {
        val original = backup().copy(quoteServices = QuoteServiceSelection())
        val json = original.toJson()
        assertEquals(original, BackupData.fromJson(json))
    }

    @Test fun emptyQuoteServicesAreRejected() {
        val empty = backup().copy(
            quoteServices = QuoteServiceSelection(all = false, selected = emptySet()),
        )
        assertThrows(IllegalArgumentException::class.java) { empty.toJson() }
    }

    @Test fun retiredQuoteSlateBackupRestoresAsHitokoto() {
        val json = backup().copy(quoteService = QuoteService.HITOKOTO).toJson()
            .replace("\"quoteService\": \"HITOKOTO\"", "\"quoteService\": \"QUOTE_SLATE\"")
        assertEquals(QuoteService.HITOKOTO, BackupData.fromJson(json).quoteService)
    }

    @Test fun oldBackupWithoutQuoteServiceKeepsDeviceBehavior() {
        val json = backup().copy(quoteService = QuoteService.HITOKOTO).toJson()
            .replace(Regex(""",\s*"quoteService"\s*:\s*"[^"]*""""), "")
        assertFalse(json.contains("\"quoteService\":"))
        assertNull(BackupData.fromJson(json).quoteService)
    }

    @Test fun quoteTranslationSurvivesExportAndImport() {
        val original = backup().copy(hitokotoTranslation = "被轻蔑的时候能平静一笑，这是一种自信。")
        val json = original.toJson()
        assertTrue(json.contains("\"hitokotoTranslation\""))
        assertEquals(original, BackupData.fromJson(json))
    }

    @Test fun oldBackupWithoutQuoteTranslationKeepsDeviceBehavior() {
        val json = backup().toJson()
            .replace(Regex(""",\s*"hitokotoTranslation"\s*:\s*(null|"[^"]*")"""), "")
        assertFalse(json.contains("hitokotoTranslation"))
        assertNull(BackupData.fromJson(json).hitokotoTranslation)
    }

    @Test fun quoteLanguageSurvivesExportAndImport() {
        val original = backup().copy(quoteLanguage = QuoteLanguage.TRADITIONAL_CHINESE)
        val json = original.toJson()
        assertTrue(json.contains("\"quoteLanguage\""))
        assertEquals(original, BackupData.fromJson(json))
    }

    @Test fun oldBackupWithoutQuoteLanguageKeepsDeviceBehavior() {
        val json = backup().toJson()
            .replace(Regex(""",\s*"quoteLanguage"\s*:\s*(null|"[^"]*")"""), "")
        assertFalse(json.contains("quoteLanguage"))
        assertNull(BackupData.fromJson(json).quoteLanguage)
    }

    @Test fun quoteServicesUseDistinctStoredValues() {
        assertEquals(
            QuoteService.entries.size,
            QuoteService.entries.map { it.storedValue }.distinct().size,
        )
    }

    @Test fun quoteSentenceTypesSurviveExportAndImport() {
        val original = backup().copy(
            quoteSentenceTypes = QuoteSentenceTypes(all = false, selected = setOf("a", "i")),
        )
        val json = original.toJson()
        assertTrue(json.contains("\"quoteSentenceTypes\""))
        assertEquals(original, BackupData.fromJson(json))
    }

    @Test fun oldBackupWithoutQuoteSentenceTypesKeepsDeviceBehavior() {
        val json = backup().copy(
            quoteSentenceTypes = QuoteSentenceTypes(all = false, selected = setOf("a")),
        ).toJson().replace(Regex(""",\s*"quoteSentenceTypes"\s*:\s*\{[^}]*\}"""), "")
        assertFalse(json.contains("quoteSentenceTypes"))
        assertNull(BackupData.fromJson(json).quoteSentenceTypes)
    }

    @Test fun quoteSentenceTypesNormalizeAllAndUnknownCodes() {
        assertEquals(QuoteSentenceTypes(), QuoteSentenceTypes(all = true, selected = setOf("a")).normalized())
        assertEquals(QuoteSentenceTypes(), QuoteSentenceTypes(all = false, selected = setOf("z")).normalized())
        assertEquals(QuoteSentenceTypes(), QuoteSentenceTypes(all = false, selected = emptySet()).normalized())
        assertEquals(
            QuoteSentenceTypes(all = false, selected = setOf("a")),
            QuoteSentenceTypes(all = false, selected = setOf("a", "z")).normalized(),
        )
        assertEquals(
            QuoteSentenceTypes(all = false, selected = setOf("a", "j")),
            QuoteSentenceTypes(all = false, selected = setOf("a", "j")).normalized(),
        )
    }

    @Test fun quoteSentenceTypesKeepTheLastCategoryAndShowAllChecked() {
        assertEquals(
            QuoteSentenceTypes(all = false, selected = HitokotoSentenceTypeCodes - "c"),
            QuoteSentenceTypes().toggled("c"),
        )
        assertEquals(
            QuoteSentenceTypes(all = false, selected = setOf("a", "b")),
            QuoteSentenceTypes(all = false, selected = setOf("a")).toggled("b"),
        )
        val only = QuoteSentenceTypes(all = false, selected = setOf("a"))
        assertEquals(only, only.toggled("a"))
        assertTrue(QuoteSentenceTypes().isSelected("a"))
        assertTrue(QuoteSentenceTypes(all = false, selected = setOf("a")).isSelected("a"))
    }

    @Test fun invalidQuoteSentenceTypesAreRejected() {
        val emptySelection = backup().copy(
            quoteSentenceTypes = QuoteSentenceTypes(all = false, selected = emptySet()),
        )
        assertThrows(IllegalArgumentException::class.java) { emptySelection.toJson() }
    }

    @Test fun backupIncludesAllSettings() {
        val original = backup().copy(
            appearance = backup().appearance.copy(bannerAllGoals = true, collapseCardActions = true,
                boldSingleWeightQuote = true, uiScale = 1.1f, navBadgeEnabled = true),
            developerMode = false, webDavBalanceEnabled = true, liquidBarBlurRadius = 0,
            goals = backup().goals.map { goal ->
                goal.copy(links = listOf(GoalAccountLink("account", GoalMode.GROWTH, 100000L, 5L)))
            },
        )
        val json = original.toJson()
        assertEquals(original, BackupData.fromJson(json))
        assertTrue(json.contains("\"language\": 3"))
        assertTrue(json.contains("\"quoteEnabled\": false"))
        assertTrue(json.contains("\"predictiveBackEnabled\": false"))
        assertTrue(json.contains("\"collapseCardActions\": true"))
        assertTrue(json.contains("\"boldSingleWeightQuote\": true"))
        assertTrue(json.contains("\"uiScale\": 1.1"))
        assertTrue(json.contains("\"navBadgeEnabled\": true"))
    }

    @Test fun backupWithoutTheCardMenuSwitchStillImports() {
        val json = backup().toJson().replace(Regex(""",\s*"collapseCardActions"\s*:\s*(?:true|false)"""), "")
        assertFalse(json.contains("collapseCardActions"))
        assertEquals(backup(), BackupData.fromJson(json))
        assertFalse(BackupData.fromJson(json).appearance.collapseCardActions)
    }

    @Test fun archivedTrendSurvivesExportAndImportAndOlderFilesDefaultToEmpty() {
        val original = backup().copy(goals = backup().goals.map {
            it.copy(archived = true, archivedAt = 1764200000000L,
                archivedTrend = listOf(BalancePoint(1764100000000L, 100_000L),
                    BalancePoint(1764200000000L, 500_000L)))
        })
        assertEquals(original, BackupData.fromJson(original.toJson()))

        val older = backup().toJson()
            .replace(Regex(""",\s*"archivedTrend"\s*:\s*\[\s*\]"""), "")
        assertFalse(older.contains("archivedTrend"))
        assertTrue(BackupData.fromJson(older).goals.single().archivedTrend.isEmpty())
    }

    /** The vault state rides along: a wish stays archived, with the day it was reached. */
    @Test fun vaultStateSurvivesExportAndImport() {
        val original = backup().copy(goals = backup().goals.map {
            it.copy(archived = true, archivedAt = 1764200000000L)
        })
        assertEquals(original, BackupData.fromJson(original.toJson()))

        // A backup written before the vault existed has neither field and still imports.
        val older = backup().toJson()
            .replace(Regex(""",\s*"archivedAt"\s*:\s*0"""), "")
            .replace(Regex(""",\s*"archived"\s*:\s*false"""), "")
            .replace(Regex(""",\s*"archivedTrend"\s*:\s*\[\s*\]"""), "")
        assertFalse(older.contains("archived"))
        val decoded = BackupData.fromJson(older).goals.single()
        assertFalse(decoded.archived)
        assertEquals(0L, decoded.archivedAt)
    }

    @Test fun oldBackupMayOmitNewSettings() {
        val json = backup().toJson().replace(
            Regex(""",\s*"(?:developerMode|webDavBalanceEnabled|iosBarBlurRadius)"\s*:\s*null"""), "",
        )
        assertFalse(json.contains("iosBarBlurRadius"))
        assertEquals(backup(), BackupData.fromJson(json))
    }

    @Test fun largeBackupRemainsImportable() {
        val accountList = List(50) { index -> BankAccount("$index-${"x".repeat(120)}", "Account $index", 100L, 1L) }
        val ids = accountList.map { it.id }.toSet()
        val links = accountList.map { GoalAccountLink(it.id, GoalMode.GROWTH, 50L, 1L) }
        val original = backup().copy(
            accounts = accountList,
            goals = List(90) { index ->
                SavingGoal("goal-$index", "Goal $index", 5000L, ids, GoalMode.GROWTH, 2500L, links = links)
            },
            appearance = Appearance(),
        )
        // Near the limit, expanded indentation must not make an exported file unreadable.
        val json = original.copy(goals = original.goals.take(60)).let { supported ->
            supported.toJson().also { assertEquals(supported, BackupData.fromJson(it)) }
        }
        assertFalse(json.contains('\n'))
        assertThrows(IllegalArgumentException::class.java) { original.toJson() }
    }

    @Test fun invalidBackupsAreRejected() {
        val original = backup()
        listOf(
            original.copy(version = 3),
            original.copy(format = "another-app"),
            original.copy(accounts = original.accounts + original.accounts),
            original.copy(accounts = emptyList()),
            original.copy(goals = listOf(original.goals.first().copy(target = -1))),
            original.copy(goals = listOf(original.goals.first().copy(deadline = "2027-13-30"))),
            original.copy(goals = listOf(original.goals.first().copy(note = "x".repeat(501)))),
            original.copy(accounts = listOf(original.accounts.first().copy(note = "x".repeat(501)))),
            original.copy(appearance = Appearance(accentIndex = 10)),
            original.copy(appearance = Appearance(bannerDecimals = 6)),
            original.copy(appearance = Appearance(fontWeight = 50)),
            original.copy(appearance = Appearance(uiScale = 0.79f)),
            original.copy(appearance = Appearance(uiScale = 1.11f)),
            original.copy(appearance = Appearance(featuredGoalId = "missing")),
            original.copy(language = AppLanguage.entries.size),
            original.copy(liquidBarBlurRadius = -1),
            original.copy(liquidBarBlurRadius = 41),
        ).forEach { value -> assertThrows(IllegalArgumentException::class.java) { value.toJson() } }
        assertThrows(IllegalArgumentException::class.java) { BackupData.fromJson("{}") }
        assertThrows(IllegalArgumentException::class.java) { BackupData.fromJson("x".repeat(BackupData.MAX_BYTES + 1)) }
    }

    @Test fun validationReasonSurvivesJsonParsing() {
        val badVersion = backup().toJson().replace("\"version\": 1", "\"version\": 3")
        val versionError = assertThrows(IllegalArgumentException::class.java) {
            BackupData.fromJson(badVersion)
        }
        assertTrue(versionError.message.orEmpty().contains("backup.error_unsupported"))
    }
}
