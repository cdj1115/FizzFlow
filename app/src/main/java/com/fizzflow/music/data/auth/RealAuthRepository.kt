package com.fizzflow.music.data.auth

import com.fizzflow.music.data.local.FizzFlowDao
import com.fizzflow.music.data.local.RegisteredAccountEntity
import com.fizzflow.music.model.LoginProvider
import com.fizzflow.music.model.UserAccount
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.security.SecureRandom
import java.util.Base64
import java.util.concurrent.TimeUnit
import javax.crypto.Mac
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * 开源拟真 + 真实联网认证仓库：
 * 1. GitHub REST API 直连登录（输入用户名拉取真实公开资料/头像；填 PAT 时走 /user 校验 Token）
 * 2. 云汐本地加密账号（Room + PBKDF2-HMAC-SHA256 加盐哈希 + 签发 3 段式 HMAC-SHA256 JWT）
 *    并兼容 DummyJSON 开源 JWT 体验接口（emilys / emilyspass -> POST /auth/login + GET /auth/me）
 * 3. QQ 真实高清头像直连预览（q1.qlogo.cn）+ 图形算式校验
 */
class RealAuthRepository(private val dao: FizzFlowDao) {

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    /**
     * 通过 GitHub REST API 校验并拉取真实头像与账号信息。
     */
    suspend fun loginWithGitHub(username: String, personalAccessToken: String = ""): Result<UserAccount> =
        withContext(Dispatchers.IO) {
            val cleanUser = username.trim().removePrefix("@")
            val cleanPat = personalAccessToken.trim()
            if (cleanPat.isEmpty() && cleanUser.isEmpty()) {
                return@withContext Result.failure(IllegalArgumentException("请输入 GitHub 用户名或 Personal Access Token"))
            }

            runCatching {
                val url = if (cleanPat.isNotEmpty()) {
                    "https://api.github.com/user"
                } else {
                    "https://api.github.com/users/$cleanUser"
                }
                val builder = Request.Builder()
                    .url(url)
                    .header("Accept", "application/vnd.github+json")
                    .header("User-Agent", "YunXiMusic/1.5")
                if (cleanPat.isNotEmpty()) {
                    builder.header("Authorization", "Bearer $cleanPat")
                }

                httpClient.newCall(builder.get().build()).execute().use { resp ->
                    if (resp.code == 404) {
                        error("未找到 GitHub 用户「$cleanUser」，请核对拼写")
                    }
                    if (resp.code == 401) {
                        error("GitHub Token 无效或已过期，请重新生成后重试")
                    }
                    if (!resp.isSuccessful) {
                        error("GitHub 接口暂时不可用（HTTP ${resp.code}）")
                    }
                    val obj = JSONObject(resp.body?.string().orEmpty())
                    val login = obj.optString("login").ifBlank { cleanUser }
                    val displayName = obj.optString("name").takeIf { it.isNotBlank() && it != "null" } ?: login
                    val avatarUrl = obj.optString("avatar_url").takeIf { it.startsWith("http") }.orEmpty()
                    val tokenSummary = if (cleanPat.isNotEmpty()) {
                        "GitHub PAT 已校验 · @${login}"
                    } else {
                        "GitHub 公开资料直连 · @${login}"
                    }
                    UserAccount(
                        isLoggedIn = true,
                        provider = LoginProvider.GITHUB,
                        accountName = displayName,
                        maskedIdentifier = "github.com/$login",
                        loginTimestampMs = System.currentTimeMillis(),
                        avatarUrl = avatarUrl,
                        authTokenSummary = tokenSummary
                    )
                }
            }
        }

