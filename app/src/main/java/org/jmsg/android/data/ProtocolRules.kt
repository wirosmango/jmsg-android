package org.jmsg.android.data

import java.net.URI
import java.nio.charset.StandardCharsets

enum class ChatCommand {
    OPEN_SETTINGS,
    QUIT,
    HELP
}

object ProtocolRules {
    fun parseChatCommand(input: String): ChatCommand? = when (input.trim().lowercase()) {
        "/settings" -> ChatCommand.OPEN_SETTINGS
        "/q" -> ChatCommand.QUIT
        "/help" -> ChatCommand.HELP
        else -> null
    }

    fun validateNick(nick: String): String? {
        val byteCount = nick.toByteArray(StandardCharsets.UTF_8).size
        if (byteCount !in 1..32) return "Ник должен занимать от 1 до 32 байт UTF-8."
        if (nick.codePoints().toArray().any { cp ->
                !Character.isLetterOrDigit(cp) && cp != '_'.code && cp != '-'.code
            }) {
            return "В нике разрешены буквы, цифры, _ и -."
        }
        return null
    }

    fun validateMessage(message: String): String? {
        val bytes = message.toByteArray(StandardCharsets.UTF_8).size
        if (message.isEmpty()) return "Сообщение не может быть пустым."
        if (bytes > 4096) return "Сообщение превышает лимит 4096 байт UTF-8."
        if ('\r' in message || '\n' in message) return "Переводы строк в сообщениях не поддерживаются."
        return null
    }

    fun normalizeServerAddress(input: String): ServerAddress? {
        return runCatching {
            val uri = URI(input.trim())
            val scheme = uri.scheme?.lowercase() ?: return null
            if (scheme !in setOf("ws", "wss")) return null
            if (uri.host.isNullOrBlank() || uri.rawUserInfo != null) return null
            if (uri.rawPath.isNullOrEmpty().not() && uri.rawPath != "/") return null
            if (uri.rawQuery != null || uri.rawFragment != null) return null
            val secure = scheme == "wss"
            val authority = uri.rawAuthority
            ServerAddress(
                httpBase = (if (secure) "https://" else "http://") + authority,
                webSocketUrl = (if (secure) "wss://" else "ws://") + authority + "/ws"
            )
        }.getOrNull()
    }
}

data class ServerAddress(
    val httpBase: String,
    val webSocketUrl: String
)
