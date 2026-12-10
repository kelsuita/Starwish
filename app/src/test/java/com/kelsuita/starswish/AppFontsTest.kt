package com.kelsuita.starswish

import com.kelsuita.starswish.data.AppFonts
import com.kelsuita.starswish.data.AppLanguage
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppFontsTest {
    @Test fun keepsTheFontsRawWeightRange() {
        assertEquals(100..900, AppFonts.continuousWeightRange(100f, 900f))
        assertEquals(300..700, AppFonts.continuousWeightRange(300f, 700f))
        assertEquals(350..750, AppFonts.continuousWeightRange(350f, 750f))
        assertEquals(301..700, AppFonts.continuousWeightRange(300.2f, 700.8f))
        assertEquals(500..900, AppFonts.continuousWeightRange(500f, 900f))
    }

    @Test fun rangeWithoutAnIntegerStepHasNoSlider() {
        assertNull(AppFonts.continuousWeightRange(300.2f, 300.8f))
        assertNull(AppFonts.continuousWeightRange(400f, 400f))
        assertNull(AppFonts.continuousWeightRange(Float.NaN, 700f))
    }

    @Test fun normalizeWeightKeepsAnyInteger() {
        assertEquals(100, AppFonts.normalizeWeight(50))
        assertEquals(350, AppFonts.normalizeWeight(350))
        assertEquals(437, AppFonts.normalizeWeight(437))
        assertEquals(900, AppFonts.normalizeWeight(950))
        assertEquals(900, AppFonts.normalizeWeight(5000))
    }

    @Test fun nearestStandardWeightRoundsTheDownloadedSerifToo() {
        assertEquals(400, AppFonts.nearestStandardWeight(AppFonts.DOWNLOADED_SERIF, 437))
        assertEquals(600, AppFonts.nearestStandardWeight(AppFonts.DOWNLOADED_SERIF, 600))
        assertEquals(800, AppFonts.nearestStandardWeight(AppFonts.DOWNLOADED_SERIF, 800))
        assertEquals(900, AppFonts.nearestStandardWeight(AppFonts.DOWNLOADED_SERIF, 900))
        assertEquals(300, AppFonts.nearestStandardWeight(AppFonts.DOWNLOADED_SERIF, 250))
    }

    @Test fun nearestStandardWeightRoundsForVariableFonts() {
        assertEquals(400, AppFonts.nearestStandardWeight(AppFonts.CUSTOM, 437))
        assertEquals(500, AppFonts.nearestStandardWeight(AppFonts.CUSTOM, 450))
        assertEquals(900, AppFonts.nearestStandardWeight(AppFonts.CUSTOM, 850))
    }

    @Test fun instanceNameUsesTheFontsOwnLadder() {
        val font = listOf(
            AppFonts.WeightInstance(150, "Thin"),
            AppFonts.WeightInstance(200, "ExtraLight"),
            AppFonts.WeightInstance(250, "Light"),
            AppFonts.WeightInstance(330, "Regular"),
            AppFonts.WeightInstance(380, "Medium"),
            AppFonts.WeightInstance(450, "Demibold"),
            AppFonts.WeightInstance(520, "Semibold"),
            AppFonts.WeightInstance(630, "Bold"),
            AppFonts.WeightInstance(700, "Heavy"),
        )
        assertEquals("Thin", AppFonts.weightInstanceName(font, 100))
        assertEquals("Thin", AppFonts.weightInstanceName(font, 150))
        assertEquals("Regular", AppFonts.weightInstanceName(font, 330))
        assertEquals("Medium", AppFonts.weightInstanceName(font, 437))
        assertEquals("Demibold", AppFonts.weightInstanceName(font, 450))
        assertEquals("Demibold", AppFonts.weightInstanceName(font, 460))
        assertEquals("Heavy", AppFonts.weightInstanceName(font, 900))
    }

    @Test fun instanceNameFallsBackWhenTheNearestNameIsMissing() {
        val font = listOf(
            AppFonts.WeightInstance(380, null),
            AppFonts.WeightInstance(450, "Demibold"),
        )
        assertEquals("Demibold", AppFonts.weightInstanceName(font, 400))
        assertNull(AppFonts.weightInstanceName(emptyList(), 400))
    }

    @Test fun readsInstancesOutOfTheFontHeader() {
        val font = minimalVariableFont()
        try {
            assertEquals(
                listOf(
                    AppFonts.WeightInstance(150, "Thin"),
                    AppFonts.WeightInstance(330, "Regular"),
                    AppFonts.WeightInstance(450, "Demibold"),
                ),
                AppFonts.customWeightInstances(font),
            )
        } finally {
            font.delete()
        }
    }

    @Test fun repairsLongLocaWithAShortFlag() {
        val font = mismatchedLocaFont()
        try {
            assertTrue(AppFonts.repairLocaFormat(font))
            assertFalse(AppFonts.repairLocaFormat(font))
            RandomAccessFile(font, "r").use { reader ->
                reader.seek(110)
                assertEquals(1, reader.readUnsignedShort())
            }
        } finally {
            font.delete()
        }
    }

    @Test fun simplifiedChineseDownloadsFromGiteeFirstWithoutMirrors() {
        assertEquals(
            listOf(AppFonts.GiteeSerifUrl, AppFonts.GitHubSerifUrl),
            AppFonts.serifUrls(AppLanguage.SimplifiedChinese),
        )
        for (language in listOf(
            AppLanguage.TraditionalChinese,
            AppLanguage.English,
            AppLanguage.Japanese,
        )) {
            assertEquals(
                listOf(AppFonts.GitHubSerifUrl, AppFonts.GiteeSerifUrl),
                AppFonts.serifUrls(language),
            )
        }
    }

    /** A tiny SFNT whose `loca` table is long while `head.indexToLocFormat` says short. */
    private fun mismatchedLocaFont(): File {
        val headOffset = 60
        val maxpOffset = 120
        val locaOffset = 128
        val file = ByteBuffer.allocate(136).order(ByteOrder.BIG_ENDIAN)
        file.putInt(0x00010000)
        file.putU16(3)
        file.putU16(0)
        file.putU16(0)
        file.putU16(0)
        listOf(
            Triple("head", headOffset, 54),
            Triple("maxp", maxpOffset, 6),
            Triple("loca", locaOffset, 8),
        ).forEach { (tag, offset, length) ->
            file.put(tag.toByteArray(Charsets.US_ASCII))
            file.putInt(0)
            file.putInt(offset)
            file.putInt(length)
        }
        file.position(maxpOffset)
        file.putInt(0x00010000)
        file.putU16(1) // one glyph, so a long loca is eight bytes
        return File.createTempFile("starwish-broken-font", ".ttf").apply { writeBytes(file.array()) }
    }

    /** A tiny SFNT with just the `fvar` and `name` tables the parser reads. */
    private fun minimalVariableFont(): File {
        val fvar = ByteBuffer.allocate(60).order(ByteOrder.BIG_ENDIAN)
        fvar.putInt(0x00010000)
        fvar.putU16(16) // axesArrayOffset
        fvar.putU16(2) // countSizePairs
        fvar.putU16(1) // axisCount
        fvar.putU16(20) // axisSize
        fvar.putU16(3) // instanceCount
        fvar.putU16(8) // instanceSize
        fvar.put("wght".toByteArray(Charsets.US_ASCII))
        fvar.putInt(150 shl 16)
        fvar.putInt(330 shl 16)
        fvar.putInt(700 shl 16)
        fvar.putU16(0)
        fvar.putU16(256)
        listOf(266 to 150, 267 to 330, 268 to 450).forEach { (nameId, weight) ->
            fvar.putU16(nameId)
            fvar.putU16(0)
            fvar.putInt(weight shl 16)
        }

        val labels = listOf("Thin", "Regular", "Demibold")
        val encoded = labels.map { it.toByteArray(Charsets.UTF_16BE) }
        val name = ByteBuffer.allocate(42 + encoded.sumOf { it.size }).order(ByteOrder.BIG_ENDIAN)
        name.putU16(0)
        name.putU16(labels.size)
        name.putU16(42)
        var stringOffset = 0
        encoded.forEachIndexed { index, bytes ->
            name.putU16(3) // Windows
            name.putU16(1) // UTF-16BE
            name.putU16(0x0409) // en-US
            name.putU16(266 + index)
            name.putU16(bytes.size)
            name.putU16(stringOffset)
            stringOffset += bytes.size
        }
        encoded.forEach { name.put(it) }

        val fvarOffset = 44
        val nameOffset = fvarOffset + fvar.capacity()
        val file = ByteBuffer.allocate(nameOffset + name.capacity()).order(ByteOrder.BIG_ENDIAN)
        file.putInt(0x00010000)
        file.putU16(2)
        file.putU16(0)
        file.putU16(0)
        file.putU16(0)
        file.put("fvar".toByteArray(Charsets.US_ASCII))
        file.putInt(0)
        file.putInt(fvarOffset)
        file.putInt(fvar.capacity())
        file.put("name".toByteArray(Charsets.US_ASCII))
        file.putInt(0)
        file.putInt(nameOffset)
        file.putInt(name.capacity())
        file.put(fvar.array())
        file.put(name.array())

        return File.createTempFile("starwish-font", ".ttf").apply { writeBytes(file.array()) }
    }

    private fun ByteBuffer.putU16(value: Int) {
        putShort(value.toShort())
    }
}