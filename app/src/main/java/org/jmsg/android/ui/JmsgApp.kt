package org.jmsg.android.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image as ComposeImage
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import org.jmsg.android.data.ChatItem
import org.jmsg.android.data.ChatCommand
import org.jmsg.android.data.ConnectionState
import org.jmsg.android.data.JmsgUiState
import org.jmsg.android.data.InputPanelShape
import org.jmsg.android.data.InputPanelStyle
import org.jmsg.android.data.ThemeMode
import org.jmsg.android.data.MainViewModel
import org.jmsg.android.data.ProtocolRules
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JmsgApp(viewModel: MainViewModel, state: JmsgUiState) {
    var settingsOpen by rememberSaveable { mutableStateOf(false) }
    var sessionDialogOpen by rememberSaveable { mutableStateOf(false) }
    val connected = state.connection == ConnectionState.CONNECTED
    val connectionLabel = when (state.connection) {
        ConnectionState.CONNECTED -> "Подключено"
        ConnectionState.CONNECTING -> "Подключение…"
        ConnectionState.DISCONNECTED -> "Не подключено"
    }
    val connectionColor = when (state.connection) {
        ConnectionState.CONNECTED -> Color(0xFF80D6A4)
        ConnectionState.CONNECTING -> Color(0xFFFFD180)
        ConnectionState.DISCONNECTED -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    LaunchedEffect(state.connection) {
        if (state.connection != ConnectionState.CONNECTED) {
            settingsOpen = false
            sessionDialogOpen = false
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                navigationIcon = {
                    if (connected && settingsOpen) {
                        IconButton(onClick = { settingsOpen = false }) {
                            Icon(Icons.Default.ArrowBack, contentDescription = "Назад к чату")
                        }
                    }
                },
                title = {
                    Column {
                        Text(
                            if (connected && settingsOpen) "Настройки" else state.serverName.ifBlank { "jmsg" },
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(7.dp).clip(CircleShape).background(connectionColor))
                            Text(
                                "  $connectionLabel",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                actions = {
                    if (connected) {
                        IconButton(onClick = { settingsOpen = !settingsOpen }) {
                            Icon(Icons.Default.Settings, contentDescription = if (settingsOpen) "Вернуться в чат" else "Настройки")
                        }
                    }
                }
            )
        }
    ) { insets ->
        Box(Modifier.fillMaxSize().padding(insets)) {
            when {
                !connected -> ConnectionScreen(viewModel, state)
                settingsOpen -> SettingsScreen(viewModel, state)
                else -> ChatScreen(viewModel, state, onOpenSettings = { settingsOpen = true })
            }
        }
    }
}

@Composable
private fun ConnectionScreen(viewModel: MainViewModel, state: JmsgUiState) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 22.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(18.dp))
        Icon(
            Icons.Default.ChatBubbleOutline,
            contentDescription = null,
            modifier = Modifier.size(48.dp),
            tint = MaterialTheme.colorScheme.primary
        )
        Text("Подключение к jmsg", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
        Text(
            "Введите адрес сервера и ник.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        ErrorBanner(state.lastError, viewModel::clearError)

        OutlinedTextField(
            value = state.serverInput,
            onValueChange = viewModel::setServerInput,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Адрес сервера") },
            placeholder = { Text("wss://148.8.67.67:8080") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
            enabled = state.connection != ConnectionState.CONNECTING
        )
        Text(
            "Поддерживаются только ws:// и wss://. Путь /ws добавляется автоматически.",
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        OutlinedTextField(
            value = state.nickInput,
            onValueChange = viewModel::setNickInput,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Ник") },
            placeholder = { Text("xixir") },
            singleLine = true,
            enabled = state.connection != ConnectionState.CONNECTING
        )

        if (state.connection == ConnectionState.CONNECTING) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CircularProgressIndicator(Modifier.size(19.dp), strokeWidth = 2.dp)
                Text("Подключение к серверу…", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            TextButton(onClick = viewModel::disconnect) { Text("Отменить подключение") }
        } else {
            Button(
                onClick = viewModel::connect,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Icon(Icons.Default.Link, contentDescription = null, modifier = Modifier.size(19.dp))
                Text("  Подключиться")
            }
        }
    }
}

@Composable
private fun ChatScreen(viewModel: MainViewModel, state: JmsgUiState, onOpenSettings: () -> Unit) {
    val context = LocalContext.current
    var draft by rememberSaveable { mutableStateOf("") }
    var selectedImageKey by remember { mutableStateOf<String?>(null) }
    var helpDialogOpen by rememberSaveable { mutableStateOf(false) }
    val submitDraft: () -> Unit = {
        when (ProtocolRules.parseChatCommand(draft)) {
            ChatCommand.OPEN_SETTINGS -> {
                draft = ""
                onOpenSettings()
            }
            ChatCommand.QUIT -> {
                draft = ""
                viewModel.disconnect()
                context.findActivity()?.finish()
            }
            ChatCommand.HELP -> {
                draft = ""
                helpDialogOpen = true
            }
            null -> {
                val message = draft
                viewModel.sendMessage(message)
                if (ProtocolRules.validateMessage(message) == null) draft = ""
            }
        }
    }
    val selectedImage = state.items.firstOrNull { it.key == selectedImageKey }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) viewModel.uploadImage(uri, context.contentResolver)
    }
    val listState = rememberLazyListState()
    LaunchedEffect(state.items.size) {
        if (state.items.isNotEmpty()) listState.animateScrollToItem(state.items.lastIndex)
    }

    Column(Modifier.fillMaxSize()) {
        ErrorBanner(state.lastError, viewModel::clearError)
        if (state.welcomeText.isNotBlank()) {
            Text(
                state.welcomeText,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 7.dp)
            )
        }
        if (state.items.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                EmptyState(
                    title = "Сессия пока пуста",
                    description = "Отправленные сообщения появятся здесь. История текущей суточной сессии загружается с сервера."
                )
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                items(state.items, key = { it.key }) { item ->
                    MessageCard(
                        item = item,
                        ownNick = state.nickInput,
                        onLoadImage = { viewModel.loadImage(item) },
                        onOpenImage = { selectedImageKey = item.key; viewModel.loadImage(item) }
                    )
                }
            }
        }

        val composerShape: Shape = when (state.inputPanelShape) {
            // A soft rectangle rather than a square-cornered box.
            InputPanelShape.RECTANGULAR -> RoundedCornerShape(12.dp)
            // CircleShape gives the field fully rounded ends, even in floating mode.
            InputPanelShape.ROUNDED -> CircleShape
        }
        val openImagePicker = {
            picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }

        when (state.inputPanelStyle) {
            InputPanelStyle.CLASSIC -> {
                // Docked classic composer: full-width footer attached to the bottom edge.
                // Only the text field gets the selected shape; the containing bar never floats.
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    tonalElevation = 0.dp
                ) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        IconButton(
                            onClick = openImagePicker,
                            enabled = state.connection == ConnectionState.CONNECTED && !state.imageUploading
                        ) {
                            if (state.imageUploading) CircularProgressIndicator(Modifier.size(21.dp), strokeWidth = 2.dp)
                            else Icon(Icons.Default.Image, contentDescription = "Прикрепить изображение")
                        }
                        OutlinedTextField(
                            value = draft,
                            onValueChange = { draft = it },
                            modifier = Modifier.weight(1f),
                            placeholder = { Text("Сообщение") },
                            singleLine = true,
                            enabled = state.connection == ConnectionState.CONNECTED,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text, imeAction = ImeAction.Send),
                            keyboardActions = KeyboardActions(onSend = { submitDraft() }),
                            shape = composerShape
                        )
                        IconButton(
                            onClick = submitDraft,
                            enabled = state.connection == ConnectionState.CONNECTED && draft.isNotEmpty()
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Отправить", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
            InputPanelStyle.FLOATING -> {
                // Compact floating composer: separate attachment button and message field,
                // kept close to the classic composer's overall height.
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        modifier = Modifier.size(52.dp),
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        tonalElevation = 1.dp
                    ) {
                        IconButton(
                            onClick = openImagePicker,
                            enabled = state.connection == ConnectionState.CONNECTED && !state.imageUploading
                        ) {
                            if (state.imageUploading) {
                                CircularProgressIndicator(Modifier.size(23.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(
                                    Icons.Default.AttachFile,
                                    contentDescription = "Прикрепить изображение",
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        modifier = Modifier.weight(1f).height(56.dp),
                        placeholder = {
                            Text("Сообщение")
                        },
                        textStyle = MaterialTheme.typography.bodyLarge,
                        singleLine = true,
                        enabled = state.connection == ConnectionState.CONNECTED,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text, imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { submitDraft() }),
                        shape = composerShape,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                            focusedBorderColor = MaterialTheme.colorScheme.outline,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                        ),
                        trailingIcon = if (draft.isNotEmpty()) {
                            {
                                IconButton(
                                    onClick = submitDraft,
                                    enabled = state.connection == ConnectionState.CONNECTED
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.Send,
                                        contentDescription = "Отправить",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        } else null
                    )
                }
            }
        }
    }

    selectedImage?.let { item ->
        ImagePreviewDialog(item = item, onDismiss = { selectedImageKey = null }, onLoad = { viewModel.loadImage(item) })
    }
    if (helpDialogOpen) {
        HelpDialog(onDismiss = { helpDialogOpen = false })
    }
}

@Composable
private fun SettingsScreen(viewModel: MainViewModel, state: JmsgUiState) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        ErrorBanner(state.lastError, viewModel::clearError)
        Text("Оформление", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Text("Тема приложения", style = MaterialTheme.typography.bodyMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
            FilterChip(
                selected = state.themeMode == ThemeMode.SYSTEM,
                onClick = { viewModel.setThemeMode(ThemeMode.SYSTEM) },
                label = { Text("Система") }
            )
            FilterChip(
                selected = state.themeMode == ThemeMode.LIGHT,
                onClick = { viewModel.setThemeMode(ThemeMode.LIGHT) },
                label = { Text("Светлая") }
            )
            FilterChip(
                selected = state.themeMode == ThemeMode.DARK,
                onClick = { viewModel.setThemeMode(ThemeMode.DARK) },
                label = { Text("Тёмная") }
            )
        }
        Text("Стиль панели ввода", style = MaterialTheme.typography.bodyMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            FilterChip(
                selected = state.inputPanelStyle == InputPanelStyle.CLASSIC,
                onClick = { viewModel.setInputPanelStyle(InputPanelStyle.CLASSIC) },
                label = { Text("Классическая") }
            )
            FilterChip(
                selected = state.inputPanelStyle == InputPanelStyle.FLOATING,
                onClick = { viewModel.setInputPanelStyle(InputPanelStyle.FLOATING) },
                label = { Text("Плавающая") }
            )
        }
        Text("Форма панели ввода", style = MaterialTheme.typography.bodyMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            FilterChip(
                selected = state.inputPanelShape == InputPanelShape.RECTANGULAR,
                onClick = { viewModel.setInputPanelShape(InputPanelShape.RECTANGULAR) },
                label = { Text("Прямоугольная") }
            )
            FilterChip(
                selected = state.inputPanelShape == InputPanelShape.ROUNDED,
                onClick = { viewModel.setInputPanelShape(InputPanelShape.ROUNDED) },
                label = { Text("Круглая") }
            )
        }
        Text("Параметры подключения", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        OutlinedTextField(
            value = state.serverInput,
            onValueChange = viewModel::setServerInput,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Адрес WebSocket-сервера") },
            singleLine = true,
            enabled = false
        )
        OutlinedTextField(
            value = state.nickInput,
            onValueChange = viewModel::setNickInput,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Никнейм") },
            singleLine = true,
            enabled = false
        )
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Работа клиента", fontWeight = FontWeight.SemiBold)
                Text(
                    "Чат использует WebSocket-соединение по адресу /ws. История и изображения синхронизируются с сервером автоматически.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    "Токен доступа хранится только в памяти и автоматически обновляется при смене суточной сессии.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    "Поддерживаемые изображения: PNG, JPEG, GIF и WebP. Максимальный размер файла в клиенте — 10 МиБ.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Button(
            onClick = viewModel::disconnect,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp)
        ) {
            Icon(Icons.Default.LinkOff, contentDescription = null, modifier = Modifier.size(18.dp))
            Text("  Отключиться")
        }
    }
}

@Composable
private fun HelpDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Команды jmsg") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("/help — показать этот список")
                Text("/settings — открыть настройки приложения")
                Text("/q — отключиться и закрыть приложение")
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Закрыть") }
        }
    )
}

