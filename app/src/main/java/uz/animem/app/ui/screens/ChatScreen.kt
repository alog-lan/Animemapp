package uz.animem.app.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import uz.animem.app.R
import uz.animem.app.data.ChatMessage
import uz.animem.app.data.UserSessionManager
import uz.animem.app.network.AnimemApi
import uz.animem.app.ui.components.bounceClick
import uz.animem.app.ui.theme.*

@Composable
fun ChatScreen(onBackClick: () -> Unit = {}) {
    val context = LocalContext.current
    val sessionManager = remember { UserSessionManager(context) }
    val token = remember { sessionManager.getToken() }
    val user = remember { sessionManager.getUser() }
    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current

    var messages by remember { mutableStateOf<List<ChatMessage>>(emptyList()) }
    var input by remember { mutableStateOf("") }
    var replyTo by remember { mutableStateOf<ChatMessage?>(null) }
    var showGifDialog by remember { mutableStateOf(false) }
    var gifUrl by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(true) }
    var sending by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    val listState = rememberLazyListState()

    fun load() {
        scope.launch {
            try {
                messages = AnimemApi.getChatMessages(limit = 80, token = token)
                errorText = null
            } catch (e: Exception) {
                errorText = e.message
            } finally {
                loading = false
            }
        }
    }

    // Yangi xabarlarni har 4 sekundda tekshirib turamiz.
    LaunchedEffect(Unit) {
        load()
        while (true) {
            delay(4000)
            try {
                val lastId = messages.lastOrNull()?.id ?: 0L
                val fresh = AnimemApi.getChatMessages(afterId = lastId, limit = 40, token = token)
                if (fresh.isNotEmpty()) {
                    messages = (messages + fresh).distinctBy { it.id }
                }
            } catch (_: Exception) {}
        }
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    fun send() {
        val t = token
        val text = input.trim()
        if (t.isNullOrBlank() || text.isBlank() || sending) return
        scope.launch {
            sending = true
            try {
                val msg = AnimemApi.sendChatMessage(t, text, replyTo?.id)
                messages = (messages + msg).distinctBy { it.id }
                input = ""
                replyTo = null
                errorText = null
                keyboard?.hide()
            } catch (e: Exception) {
                errorText = e.message
            } finally {
                sending = false
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgDark)
            .statusBarsPadding()
    ) {
        // ---- Header: logo + nom ----
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .bounceClick { onBackClick() }
                    .clip(CircleShape)
                    .background(BgCard)
                    .border(0.8.dp, CardBorder, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Orqaga",
                    tint = TextPrimary,
                    modifier = Modifier.size(18.dp)
                )
            }
            Image(
                painter = painterResource(id = R.drawable.animem_logo),
                contentDescription = "Animem",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Jonli chat",
                    color = TextPrimary,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1
                )
                Text(
                    text = if (user != null) user.getEffectiveName() else "Animem foydalanuvchilari",
                    color = TextMuted,
                    fontSize = 11.5.sp,
                    maxLines = 1
                )
            }
        }

        errorText?.let { err ->
            Text(
                text = err,
                color = Color(0xFFFF8A80),
                fontSize = 12.sp,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            )
        }

        // ---- Xabarlar ro'yxati ----
        Box(modifier = Modifier.weight(1f)) {
            if (loading && messages.isEmpty()) {
                CircularProgressIndicator(
                    color = TextPrimary,
                    strokeWidth = 2.5.dp,
                    modifier = Modifier
                        .size(28.dp)
                        .align(Alignment.Center)
                )
            } else if (messages.isEmpty()) {
                Text(
                    text = "Hozircha xabar yo'q. Birinchi bo'lib yozing!",
                    color = TextMuted,
                    fontSize = 13.sp,
                    modifier = Modifier.align(Alignment.Center)
                )
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(messages, key = { it.id }) { message ->
                        ChatBubble(
                            message = message,
                            onReply = { replyTo = message },
                            onReact = { emoji ->
                                val t = token
                                if (!t.isNullOrBlank()) {
                                    scope.launch {
                                        AnimemApi.reactChatMessage(t, message.id, emoji)
                                    }
                                }
                            }
                        )
                    }
                }
            }
        }

        // ---- Yozish maydoni (klaviatura va pastki menu ustida turadi) ----
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .padding(bottom = 72.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                if (replyTo != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "↩ ${replyTo!!.displayName()}: ${replyTo!!.displayText().take(40)}",
                            color = TextMuted,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "✕",
                            color = TextMuted,
                            fontSize = 12.sp,
                            modifier = Modifier.bounceClick { replyTo = null }
                        )
                    }
                }
                OutlinedTextField(
                    value = input,
                onValueChange = { input = it.take(600) },
                modifier = Modifier.weight(1f),
                placeholder = {
                    Text(
                        text = if (token.isNullOrBlank()) "Yozish uchun tizimga kiring" else "Xabar yozish...",
                        color = TextMuted,
                        fontSize = 13.sp
                    )
                },
                maxLines = 4,
                shape = RoundedCornerShape(22.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = TextPrimary.copy(alpha = 0.5f),
                    unfocusedBorderColor = CardBorder,
                    focusedContainerColor = BgCard,
                    unfocusedContainerColor = BgCard,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary,
                    cursorColor = TextPrimary
                ),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { send() })
            )
            }
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .bounceClick { showGifDialog = true }
                    .clip(CircleShape)
                    .background(BgCard)
                    .border(0.8.dp, CardBorder, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(text = "GIF", color = TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .bounceClick { send() }
                    .clip(CircleShape)
                    .background(
                        if (token.isNullOrBlank() || input.isBlank()) BgCard else TextPrimary
                    )
                    .border(
                        0.8.dp, CardBorder, CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (sending) {
                    CircularProgressIndicator(
                        color = if (token.isNullOrBlank() || input.isBlank()) TextMuted else BgSurface,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp)
                    )
                } else {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Yuborish",
                        tint = if (token.isNullOrBlank() || input.isBlank()) TextMuted else BgSurface,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }

    if (showGifDialog) {
        androidx.compose.ui.window.Dialog(onDismissRequest = { showGifDialog = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(BgSurface)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(text = "GIF yuborish", color = TextPrimary, fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = gifUrl,
                    onValueChange = { gifUrl = it },
                    placeholder = { Text("GIF URL", color = TextMuted) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Bekor", color = TextMuted, modifier = Modifier.bounceClick { showGifDialog = false })
                    Text("Yuborish", color = TextPrimary, fontWeight = FontWeight.SemiBold, modifier = Modifier.bounceClick {
                        val t = token
                        val g = gifUrl.trim()
                        if (!t.isNullOrBlank() && g.isNotBlank()) {
                            scope.launch {
                                try {
                                    val msg = AnimemApi.sendChatMessage(t, "[gif]$g[/gif]")
                                    messages = (messages + msg).distinctBy { it.id }
                                    gifUrl = ""
                                    showGifDialog = false
                                } catch (_: Exception) {}
                            }
                        }
                    })
                }
            }
        }
    }
}

@Composable
private fun ChatBubble(message: ChatMessage, onReply: () -> Unit = {}, onReact: (String) -> Unit = {}) {
    val gif = message.gifUrl()
    val image = if (gif == null) message.imageUrl() else null
    val text = message.displayText()
        .replace(Regex("\\[gif\\](.*?)\\[/gif\\]"), "")
        .trim()

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (message.userAvatar.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(TextPrimary),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = message.displayName().take(1).uppercase(),
                    color = BgSurface,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Black
                )
            }
        } else {
            AsyncImage(
                model = message.userAvatar,
                contentDescription = message.displayName(),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(14.dp))
                .background(BgCard)
                .border(0.7.dp, CardBorder, RoundedCornerShape(14.dp))
                .padding(horizontal = 10.dp, vertical = 8.dp)
        ) {
            Text(
                text = message.displayName(),
                color = TextMuted,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
            if (!message.replyToContent.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "↩ ${message.replyToName ?: ""}: ${message.replyToContent}",
                    color = TextMuted,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (text.isNotBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(text = text, color = TextPrimary, fontSize = 13.5.sp)
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(top = 4.dp)
            ) {
                Text(
                    text = "↩",
                    color = TextMuted,
                    fontSize = 12.sp,
                    modifier = Modifier.bounceClick { onReply() }
                )
                Text(
                    text = "👍",
                    color = TextMuted,
                    fontSize = 12.sp,
                    modifier = Modifier.bounceClick { onReact("👍") }
                )
            }
            if (gif != null || image != null) {
                Spacer(modifier = Modifier.height(6.dp))
                AsyncImage(
                    model = gif ?: image,
                    contentDescription = "GIF",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 120.dp, max = 320.dp)
                        .clip(RoundedCornerShape(10.dp))
                )
            }
            if (!message.audioUrl.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(text = "🎤 Ovozli xabar", color = TextMuted, fontSize = 12.sp)
            }
        }
    }
}
