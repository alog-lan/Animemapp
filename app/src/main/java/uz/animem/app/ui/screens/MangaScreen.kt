package uz.animem.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import kotlinx.coroutines.launch
import uz.animem.app.data.MangaItem
import uz.animem.app.network.AnimemApi

@Composable
fun MangaScreen(
    onMangaClick: (String) -> Unit = {}
) {
    val scope = rememberCoroutineScope()
    var mangas by remember { mutableStateOf<List<MangaItem>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        scope.launch {
            try {
                mangas = AnimemApi.getMangas()
            } catch (e: Exception) {
                error = e.message
            } finally {
                loading = false
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize().padding(12.dp)) {
        Text("Mangalar", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(bottom = 8.dp))
        if (loading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Column
        }
        error?.let { Text("Xato: $it", color = MaterialTheme.colorScheme.error) }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(mangas, key = { it.getId() }) { m ->
                Card(modifier = Modifier.fillMaxWidth().clickable { onMangaClick(m.getId()) }) {
                    Row(modifier = Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        AsyncImage(
                            model = m.displayCover(),
                            contentDescription = m.displayTitle(),
                            modifier = Modifier.size(72.dp, 96.dp),
                            contentScale = ContentScale.Crop
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(m.displayTitle(), maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@Composable
fun MangaDetailScreen(
    mangaId: String,
    onBackClick: () -> Unit = {}
) {
    val scope = rememberCoroutineScope()
    var detail by remember { mutableStateOf<uz.animem.app.data.MangaDetail?>(null) }
    var loading by remember { mutableStateOf(true) }
    var selectedChapter by remember { mutableStateOf<uz.animem.app.data.MangaChapter?>(null) }

    LaunchedEffect(mangaId) {
        scope.launch {
            try { detail = AnimemApi.getMangaDetail(mangaId) } catch (_: Exception) {}
            finally { loading = false }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(modifier = Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBackClick) { Text("Orqaga") }
            Text(detail?.displayTitle() ?: "Manga", style = MaterialTheme.typography.titleMedium)
        }
        if (loading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Column
        }
        detail?.let { d ->
            if (selectedChapter == null) {
                Column(Modifier.padding(12.dp)) {
                    AsyncImage(model = d.displayCover(), contentDescription = d.displayTitle(), modifier = Modifier.fillMaxWidth().height(220.dp), contentScale = ContentScale.Crop)
                    Spacer(Modifier.height(8.dp))
                    Text(d.description ?: "", style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(8.dp))
                    Text("Boblar", style = MaterialTheme.typography.titleSmall)
                    LazyColumn {
                        items(d.chapters ?: emptyList()) { ch ->
                            ListItem(
                                headlineContent = { Text(ch.title ?: "${ch.chapterNumber}-bob") },
                                modifier = Modifier.clickable { selectedChapter = ch }
                            )
                        }
                    }
                }
            } else {
                val ch = selectedChapter!!
                LazyColumn {
                    items(ch.pages ?: emptyList()) { page ->
                        AsyncImage(model = page, contentDescription = null, modifier = Modifier.fillMaxWidth(), contentScale = ContentScale.FillWidth)
                    }
                }
                TextButton(onClick = { selectedChapter = null }) { Text("Boblar ro'yxatiga qaytish") }
            }
        }
    }
}
EOF
echo done