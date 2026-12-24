package com.project.inkling.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CoverColorTest {
    @Test
    fun hex_roundTripsWithLeadingZeros() {
        assertEquals("#1F2A44", CoverColor.DEFAULT_MANUAL.toHex())
        assertEquals("#00000A", CoverColor(0x00000A).toHex())
        assertEquals(CoverColor(0x00000A), CoverColor.fromHexOrNull("#00000a"))
    }

    @Test
    fun fromHexOrNull_rejectsOtherFormats() {
        listOf("", "1F2A44", "#FFF", "#FF1F2A44", "#GG2A44", "#-12345").forEach { hex ->
            assertNull(hex, CoverColor.fromHexOrNull(hex))
        }
    }
}
