package com.kelsuita.starswish.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.LocalDate

@Serializable
data class BackupData(
    val format: String = "starswish-backup",
    val version: Int = 1,
    val exportedAt: Long,
    val accounts: List<BankAccount>,
    val goals: List<SavingGoal>,
    val appearance: Appearance,
    val hitokoto: String? = null,
    /** Attribution fetched together with [hitokoto]; null when the sentence has none. */
    val hitokotoAuthor: String? = null,
    val hitokotoSource: String? = null,
    /** The Chinese line paired with an English daily sentence; null for other services. */
    val hitokotoTranslation: String? = null,
    /** Absent in older backups; those keep the device's current typography. */
    val quoteStyle: QuoteStyle? = null,
    /** Absent in older backups; those keep the device's current fetch behavior. */
    val quoteInteraction: QuoteInteraction? = null,
    /** Absent in older backups; those keep the device's current card placement. */
    val quotePlacement: QuotePlacement? = null,
    /** Absent in older backups; those keep the device's current sentence service. */
    val quoteService: QuoteService? = null,
    /** Absent in older backups; [quoteService] is then restored as a single selection. */
    val quoteServices: QuoteServiceSelection? = null,
    /** Absent in older backups or when the language follows the app; null keeps the current value. */
    val quoteLanguage: QuoteLanguage? = null,
    /** Absent in older backups; those keep the device's current sentence categories. */
    val quoteSentenceTypes: QuoteSentenceTypes? = null,
    /** Stored language choice; an index into [AppLanguage.entries]. */
    val language: Int = 0,
    /** Null means no manual quote choice; the language default then applies. */
    val quoteEnabled: Boolean? = null,
    // Absent in older backups. Keep the device's current value when restoring those files.
    val developerMode: Boolean? = null,
    val ledgerReaderApp: String? = null,
    val webDavBalanceEnabled: Boolean? = null,
    val starroadAutoSync: Boolean? = null,
    /** Blur radius of the liquid glass bar; the JSON key keeps its original spelling so older
     *  backups keep restoring. */
    @SerialName("iosBarBlurRadius")
    val liquidBarBlurRadius: Int? = null,
    /** Absent in older backups; those keep the device's current saved sentences. */
    val favorites: List<FavoriteQuote>? = null,
    /** Absent in older backups; those keep the device's current notification settings. */
    val notifyGoalMilestones: Boolean? = null,
    val notifyMonthlyReminder: Boolean? = null,
    val notifyMonthlyDay: Int? = null,
    val notifyAppUpdates: Boolean? = null,
) {
    fun validate(): BackupData {
        require(format == "starswish-backup" && version in 1..2) { tr("backup.error_unsupported") }
        require(version == 2 || (accounts.all { it.currency == CNY } && goals.all { it.currency == CNY })) { tr("backup.error_unsupported") }
        require(exportedAt >= 0 && accounts.size <= 50 && goals.size <= 100) { tr("backup.error_too_large") }
        require(accounts.map { it.id }.distinct().size == accounts.size &&
            accounts.map { it.name }.distinct().size == accounts.size &&
            goals.map { it.id }.distinct().size == goals.size) { tr("backup.error_duplicates") }
        accounts.forEach {
            require(it.currency in SavingsCurrencies && it.id.isNotBlank() && it.id.length <= 128 && it.name.isNotBlank() && it.name.length <= 40 &&
                it.note.length <= 500 &&
                it.balance in -Money.MAX_CENTS..Money.MAX_CENTS && it.updatedAt >= 0 && it.createdAt >= 0 && it.source.length <= 200 &&
                isSupportedCardImageUrl(it.cardImageUrl) &&
                it.history.size <= AccountHistory.MAX_POINTS &&
                it.history.all { point -> point.at >= 0 && point.balance in -Money.MAX_CENTS..Money.MAX_CENTS } &&
                it.history.zipWithNext().all { (a, b) -> a.at <= b.at } &&
                it.tags.size <= AccountTags.MAX_COUNT &&
                it.tags.distinct().size == it.tags.size &&
                it.tags.all { tag -> tag.isNotBlank() && tag.length <= AccountTags.MAX_LENGTH }) {
                tr("backup.error_accounts")
            }
        }
        val accountIds = accounts.map { it.id }.toSet()
        goals.forEach {
            require(it.currency in SavingsCurrencies && it.id.isNotBlank() && it.id.length <= 128 && it.title.isNotBlank() && it.title.length <= 40 &&
                it.note.length <= 500 &&
                it.target in 0..Money.MAX_CENTS &&
                it.accountIds.size <= accounts.size &&
                it.accountIds.all { id -> id in accountIds } &&
                (it.archived || it.deletedLinkedAccounts.isEmpty()) &&
                it.deletedLinkedAccounts.all { (id, name) ->
                    id.isNotBlank() && id.length <= 128 && id !in it.accountIds &&
                        name.isNotBlank() && name.length <= 40
                } &&
                it.baseline in -(50 * Money.MAX_CENTS)..(50 * Money.MAX_CENTS) &&
                it.links.map { link -> link.accountId }.distinct().size == it.links.size &&
                it.links.all { link ->
                    link.accountId in it.accountIds &&
                        link.baseline in -Money.MAX_CENTS..Money.MAX_CENTS && link.baselineAt >= 0
                } &&
                it.archivedTrend.size <= 400 &&
                it.archivedTrend.all { point -> point.at >= 0 && point.balance in 0..(Long.MAX_VALUE / 4) } &&
                it.archivedTrend.zipWithNext().all { (a, b) -> a.at <= b.at } &&
                it.tags.size <= GoalTags.MAX_COUNT &&
                it.tags.distinct().size == it.tags.size &&
                it.tags.all { tag -> tag.isNotBlank() && tag.length <= GoalTags.MAX_LENGTH } &&
                it.colorIndex >= 0 && it.createdAt >= 0 && (it.deadline.isEmpty() ||
                (it.deadline.length == 10 && runCatching { LocalDate.parse(it.deadline) }.isSuccess))) {
                tr("backup.error_goal_or_account")
            }
        }
        require(appearance.themeMode in 0..2 && appearance.accentIndex in 0..5 &&
            appearance.keyColorIndex in 0..KEY_COLOR_COUNT &&
            appearance.paletteStyle in 0..PALETTE_STYLE_MAX && appearance.colorSpec in 0..1 &&
            appearance.floatingNavBarStyle in 0..2 &&
            appearance.pagerInterceptionMode in 0..1 &&
            appearance.uiScale.isFinite() && appearance.uiScale in UI_SCALE_MIN..UI_SCALE_MAX &&
            appearance.bannerDecimals in 0..5 &&
            appearance.fontWeight in AppFonts.MIN_WEIGHT..AppFonts.MAX_WEIGHT &&
            (appearance.featuredGoalId.isEmpty() || appearance.featuredGoalId.length <= 128) &&
            (appearance.featuredGoalId.isEmpty() || goals.any { it.id == appearance.featuredGoalId })) {
            tr("backup.error_appearance")
        }
        require(language in AppLanguage.entries.indices &&
            (liquidBarBlurRadius == null || liquidBarBlurRadius in 0..LIQUID_BAR_BLUR_MAX_PX) &&
            (notifyMonthlyDay == null || notifyMonthlyDay in 1..31)) {
            tr("backup.error_settings")
        }
        require(hitokoto == null || (hitokoto.isNotBlank() && hitokoto.length <= 8192)) { tr("backup.error_quote") }
        require(hitokotoAuthor == null || (hitokotoAuthor.isNotBlank() && hitokotoAuthor.length <= 200)) { tr("backup.error_quote") }
        require(hitokotoSource == null || (hitokotoSource.isNotBlank() && hitokotoSource.length <= 200)) { tr("backup.error_quote") }
        require(hitokotoTranslation == null || (hitokotoTranslation.isNotBlank() && hitokotoTranslation.length <= 8192)) { tr("backup.error_quote") }
        favorites?.let { saved ->
            // The store trims bodies on read; dedup on the trimmed text so "x " and "x"
            // cannot both pass validation and collide after restore.
            require(saved.map { it.text.trim() }.distinct().size == saved.size) {
                tr("backup.error_favorites")
            }
            saved.forEach {
                require(it.text.isNotBlank() && it.text.length <= 8192 &&
                    (it.author == null || (it.author.isNotBlank() && it.author.length <= 200)) &&
                    (it.source == null || (it.source.isNotBlank() && it.source.length <= 200)) &&
                    (it.translation == null || (it.translation.isNotBlank() && it.translation.length <= 8192)) &&
                    it.savedAt >= 0) { tr("backup.error_favorites") }
            }
        }
        require(quoteStyle == null || quoteStyle.isValid) { tr("backup.error_settings") }
        require(quoteSentenceTypes == null || quoteSentenceTypes.isValid) { tr("backup.error_settings") }
        require(quoteServices == null || quoteServices.isValid) { tr("backup.error_settings") }
        return this
    }

    fun toJson(): String {
        val backup = validate()
        val formatted = codec.encodeToString(backup)
        if (fitsSizeLimit(formatted)) return formatted
        val compact = compactCodec.encodeToString(backup)
        require(fitsSizeLimit(compact)) { tr("backup.error_over_1mb") }
        return compact
    }

    companion object {
        const val MAX_BYTES = 1024 * 1024
        private val codec = Json { prettyPrint = true; encodeDefaults = true; ignoreUnknownKeys = true }
        private val compactCodec = Json(codec) { prettyPrint = false }

        private fun fitsSizeLimit(text: String) = text.toByteArray(Charsets.UTF_8).size <= MAX_BYTES

        fun fromJson(text: String): BackupData {
            require(fitsSizeLimit(text)) { tr("backup.error_over_1mb") }
            val decoded = try {
                codec.decodeFromString<BackupData>(text.removePrefix("\uFEFF"))
            } catch (error: SerializationException) {
                throw IllegalArgumentException(tr("backup.error_invalid_file"), error)
            }
            // Validation messages are already written for the user; do not replace them with
            // the generic parse error above.
            // Older vault builds kept deleted account IDs in the wish itself. Only repair
            // archived wishes here so genuinely broken active links still fail validation.
            val liveIds = decoded.accounts.map { it.id }.toSet()
            val archivedRepaired = decoded.goals.map { goal ->
                if (goal.archived) migrateMissingGoalAccounts(goal, liveIds, emptyMap(),
                    tr("vault.restore_missing_unknown")) else goal
            }
            return decoded.copy(goals = archivedRepaired).validate()
        }
    }
}
