package com.fizzflow.music.player

import okhttp3.Credentials
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/**
 * 为 ExoPlayer 的 OkHttp 流媒体数据源安全注入 WebDAV Basic Auth 凭证。
 * 严格按主机名与端口匹配，绝不会将密码头发送到第三方电台或其它域名。
 */
object StreamAuthRegistry {

    @Volatile
    private var webDavHost: String? = null

    @Volatile
    private var webDavPort: Int = -1

    @Volatile
    private var webDavBasicHeader: String? = null

    fun updateWebDavAuth(serverUrl: String, username: String, password: String, enabled: Boolean) {
        val parsed = serverUrl.trim().toHttpUrlOrNull()
        if (!enabled || parsed == null || username.isBlank()) {
            webDavHost = null
            webDavPort = -1
            webDavBasicHeader = null
            return
        }
        webDavHost = parsed.host
        webDavPort = parsed.port
        webDavBasicHeader = Credentials.basic(username, password)
    }

    fun resolveAuthHeader(host: String, port: Int): String? {
        val configuredHost = webDavHost ?: return null
        return if (configuredHost.equals(host, ignoreCase = true) && webDavPort == port) {
            webDavBasicHeader
        } else {
            null
        }
    }
}
