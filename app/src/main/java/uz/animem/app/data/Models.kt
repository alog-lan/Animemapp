package uz.animem.app.data

import com.google.gson.annotations.SerializedName

data class Anime(
    val id: Int,
    val slug: String? = null,
    val url: String? = null,
    val title: String? = null,
    val nom: String? = null,
    val poster: String? = null,
    @SerializedName(value = "image_url", alternate = ["poster_url", "poster", "image"]) val imageUrl: String? = null,
    @SerializedName(value = "banner", alternate = ["banner_url"]) val banner: String? = null,
    @SerializedName(value = "year", alternate = ["yil", "release_year"]) val year: String? = null,
    @SerializedName(value = "yili", alternate = ["yil", "release_year"]) val yili: String? = null,
    @SerializedName(value = "rating", alternate = ["reyting"]) val rating: Any? = null,
    @SerializedName(value = "reyting", alternate = ["rating"]) val reyting: Any? = null,
    @SerializedName(value = "genres", alternate = ["janrlar", "genre"]) val genres: String? = null,
    @SerializedName(value = "janri", alternate = ["janrlar", "genre"]) val janri: String? = null,
    val country: String? = null,
    val lang: String? = null,
    @SerializedName(value = "status", alternate = ["holati"]) val status: String? = null,
    val description: String? = null,
    val tavsif: String? = null,
    @SerializedName("ep_count") val epCount: Any? = null,
    @SerializedName("last_qism") val lastQism: Any? = null,
    val qism: Any? = null,
    @SerializedName("episodes_count") val episodesCount: Any? = null,
    @SerializedName("qismlar_soni") val qismlarSoni: Any? = null,
    @SerializedName("mal_id") val malId: Int? = null,
    @SerializedName(value = "korishlar", alternate = ["views", "view_count"]) val korishlar: Any? = null
) {
    fun korishlar(): Int? = (korishlar as? Number)?.toInt() ?: korishlar?.toString()?.toIntOrNull()
    fun displayTitle(): String = title ?: nom ?: "Nomsiz anime"
    fun displayPoster(): String = poster ?: imageUrl ?: ""
    fun displayRating(): String = (rating ?: reyting)?.toString()?.takeIf { it.isNotBlank() && it != "null" } ?: "8.5"
    fun displayYear(): String = year ?: yili ?: "2024"
    fun displayGenres(): String = genres ?: janri ?: ""
    fun displayEpisodes(): String {
        val raw = (lastQism ?: qism ?: epCount ?: episodesCount ?: qismlarSoni ?: "")
            .toString()
            .removeSuffix(".0")
            .trim()
        return if (raw == "0" || raw == "null") "" else raw
    }
    fun displayDescription(): String = description ?: tavsif ?: "Tavsif mavjud emas."
    fun getEffectiveSlug(): String = slug ?: id.toString()
}

data class Episode(
    @SerializedName(value = "qism", alternate = ["episode_number", "episode"]) val qism: Int = 0,
    val title: String? = null,
    @SerializedName("video_url") val videoUrl: String? = null,
    @SerializedName("embed_url") val embedUrl: String? = null,
    val duration: String? = null
)

data class HomeResponse(
    val ok: Boolean,
    val data: HomeData?
)

data class HomeData(
    val featured: List<Anime>? = emptyList(),
    val trending: List<Anime>? = emptyList(),
    val latest: List<Anime>? = emptyList(),
    @SerializedName("latest_episodes") val latestEpisodes: List<Anime>? = emptyList(),
    val top: List<Anime>? = emptyList(),
    @SerializedName("top_rated") val topRated: List<Anime>? = emptyList(),
    val genres: List<String>? = emptyList()
)

data class CatalogResponse(
    val ok: Boolean,
    val data: CatalogData?
)

data class CatalogData(
    val items: List<Anime>? = emptyList(),
    val total: Int = 0,
    @SerializedName("total_pages") val totalPages: Int = 1
)

data class AnimeDetailResponse(
    val ok: Boolean,
    val data: AnimeDetailData?
)

data class AnimeDetailData(
    val anime: Anime?,
    val episodes: List<Episode>? = emptyList(),
    val similar: List<Anime>? = emptyList()
)

