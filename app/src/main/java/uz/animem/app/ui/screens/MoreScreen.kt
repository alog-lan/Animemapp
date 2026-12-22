package uz.animem.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun MoreScreen(
    onMangaClick: () -> Unit,
    onReelsClick: () -> Unit,
    onChatClick: () -> Unit
) {
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Ko'proq", style = MaterialTheme.typography.headlineSmall)
        Button(onClick = onMangaClick, modifier = Modifier.fillMaxWidth()) { Text("Mangalar") }
        Button(onClick = onReelsClick, modifier = Modifier.fillMaxWidth()) { Text("Reels") }
        Button(onClick = onChatClick, modifier = Modifier.fillMaxWidth()) { Text("Chat") }
    }
}
EOF
echo done