package com.alperen.spendcraft.core.ai

import org.junit.Assert.assertEquals
import org.junit.Test

class AdviceTextTest {

    @Test
    fun `tablo ve kalin yazi duz satira doner`() {
        val raw = "**Öneriler**\n\n| Adım | Ne yapmalı? |\n|------|-------------|\n" +
            "| **1. Gideri kıs** | Abonelikleri gözden geçir.<br>• Limiti düşür |"
        assertEquals(
            "Öneriler\n\nAdım – Ne yapmalı?\n1. Gideri kıs – Abonelikleri gözden geçir.\n• Limiti düşür",
            AdviceText.plain(raw)
        )
    }

    @Test
    fun `baslik ve maddeler sadelesir`() {
        assertEquals("Plan\n• Kahveyi azalt\n• Fon kur", AdviceText.plain("## Plan\n- Kahveyi azalt\n* Fon kur"))
    }

    @Test
    fun `duz yazi, eksi tutar ve carpma isareti degismez`() {
        val text = "• Bakiyen -500 TL.\n• 3 * 100 TL ayır."
        assertEquals(text, AdviceText.plain(text))
    }
}
