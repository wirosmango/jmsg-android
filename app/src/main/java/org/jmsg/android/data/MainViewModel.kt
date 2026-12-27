package org.jmsg.android.data

import android.Manifest
import android.app.Application
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ContentResolver
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okhttp3.Response
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.RequestBody.Companion.toRequestBody
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONArray
import org.json.JSONObject
import org.jmsg.android.MainActivity
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.util.ArrayDeque
import java.util.UUID
import java.util.concurrent.TimeUnit

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val preferences = application.getSharedPreferences("jmsg-settings", 0)
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()
    private val webSocketClient = httpClient.newBuilder()
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .build()

    private val _state = MutableStateFlow(
        JmsgUiState(
            serverInput = preferences.getString("server", "") ?: "",
            nickInput = preferences.getString("nick", "") ?: "",
            themeMode = ThemeMode.fromPreference(preferences.getString("theme", "dark")),
            inputPanelStyle = InputPanelStyle.fromPreference(preferences.getString("input_panel_style", "classic")),
            inputPanelShape = InputPanelShape.fromPreference(preferences.getString("input_panel_shape", "rounded"))
        )
    )
    val state: StateFlow<JmsgUiState> = _state.asStateFlow()

    @Volatile private var socket: WebSocket? = null
    @Volatile private var generation: Long = 0
    @Volatile private var baseUrl: String? = null
    @Volatile private var currentNick: String = ""
    @Volatile private var sessionId: String? = null
    @Volatile private var sessionToken: String? = null
    @Volatile private var appForeground: Boolean = true
    private var historyJob: Job? = null

    fun setServerInput(value: String) = _state.update { it.copy(serverInput = value) }
    fun setNickInput(value: String) = _state.update { it.copy(nickInput = value) }
    fun setThemeMode(value: ThemeMode) {
        preferences.edit().putString("theme", value.preferenceValue).apply()
        _state.update { it.copy(themeMode = value) }
    }
    fun setInputPanelStyle(value: InputPanelStyle) {
        preferences.edit().putString("input_panel_style", value.preferenceValue).apply()
        _state.update { it.copy(inputPanelStyle = value) }
    }
    fun setInputPanelShape(value: InputPanelShape) {
        preferences.edit().putString("input_panel_shape", value.preferenceValue).apply()
        _state.update { it.copy(inputPanelShape = value) }
    }
    fun setAppForeground(value: Boolean) { appForeground = value }
    fun clearError() = _state.update { it.copy(lastError = null) }

    fun connect() {
        val current = _state.value
        val address = ProtocolRules.normalizeServerAddress(current.serverInput)
        if (address == null) {
            setError("Укажи адрес WebSocket-сервера в формате ws://host:8080 или wss://host:8080.")
            return
        }
        val nick = current.nickInput.trim()
        ProtocolRules.validateNick(nick)?.let {
            setError(it)
            return
        }

        val myGeneration = ++generation
        disconnectInternal(updateUi = false)
        baseUrl = address.httpBase
        currentNick = nick
        sessionId = null
        sessionToken = null
        historyJob?.cancel()
        preferences.edit().putString("server", current.serverInput.trim()).putString("nick", nick).apply()
        _state.update {
            it.copy(
                nickInput = nick,
                connection = ConnectionState.CONNECTING,
                serverName = "",
                welcomeText = "",
                items = emptyList(),
                historyLoading = false,
                lastError = null
            )
        }

        val request = Request.Builder().url(address.webSocketUrl).build()
        socket = webSocketClient.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                if (myGeneration != generation) {
                    webSocket.close(1000, "superseded")
                    return
                }
                val join = JSONObject().put("type", "join").put("nick", nick).toString()
                if (!webSocket.send(join)) {
                    setError("Не удалось отправить запрос на вход.")
                }
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                if (myGeneration == generation) handleFrame(text)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                if (myGeneration == generation) markDisconnected(reason.ifBlank { "Соединение закрыто ($code)." })
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                if (myGeneration == generation) {
                    val status = response?.code?.let { " HTTP $it." } ?: ""
                    setError("Ошибка соединения.$status ${t.localizedMessage ?: "Проверь адрес и доступность сервера."}")
                    markDisconnected("Соединение потеряно.")
                }
            }
        })
    }

    fun disconnect() {
        generation++
        disconnectInternal(updateUi = true)
    }

    private fun disconnectInternal(updateUi: Boolean) {
        historyJob?.cancel()
        val old = socket
        socket = null
        old?.close(1000, "client disconnected")
        sessionId = null
        sessionToken = null
        if (updateUi) {
            _state.update {
                it.copy(
                    connection = ConnectionState.DISCONNECTED,
                    historyLoading = false
                )
            }
        }
    }

    private fun markDisconnected(reason: String) {
        socket = null
        sessionId = null
        sessionToken = null
        _state.update {
            it.copy(
                connection = ConnectionState.DISCONNECTED,
                historyLoading = false,
                lastError = it.lastError ?: reason
            )
        }
    }

    fun sendMessage(text: String) {
        ProtocolRules.validateMessage(text)?.let {
            setError(it)
            return
        }
        if (_state.value.connection != ConnectionState.CONNECTED) {
            setError("Нет активного подключения.")
            return
        }
        val sent = socket?.send(JSONObject().put("type", "message").put("text", text).toString()) ?: false
        if (!sent) setError("Не удалось передать сообщение в WebSocket.")
    }

    private fun handleFrame(raw: String) {
        val envelope = try {
            JSONObject(raw)
        } catch (_: Exception) {
            setError("Сервер прислал некорректный JSON.")
            return
        }
        when (envelope.optString("type")) {
            "welcome" -> {
                sessionId = envelope.optString("session_id").takeUnless { it.isBlank() || it == "null" }
                sessionToken = envelope.optString("session_token").takeUnless { it.isBlank() || it == "null" }
                _state.update {
                    it.copy(
                        connection = ConnectionState.CONNECTED,
                        serverName = envelope.optString("server").takeUnless { it.isBlank() || it == "null" } ?: "jmsg",
                        welcomeText = envelope.optString("text").takeUnless { it.isBlank() || it == "null" }.orEmpty(),
                        lastError = null
                    )
                }
                refreshHistory()
            }
            "message" -> {
                val item = envelope.toChatItem()
                appendItem(item)
                val mentioned = item.mentions.any { it.equals(currentNick, ignoreCase = true) }
                if (mentioned && item.nick != currentNick) notifyMention(item)
            }
            "system" -> appendItem(envelope.toChatItem())
            "error" -> {
                val message = envelope.optString("text", "Ошибка сервера.")
                _state.update { it.copy(lastError = message) }
                appendItem(envelope.toChatItem())
            }
            "session" -> {
                historyJob?.cancel()
                sessionId = envelope.optString("session_id").takeUnless { it.isBlank() || it == "null" }
                sessionToken = envelope.optString("session_token").takeUnless { it.isBlank() || it == "null" }
                _state.update {
                    it.copy(
                        items = emptyList(),
                        historyLoading = false,
                        lastError = null
                    )
                }
                appendItem(envelope.toChatItem())
                refreshHistory()
            }
            "image" -> appendItem(envelope.toChatItem())
        }
    }

    private fun JSONObject.toChatItem(): ChatItem {
        val type = optString("type", "system")
        val nick = optString("nick").takeUnless { it.isBlank() || it == "null" }
        val text = optString("text").takeUnless { it.isBlank() || it == "null" }
        val time = optString("time").takeUnless { it.isBlank() || it == "null" }
        val mentionsArray = optJSONArray("mentions") ?: JSONArray()
        val mentions = buildList {
            for (index in 0 until mentionsArray.length()) {
                mentionsArray.optString(index).takeIf { it.isNotBlank() }?.let(::add)
            }
        }
        val imageId = optString("image_id").takeUnless { it.isBlank() || it == "null" }
        val filename = optString("filename").takeUnless { it.isBlank() || it == "null" }
        val mime = optString("mime").takeUnless { it.isBlank() || it == "null" }
        val size = if (has("size") && !isNull("size")) optLong("size") else null
        val fingerprint = listOf(type, time.orEmpty(), nick.orEmpty(), text.orEmpty(), imageId.orEmpty(), filename.orEmpty()).joinToString("|")
        return ChatItem(
            key = "$fingerprint#${UUID.randomUUID()}",
            fingerprint = fingerprint,
            type = type,
            nick = nick,
            text = text,
            time = time,
            mentions = mentions,
            imageId = imageId,
            filename = filename,
            mime = mime,
            size = size
        )
    }

    private fun appendItem(item: ChatItem) {
        _state.update { current -> current.copy(items = current.items + item) }
    }

    fun refreshHistory() {
        val base = baseUrl ?: return
        val id = sessionId ?: return
        val token = sessionToken ?: return
        historyJob?.cancel()
        val requestGeneration = generation
        historyJob = viewModelScope.launch(Dispatchers.IO) {
            _state.update { it.copy(historyLoading = true) }
            try {
                val request = Request.Builder()
                    .url("$base/history")
                    .header("X-JMSG-Session", id)
                    .header("Authorization", "Bearer $token")
                    .get()
                    .build()
                httpClient.newCall(request).execute().use { response ->
                    val body = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        throw IllegalStateException(body.trim().ifBlank { "HTTP ${response.code}" })
                    }
                    val parsed = body.lineSequence()
                        .filter { it.isNotBlank() }
                        .mapNotNull { line -> runCatching { JSONObject(line).toChatItem() }.getOrNull() }
                        .toList()
                    if (requestGeneration == generation && sessionId == id && sessionToken == token) {
                        _state.update { current ->
                            val liveQueues = current.items.groupBy { it.fingerprint }
                                .mapValues { (_, entries) -> ArrayDeque(entries) }
                                .toMutableMap()
                            val historyWithCachedImages = parsed.map { historyItem ->
                                val cached = liveQueues[historyItem.fingerprint]?.pollFirst()
                                if (cached?.imageBytes != null) historyItem.copy(imageBytes = cached.imageBytes)
                                else historyItem
                            }
                            val liveOnly = liveQueues.values.flatMap { it.toList() }
                            current.copy(
                                items = (historyWithCachedImages + liveOnly).sortedBy { it.time.orEmpty() },
                                historyLoading = false
                            )
                        }
                    }
                }
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                if (requestGeneration == generation && sessionId == id && sessionToken == token) {
                    _state.update {
                        it.copy(historyLoading = false, lastError = "Не удалось загрузить историю: ${error.localizedMessage ?: "ошибка запроса"}")
                    }
                }
            }
        }
    }

    fun uploadImage(uri: Uri, resolver: ContentResolver) {
        val base = baseUrl
        val id = sessionId
        val token = sessionToken
        if (_state.value.connection != ConnectionState.CONNECTED || base == null || id == null || token == null) {
            setError("Для загрузки изображения нужно подключиться к серверу.")
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            _state.update { it.copy(imageUploading = true, lastError = null) }
            try {
                val filename = queryDisplayName(resolver, uri) ?: "image"
                val mime = resolver.getType(uri)?.lowercase()
                if (mime == null || mime !in setOf("image/png", "image/jpeg", "image/gif", "image/webp")) {
                    throw IllegalArgumentException("Поддерживаются только PNG, JPEG, GIF и WebP.")
                }
                val bytes = resolver.openInputStream(uri)?.use { readLimited(it, 10 * 1024 * 1024) }
                    ?: throw IllegalStateException("Не удалось прочитать выбранный файл.")
                val request = Request.Builder()
                    .url("$base/upload")
                    .header("X-JMSG-Session", id)
                    .header("Authorization", "Bearer $token")
                    .header("X-Filename", filename)
                    .post(bytes.toRequestBody(mime.toMediaTypeOrNull()))
                    .build()
                httpClient.newCall(request).execute().use { response ->
                    if (response.code != 201) {
                        val details = response.body?.string()?.trim().orEmpty()
                        throw IllegalStateException(details.ifBlank { "HTTP ${response.code}" })
                    }
                }
            } catch (error: Exception) {
                _state.update { it.copy(lastError = "Не удалось загрузить изображение: ${error.localizedMessage ?: "ошибка"}") }
            } finally {
                _state.update { it.copy(imageUploading = false) }
            }
        }
    }

    fun loadImage(item: ChatItem) {
        if (item.imageId.isNullOrBlank() || item.imageBytes != null) return
        val base = baseUrl ?: return
        val id = sessionId ?: return
        val token = sessionToken ?: return
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val request = Request.Builder()
                    .url("$base/images/${item.imageId}")
                    .header("X-JMSG-Session", id)
                    .header("Authorization", "Bearer $token")
                    .get()
                    .build()
                val bytes = httpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        val detail = response.body?.string()?.trim().orEmpty()
                        throw IllegalStateException(detail.ifBlank { "HTTP ${response.code}" })
                    }
                    response.body?.bytes() ?: throw IllegalStateException("Пустой ответ сервера.")
                }
                _state.update { current ->
                    current.copy(items = current.items.map { existing ->
                        if (existing.key == item.key) existing.copy(imageBytes = bytes) else existing
                    })
                }
            } catch (error: Exception) {
                _state.update { it.copy(lastError = "Не удалось получить изображение: ${error.localizedMessage ?: "ошибка"}") }
            }
        }
    }

    private fun queryDisplayName(resolver: ContentResolver, uri: Uri): String? {
        return resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }

    private fun readLimited(input: InputStream, limit: Int): ByteArray {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        var total = 0
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            total += count
            if (total > limit) throw IllegalArgumentException("Размер изображения превышает 10 МиБ.")
            output.write(buffer, 0, count)
        }
        if (total == 0) throw IllegalArgumentException("Файл пуст.")
        return output.toByteArray()
    }

    private fun notifyMention(item: ChatItem) {
        if (appForeground) return
        val context = getApplication<Application>()
        if (Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        try {
            val manager = context.getSystemService(NotificationManager::class.java)
            val channelId = "jmsg_mentions"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                manager.createNotificationChannel(
                    NotificationChannel(channelId, "Упоминания jmsg", NotificationManager.IMPORTANCE_HIGH)
                )
            }
            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            val pending = PendingIntent.getActivity(
                context, 1, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val notification = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                Notification.Builder(context, channelId)
            } else {
                Notification.Builder(context)
            }
                .setSmallIcon(android.R.drawable.stat_notify_chat)
                .setContentTitle("Упоминание от ${item.nick ?: "участника"}")
                .setContentText(item.text ?: "Вас упомянули в чате")
                .setAutoCancel(true)
                .setContentIntent(pending)
                .build()
            manager.notify(UUID.randomUUID().hashCode(), notification)
        } catch (_: SecurityException) {
            // Notification permission is optional; the chat connection remains usable.
        }
    }

    private fun setError(message: String) {
        _state.update { it.copy(lastError = message) }
    }

    override fun onCleared() {
        generation++
        socket?.close(1000, "app closed")
        socket = null
        sessionId = null
        sessionToken = null
        historyJob?.cancel()
        httpClient.dispatcher.cancelAll()
        webSocketClient.dispatcher.cancelAll()
        httpClient.connectionPool.evictAll()
        webSocketClient.connectionPool.evictAll()
        super.onCleared()
    }
}
