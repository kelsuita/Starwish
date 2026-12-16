package com.kelsuita.starswish

import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The four language packs are edited by hand and `tr()` falls back to the key itself when a
 * string is missing, so a typo or a forgotten translation only shows up as a raw identifier on
 * screen. These checks run in plain JVM tests: they read the JSON files and the sources directly,
 * because the packs are loaded from `assets/` and unit tests have no `Context`.
 */
class I18nTest {
    private val assetDir: File = generateSequence(File("").absoluteFile) { it.parentFile }
        .map { File(it, "app/src/main/assets/i18n") }
        .firstOrNull { it.isDirectory }
        ?: error("assets/i18n not found above ${File("").absoluteFile}")

    private val projectRoot: File = assetDir.parentFile.parentFile.parentFile.parentFile.parentFile

    private fun pack(code: String): Map<String, String> {
        // The files are saved with a UTF-8 BOM; the parser wants plain JSON.
        val text = File(assetDir, "$code.json").readText().removePrefix("\uFEFF")
        return Json.parseToJsonElement(text).jsonObject
            .mapValues { (_, value) -> value.jsonPrimitive.content }
    }

    @Test fun everyPackHasTheSameKeys() {
        val english = pack("en")
        assertTrue("English pack is empty", english.size > 100)
        // The active Simplified Chinese pack must mirror English.
        val simplified = pack("zh-CN")
        assertEquals("zh-CN is missing keys", emptySet<String>(), english.keys - simplified.keys)
        assertEquals("zh-CN has keys English lacks", emptySet<String>(), simplified.keys - english.keys)
        // Traditional Chinese and Japanese are paused legacy packs: new strings are not added to
        // them, so they may be missing keys, but must never carry keys English does not know.
        for (code in listOf("zh-TW", "ja")) {
            val other = pack(code)
            assertEquals("$code has keys English lacks", emptySet<String>(), other.keys - english.keys)
        }
    }

    @Test fun everyPackUsesTheSamePlaceholders() {
        val english = pack("en")
        val specifier = Regex("%(?:\\d+\\$)?[-+ 0,(<]*\\d*(?:\\.\\d+)?[a-zA-Z]")
        for (code in listOf("zh-CN", "zh-TW", "ja")) {
            val strings = pack(code)
            for ((key, value) in strings) {
                val expected = specifier.findAll(english.getValue(key)).count()
                val actual = specifier.findAll(value).count()
                assertEquals("$code placeholder count for $key (${english.getValue(key)})", expected, actual)
            }
        }
    }

    @Test fun everyKeyUsedInSourceExists() {
        val english = pack("en")
        val call = Regex("\\btr\\(\\s*\"([A-Za-z0-9_.\\-]+)\"")
        val missing = sortedSetOf<String>()
        File(projectRoot, "app/src/main/java").walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .forEach { file ->
                call.findAll(file.readText()).forEach { match ->
                    val key = match.groupValues[1]
                    if (key !in english) missing += "$key (${file.name})"
                }
            }
        assertEquals("tr() keys with no English string", emptySet<String>(), missing)
    }
}
