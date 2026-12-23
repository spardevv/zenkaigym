package com.zenkaigym.domain

import com.zenkaigym.data.entity.BodyMeasure
import com.zenkaigym.data.entity.BodyPart
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BodyMeasuresTest {
    @Test fun medidaDigitada() {
        assertEquals(82.5, BodyMeasures.parse("82,5")!!, 0.0)
        listOf("", "abc", "9", "251", "-80").forEach { assertNull(it, BodyMeasures.parse(it)) }
    }

    @Test fun resumoTrazAUltimaEAMudancaDesdeAPrimeira() {
        val entries = listOf(
            BodyMeasure(2, 110, BodyPart.WAIST, 84.0), BodyMeasure(1, 100, BodyPart.WAIST, 86.5), BodyMeasure(3, 105, BodyPart.ARM, 35.0)
        )
        val all = BodyMeasures.summary(entries)
        assertEquals(BodyPart.entries, all.map { it.part })
        val waist = all.first { it.part == BodyPart.WAIST }
        assertEquals(84.0, waist.current!!, 0.0)
        assertEquals(-2.5, waist.change!!, 0.001)
        assertEquals(listOf(110L, 100L), waist.history.map { it.epochDay })
        val arm = all.first { it.part == BodyPart.ARM }
        assertEquals(35.0, arm.current!!, 0.0)
        assertNull(arm.change)
        assertNull(all.first { it.part == BodyPart.HIPS }.current)
    }

    @Test fun planilhaDeMedidas() {
        assertEquals("data,medida,cm\r\n1970-01-02,Cintura,84.5\r\n", Csv.measures(listOf(BodyMeasure(1, 1, BodyPart.WAIST, 84.5))))
    }
}
