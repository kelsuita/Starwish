package com.kelsuita.starswish

import com.kelsuita.starswish.data.AppLanguage
import com.kelsuita.starswish.data.Languages
import com.kelsuita.starswish.data.SavingsCurrencies
import com.kelsuita.starswish.data.currencyLabel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CurrencyLabelsTest {
    @After
    fun reset() {
        Languages.set(AppLanguage.SimplifiedChinese)
    }

    @Test
    fun labelPutsTheLocalisedNameBeforeTheCode() {
        Languages.set(AppLanguage.SimplifiedChinese)
        val label = currencyLabel("CNY")
        assertTrue("expected a localised name in '$label'", label != "CNY")
        assertTrue("expected the code last in '$label'", label.endsWith(" CNY"))
    }

    @Test
    fun everySupportedCurrencyGetsACodeSuffix() {
        Languages.set(AppLanguage.English)
        for (code in SavingsCurrencies) {
            val label = currencyLabel(code)
            assertTrue("'$label' should end with $code", label == code || label.endsWith(" $code"))
        }
    }

    @Test
    fun englishLabelIsReadable() {
        Languages.set(AppLanguage.English)
        assertEquals("Chinese Yuan CNY", currencyLabel("CNY"))
    }
}
