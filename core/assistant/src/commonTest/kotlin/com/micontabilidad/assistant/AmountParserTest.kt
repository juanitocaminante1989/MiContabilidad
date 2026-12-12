package com.micontabilidad.assistant

import com.micontabilidad.assistant.tool.AmountParser
import com.micontabilidad.domain.model.Money
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class AmountParserTest {

    @Test
    fun parsesSpanishAndPointFormats() {
        assertEquals(Money(3400), AmountParser.parse("34"))
        assertEquals(Money(3450), AmountParser.parse("34,5"))
        assertEquals(Money(3450), AmountParser.parse("34.50"))
        assertEquals(Money(3450), AmountParser.parse("34,50 €"))
        assertEquals(Money(123456), AmountParser.parse("1.234,56"))
        assertEquals(Money(123456), AmountParser.parse("1234.56"))
        assertEquals(Money(123400), AmountParser.parse("1.234"))
        assertEquals(Money(1599), AmountParser.parse("15.99"))
    }

    @Test
    fun rejectsInvalidAmounts() {
        assertNull(AmountParser.parse("-12"))
        assertNull(AmountParser.parse("12,345"))
        assertNull(AmountParser.parse("doce"))
        assertNull(AmountParser.parse(""))
        assertNull(AmountParser.parse("1,234.56"))
    }
}
