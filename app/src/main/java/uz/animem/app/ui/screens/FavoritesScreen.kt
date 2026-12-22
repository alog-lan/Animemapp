package uz.animem.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import uz.animem.app.data.Anime
import uz.animem.app.data.UserSessionManager
import uz.animem.app.network.AnimemApi
import uz.animem.app.ui.components.AnimeCard
import uz.animem.app.ui.theme.*

@Composable
fun FavoritesScreen(
    favorites: List<Anime> = emptyList(),
    onAnimeClick: (String) -> Unit,
    onExploreClick: () -> Unit = {}
) {
    val context = LocalContext.current
    val sessionManager = remember { UserSessionManager(context) }
    var favoriteList by remember { mutableStateOf(sessionManager.getFavoriteAnimes()) }

    LaunchedEffect(Unit) {
        val localStored = sessionManager.getFavoriteAnimes()
        if (localStored.isNotEmpty()) {
            favoriteList = localStored
        } else if (favorites.isNotEmpty()) {
            favoriteList = favorites
        }

        val tok = sessionManager.getToken()
        if (!tok.isNullOrBlank()) {
            try {
                val cloudRes = AnimemApi.getBookmarks(tok)
                if (cloudRes.ok && !cloudRes.data.isNullOrEmpty()) {
                    val merged = (localStored + cloudRes.data).distinctBy { it.id }
                    favoriteList = merged
                    sessionManager.saveFavoriteAnimesList(merged)
                }
            } catch (_: Exception) {}
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgDark)
            .statusBarsPadding()
            .padding(horizontal = 18.dp, vertical = 16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = tr("Sevimlilar", "Favorites", "Избранное"),
                color = TextPrimary,
                fontSize = 23.sp,
                fontWeight = FontWeight.Bold
            )

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(BgCard)
                    .border(0.8.dp, CardBorder, RoundedCornerShape(50))
                    .padding(horizontal = 12.dp, vertical = 5.dp)
            ) {
                Text(
                    text = "${favoriteList.size} ${tr("ta", "items", "шт.")}",
                    color = TextPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        if (favoriteList.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = 90.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(24.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(BgCard)
                            .border(0.8.dp, CardBorder, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.BookmarkBorder,
                            contentDescription = null,
                            tint = TextPrimary,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                    Text(
                        text = tr("Sevimlilar ro'yxati bo'sh", "Favorites list is empty", "Список избранного пуст"),
                        color = TextPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = tr(
                            "Yoqtirgan animelaringiz sahifasidagi saqlash tugmasini bosib, ularni shu yerga qo'shishingiz mumkin.",
                            "Tap the bookmark icon on any anime page to save your favorite titles here.",
                            "Нажмите кнопку закладки на странице аниме, чтобы добавить его сюда."
                        ),
                        color = TextMuted,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center,
                        lineHeight = 19.sp
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Button(
                        onClick = onExploreClick,
                        colors = ButtonDefaults.buttonColors(containerColor = TextPrimary),
                        shape = RoundedCornerShape(50)
                    ) {
                        Icon(Icons.Default.Explore, contentDescription = null, tint = BgSurface)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(tr("Katalogga o'tish", "Explore Catalog", "Перейти в каталог"), color = BgSurface, fontWeight = FontWeight.Bold)
                    }
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                contentPadding = PaddingValues(bottom = 115.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                itemsIndexed(favoriteList) { index, anime ->
                    AnimeCard(
                        anime = anime,
                        index = index,
                        onClick = { onAnimeClick(anime.getEffectiveSlug()) },
                        width = 170,
                        height = 238
                    )
                }
            }
        }
    }
}