@Composable
private fun SessionInfoDialog(
    state: JmsgUiState,
    onDismiss: () -> Unit,
    onRefreshHistory: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Суточная сессия") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    "Сервер управляет суточной сессией автоматически. При её смене клиент очистит предыдущую ленту и загрузит историю новой сессии.",
                    style = MaterialTheme.typography.bodyMedium
                )
                if (state.historyLoading) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                        Text("  Обновление истории…", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onRefreshHistory, enabled = !state.historyLoading) { Text("Обновить историю") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Закрыть") }
        }
    )
}

@Composable
private fun MessageCard(
    item: ChatItem,
    ownNick: String,
    onLoadImage: () -> Unit,
    onOpenImage: () -> Unit
) {
    when (item.type) {
        "system", "session" -> {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(18.dp)) {
                    Text(
                        item.text ?: "Системное событие",
                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
        "error" -> {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                Text(item.text ?: "Ошибка", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
        }
        "image" -> {
            val own = item.nick == ownNick
            Row(Modifier.fillMaxWidth(), horizontalArrangement = if (own) Arrangement.End else Arrangement.Start) {
                Column(
                    Modifier.widthIn(max = 300.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(if (own) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant)
                        .clickable(onClick = onOpenImage)
                        .padding(11.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(item.nick ?: "Изображение", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    val bitmap = remember(item.imageBytes) {
                        item.imageBytes?.let(::decodeImagePreview)
                    }
                    if (bitmap != null) {
                        ComposeImage(bitmap, contentDescription = item.filename, modifier = Modifier.fillMaxWidth().heightIn(max = 230.dp).clip(RoundedCornerShape(12.dp)), contentScale = ContentScale.Fit)
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Image, contentDescription = null)
                            Text("  ${item.filename ?: "Изображение"}", maxLines = 1)
                        }
                        TextButton(onClick = onLoadImage) { Text("Загрузить изображение (${formatBytes(item.size)})") }
                    }
                    Text(formatTime(item.time), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        else -> {
            val own = item.nick == ownNick
            Row(Modifier.fillMaxWidth(), horizontalArrangement = if (own) Arrangement.End else Arrangement.Start) {
                Column(
                    Modifier.widthIn(max = 340.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(if (own) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant)
                        .padding(horizontal = 13.dp, vertical = 9.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(item.nick ?: "Участник", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.size(9.dp))
                        Text(formatTime(item.time), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(
                        text = mentionText(item.text.orEmpty(), MaterialTheme.colorScheme.primary),
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (own) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
private fun ImagePreviewDialog(item: ChatItem, onDismiss: () -> Unit, onLoad: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(item.filename ?: "Изображение") },
        text = {
            val bitmap = remember(item.imageBytes) {
                item.imageBytes?.let(::decodeImagePreview)
            }
            if (bitmap != null) {
                ComposeImage(bitmap, contentDescription = item.filename, modifier = Modifier.fillMaxWidth().heightIn(max = 480.dp), contentScale = ContentScale.Fit)
            } else {
                Text("Изображение ещё не загружено.")
            }
        },
        confirmButton = {
            if (item.imageBytes == null) TextButton(onClick = onLoad) { Text("Загрузить") }
            else TextButton(onClick = onDismiss) { Text("Закрыть") }
        },
        dismissButton = {
            if (item.imageBytes == null) TextButton(onClick = onDismiss) { Text("Отмена") }
        }
    )
}

@Composable
private fun ErrorBanner(message: String?, onDismiss: () -> Unit) {
    if (message.isNullOrBlank()) return
    Card(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 5.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
    ) {
        Row(Modifier.padding(start = 12.dp, end = 5.dp, top = 7.dp, bottom = 7.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(message, modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodySmall)
            TextButton(onClick = onDismiss) { Text("Закрыть") }
        }
    }
}

@Composable
private fun EmptyState(title: String, description: String) {
    Column(
        Modifier.fillMaxSize().padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(Icons.Default.ChatBubbleOutline, contentDescription = null, modifier = Modifier.size(42.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(13.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Text(description, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
    }
}

private fun mentionText(value: String, mentionColor: Color) = buildAnnotatedString {
    val regex = Regex("(?<![\\p{L}\\p{N}_@-])@[\\p{L}\\p{N}_-]{1,32}(?![\\p{L}\\p{N}_-])")
    var cursor = 0
    regex.findAll(value).forEach { match ->
        append(value.substring(cursor, match.range.first))
        withStyle(SpanStyle(color = mentionColor, fontWeight = FontWeight.Bold)) {
            append(match.value)
        }
        cursor = match.range.last + 1
    }
    append(value.substring(cursor))
}

private fun formatTime(value: String?): String {
    if (value.isNullOrBlank()) return ""
    return runCatching {
        OffsetDateTime.parse(value).atZoneSameInstant(ZoneId.systemDefault())
            .format(DateTimeFormatter.ofPattern("HH:mm", Locale.getDefault()))
    }.getOrElse { value }
}

private fun formatBytes(size: Long?): String {
    if (size == null || size < 0) return "размер неизвестен"
    return when {
        size >= 1024 * 1024 -> String.format(Locale.getDefault(), "%.1f МиБ", size / (1024.0 * 1024.0))
        size >= 1024 -> String.format(Locale.getDefault(), "%.1f КиБ", size / 1024.0)
        else -> "$size байт"
    }
}

private fun decodeImagePreview(bytes: ByteArray): androidx.compose.ui.graphics.ImageBitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    var sample = 1
    while (bounds.outWidth / sample > 2048 || bounds.outHeight / sample > 2048) sample *= 2
    val options = BitmapFactory.Options().apply { inSampleSize = sample }
    return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)?.asImageBitmap()
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