    /**
     * 注册云汐本地加密账号（Room + PBKDF2-HMAC-SHA256 12,000 次迭代 + 随机 16B 盐值）。
     */
    suspend fun registerLocalJwtAccount(
        username: String,
        password: String,
        nickname: String
    ): Result<UserAccount> = withContext(Dispatchers.IO) {
        val cleanUser = username.trim().lowercase()
        if (cleanUser.length < 3 || !cleanUser.matches(Regex("""^[a-z0-9._-]+$"""))) {
            return@withContext Result.failure(IllegalArgumentException("用户名至少 3 位，仅支持字母、数字、点、下划线"))
        }
        if (password.length < 6) {
            return@withContext Result.failure(IllegalArgumentException("密码长度至少 6 位"))
        }
        val existing = dao.getRegisteredAccount(cleanUser)
        if (existing != null) {
            return@withContext Result.failure(IllegalArgumentException("该账号已存在，请直接切换到登录"))
        }

        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val hashBase64 = hashPasswordPbkdf2(password, salt)
        val saltBase64 = Base64.getEncoder().encodeToString(salt)
        val safeNick = nickname.trim().ifEmpty { cleanUser }

        dao.insertRegisteredAccount(
            RegisteredAccountEntity(
                username = cleanUser,
                nickname = safeNick,
                saltBase64 = saltBase64,
                passwordHashBase64 = hashBase64
            )
        )

        val jwt = issueLocalJwt(cleanUser, safeNick)
        Result.success(
            UserAccount(
                isLoggedIn = true,
                provider = LoginProvider.JWT_ACCOUNT,
                accountName = safeNick,
                maskedIdentifier = "@$cleanUser · 本地加密",
                loginTimestampMs = System.currentTimeMillis(),
                authTokenSummary = "本地 JWT · ${jwt.take(18)}…"
            )
        )
    }

    /**
     * 登录云汐账号：先核验本地 Room PBKDF2 账密，若不存在则自动尝试 DummyJSON 开源 JWT 接口（支持 emilys / emilyspass）。
     */
    suspend fun loginWithJwtAccount(username: String, password: String): Result<UserAccount> =
        withContext(Dispatchers.IO) {
            val cleanUser = username.trim().lowercase()
            if (cleanUser.isEmpty() || password.isEmpty()) {
                return@withContext Result.failure(IllegalArgumentException("请输入账号和密码"))
            }

            // 1. 优先校验本地加密账号
            val localEntity = dao.getRegisteredAccount(cleanUser)
            if (localEntity != null) {
                val saltBytes = Base64.getDecoder().decode(localEntity.saltBase64)
                val computed = hashPasswordPbkdf2(password, saltBytes)
                if (computed != localEntity.passwordHashBase64) {
                    return@withContext Result.failure(IllegalArgumentException("密码不正确，请重试"))
                }
                val jwt = issueLocalJwt(localEntity.username, localEntity.nickname)
                return@withContext Result.success(
                    UserAccount(
                        isLoggedIn = true,
                        provider = LoginProvider.JWT_ACCOUNT,
                        accountName = localEntity.nickname,
                        maskedIdentifier = "@${localEntity.username} · 本地加密",
                        loginTimestampMs = System.currentTimeMillis(),
                        authTokenSummary = "本地 JWT · ${jwt.take(18)}…"
                    )
                )
            }

            // 2. 尝试 DummyJSON 开源 JWT 体验接口（如 emilys / emilyspass）
            loginWithDummyJson(username.trim(), password)
        }

    private fun loginWithDummyJson(username: String, password: String): Result<UserAccount> = runCatching {
        val payload = JSONObject().apply {
            put("username", username)
            put("password", password)
            put("expiresInMins", 120)
        }.toString()

        val loginReq = Request.Builder()
            .url("https://dummyjson.com/auth/login")
            .header("Content-Type", "application/json")
            .header("User-Agent", "YunXiMusic/1.5")
            .post(payload.toRequestBody(jsonMediaType))
            .build()

        val loginJson = httpClient.newCall(loginReq).execute().use { resp ->
            if (!resp.isSuccessful) {
                error("账号或密码不正确（若体验开源 JWT，可填 emilys / emilyspass）")
            }
            JSONObject(resp.body?.string().orEmpty())
        }

        val accessToken = loginJson.optString("accessToken")
        var fullName = "${loginJson.optString("firstName")} ${loginJson.optString("lastName")}".trim()
            .ifBlank { loginJson.optString("username").ifBlank { username } }
        var avatarUrl = loginJson.optString("image").takeIf { it.startsWith("http") }.orEmpty()

        // 二次调用 /auth/me 校验 Bearer Token 有效性
        if (accessToken.isNotBlank()) {
            runCatching {
                val meReq = Request.Builder()
                    .url("https://dummyjson.com/auth/me")
                    .header("Authorization", "Bearer $accessToken")
                    .get()
                    .build()
                httpClient.newCall(meReq).execute().use { meResp ->
                    if (meResp.isSuccessful) {
                        val me = JSONObject(meResp.body?.string().orEmpty())
                        val meName = "${me.optString("firstName")} ${me.optString("lastName")}".trim()
                        if (meName.isNotBlank()) fullName = meName
                        val meImg = me.optString("image")
                        if (meImg.startsWith("http")) avatarUrl = meImg
                    }
                }
            }
        }

        UserAccount(
            isLoggedIn = true,
            provider = LoginProvider.JWT_ACCOUNT,
            accountName = fullName,
            maskedIdentifier = "@$username · DummyJSON JWT",
            loginTimestampMs = System.currentTimeMillis(),
            avatarUrl = avatarUrl,
            authTokenSummary = "DummyJSON JWT · ${accessToken.take(18)}…"
        )
    }

