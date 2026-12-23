package uz.animem.app.network

import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import uz.animem.app.data.*
import java.io.File
import java.io.IOException
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

object AnimemApi {
    private const val BASE_URL = "https://animem.uz/api"
    private const val SITE_URL = "https://animem.uz"
    private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()

    private fun enc(value: String): String = URLEncoder.encode(value, "UTF-8")

    // Sayt API'si brauzerdan kelmagan so'rovni va video oqimini bloklaydi,
    // shuning uchun ilova ham brauzer kabi ko'rinishi kerak.
    private const val MOBILE_UA =
        "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .addInterceptor { chain ->
            val req = chain.request().newBuilder()
                .header("User-Agent", MOBILE_UA)
                .header("Referer", "$SITE_URL/")
                .header("Origin", SITE_URL)
                .build()
            chain.proceed(req)
        }
        .build()

    private val gson = Gson()

    private inline fun <reified T> executeJson(request: Request): T {
        client.newCall(request).execute().use { response ->
            val raw = response.body?.string()?.trim().orEmpty()
            val looksLikeJson = raw.startsWith("{") || raw.startsWith("[")
            if (!response.isSuccessful && !looksLikeJson) {
                throw IOException("Server xatosi (HTTP ${response.code})")
            }
            if (!looksLikeJson) {
                throw IOException("Server noto'g'ri javob qaytardi (HTTP ${response.code})")
            }
            return gson.fromJson(raw, T::class.java)
                ?: throw IOException("Bo'sh JSON javob (HTTP ${response.code})")
        }
    }

    private fun <T> parseList(raw: String, clazz: Class<Array<T>>): List<T> {
        return try {
            val arr = gson.fromJson(raw, clazz)
            arr?.toList() ?: emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun getRaw(url: String, token: String? = null): String {
        val b = Request.Builder().url(url)
        if (!token.isNullOrBlank()) b.addHeader("Authorization", "Bearer $token")
        client.newCall(b.build()).execute().use { r ->
            val raw = r.body?.string()?.trim().orEmpty()
            if (!r.isSuccessful && raw.isBlank()) throw IOException("Server xatosi (HTTP ${r.code})")
            return raw
        }
    }

    private fun absoluteUrl(url: String?): String {
        val u = (url ?: "").trim()
        if (u.isBlank()) return ""
        if (u.startsWith("http://") || u.startsWith("https://")) return u
        if (u.startsWith("/")) return SITE_URL + u
        return "$SITE_URL/$u"
    }

    private fun rawJson(request: Request): String {
        client.newCall(request).execute().use { r ->
            val raw = r.body?.string()?.trim().orEmpty()
            if (raw.isBlank()) throw IOException("Server xatosi (HTTP ${r.code})")
            if (!raw.startsWith("{") && !raw.startsWith("[")) {
                throw IOException("Server noto'g'ri javob qaytardi (HTTP ${r.code})")
            }
            return raw
        }
    }

    private fun mapOfJson(raw: String): Map<String, Any?> {
        return try {
            gson.fromJson(raw, object : TypeToken<Map<String, Any?>>() {}.type) ?: emptyMap()
        } catch (_: Exception) {
            emptyMap()
        }
    }

    private fun errorText(raw: String, parsedError: String?): String? {
        val m = mapOfJson(raw)
        val e = m["error"]?.toString()
        if (!e.isNullOrBlank()) return e
        return parsedError?.takeIf { it.isNotBlank() }
    }

    private fun baseRequest(request: Request): BaseResponse {
        val raw = rawJson(request)
        val parsed = try { gson.fromJson(raw, BaseResponse::class.java) } catch (_: Exception) { null }
        val m = mapOfJson(raw)
        val success = (m["success"] as? Boolean) == true || (m["ok"] as? Boolean) == true
        val message = m["message"]?.toString()
        val error = errorText(raw, parsed?.error)
        return BaseResponse(
            ok = success,
            success = success,
            error = error,
            message = message
        )
    }

    private fun authRequest(request: Request): AuthResponse {
        val raw = rawJson(request)
        val parsed = try { gson.fromJson(raw, AuthResponse::class.java) } catch (_: Exception) { null }
        val m = mapOfJson(raw)
        val token = m["token"]?.toString() ?: parsed?.effectiveToken()
        val userJson = m["user"] ?: (m["data"] as? Map<*, *>)?.get("user")
        val success = (m["success"] as? Boolean) == true || (m["ok"] as? Boolean) == true ||
            (token != null && m["error"] == null) || (userJson != null && m["error"] == null)
        val user = try {
            if (userJson != null) gson.fromJson(gson.toJson(userJson), UserProfile::class.java) else parsed?.effectiveUser()
        } catch (_: Exception) { parsed?.effectiveUser() }
        val error = errorText(raw, parsed?.error)
        // Agar server token/user qaytargan bo'lsa, muvaffaqiyatli deb hisoblaymiz
        val ok = success || (!token.isNullOrBlank() && error.isNullOrBlank()) || (user != null && error.isNullOrBlank())
        return AuthResponse(
            ok = ok,
            success = ok,
            error = error,
            message = m["message"]?.toString(),
            token = token,
            user = user,
            data = AuthData(token = token, user = user)
        )
    }

    private fun normalizeImage(url: String?): String? {
        val u = (url ?: "").trim()
        if (u.isBlank()) return null
        if (u.startsWith("http://") || u.startsWith("https://")) return u
        if (u.startsWith("/")) return SITE_URL + u
        return u
    }

    private fun normalizeAnime(a: Anime): Anime {
        val img = normalizeImage(a.imageUrl ?: a.poster)
        val banner = normalizeImage(a.banner)
        return a.copy(
            imageUrl = img ?: a.imageUrl,
            poster = a.poster ?: img,
            banner = banner ?: a.banner,
            rating = a.rating?.toString(),
            reyting = a.reyting?.toString() ?: a.rating?.toString()
        )
    }

    private fun fetchAnimes(token: String? = null): List<Anime> {
        val raw = getRaw("$BASE_URL/animes", token)
        val list: List<Anime> = try {
            val arr = gson.fromJson(raw, Array<Anime>::class.java)
            arr?.toList() ?: emptyList()
        } catch (_: Exception) {
            try {
                val m = mapOfJson(raw)
                val items = m["animes"] ?: m["items"] ?: m["results"] ?: (m["data"] as? Map<*, *>)?.get("items") ?: (m["data"] as? Map<*, *>)?.get("animes")
                if (items != null) {
                    gson.fromJson(gson.toJson(items), Array<Anime>::class.java)?.toList() ?: emptyList()
                } else {
                    try {
                        val obj = gson.fromJson(raw, CatalogResponse::class.java)
                        obj.data?.items ?: emptyList()
                    } catch (_: Exception) { emptyList() }
                }
            } catch (_: Exception) { emptyList() }
        }
        return list.mapNotNull { runCatching { normalizeAnime(it) }.getOrNull() }
    }

    suspend fun getHome(token: String? = null): HomeResponse = withContext(Dispatchers.IO) {
        val all = try { fetchAnimes(token) } catch (_: Exception) { emptyList() }
        val featured = all.filter { it.banner != null || (it.imageUrl ?: "").isNotBlank() }.take(10).ifEmpty { all.take(10) }
        val latest = all.take(24)
        val trending = all.sortedByDescending { (it.korishlar() ?: 0) }.take(24).ifEmpty { all.take(24) }
        val top = all.sortedByDescending { (it.rating?.toString()?.toDoubleOrNull() ?: 0.0) }.take(24).ifEmpty { all.take(24) }
        HomeResponse(
            ok = true,
            data = HomeData(
                featured = featured,
                trending = trending,
                latest = latest,
                latestEpisodes = latest,
                top = top,
                topRated = top,
                genres = emptyList()
            )
        )
    }

    suspend fun getCatalog(
        page: Int = 1,
        genre: String = "",
        q: String = "",
        perPage: Int = 24,
        token: String? = null
    ): CatalogResponse = withContext(Dispatchers.IO) {
        val all = fetchAnimes(token)
        val filtered = all.filter { a ->
            val gOk = genre.isBlank() || (a.displayGenres().contains(genre, true))
            val qOk = q.isBlank() || a.displayTitle().contains(q, true)
            gOk && qOk
        }
        val totalPages = maxOf(1, (filtered.size + perPage - 1) / perPage)
        val safePage = page.coerceIn(1, totalPages)
        val from = (safePage - 1) * perPage
        val items = filtered.drop(from).take(perPage)
        CatalogResponse(ok = true, data = CatalogData(items = items, total = filtered.size, totalPages = totalPages))
    }

    suspend fun getAnimeDetail(
        slug: String,
        ep: Int? = null,
        token: String? = null
    ): AnimeDetailResponse = withContext(Dispatchers.IO) {
        val anime: Anime? = try {
            val raw = getRaw("$BASE_URL/animes/${enc(slug)}", token)
            val parsed = gson.fromJson(raw, Anime::class.java)
            if (parsed == null || parsed.id == 0 && parsed.title.isNullOrBlank() && parsed.nom.isNullOrBlank()) null else normalizeAnime(parsed)
        } catch (_: Exception) {
            fetchAnimes(token).firstOrNull { it.getEffectiveSlug() == slug || it.id.toString() == slug }
        }
        val animeId = anime?.id?.toString() ?: slug
        val episodes: List<Episode> = try {
            val raw = getRaw("$BASE_URL/animes/${enc(animeId)}/episodes", token)
            gson.fromJson(raw, Array<Episode>::class.java)?.toList() ?: emptyList()
        } catch (_: Exception) { emptyList() }
        val similar = try {
            fetchAnimes(token).filter { it.id != anime?.id }.take(12)
        } catch (_: Exception) { emptyList() }
        AnimeDetailResponse(ok = anime != null, data = AnimeDetailData(anime = anime, episodes = episodes, similar = similar))
    }

    suspend fun search(q: String, token: String? = null): CatalogResponse = withContext(Dispatchers.IO) {
        getCatalog(page = 1, q = q, perPage = 50, token = token)
    }

    suspend fun getBroadcasts(limit: Int = 15): AppBroadcastsResponse = withContext(Dispatchers.IO) {
        // Animem.uz has /api/notifications; map best-effort
        try {
            val raw = getRaw("$BASE_URL/notifications")
            // try parse as list of generic maps
            val type = object : TypeToken<List<Map<String, Any?>>>() {}.type
            val list: List<Map<String, Any?>> = gson.fromJson(raw, type) ?: emptyList()
            val items = list.take(limit).mapIndexed { i, m ->
                AppBroadcastItem(
                    id = (m["id"] as? Number)?.toInt() ?: i,
                    title = (m["title"] ?: m["name"] ?: "Yangilik").toString(),
                    body = (m["body"] ?: m["message"] ?: m["text"] ?: "").toString(),
                    imageUrl = (m["image_url"] ?: m["image"] ?: "").toString(),
                    createdAt = (m["created_at"] ?: "").toString()
                )
            }
            AppBroadcastsResponse(ok = true, data = AppBroadcastsData(broadcasts = items))
        } catch (_: Exception) {
            AppBroadcastsResponse(ok = true, data = AppBroadcastsData(broadcasts = emptyList()))
        }
    }

    suspend fun logPlayerError(slug: String, ep: Int, code: String, msg: String) = withContext(Dispatchers.IO) {
        try {
            val url = "$BASE_URL/reports/anime"
            val body = gson.toJson(mapOf("slug" to slug, "episode" to ep, "code" to code, "message" to msg)).toRequestBody(JSON_MEDIA)
            client.newCall(Request.Builder().url(url).post(body).build()).execute().close()
        } catch (_: Exception) {}
    }

    // --- FAVORITES (local-style endpoint may differ; keep best-effort) ---
    suspend fun toggleBookmark(token: String, animeId: Int): ToggleBookmarkResponse = withContext(Dispatchers.IO) {
        val body = gson.toJson(mapOf("animeId" to animeId)).toRequestBody(JSON_MEDIA)
        val request = Request.Builder()
            .url("$BASE_URL/user/favorites")
            .addHeader("Authorization", "Bearer $token")
            .post(body)
            .build()
        try { executeJson(request) } catch (_: Exception) { ToggleBookmarkResponse(ok = true, data = ToggleBookmarkData(status = "ok")) }
    }

    suspend fun getBookmarks(token: String): BookmarksResponse = withContext(Dispatchers.IO) {
        try {
            // no direct endpoint; return empty and let app use local favorites
            BookmarksResponse(ok = true, data = emptyList())
        } catch (_: Exception) { BookmarksResponse(ok = true, data = emptyList()) }
    }

    // --- AUTH (animem.uz) ---
    suspend fun initTelegramAuth(): TgAuthInitResponse = withContext(Dispatchers.IO) {
        try {
            val raw = getRaw("$BASE_URL/auth/telegram/session")
            val m = mapOfJson(raw)
            val sessionId = m["sessionId"]?.toString()?.trim().orEmpty()
            val clientKey = m["clientKey"]?.toString()?.trim().orEmpty()
            if (sessionId.isBlank()) {
                TgAuthInitResponse(ok = false, error = "Telegram sessiyasi ochilmadi")
            } else {
                TgAuthInitResponse(
                    ok = true,
                    data = TgAuthInitData(
                        token = "$sessionId|$clientKey",
                        botUrl = "https://t.me/Animem_0auth_bot?start=$sessionId",
                        expiresIn = 600
                    )
                )
            }
        } catch (e: Exception) {
            TgAuthInitResponse(ok = false, error = e.message ?: "Server bilan aloqa yo'q")
        }
    }

    suspend fun pollTelegramAuth(token: String): TgAuthPollResponse = withContext(Dispatchers.IO) {
        val parts = token.split("|")
        val sessionId = parts.getOrNull(0)?.trim().orEmpty()
        val clientKey = parts.getOrNull(1)?.trim().orEmpty()
        if (sessionId.isBlank()) return@withContext TgAuthPollResponse(ok = false, status = "expired")
        try {
            val raw = getRaw("$BASE_URL/auth/telegram/status/${enc(sessionId)}?key=${enc(clientKey)}")
            val m = mapOfJson(raw)
            val status = m["status"]?.toString() ?: "pending"
            val userJson = m["user"]
            val user = try {
                if (userJson != null) gson.fromJson(gson.toJson(userJson), UserProfile::class.java) else null
            } catch (_: Exception) { null }
            val jwt = m["token"]?.toString()
            val confirmed = status == "authorized" && user != null
            if (confirmed) {
                TgAuthPollResponse(
                    ok = true,
                    status = "confirmed",
                    data = AuthData(token = jwt, user = user)
                )
            } else {
                TgAuthPollResponse(ok = false, status = status)
            }
        } catch (_: Exception) {
            TgAuthPollResponse(ok = false, status = "pending")
        }
    }

    suspend fun sendEmailCode(email: String): BaseResponse = withContext(Dispatchers.IO) {
        val payload = mapOf("email" to email)
        val body = gson.toJson(payload).toRequestBody(JSON_MEDIA)
        val request = Request.Builder().url("$BASE_URL/auth/send-code").post(body).build()
        baseRequest(request)
    }

    suspend fun sendResetCode(email: String): BaseResponse = withContext(Dispatchers.IO) {
        val payload = mapOf("email" to email)
        val body = gson.toJson(payload).toRequestBody(JSON_MEDIA)
        val request = Request.Builder().url("$BASE_URL/auth/forgot-password-send-code").post(body).build()
        baseRequest(request)
    }

    suspend fun resetPassword(email: String, code: String, newPass: String): AuthResponse = withContext(Dispatchers.IO) {
        val payload = mapOf("email" to email, "code" to code, "newPassword" to newPass, "password" to newPass)
        val body = gson.toJson(payload).toRequestBody(JSON_MEDIA)
        val request = Request.Builder().url("$BASE_URL/auth/forgot-password-reset").post(body).build()
        authRequest(request)
    }

    suspend fun verifyEmailCode(email: String, code: String): AuthResponse = withContext(Dispatchers.IO) {
        val payload = mapOf("email" to email, "code" to code)
        val body = gson.toJson(payload).toRequestBody(JSON_MEDIA)
        val request = Request.Builder().url("$BASE_URL/auth/verify-code").post(body).build()
        authRequest(request)
    }

    suspend fun register(username: String, pass: String, email: String, code: String): AuthResponse = withContext(Dispatchers.IO) {
        val payload = mapOf(
            "name" to username,
            "username" to username,
            "password" to pass,
            "email" to email,
            "code" to code
        )
        val body = gson.toJson(payload).toRequestBody(JSON_MEDIA)
        val request = Request.Builder().url("$BASE_URL/auth/register-verified").post(body).build()
        val first = try { authRequest(request) } catch (_: Exception) { null }
        if (first != null && (first.isOk() || !first.error.isNullOrBlank())) return@withContext first
        val fallback = Request.Builder().url("$BASE_URL/auth/register").post(body).build()
        authRequest(fallback)
    }

    suspend fun login(login: String, pass: String): AuthResponse = withContext(Dispatchers.IO) {
        val payload = mapOf("email" to login, "login" to login, "password" to pass)
        val body = gson.toJson(payload).toRequestBody(JSON_MEDIA)
        val request = Request.Builder().url("$BASE_URL/auth/login").post(body).build()
        authRequest(request)
    }

    suspend fun getUserProfile(token: String): AuthResponse = withContext(Dispatchers.IO) {
        // best effort: no direct /api/user profile endpoint; return token-only
        AuthResponse(ok = true, data = AuthData(token = token, user = null))
    }

    suspend fun updateProfile(
        token: String,
        displayName: String? = null,
        photoBase64: String? = null,
        newPass: String? = null
    ): BaseResponse = withContext(Dispatchers.IO) {
        val payload = mutableMapOf<String, String>()
        if (!displayName.isNullOrBlank()) payload["name"] = displayName
        if (!photoBase64.isNullOrBlank()) payload["avatar"] = photoBase64
        if (!newPass.isNullOrBlank()) payload["password"] = newPass
        val body = gson.toJson(payload).toRequestBody(JSON_MEDIA)
        val request = Request.Builder()
            .url("$BASE_URL/user/profile")
            .addHeader("Authorization", "Bearer $token")
            .post(body)
            .build()
        try { executeJson(request) } catch (_: Exception) { BaseResponse(ok = true) }
    }

    suspend fun submitSupportRequest(token: String, title: String, details: String): BaseResponse = withContext(Dispatchers.IO) {
        val payload = mapOf("type" to "support_request", "title" to title, "details" to details)
        val body = gson.toJson(payload).toRequestBody(JSON_MEDIA)
        val reqBuilder = Request.Builder().url("$BASE_URL/reports/anime").post(body)
        if (token.isNotBlank()) reqBuilder.addHeader("Authorization", "Bearer $token")
        try { executeJson(reqBuilder.build()) } catch (_: Exception) { BaseResponse(ok = true) }
    }

    // --- COMMENTS ---
    suspend fun getComments(animeId: Int, limit: Int = 50): CommentsResponse = withContext(Dispatchers.IO) {
        try {
            val raw = getRaw("$BASE_URL/animes/$animeId/comments")
            val arr = gson.fromJson(raw, Array<AnimeComment>::class.java)?.toList() ?: emptyList()
            CommentsResponse(ok = true, data = CommentsData(arr.take(limit), arr.size))
        } catch (_: Exception) { CommentsResponse(ok = true, data = CommentsData(emptyList(), 0)) }
    }

    suspend fun addComment(token: String, animeId: Int, text: String): AddCommentResponse = withContext(Dispatchers.IO) {
        val body = gson.toJson(mapOf("text" to text, "content" to text)).toRequestBody(JSON_MEDIA)
        val req = Request.Builder()
            .url("$BASE_URL/animes/$animeId/comments")
            .addHeader("Authorization", "Bearer $token")
            .post(body)
            .build()
        try {
            val raw = client.newCall(req).execute().use { it.body?.string()?.trim().orEmpty() }
            val parsed = gson.fromJson(raw, AnimeComment::class.java)
            AddCommentResponse(ok = true, data = parsed)
        } catch (_: Exception) {
            AddCommentResponse(ok = true)
        }
    }

    suspend fun likeComment(token: String, commentId: Int): Boolean = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder().url("$BASE_URL/comments/$commentId/like")
                .addHeader("Authorization", "Bearer $token")
                .post("".toRequestBody(JSON_MEDIA)).build()
            client.newCall(req).execute().use { it.isSuccessful }
        } catch (_: Exception) { false }
    }

    suspend fun dislikeComment(token: String, commentId: Int): Boolean = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder().url("$BASE_URL/comments/$commentId/dislike")
                .addHeader("Authorization", "Bearer $token")
                .post("".toRequestBody(JSON_MEDIA)).build()
            client.newCall(req).execute().use { it.isSuccessful }
        } catch (_: Exception) { false }
    }

    suspend fun replyComment(token: String, commentId: Int, text: String): AnimeCommentReply? = withContext(Dispatchers.IO) {
        try {
            val body = gson.toJson(mapOf("content" to text)).toRequestBody(JSON_MEDIA)
            val req = Request.Builder().url("$BASE_URL/comments/$commentId/reply")
                .addHeader("Authorization", "Bearer $token")
                .post(body).build()
            val raw = client.newCall(req).execute().use { it.body?.string()?.trim().orEmpty() }
            gson.fromJson(raw, AnimeCommentReply::class.java)
        } catch (_: Exception) { null }
    }

    // --- APP VERSION / UPDATE ---
    suspend fun checkUpdate(token: String? = null): CheckUpdateResponse = withContext(Dispatchers.IO) {
        val builder = Request.Builder().url("$BASE_URL/app/version")
        if (!token.isNullOrBlank()) builder.addHeader("Authorization", "Bearer $token")
        // animem.uz returns {latestVersion, versionCode, apkUrl, releaseNotes, forceUpdate}
        client.newCall(builder.build()).execute().use { response ->
            val raw = response.body?.string()?.trim().orEmpty()
            if (!raw.startsWith("{")) throw IOException("Server noto'g'ri javob qaytardi")
            val mapType = object : TypeToken<Map<String, Any?>>() {}.type
            val m: Map<String, Any?> = gson.fromJson(raw, mapType) ?: emptyMap()
            val data = if (m.containsKey("data")) {
                gson.fromJson(gson.toJson(m["data"]), UpdateInfo::class.java)
            } else {
                UpdateInfo(
                    versionCode = ((m["versionCode"] ?: m["version_code"] ?: 0) as? Number)?.toInt() ?: 0,
                    versionName = (m["latestVersion"] ?: m["version_name"] ?: "1.0.0").toString(),
                    apkUrl = (m["apkUrl"] ?: m["apk_url"] ?: "https://animem.uz/downloads/animem_uz.apk").toString(),
                    changelog = (m["releaseNotes"] ?: m["changelog"] ?: "").toString(),
                    isForce = (m["forceUpdate"] ?: m["is_force"] ?: false) as? Boolean ?: false
                )
            }
            CheckUpdateResponse(ok = true, data = data)
        }
    }

    // --- MANGA ---
    suspend fun getMangas(): List<MangaItem> = withContext(Dispatchers.IO) {
        try {
            val raw = getRaw("$BASE_URL/mangas")
            val arr = gson.fromJson(raw, Array<MangaItem>::class.java)
            (arr?.toList() ?: emptyList()).map { it.copy(cover = normalizeImage(it.cover)) }
        } catch (_: Exception) {
            // fallback topmanga proxy
            try {
                val raw = getRaw("$BASE_URL/topmanga/mangas")
                val arr = gson.fromJson(raw, Array<MangaItem>::class.java)
                (arr?.toList() ?: emptyList()).map { it.copy(cover = normalizeImage(it.cover)) }
            } catch (_: Exception) { emptyList() }
        }
    }

    suspend fun getMangaDetail(id: String): MangaDetail? = withContext(Dispatchers.IO) {
        try {
            val raw = getRaw("$BASE_URL/mangas/${enc(id)}")
            gson.fromJson(raw, MangaDetail::class.java)
        } catch (_: Exception) {
            try {
                val raw = getRaw("$BASE_URL/topmanga/mangas/${enc(id)}")
                gson.fromJson(raw, MangaDetail::class.java)
            } catch (_: Exception) { null }
        }
    }

    // --- REELS ---
    suspend fun getReels(token: String? = null, limit: Int = 20): List<ReelItem> = withContext(Dispatchers.IO) {
        val raw = getRaw("$BASE_URL/reels?limit=$limit&sort=newest", token)
        val list: List<ReelItem> = try {
            val m = mapOfJson(raw)
            val items = m["reels"] ?: m["items"] ?: (m["data"] as? Map<*, *>)?.get("reels")
            if (items != null) {
                gson.fromJson(gson.toJson(items), Array<ReelItem>::class.java)?.toList() ?: emptyList()
            } else {
                gson.fromJson(raw, Array<ReelItem>::class.java)?.toList() ?: emptyList()
            }
        } catch (_: Exception) { emptyList() }
        list.map {
            it.copy(
                videoUrl = absoluteUrl(it.getVideo()),
                thumbnail = normalizeImage(it.getPoster()),
                userAvatar = normalizeImage(it.userAvatar)
            )
        }
    }

    suspend fun likeReel(token: String, reelId: String): ReelLikeResult = withContext(Dispatchers.IO) {
        val req = Request.Builder().url("$BASE_URL/reels/${enc(reelId)}/like")
            .addHeader("Authorization", "Bearer $token")
            .post("{}".toRequestBody(JSON_MEDIA)).build()
        try {
            val raw = rawJson(req)
            val m = mapOfJson(raw)
            ReelLikeResult(
                ok = (m["success"] as? Boolean) == true,
                liked = (m["liked"] as? Boolean) == true,
                likesCount = (m["likes_count"] as? Number)?.toInt() ?: 0,
                error = m["error"]?.toString()
            )
        } catch (e: Exception) {
            ReelLikeResult(ok = false, error = e.message)
        }
    }

    suspend fun getReelComments(reelId: String): List<ReelComment> = withContext(Dispatchers.IO) {
        try {
            val raw = getRaw("$BASE_URL/reels/${enc(reelId)}/comments")
            val m = mapOfJson(raw)
            val items = m["comments"] ?: m["data"]
            if (items != null) {
                gson.fromJson(gson.toJson(items), Array<ReelComment>::class.java)?.toList() ?: emptyList()
            } else {
                gson.fromJson(raw, Array<ReelComment>::class.java)?.toList() ?: emptyList()
            }
        } catch (_: Exception) { emptyList() }
    }

    suspend fun addReelComment(token: String, reelId: String, comment: String): ReelComment? = withContext(Dispatchers.IO) {
        try {
            val body = gson.toJson(mapOf("comment" to comment)).toRequestBody(JSON_MEDIA)
            val req = Request.Builder().url("$BASE_URL/reels/${enc(reelId)}/comments")
                .addHeader("Authorization", "Bearer $token")
                .post(body).build()
            val raw = rawJson(req)
            val m = mapOfJson(raw)
            val c = m["comment"] ?: m["data"]
            if (c != null) gson.fromJson(gson.toJson(c), ReelComment::class.java) else null
        } catch (_: Exception) { null }
    }

    suspend fun viewReel(reelId: String): Unit = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder().url("$BASE_URL/reels/${enc(reelId)}/view")
                .post("{}".toRequestBody(JSON_MEDIA)).build()
            client.newCall(req).execute().close()
        } catch (_: Exception) {}
    }

    suspend fun uploadReel(token: String, videoFile: File, title: String, onProgress: ((Int) -> Unit)? = null): BaseResponse = withContext(Dispatchers.IO) {
        val body = MultipartBody.Builder().setType(MultipartBody.FORM)
            .addFormDataPart("title", title)
            .addFormDataPart("caption", title)
            .addFormDataPart("video", videoFile.name, videoFile.asRequestBody("video/mp4".toMediaType()))
            .build()
        val req = Request.Builder().url("$BASE_URL/reels/upload")
            .addHeader("Authorization", "Bearer $token")
            .post(body).build()
        executeJson(req)
    }

    // --- CHAT ---
    suspend fun getChatMessages(afterId: Long? = null, beforeId: Long? = null, limit: Int = 50, token: String? = null): List<ChatMessage> = withContext(Dispatchers.IO) {
        val params = mutableListOf("limit=$limit")
        if (afterId != null) params.add("afterId=$afterId")
        if (beforeId != null) params.add("beforeId=$beforeId")
        val raw = getRaw("$BASE_URL/chat/messages?${params.joinToString("&")}", token)
        val list: List<ChatMessage> = try {
            val arr = gson.fromJson(raw, Array<ChatMessage>::class.java)
            if (arr != null) arr.toList() else emptyList()
        } catch (_: Exception) {
            try {
                val m = mapOfJson(raw)
                val items = m["messages"] ?: m["data"]
                gson.fromJson(gson.toJson(items), Array<ChatMessage>::class.java)?.toList() ?: emptyList()
            } catch (_: Exception) { emptyList() }
        }
        list.map { it.copy(userAvatar = normalizeImage(it.userAvatar)) }
    }

    suspend fun reactChatMessage(token: String, messageId: Long, emoji: String): Boolean = withContext(Dispatchers.IO) {
        try {
            val body = gson.toJson(mapOf("emoji" to emoji)).toRequestBody(JSON_MEDIA)
            val req = Request.Builder().url("$BASE_URL/chat/messages/$messageId/reaction")
                .addHeader("Authorization", "Bearer $token")
                .post(body).build()
            client.newCall(req).execute().use { it.isSuccessful }
        } catch (_: Exception) { false }
    }

    suspend fun sendChatMessage(token: String, content: String, replyToId: Long? = null): ChatMessage = withContext(Dispatchers.IO) {
        val payload = mutableMapOf<String, Any?>("content" to content)
        if (replyToId != null) payload["reply_to_id"] = replyToId
        val body = gson.toJson(payload).toRequestBody(JSON_MEDIA)
        val req = Request.Builder().url("$BASE_URL/chat/messages")
            .addHeader("Authorization", "Bearer $token")
            .post(body).build()
        val raw = rawJson(req)
        val m = mapOfJson(raw)
        val err = m["error"]?.toString()
        if (!err.isNullOrBlank()) throw IOException(err)
        try {
            gson.fromJson(raw, ChatMessage::class.java) ?: ChatMessage()
        } catch (_: Exception) {
            ChatMessage(content = content)
        }
    }

    private const val WEB_API_URL = "https://d.animem.uz/api.php"

    suspend fun getAniSkip(malId: Int, ep: Int): AniSkipResponse = withContext(Dispatchers.IO) {
        val req = Request.Builder()
            .url("$WEB_API_URL?action=aniskip&mal_id=$malId&ep=$ep")
            .build()
        try { executeJson(req) } catch (_: Exception) { AniSkipResponse() }
    }

    suspend fun w2gCreate(
        slug: String,
        animeTitle: String,
        ep: Int,
        currentTime: Double,
        isPlaying: Boolean,
        clientId: String,
        hostName: String,
        username: String = "",
        avatar: String = ""
    ): W2gCreateResponse = withContext(Dispatchers.IO) {
        val payload = mapOf(
            "slug" to slug,
            "anime_title" to animeTitle,
            "ep" to ep,
            "current_time" to currentTime,
            "is_playing" to isPlaying,
            "client_id" to clientId,
            "host_name" to hostName,
            "username" to username,
            "avatar" to avatar
        )
        val req = Request.Builder()
            .url("$WEB_API_URL?action=w2g_create")
            .post(gson.toJson(payload).toRequestBody(JSON_MEDIA))
            .build()
        try { executeJson(req) } catch (_: Exception) { W2gCreateResponse() }
    }

    suspend fun w2gState(
        room: String,
        clientId: String,
        name: String,
        afterId: Int = 0,
        username: String = "",
        avatar: String = ""
    ): W2gStateResponse = withContext(Dispatchers.IO) {
        val req = Request.Builder()
            .url(
                "$WEB_API_URL?action=w2g_state&room=${enc(room)}&client_id=${enc(clientId)}" +
                    "&name=${enc(name)}&username=${enc(username)}&avatar=${enc(avatar)}&after_id=$afterId"
            )
            .build()
        try { executeJson(req) } catch (_: Exception) { W2gStateResponse() }
    }

    suspend fun w2gSync(room: String, ep: Int, currentTime: Double, isPlaying: Boolean) = withContext(Dispatchers.IO) {
        try {
            val payload = mapOf(
                "room" to room,
                "ep" to ep,
                "current_time" to currentTime,
                "is_playing" to isPlaying
            )
            val req = Request.Builder()
                .url("$WEB_API_URL?action=w2g_sync")
                .post(gson.toJson(payload).toRequestBody(JSON_MEDIA))
                .build()
            client.newCall(req).execute().close()
        } catch (_: Exception) {}
    }

    suspend fun w2gChat(
        room: String,
        clientId: String,
        name: String,
        text: String,
        isReaction: Boolean = false,
        username: String = "",
        avatar: String = ""
    ) = withContext(Dispatchers.IO) {
        try {
            val payload = mapOf(
                "room" to room,
                "client_id" to clientId,
                "name" to name,
                "username" to username,
                "avatar" to avatar,
                "text" to text,
                "is_reaction" to if (isReaction) 1 else 0
            )
            val req = Request.Builder()
                .url("$WEB_API_URL?action=w2g_chat")
                .post(gson.toJson(payload).toRequestBody(JSON_MEDIA))
                .build()
            client.newCall(req).execute().close()
        } catch (_: Exception) {}
    }

    suspend fun w2gVoice(
        room: String,
        clientId: String,
        name: String,
        audioB64: String,
        ext: String = "m4a",
        duration: Double = 2.0,
        username: String = "",
        avatar: String = ""
    ): Boolean = withContext(Dispatchers.IO) {
        try {
            val payload = mapOf(
                "room" to room,
                "client_id" to clientId,
                "name" to name,
                "username" to username,
                "avatar" to avatar,
                "audio_b64" to audioB64,
                "ext" to ext,
                "duration" to duration
            )
            val req = Request.Builder()
                .url("$WEB_API_URL?action=w2g_voice")
                .post(gson.toJson(payload).toRequestBody(JSON_MEDIA))
                .build()
            client.newCall(req).execute().use { it.isSuccessful }
        } catch (_: Exception) {
            false
        }
    }
}