data class UserProfile(
    val id: Any? = null,
    @SerializedName("db_id") val dbId: Int? = null,
    @SerializedName("user_code") val userCode: String? = null,
    val username: String? = null,
    @SerializedName(value = "display_name", alternate = ["name", "username"]) val displayName: String? = null,
    val email: String? = null,
    val phone: String? = null,
    @SerializedName(value = "photo_url", alternate = ["avatar_url", "photo"]) val photoUrl: String? = null,
    @SerializedName(value = "is_admin", alternate = ["admin"]) val isAdmin: Boolean = false,
    @SerializedName("is_owner") val isOwner: Boolean = false,
    val role: String? = null,
    val name: String? = null
) {
    fun getEffectiveName(): String = displayName?.takeIf { it.isNotBlank() } ?: username ?: "Animem Foydalanuvchisi"
}

data class AuthData(
    val user: UserProfile? = null,
    val token: String? = null,
    val session: String? = null,
    val msg: String? = null
)

data class AuthResponse(
    val ok: Boolean = false,
    val success: Boolean? = null,
    val status: String? = null,
    val error: String? = null,
    val message: String? = null,
    val token: String? = null,
    val user: UserProfile? = null,
    val data: AuthData? = null
) {
    fun isOk(): Boolean = ok || success == true
    fun effectiveToken(): String? = data?.token ?: token
    fun effectiveUser(): UserProfile? = data?.user ?: user
}

data class TgAuthInitData(
    val token: String,
    @SerializedName("bot_url") val botUrl: String,
    @SerializedName("expires_in") val expiresIn: Int = 600
)

data class TgAuthInitResponse(
    val ok: Boolean,
    val error: String? = null,
    val data: TgAuthInitData? = null
)

data class TgAuthPollResponse(
    val ok: Boolean,
    val status: String? = null,
    val error: String? = null,
    val data: AuthData? = null
)

data class UpdateInfo(
    @SerializedName("version_code") val versionCode: Int,
    @SerializedName("version_name") val versionName: String,
    @SerializedName("apk_url") val apkUrl: String,
    val changelog: String? = null,
    @SerializedName("is_force") val isForce: Boolean = false
)

data class CheckUpdateResponse(
    val ok: Boolean,
    val error: String? = null,
    val data: UpdateInfo? = null
)

data class BaseResponse(
    val ok: Boolean = false,
    val success: Boolean? = null,
    val error: String? = null,
    val message: String? = null,
    @SerializedName("photo_url") val photoUrl: String? = null
) {
    fun isOk(): Boolean = ok || success == true
}

data class AppBroadcastItem(
    val id: Int = 0,
    val title: String = "",
    val body: String = "",
    @SerializedName("anime_slug") val animeSlug: String? = "",
    @SerializedName("image_url") val imageUrl: String? = "",
    @SerializedName("created_at") val createdAt: String? = ""
)

data class AppBroadcastsData(
    val broadcasts: List<AppBroadcastItem>? = emptyList()
)

data class AppBroadcastsResponse(
    val ok: Boolean = false,
    val error: String? = null,
    val data: AppBroadcastsData? = null
)

data class BookmarksResponse(
    val ok: Boolean = false,
    val error: String? = null,
    val data: List<Anime>? = emptyList()
)

data class ToggleBookmarkData(
    val status: String? = null
)

data class ToggleBookmarkResponse(
    val ok: Boolean = false,
    val error: String? = null,
    val data: ToggleBookmarkData? = null
)

data class AnimeCommentReply(
    val id: Any? = null,
    @SerializedName("user_id") val userId: Long? = null,
    @SerializedName(value = "username", alternate = ["user_name"]) val username: String = "Foydalanuvchi",
    @SerializedName(value = "photo_url", alternate = ["user_avatar", "avatar_url"]) val photoUrl: String? = null,
    @SerializedName(value = "text", alternate = ["content"]) val text: String = "",
    @SerializedName("created_at") val createdAt: Any? = null
)

