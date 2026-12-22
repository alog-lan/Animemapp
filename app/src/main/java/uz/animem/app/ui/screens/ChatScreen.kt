package uz.animem.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import uz.animem.app.data.ChatMessage
import uz.animem.app.data.UserSessionManager
import uz.animem.app.network.AnimemApi

@Composable
fun ChatScreen() {
    val context = LocalContext.current
    val sessionManager = remember { UserSessionManager(context) }
    val token = sessionManager.getToken()
    val scope = rememberCoroutineScope()
    var messages by remember { mutableStateOf<List<ChatMessage>>(emptyList()) }
    var input by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(true) }

    fun load() {
        scope.launch {
            try { messages = AnimemApi.getChatMessages(limit = 80) } catch (_: Exception) {}
            loading = false
        }
    }

    LaunchedEffect(Unit) { load() }

    Column(Modifier.fillMaxSize()) {
        Text("Chat", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(12.dp))
        if (loading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Column
        }
        LazyColumn(Modifier.weight(1f).padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(messages, key = { it.id }) { m ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(8.dp)) {
                        Text(m.displayName(), style = MaterialTheme.typography.labelMedium)
                        Text(m.displayText())
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                modifier = Modifier.weight(1f),
                placeholder = { Text("Xabar...") }
            )
            Spacer(Modifier.width(8.dp))
            Button(onClick = {
                val t = token
                if (t.isNullOrBlank()) return@Button
                val text = input.trim()
                if (text.isBlank()) return@Button
                scope.launch {
                    try {
                        val msg = AnimemApi.sendChatMessage(t, text)
                        messages = messages + msg
                        input = ""
                    } catch (_: Exception) {}
                }
            }, enabled = !token.isNullOrBlank() && input.isNotBlank()) {
                Text("Yuborish")
            }
        }
        if (token.isNullOrBlank()) {
            Text("Xabar yuborish uchun tizimga kiring", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(8.dp))
        }
    }
}
EOF
echo done