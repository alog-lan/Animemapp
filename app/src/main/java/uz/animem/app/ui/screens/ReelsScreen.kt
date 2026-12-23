package uz.animem.app.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.*
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import kotlinx.coroutines.launch
import uz.animem.app.R
import uz.animem.app.data.ReelComment
import uz.animem.app.data.ReelItem
import uz.animem.app.data.UserSessionManager
import uz.animem.app.network.AnimemApi
import uz.animem.app.ui.components.bounceClick
import uz.animem.app.ui.theme.*
import java.io.File

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun ReelsScreen(onBackClick: () -> Unit = {}) {
    val context = LocalContext.current
    val sessionManager = remember { UserSessionManager(context) }
    val scope = rememberCoroutineScope()
    var reels by remember { mutableStateOf<List<ReelItem>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var uploading by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var commentReel by remember { mutableStateOf<ReelItem?>(null) }
    var reelComments by remember { mutableStateOf<List<ReelComment>>(emptyList()) }
    var reelCommentDraft by remember { mutableStateOf("") }
    var loadingReelComments by remember { mutableStateOf(false) }

    fun load() {
        scope.launch {
            loading = true
            try {
                reels = AnimemApi.getReels(token = sessionManager.getToken())
                errorText = null
            } catch (e: Exception) {
                errorText = e.message ?: "Reels yuklanmadi"
            } finally {
                loading = false
            }
        }
    }

    LaunchedEffect(Unit) { load() }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        val token = sessionManager.getToken()
        if (token.isNullOrBlank()) {
            Toast.makeText(context, "Avval tizimga kiring", Toast.LENGTH_SHORT).show()
            return@rememberLauncherForActivityResult
        }
        scope.launch {
            uploading = true
            try {
                val file = uriToFile(context, uri)
                if (file == null) {
                    Toast.makeText(context, "Faylni o'qib bo'lmadi", Toast.LENGTH_SHORT).show()
                } else {
                    val res = AnimemApi.uploadReel(token, file, "Reel")
                    Toast.makeText(
                        context,
                        if (res.isOk()) "Reel yuklandi" else (res.error ?: "Yuklashda xatolik"),
                        Toast.LENGTH_SHORT
                    ).show()
                    if (res.isOk()) load()
                }
            } catch (e: Exception) {
                Toast.makeText(context, "Xato: ${e.message}", Toast.LENGTH_SHORT).show()
            } finally {
                uploading = false
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        if (loading && reels.isEmpty()) {
            CircularProgressIndicator(
                color = Color.White,
                strokeWidth = 2.5.dp,
                modifier = Modifier
                    .size(30.dp)
                    .align(Alignment.Center)
            )
        } else if (reels.isEmpty()) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = errorText ?: "Hozircha reels yo'q",
                    color = Color.White,
                    fontSize = 14.sp
                )
                TextButton(onClick = { load() }) {
                    Text(text = "Qayta urinish", color = Color.White)
                }
            }
        } else {
            val pagerState = rememberPagerState(pageCount = { reels.size })
            VerticalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
                beyondViewportPageCount = 1
            ) { page ->
                val reel = reels[page]
                ReelPage(
                    reel = reel,
                    isActive = pagerState.currentPage == page,
                    onLike = {
                        val token = sessionManager.getToken()
                        if (token.isNullOrBlank()) {
                            Toast.makeText(context, "Like bosish uchun tizimga kiring", Toast.LENGTH_SHORT).show()
                        } else {
                            scope.launch {
                                val res = AnimemApi.likeReel(token, reel.getId())
                                if (res.ok) {
                                    reels = reels.map { item ->
                                        if (item.getId() == reel.getId()) {
                                            item.copy(
                                                isLiked = res.liked,
                                                likesCount = res.likesCount
                                            )
                                        } else item
                                    }
                                } else {
                                    Toast.makeText(
                                        context,
                                        res.error ?: "Like bosishda xatolik",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                        }
                    },
                    onShare = { shareReel(context, reel) },
                    onComment = {
                        commentReel = reel
                        loadingReelComments = true
                        scope.launch {
                            reelComments = AnimemApi.getReelComments(reel.getId())
                            loadingReelComments = false
                        }
                    },
                    onView = {
                        scope.launch {
                            try { AnimemApi.viewReel(reel.getId()) } catch (_: Exception) {}
                        }
                    }
                )
            }
        }

        // ---- Tepa panel: orqaga + logo ----
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color(0xCC000000), Color.Transparent)
                    )
                )
                .statusBarsPadding()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .bounceClick { onBackClick() }
                    .clip(CircleShape)
                    .background(Color(0x66000000)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Orqaga",
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }
            Image(
                painter = painterResource(id = R.drawable.animem_logo),
                contentDescription = "Animem",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(9.dp))
            )
            Text(
                text = "Reels",
                color = Color.White,
                fontSize = 17.sp,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .bounceClick { if (!uploading) picker.launch("video/*") }
                    .clip(CircleShape)
                    .background(Color(0x66000000)),
                contentAlignment = Alignment.Center
            ) {
                if (uploading) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(16.dp)
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.Upload,
                        contentDescription = "Reel yuklash",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
     // ---- Izohlar dialogi ----
     if (commentReel != null) {
         val r = commentReel!!
         Dialog(onDismissRequest = { commentReel = null }) {
             Column(
                 modifier = Modifier
                     .fillMaxWidth()
                     .clip(RoundedCornerShape(20.dp))
                     .background(BgSurface)
                     .padding(16.dp)
             ) {
                 Text(
                     text = tr("Izohlar", "Comments", "Комментарии"),
                     color = TextPrimary,
                     fontSize = 16.sp,
                     fontWeight = FontWeight.Bold
                 )
                 Spacer(Modifier.height(8.dp))
                 if (loadingReelComments) {
                     CircularProgressIndicator(modifier = Modifier.size(24.dp))
                 } else {
                     LazyColumn(
                         modifier = Modifier
                             .fillMaxWidth()
                             .heightIn(max = 320.dp),
                         verticalArrangement = Arrangement.spacedBy(8.dp)
                     ) {
                         items(reelComments) { c ->
                             Column(modifier = Modifier.fillMaxWidth()) {
                                 Text(
                                     text = c.name(),
                                     color = TextPrimary,
                                     fontSize = 12.sp,
                                     fontWeight = FontWeight.SemiBold
                                 )
                                 Text(
                                     text = c.text(),
                                     color = TextMuted,
                                     fontSize = 13.sp
                                 )
                             }
                         }
                     }
                 }
                 Spacer(Modifier.height(8.dp))
                 Row(
                     verticalAlignment = Alignment.CenterVertically,
                     horizontalArrangement = Arrangement.spacedBy(8.dp)
                 ) {
                     OutlinedTextField(
                         value = reelCommentDraft,
                         onValueChange = { reelCommentDraft = it.take(300) },
                         modifier = Modifier.weight(1f),
                         placeholder = { Text("Izoh yozing...", color = TextMuted, fontSize = 13.sp) },
                         maxLines = 3,
                         shape = RoundedCornerShape(18.dp)
                     )
                     Box(
                         modifier = Modifier
                             .size(40.dp)
                             .bounceClick {
                                 val t = sessionManager.getToken()
                                 if (t.isNullOrBlank() || reelCommentDraft.isBlank()) return@bounceClick
                                 scope.launch {
                                     val c = AnimemApi.addReelComment(t, r.getId(), reelCommentDraft.trim())
                                     if (c != null) {
                                         reelComments = reelComments + c
                                         reelCommentDraft = ""
                                     }
                                 }
                             }
                             .clip(CircleShape)
                             .background(TextPrimary),
                         contentAlignment = Alignment.Center
                     ) {
                         Icon(
                             imageVector = Icons.AutoMirrored.Filled.Send,
                             contentDescription = "Yuborish",
                             tint = BgSurface,
                             modifier = Modifier.size(16.dp)
                         )
                                   }
          }
      }
  }

 }

}