data class AnimeComment(
    val id: Int = 0,
    @SerializedName("anime_id") val animeId: Int = 0,
    @SerializedName("user_id") val userId: Long? = null,
    @SerializedName(value = "username", alternate = ["user_name"]) val username: String = "Foydalanuvchi",
    @SerializedName(value = "photo_url", alternate = ["user_avatar", "avatar_url"]) val photoUrl: String? = null,
    @SerializedName(value = "text", alternate = ["content"]) val text: String = "",
    @SerializedName("created_at") val createdAt: Any? = null,
    val likes: Int = 0,
    val dislikes: Int = 0,
    @SerializedName("liked_users") val likedUsers: List<Any>? = emptyList(),
    @SerializedName("disliked_users") val dislikedUsers: List<Any>? = emptyList(),
    val replies: List<AnimeCommentReply>? = emptyList()
)

data class CommentsData(
    val comments: List<AnimeComment>? = emptyList(),
    val total: Int = 0
)

data class CommentsResponse(
    val ok: Boolean = false,
    val error: String? = null,
    val data: CommentsData? = null
)

data class AddCommentResponse(
    val ok: Boolean = false,
    val error: String? = null,
    val data: AnimeComment? = null
)

data class AniSkipResponse(
    val ok: Boolean = false,
    val op: List<Double>? = null,
    val ed: List<Double>? = null,
    val recap: List<Double>? = null
)

data class W2gCreateResponse(
    val ok: Boolean = false,
    val code: String? = null,
    @SerializedName("share_url") val shareUrl: String? = null,
    val error: String? = null
)

data class W2gRoomInfo(
    val code: String = "",
    val slug: String = "",
    @SerializedName("anime_title") val animeTitle: String = "",
    val ep: Int = 1,
    @SerializedName("current_time") val currentTime: Double = 0.0,
    @SerializedName("is_playing") val isPlaying: Boolean = true,
    val viewers: Int = 1,
    @SerializedName("updated_at") val updatedAt: Double = 0.0
)

data class W2gMemberItem(
    @SerializedName("client_id") val clientId: String = "",
    val name: String = "",
    val username: String = "",
    val avatar: String = "",
    @SerializedName("is_host") val isHost: Boolean = false
)

data class W2gMessageItem(
    val id: Int = 0,
    @SerializedName("client_id") val clientId: String = "",
    val name: String = "",
    val username: String = "",
    val avatar: String = "",
    val text: String = "",
    @SerializedName("is_reaction") val isReaction: Int = 0,
    @SerializedName("msg_type") val msgType: String = "text",
    @SerializedName("audio_url") val audioUrl: String = "",
    val duration: Double = 0.0,
    @SerializedName("created_at") val createdAt: Long = 0L
)

data class W2gStateResponse(
    val ok: Boolean = false,
    val room: W2gRoomInfo? = null,
    val members: List<W2gMemberItem>? = emptyList(),
    val messages: List<W2gMessageItem>? = emptyList(),
    val error: String? = null
)

// --- Animem.uz extra models ---
data class MangaItem(
    val id: Any? = null,
    val title: String? = null,
    val name: String? = null,
    val slug: String? = null,
    val cover: String? = null,
    @SerializedName("cover_url") val coverUrl: String? = null,
    @SerializedName("poster_url") val posterUrl: String? = null,
    val description: String? = null,
    val author: String? = null,
    val status: String? = null,
    val chapters: Any? = null,
    @SerializedName("chapter_count") val chapterCount: Any? = null
) {
    fun displayTitle(): String = title ?: name ?: "Manga"
    fun displayCover(): String = cover ?: coverUrl ?: posterUrl ?: ""
    fun getId(): String = id?.toString() ?: slug ?: ""
}

data class MangaChapter(
    val id: Any? = null,
    @SerializedName("chapter_number") val chapterNumber: Int = 0,
    val title: String? = null,
    val pages: List<String>? = emptyList()
)

data class MangaDetail(
    val id: Any? = null,
    val title: String? = null,
    val name: String? = null,
    val slug: String? = null,
    val cover: String? = null,
    @SerializedName("cover_url") val coverUrl: String? = null,
    @SerializedName("poster_url") val posterUrl: String? = null,
    val description: String? = null,
    val author: String? = null,
    val status: String? = null,
    val chapters: List<MangaChapter>? = emptyList()
) {
    fun displayTitle(): String = title ?: name ?: "Manga"
    fun displayCover(): String = cover ?: coverUrl ?: posterUrl ?: ""
}

