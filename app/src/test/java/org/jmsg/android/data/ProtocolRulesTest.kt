package org.jmsg.android.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertNotNull
import org.junit.Test

class ProtocolRulesTest {
    @Test
    fun nicknameRulesMatchServerLimits() {
        assertNull(ProtocolRules.validateNick("alice_01"))
        assertNull(ProtocolRules.validateNick("тест-1"))
        assertNotNull(ProtocolRules.validateNick(""))
        assertNotNull(ProtocolRules.validateNick("bad nick"))
        assertNotNull(ProtocolRules.validateNick("a".repeat(33)))
    }

    @Test
    fun messageRulesMatchServerLimits() {
        assertNull(ProtocolRules.validateMessage("hello"))
        assertNotNull(ProtocolRules.validateMessage(""))
        assertNotNull(ProtocolRules.validateMessage("line1\nline2"))
        assertNotNull(ProtocolRules.validateMessage("я".repeat(2049)))
        assertNull(ProtocolRules.validateMessage("я".repeat(2048)))
    }

    @Test
    fun localChatCommandsAreRecognizedExactly() {
        assertEquals(ChatCommand.OPEN_SETTINGS, ProtocolRules.parseChatCommand("/settings"))
        assertEquals(ChatCommand.OPEN_SETTINGS, ProtocolRules.parseChatCommand("  /SETTINGS  "))
        assertEquals(ChatCommand.QUIT, ProtocolRules.parseChatCommand("/q"))
        assertEquals(ChatCommand.QUIT, ProtocolRules.parseChatCommand(" /Q "))
        assertEquals(ChatCommand.HELP, ProtocolRules.parseChatCommand("/help"))
        assertEquals(ChatCommand.HELP, ProtocolRules.parseChatCommand(" /HELP "))
        assertNull(ProtocolRules.parseChatCommand("/settings now"))
        assertNull(ProtocolRules.parseChatCommand("please /q"))
        assertNull(ProtocolRules.parseChatCommand("hello"))
    }

    @Test
    fun appearancePreferencesMapToStableValues() {
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromPreference("system"))
        assertEquals(ThemeMode.LIGHT, ThemeMode.fromPreference("light"))
        assertEquals(ThemeMode.DARK, ThemeMode.fromPreference("dark"))
        assertEquals(ThemeMode.DARK, ThemeMode.fromPreference("unknown"))
        assertEquals(InputPanelStyle.CLASSIC, InputPanelStyle.fromPreference("classic"))
        assertEquals(InputPanelStyle.FLOATING, InputPanelStyle.fromPreference("floating"))
        assertEquals(InputPanelStyle.CLASSIC, InputPanelStyle.fromPreference(null))
        assertEquals(InputPanelShape.RECTANGULAR, InputPanelShape.fromPreference("rectangular"))
        assertEquals(InputPanelShape.ROUNDED, InputPanelShape.fromPreference("rounded"))
        assertEquals(InputPanelShape.ROUNDED, InputPanelShape.fromPreference(null))
    }

    @Test
    fun serverAddressAcceptsOnlyWebSocketSchemes() {
        assertEquals(
            "ws://example.org:8080/ws",
            ProtocolRules.normalizeServerAddress("ws://example.org:8080")?.webSocketUrl
        )
        assertEquals(
            "https://example.org",
            ProtocolRules.normalizeServerAddress("wss://example.org")?.httpBase
        )
        assertNull(ProtocolRules.normalizeServerAddress("http://example.org:8080"))
        assertNull(ProtocolRules.normalizeServerAddress("https://example.org"))
        assertNull(ProtocolRules.normalizeServerAddress("ftp://example.org"))
        assertNull(ProtocolRules.normalizeServerAddress("wss://example.org/path"))
    }
}
