package com.micontabilidad.app

import com.micontabilidad.app.presentation.format.MoneyFormat
import com.micontabilidad.domain.model.Money
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class MoneyFormatTest {

    @Test
    fun parsesCommaAndDotDecimals() {
        assertEquals(Money(1250), MoneyFormat.parse("12,5"))
        assertEquals(Money(1250), MoneyFormat.parse("12.50"))
        assertEquals(Money(800), MoneyFormat.parse(" 8 "))
    }

    @Test
    fun rejectsInvalidAmounts() {
        assertNull(MoneyFormat.parse(""))
        assertNull(MoneyFormat.parse("12,345"))
        assertNull(MoneyFormat.parse("abc"))
        assertNull(MoneyFormat.parse("-3"))
    }

    @Test
    fun formatsForDisplayAndInput() {
        assertEquals("1.234,50 €", MoneyFormat.display(Money(123450)))
        assertEquals("-0,05 €", MoneyFormat.display(Money(-5)))
        assertEquals("1234,05", MoneyFormat.toInput(Money(123405)))
        assertEquals("12", MoneyFormat.toInput(Money(1200)))
    }

    @Test
    fun parsesSignedBalancesAndKeepsTheSignWhenEditing() {
        assertEquals(Money(-8050), MoneyFormat.parseSigned("-80,50"))
        assertEquals(Money(8050), MoneyFormat.parseSigned("80,50"))
        assertNull(MoneyFormat.parseSigned("--1"))
        assertNull(MoneyFormat.parseSigned("-"))
        assertEquals("-0,50", MoneyFormat.toInput(Money(-50)))
        assertEquals("-120,05", MoneyFormat.toInput(Money(-12005)))
        assertEquals(Money(-50), MoneyFormat.parseSigned(MoneyFormat.toInput(Money(-50))))
    }
}
