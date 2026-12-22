package uz.animem.app.ui.screens

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.launch
import uz.animem.app.data.ReelItem
import uz.animem.app.data.UserSessionManager
import uz.animem.app.network.AnimemApi
import java.io.File

@Composable
fun ReelsScreen() {
    val context = LocalContext.current
    val sessionManager = remember { UserSessionManager(context) }
    val scope = rememberCoroutineScope()
    var reels by remember { mutableStateOf<List<ReelItem>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var uploading by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    fun load() {
        scope.launch {
            loading = true
            try { reels = AnimemApi.getReels() } catch (_: Exception) {}
            loading = false
        }
    }

    LaunchedEffect(Unit) { load() }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        val token = sessionManager.getToken()
        if (token.isNullOrBlank()) { message = "Avval tizimga kiring"; return@rememberLauncherForActivityResult }
        scope.launch {
            uploading = true
            try {
                val file = uriToFile(context, uri)
                if (file != null) {
                    AnimemApi.uploadReel(token, file, "Reel")
                    message = "Reel yuklandi"
                    load()
                } else {
                    message = "Faylni o'qib bo'lmadi"
                }
            } catch (e: Exception) {
                message = "Xato: ${e.message}"
            } finally {
                uploading = false
            }
        }
    }

    Column(Modifier.fillMaxSize().padding(12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Reels", style = MaterialTheme.typography.headlineSmall)
            Button(onClick = { picker.launch("video/*") }, enabled = !uploading) {
                Text(if (uploading) "Yuklanmoqda..." else "Reel yuklash")
            }
        }
        message?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
        if (loading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Column
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            items(reels, key = { it.getId() }) { reel ->
                ReelCard(reel, sessionManager.getToken())
            }
        }
    }
}

@Composable
private fun ReelCard(reel: ReelItem, token: String?) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(8.dp)) {
            Text(reel.displayTitle(), style = MaterialTheme.typography.titleSmall)
            val url = reel.getVideo()
            if (url.isNotBlank()) {
                val player = remember { ExoPlayer.Builder(context).build() }
                DisposableEffect(url) {
                    player.setMediaItem(MediaItem.fromUri(url))
                    player.prepare()
                    player.playWhenReady = false
                    onDispose { player.release() }
                }
                AndroidView(factory = { PlayerView(context).apply { this.player = player } }, modifier = Modifier.fillMaxWidth().height(360.dp))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = {
                    scope.launch {
                        try { AnimemApi.viewReel(reel.getId()) } catch (_: Exception) {}
                    }
                }) { Text("Ko'rish") }
                if (!token.isNullOrBlank()) {
                    TextButton(onClick = {
                        scope.launch {
                            try { AnimemApi.likeReel(token, reel.getId()) } catch (_: Exception) {}
                        }
                    }) { Text("Like") }
                }
            }
        }
    }
}

private fun uriToFile(context: Context, uri: Uri): File? {
    return try {
        val input = context.contentResolver.openInputStream(uri) ?: return null
        val file = File(context.cacheDir, "reel_upload_${System.currentTimeMillis()}.mp4")
        file.outputStream().use { out -> input.copyTo(out) }
        file
    } catch (_: Exception) { null }
}
EOF
echo done