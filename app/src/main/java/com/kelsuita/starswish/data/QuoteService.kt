package com.kelsuita.starswish.data

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonNames
import kotlin.random.Random

/**
 * The service that supplies sentences. [storedValue] is the integer kept in preferences, with a
 * gap at 2 for the retired QuoteSlate service.
 */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
enum class QuoteService(val storedValue: Int) {
    // Older development builds stored QuoteSlate under this name; restore those backups as Hitokoto
    // now that the service is gone.
    @JsonNames("QUOTE_SLATE")
    HITOKOTO(0),
    INBOX_CARD(1),
    ICIBA_DAILY(3),
    BEHIND_THE_QUOTES(4),
}

/**
 * Which services may supply a sentence. `all` is a separate state from an empty [selected] set:
 * it lets the UI show every service row unchecked while "all services" is the active choice.
 */
@Serializable
data class QuoteServiceSelection(
    val all: Boolean = true,
    val selected: Set<QuoteService> = emptySet(),
) {
    val isValid: Boolean
        get() = all || selected.isNotEmpty()

    /** Drops contradictory stored values and guarantees at least one service. */
    fun normalized(): QuoteServiceSelection {
        if (all) return QuoteServiceSelection()
        val valid = QuoteService.entries.filterTo(linkedSetOf()) { it in selected }
        return when {
            valid.size == QuoteService.entries.size -> QuoteServiceSelection()
            valid.isEmpty() -> QuoteServiceSelection(
                all = false,
                selected = setOf(QuoteService.HITOKOTO),
            )
            else -> QuoteServiceSelection(all = false, selected = valid)
        }
    }

    fun isSelected(service: QuoteService): Boolean = all || service in selected

    /** Adds or removes one service, refusing to drop the last concrete service. */
    fun toggled(service: QuoteService): QuoteServiceSelection {
        val current = normalized()
        // "Select all" shows every row checked, so tapping one there unchecks it and keeps the
        // rest. Switching to a single service would make the multi-select menu behave like a
        // radio group and drop the other ticks the user can see.
        if (current.all) {
            return QuoteServiceSelection(
                all = false,
                selected = QuoteService.entries.toSet() - service,
            )
        }
        val next = if (service in current.selected) current.selected - service else current.selected + service
        return when {
            next.isEmpty() -> current
            // Picking the last missing service is the same state as "select all"; reflect that in
            // the menu instead of leaving "all" unchecked with four separate ticks.
            next.size == QuoteService.entries.size -> QuoteServiceSelection()
            else -> QuoteServiceSelection(all = false, selected = next)
        }
    }

    /**
     * Toggles the "all services" row. Turning it off leaves the first service selected so the
     * menu never ends up with every row unchecked.
     */
    fun toggledAll(): QuoteServiceSelection {
        val current = normalized()
        return if (current.all) {
            QuoteServiceSelection(all = false, selected = setOf(QuoteService.entries.first()))
        } else {
            QuoteServiceSelection()
        }
    }

    /** Every service a refresh may use, in the menu's enum order. */
    fun services(): List<QuoteService> {
        val current = normalized()
        return if (current.all) QuoteService.entries else QuoteService.entries.filter { it in current.selected }
    }

    /** A random order so a refresh tries one service first and falls back through the rest. */
    fun shuffledServices(random: Random = Random.Default): List<QuoteService> =
        services().shuffled(random)
}

/** One sentence category exposed by the Hitokoto API. [labelKey] points at the localized name. */
data class QuoteSentenceType(val code: String, val labelKey: String)

/** The sentence categories the Hitokoto API documents, including 网易云 (`j`). */
val HitokotoSentenceTypes: List<QuoteSentenceType> = listOf(
    QuoteSentenceType("a", "settings.quote_type_animation"),
    QuoteSentenceType("b", "settings.quote_type_comic"),
    QuoteSentenceType("c", "settings.quote_type_game"),
    QuoteSentenceType("d", "settings.quote_type_literature"),
    QuoteSentenceType("e", "settings.quote_type_original"),
    QuoteSentenceType("f", "settings.quote_type_web"),
    QuoteSentenceType("g", "settings.quote_type_other"),
    QuoteSentenceType("h", "settings.quote_type_film"),
    QuoteSentenceType("i", "settings.quote_type_poetry"),
    QuoteSentenceType("j", "settings.quote_type_netease"),
    QuoteSentenceType("k", "settings.quote_type_philosophy"),
    QuoteSentenceType("l", "settings.quote_type_witty"),
)

val HitokotoSentenceTypeCodes: Set<String> = HitokotoSentenceTypes.map { it.code }.toSet()

/**
 * Which Hitokoto categories may be returned. `all` is a separate state from an empty [selected]
 * set: it lets the UI show every category row unchecked while "全部选择" is the active choice.
 */
@Serializable
data class QuoteSentenceTypes(
    val all: Boolean = true,
    val selected: Set<String> = emptySet(),
) {
    val isValid: Boolean
        get() = selected.all { it in HitokotoSentenceTypeCodes } && (all || selected.isNotEmpty())

    /** Drops unknown or contradictory values from a stored or imported preference. */
    fun normalized(): QuoteSentenceTypes {
        if (all) return QuoteSentenceTypes()
        val valid = selected.filterTo(linkedSetOf()) { it in HitokotoSentenceTypeCodes }
        return when {
            valid.size == HitokotoSentenceTypeCodes.size -> QuoteSentenceTypes()
            valid.isEmpty() -> QuoteSentenceTypes()
            else -> QuoteSentenceTypes(all = false, selected = valid)
        }
    }

    /** True for every row while "全部选择" is active, matching the service menu. */
    fun isSelected(code: String): Boolean = all || code in selected

    /** Adds or removes one category, refusing to drop the last concrete category. */
    fun toggled(code: String): QuoteSentenceTypes {
        require(code in HitokotoSentenceTypeCodes)
        val current = normalized()
        // "全部选择" shows every row checked; unchecking one keeps the remaining categories.
        if (current.all) {
            return QuoteSentenceTypes(all = false, selected = HitokotoSentenceTypeCodes - code)
        }
        val next = if (code in current.selected) current.selected - code else current.selected + code
        return when {
            next.isEmpty() -> current
            // Picking the last missing category is the same state as "全部选择".
            next.size == HitokotoSentenceTypeCodes.size -> QuoteSentenceTypes()
            else -> QuoteSentenceTypes(all = false, selected = next)
        }
    }

    /** Toggles "全部选择"; turning it off leaves the first category selected. */
    fun toggledAll(): QuoteSentenceTypes {
        val current = normalized()
        return if (current.all) {
            QuoteSentenceTypes(all = false, selected = setOf(HitokotoSentenceTypes.first().code))
        } else {
            QuoteSentenceTypes()
        }
    }

    /** Null means "do not send `c` at all", which is how the API requests every category. */
    fun requestCodes(): List<String>? {
        val current = normalized()
        if (current.all) return null
        return HitokotoSentenceTypes.map { it.code }.filter { it in current.selected }
    }
}