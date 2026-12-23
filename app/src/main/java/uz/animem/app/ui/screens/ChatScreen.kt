package uz.animem.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Reply
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.launch
import uz.animem.app.data.ChatMessage
import uz.animem.app.data.UserSessionManager
import uz.animem.app.network.AnimemApi
import uz.animem.app.ui.theme.*

@Composable
fun ChatScreen() {
    val context = LocalContext.current
    val sessionManager = remember { UserSessionManager(context) }
    val token = sessionManager.getToken()
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    var messages by remember { mutableStateOf<List<ChatMessage>>(emptyList()) }
    var input by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(true) }
    var replyingTo by remember { mutableStateOf<ChatMessage?>(null) }
    var sending by remember { mutableStateOf(false) }

    fun load() {
        scope.launch {
            try { messages = AnimemApi.getChatMessages(limit = 80) } catch (_: Exception) {}
            loading = false
        }
    }

    LaunchedEffect(Unit) { load() }
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.size - 1)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgDark)
            .statusBarsPadding()
    ) {
        // Header
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Text(
                text = "Chat",
                color = TextPrimary,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold
            )
        }

        if (loading) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = PrimaryBlue)
            }
            return@Column
        }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 8.dp)
        ) {
            items(messages, key = { it.id }) { m ->
                ChatBubble(
                    message = m,
                    onReply = { replyingTo = m }
                )
            }
        }

        // Reply preview
        replyingTo?.let { r ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(BgCard)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Reply, contentDescription = null, tint = PrimaryBlue, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "${r.displayName()}: ${r.displayText().take(60)}",
                    color = TextMuted,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = { replyingTo = null }) {
                    Text("Bekor", color = TextMuted, fontSize = 12.sp)
                }
            }
        }

        // Input
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                modifier = Modifier.weight(1f),
                placeholder = { Text("Xabar...", color = TextMuted) },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary,
                    focusedBorderColor = PrimaryBlue,
                    unfocusedBorderColor = CardBorder,
                    cursorColor = PrimaryBlue
                ),
                shape = RoundedCornerShape(24.dp),
                maxLines = 4
            )
            Spacer(Modifier.width(8.dp))
            IconButton(
                onClick = {
                    val t = token
                    if (t.isNullOrBlank()) return@IconButton
                    val text = input.trim()
                    if (text.isBlank()) return@IconButton
                    sending = true
                    scope.launch {
                        try {
                            val msg = AnimemApi.sendChatMessage(t, text, replyingTo?.id, replyingTo?.displayName(), replyingTo?.displayText())
                            messages = messages + msg
                            input = ""
                            replyingTo = null
                        } catch (_: Exception) {}
                        sending = false
                    }
                },
                enabled = !token.isNullOrBlank() && input.isNotBlank() && !sending,
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(if (input.isNotBlank()) PrimaryBlue else BgCard)
            ) {
                if (sending) {
                    CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                } else {
                    Icon(Icons.Default.Send, contentDescription = "Yuborish", tint = Color.White)
                }
            }
        }
        if (token.isNullOrBlank()) {
            Text(
                "Xabar yuborish uchun tizimga kiring",
                color = TextMuted,
                fontSize = 12.sp,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
private fun ChatBubble(message: ChatMessage, onReply: () -> Unit) {
    val isOwn = false
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(BgCard)
            .clickable { onReply() }
            .padding(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = message.displayName(),
                color = PrimaryBlue,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = formatTime(message.createdAt),
                color = TextMuted,
                fontSize = 10.sp
            )
        }

        // Reply snippet
        message.replyToContent?.takeIf { it.isNotBlank() }?.let { rc ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(BgSurface)
                    .padding(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .height(28.dp)
                        .background(PrimaryBlue, RoundedCornerShape(2.dp))
                )
                Spacer(Modifier.width(6.dp))
                Column {
                    Text(
                        text = message.replyToName ?: "Foydalanuvchi",
                        color = PrimaryBlue,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = rc,
                        color = TextMuted,
                        fontSize = 11.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Image / gif
        val img = message.imageUrl ?: message.displayText().trim().takeIf {
            it.matches(Regex("https?://\\S+\\.(gif|png|jpe?g|webp)(\\?\\S*)?", RegexOption.IGNORE_CASE))
        }
        if (img != null) {
            Spacer(Modifier.height(6.dp))
            AsyncImage(
                model = img,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 260.dp)
                    .clip(RoundedCornerShape(12.dp))
            )
        }

        // Text (if not pure image url)
        val t = message.displayText().trim()
        if (t.isNotBlank() && img == null) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = t,
                color = TextPrimary,
                fontSize = 14.sp,
                lineHeight = 20.sp
            )
        } else if (t.isNotBlank() && img != null && t != img) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = t,
                color = TextPrimary,
                fontSize = 14.sp,
                lineHeight = 20.sp
            )
        }

        // Audio
        message.audioUrl?.takeIf { it.isNotBlank() }?.let { url ->
            Spacer(Modifier.height(4.dp))
            Text("🔊 Ovozli xabar", color = PrimaryBlue, fontSize = 12.sp)
        }
    }
}

private fun formatTime(created: Any?): String {
    return try {
        when (created) {
            is Number -> {
                val ts = created.toLong()
                val sdf = java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault())
                sdf.format(java.util.Date(if (ts < 1_000_000_000_000L) ts * 1000 else ts))
            }
            is String -> created.take(16)
            else -> ""
        }
    } catch (_: Exception) { "" }
}
