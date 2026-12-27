package org.jmsg.android.data

data class ChatItem(
    val key: String,
    val fingerprint: String,
    val type: String,
    val nick: String? = null,
    val text: String? = null,
    val time: String? = null,
    val mentions: List<String> = emptyList(),
    val imageId: String? = null,
    val filename: String? = null,
    val mime: String? = null,
    val size: Long? = null,
    val imageBytes: ByteArray? = null
)

enum class ThemeMode(val preferenceValue: String) {
    SYSTEM("system"),
    LIGHT("light"),
    DARK("dark");

    companion object {
        fun fromPreference(value: String?): ThemeMode = entries.firstOrNull { it.preferenceValue == value } ?: DARK
    }
}

enum class InputPanelStyle(val preferenceValue: String) {
    CLASSIC("classic"),
    FLOATING("floating");

    companion object {
        fun fromPreference(value: String?): InputPanelStyle = entries.firstOrNull { it.preferenceValue == value } ?: CLASSIC
    }
}

enum class InputPanelShape(val preferenceValue: String) {
    RECTANGULAR("rectangular"),
    ROUNDED("rounded");

    companion object {
        fun fromPreference(value: String?): InputPanelShape = entries.firstOrNull { it.preferenceValue == value } ?: ROUNDED
    }
}

enum class ConnectionState {
    DISCONNECTED,
    CONNECTING,
    CONNECTED
}

data class JmsgUiState(
    val serverInput: String = "",
    val nickInput: String = "",
    val connection: ConnectionState = ConnectionState.DISCONNECTED,
    val serverName: String = "",
    val welcomeText: String = "",
    val items: List<ChatItem> = emptyList(),
    val historyLoading: Boolean = false,
    val imageUploading: Boolean = false,
    val lastError: String? = null,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val inputPanelStyle: InputPanelStyle = InputPanelStyle.CLASSIC,
    val inputPanelShape: InputPanelShape = InputPanelShape.ROUNDED
)