    /**
     * 通过 QQ 官方公开头像 CDN 组装真实高清头像并构建登录态（须在 UI 完成算式校验）。
     */
    fun verifyQqAndBuildAccount(qqNumber: String, customNickname: String = ""): Result<UserAccount> {
        val clean = qqNumber.trim()
        if (!clean.matches(Regex("""^[1-9]\d{4,11}$"""))) {
            return Result.failure(IllegalArgumentException("请输入 5–12 位有效 QQ 号"))
        }
        val avatarUrl = buildQqAvatarUrl(clean)
        val masked = if (clean.length > 5) "${clean.take(2)}***${clean.takeLast(2)}" else clean
        return Result.success(
            UserAccount(
                isLoggedIn = true,
                provider = LoginProvider.QQ,
                accountName = customNickname.trim().ifEmpty { "QQ 用户 ${clean.takeLast(4)}" },
                maskedIdentifier = "QQ $masked",
                loginTimestampMs = System.currentTimeMillis(),
                avatarUrl = avatarUrl,
                authTokenSummary = "QQ 高清头像已直连"
            )
        )
    }

    companion object {
        private const val PBKDF2_ITERATIONS = 12_000
        private const val PBKDF2_KEY_BITS = 256
        private const val LOCAL_JWT_SECRET = "yunxi-music-local-dev-hmac-secret-v1"

        internal fun hashPasswordPbkdf2(password: String, salt: ByteArray): String {
            val spec = PBEKeySpec(password.toCharArray(), salt, PBKDF2_ITERATIONS, PBKDF2_KEY_BITS)
            val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            val bytes = factory.generateSecret(spec).encoded
            return Base64.getEncoder().encodeToString(bytes)
        }

        internal fun issueLocalJwt(username: String, nickname: String): String {
            val encoder = Base64.getUrlEncoder().withoutPadding()
            val header = encoder.encodeToString("""{"alg":"HS256","typ":"JWT"}""".toByteArray(Charsets.UTF_8))
            val nowSec = System.currentTimeMillis() / 1000L
            val expSec = nowSec + 7L * 24L * 3600L
            val payloadJson = JSONObject().apply {
                put("sub", username)
                put("name", nickname)
                put("iss", "yunxi-local")
                put("iat", nowSec)
                put("exp", expSec)
            }.toString()
            val payload = encoder.encodeToString(payloadJson.toByteArray(Charsets.UTF_8))
            val signingInput = "$header.$payload"
            val mac = Mac.getInstance("HmacSHA256").apply {
                init(SecretKeySpec(LOCAL_JWT_SECRET.toByteArray(Charsets.UTF_8), "HmacSHA256"))
            }
            val sig = encoder.encodeToString(mac.doFinal(signingInput.toByteArray(Charsets.UTF_8)))
            return "$signingInput.$sig"
        }

        internal fun buildQqAvatarUrl(qqNumber: String): String =
            "https://q1.qlogo.cn/g?b=qq&nk=${qqNumber.trim()}&s=640"
    }
}
