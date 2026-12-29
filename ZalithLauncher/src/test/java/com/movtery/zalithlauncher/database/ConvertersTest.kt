package com.movtery.zalithlauncher.database

import com.movtery.zalithlauncher.game.account.wardrobe.SkinModelType
import org.junit.Assert.assertEquals
import org.junit.Test

class ConvertersTest {
    private val converters = Converters()

    @Test
    fun `skin model type round trips for every value`() {
        SkinModelType.entries.forEach { type ->
            val stored = converters.fromSkinModelType(type)
            assertEquals(type.name, stored)
            assertEquals(type, converters.toSkinModelType(stored))
        }
    }

    @Test
    fun `unknown or blank database values fall back to none`() {
        assertEquals(SkinModelType.NONE, converters.toSkinModelType(""))
        assertEquals(SkinModelType.NONE, converters.toSkinModelType("   "))
        assertEquals(SkinModelType.NONE, converters.toSkinModelType("LEGACY_UNKNOWN"))
        assertEquals(SkinModelType.NONE, converters.toSkinModelType("null"))
    }

    @Test
    fun `converter accepts legacy casing and whitespace`() {
        assertEquals(SkinModelType.STEVE, converters.toSkinModelType(" steve "))
        assertEquals(SkinModelType.ALEX, converters.toSkinModelType("Alex"))
    }
}