data class ReelItem(
    val id: Any? = null,
    val title: String? = null,
    val caption: String? = null,
    val description: String? = null,
    @SerializedName(value = "video_url", alternate = ["stream_url"]) val videoUrl: String? = null,
    @SerializedName("r2_key") val r2Key: String? = null,
    @SerializedName(value = "thumbnail_url", alternate = ["poster_url", "thumbnail"]) val thumbnail: String? = null,
    @SerializedName(value = "user_name", alternate = ["author_name"]) val userName: String? = null,
    @SerializedName("user_avatar") val userAvatar: String? = null,
    @SerializedName(value = "likes_count", alternate = ["likes"]) val likesCount: Any? = null,
    @SerializedName(value = "views_count", alternate = ["views"]) val viewsCount: Any? = null,
    @SerializedName("comments_count") val commentsCount: Any? = null,
    @SerializedName("is_liked") val isLiked: Boolean = false
) {
    fun getId(): String = id?.toString() ?: ""
    fun displayTitle(): String = listOfNotNull(title, caption, description)
        .firstOrNull { it.isNotBlank() } ?: "Animem Reels"
    fun getVideo(): String = videoUrl ?: ""
    fun getPoster(): String = thumbnail ?: ""
    fun likes(): Int = (likesCount as? Number)?.toInt() ?: likesCount?.toString()?.toIntOrNull() ?: 0
    fun views(): Int = (viewsCount as? Number)?.toInt() ?: viewsCount?.toString()?.toIntOrNull() ?: 0
    fun comments(): Int = (commentsCount as? Number)?.toInt() ?: commentsCount?.toString()?.toIntOrNull() ?: 0
    fun author(): String = userName?.takeIf { it.isNotBlank() } ?: "Animem"
}

data class ReelComment(
    val id: Any? = null,
    @SerializedName("user_name") val userName: String? = null,
    @SerializedName("user_avatar") val userAvatar: String? = null,
    val comment: String? = null,
    @SerializedName("created_at") val createdAt: Any? = null
) {
    fun getId(): String = id?.toString() ?: ""
    fun text(): String = comment ?: ""
    fun name(): String = userName ?: "Foydalanuvchi"
}

data class ReelLikeResult(
    val ok: Boolean = false,
    val liked: Boolean = false,
    @SerializedName("likes_count") val likesCount: Int = 0,
    val error: String? = null
)

data class ChatMessage(
    val id: Long = 0L,
    @SerializedName("user_id") val userId: Any? = null,
    @SerializedName("user_name") val userName: String? = null,
    @SerializedName("user_avatar") val userAvatar: String? = null,
    val name: String? = null,
    val content: String? = null,
    val text: String? = null,
    @SerializedName("created_at") val createdAt: Any? = null,
    @SerializedName("audio_url") val audioUrl: String? = null,
    @SerializedName("msg_type") val msgType: String? = null,
    @SerializedName("reply_to_id") val replyToId: Any? = null,
    @SerializedName("reply_to_name") val replyToName: String? = null,
    @SerializedName("reply_to_content") val replyToContent: String? = null,
    val reactions: Map<String, List<String>>? = null
) {
    fun displayText(): String = content ?: text ?: ""
    fun displayName(): String = userName ?: name ?: "Foydalanuvchi"
    fun userIdText(): String = userId?.toString() ?: ""
    fun gifUrl(): String? {
        val raw = displayText()
        val m = Regex("\\[gif\\](.*?)\\[/gif\\]").find(raw) ?: return null
        return m.groupValues.getOrNull(1)?.trim()?.takeIf { it.isNotBlank() }
    }
    fun imageUrl(): String? {
        val raw = displayText()
        return Regex("https?://[^\\s\"')]+\\.(?:png|jpe?g|webp|gif|avif)(?:\\?[^\\s\"')]*)?", RegexOption.IGNORE_CASE)
            .find(raw)?.value
    }
}
