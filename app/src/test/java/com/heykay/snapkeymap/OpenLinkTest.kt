package com.heykay.snapkeymap

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OpenLinkTest {
    @Test
    fun acceptsLinksWithContentAfterTheScheme() {
        listOf(
            "https://example.com",
            "http://192.168.1.10:8080/path",
            "  https://example.com  ",
            "sms:+15551234567?body=On my way",
            "tel:+15551234567",
            "geo:0,0?q=coffee",
            "mailto:me@example.com",
            "spotify:playlist:37i9dQZF1DXcBWIGoYBM5M",
        ).forEach { assertTrue(it, SnapAction.OpenLink.isLink(it)) }
    }

    @Test
    fun rejectsTheBarePlaceholderAndSchemeOnlyText() {
        listOf("", "https://", " https:// ", "https:///", "https:", "spotify:", "sms:", "example.com", "1http://x")
            .forEach { assertFalse(it, SnapAction.OpenLink.isLink(it)) }
    }
}