@OptIn(UnstableApi::class)
@Composable
private fun ReelPage(
    reel: ReelItem,
    isActive: Boolean,
    onLike: () -> Unit,
    onShare: () -> Unit,
    onComment: () -> Unit,
    onView: () -> Unit
) {
    val context = LocalContext.current
    val videoUrl = reel.getVideo()
    var isPlaying by remember { mutableStateOf(false) }

    val player = remember {
        val httpFactory = DefaultHttpDataSource.Factory()
            .setUserAgent(
                "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"
            )
            .setAllowCrossProtocolRedirects(true)
            .setDefaultRequestProperties(
                mapOf(
                    "Referer" to "https://animem.uz/",
                    "Origin" to "https://animem.uz"
                )
            )
        ExoPlayer.Builder(context)
            .setMediaSourceFactory(DefaultMediaSourceFactory(context).setDataSourceFactory(httpFactory))
            .build()
            .apply {
                repeatMode = Player.REPEAT_MODE_ONE
                volume = 1f
            }
    }

    DisposableEffect(videoUrl) {
        if (videoUrl.isNotBlank()) {
            player.setMediaItem(MediaItem.fromUri(videoUrl))
            player.prepare()
        }
        onDispose { player.release() }
    }

    LaunchedEffect(isActive) {
        if (isActive && videoUrl.isNotBlank()) {
            player.playWhenReady = true
            isPlaying = true
            onView()
        } else {
            player.playWhenReady = false
            isPlaying = false
            player.pause()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                if (videoUrl.isNotBlank()) {
                    if (player.isPlaying) {
                        player.pause()
                        isPlaying = false
                    } else {
                        player.play()
                        isPlaying = true
                    }
                }
            }
    ) {
        if (videoUrl.isBlank()) {
            Text(
                text = "Video manzili topilmadi",
                color = Color.White,
                fontSize = 13.sp,
                modifier = Modifier.align(Alignment.Center)
            )
        } else {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        this.player = player
                        useController = false
                        setShutterBackgroundColor(android.graphics.Color.BLACK)
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        }

        if (!isPlaying && videoUrl.isNotBlank()) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(Color(0x66000000)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = "Ijro",
                    tint = Color.White,
                    modifier = Modifier.size(30.dp)
                )
            }
        }

        // Pastki matn
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Transparent, Color(0xE6000000))
                    )
                )
                .navigationBarsPadding()
                .padding(start = 16.dp, end = 86.dp, top = 60.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (reel.userAvatar.isNullOrBlank()) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(Color.White),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = reel.author().take(1).uppercase(),
                            color = Color.Black,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Black
                        )
                    }
                } else {
                    AsyncImage(
                        model = reel.userAvatar,
                        contentDescription = reel.author(),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                    )
                }
                Text(
                    text = reel.author(),
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = reel.displayTitle(),
                color = Color.White,
                fontSize = 14.sp,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Visibility,
                    contentDescription = null,
                    tint = Color(0xCCFFFFFF),
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = "${reel.views()} ko'rish",
                    color = Color(0xCCFFFFFF),
                    fontSize = 11.5.sp
                )
            }
        }

        // O'ng tomondagi tugmalar: like + share
        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .navigationBarsPadding()
                .padding(end = 14.dp, bottom = 120.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.bounceClick { onLike() }
            ) {
                Icon(
                    imageVector = if (reel.isLiked) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                    contentDescription = "Like",
                    tint = if (reel.isLiked) Color(0xFFFF4D6D) else Color.White,
                    modifier = Modifier.size(32.dp)
                )
                Text(
                    text = "${reel.likes()}",
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.bounceClick { onShare() }
            ) {
                Icon(
                    imageVector = Icons.Default.Share,
                    contentDescription = "Ulashish",
                    tint = Color.White,
                    modifier = Modifier.size(30.dp)
                )
                Text(
                    text = "Ulashish",
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.bounceClick { onComment() }
            ) {
                Icon(
                    imageVector = Icons.Outlined.ChatBubbleOutline,
                    contentDescription = "Izoh",
                    tint = Color.White,
                    modifier = Modifier.size(28.dp)
                )
                Text(
                    text = "${reel.comments()}",
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
                        }
         }
           }
      
 }

 private fun shareReel(context: Context, reel: ReelItem) {
    val link = reel.getVideo().ifBlank { "https://animem.uz" }
    val text = "${reel.displayTitle()}\n\nAnimem.uz ilovasida ko'ring: https://animem.uz\n$link"
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    try {
        context.startActivity(Intent.createChooser(intent, "Ulashish"))
    } catch (_: Exception) {
        Toast.makeText(context, "Ulashish uchun ilova topilmadi", Toast.LENGTH_SHORT).show()
    }
}

private fun uriToFile(context: Context, uri: Uri): File? {
    return try {
        val input = context.contentResolver.openInputStream(uri) ?: return null
        val file = File(context.cacheDir, "reel_upload_${System.currentTimeMillis()}.mp4")
        file.outputStream().use { out -> input.copyTo(out) }
        file
    } catch (_: Exception) {
        null
    }
}
