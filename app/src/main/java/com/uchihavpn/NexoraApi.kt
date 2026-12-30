package com.uchihavpn

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

object NexoraApi {
    private val baseUrl = BuildConfig.NEXORA_API_BASE_URL.trimEnd('/')
    private val appVersion = BuildConfig.VERSION_NAME

    data class ProvisionState(
        val status: String,
        val token: String? = null,
        val payload: String? = null,
        val planName: String? = null,
        val expiresAt: String? = null,
        val reason: String? = null,
        val onlineUsers: Int? = null,
        val loadPercent: Int? = null,
        val latencyMs: Int? = null,
        val networkStatus: String? = null,
        val serverName: String? = null,
    )

    suspend fun requestAccess(deviceId: String, label: String, paymentProvider: String, voucherCode: String): Result<ProvisionState> = withContext(Dispatchers.IO) {
        runCatching {
            val response = request("POST", "/api/mobile/access-requests", null, JSONObject()
                .put("name", "Owami Mthethwa")
                .put("deviceLabel", label)
                .put("deviceId", deviceId)
                .put("appVersion", appVersion)
                .put("paymentProvider", paymentProvider)
                .put("voucherCode", voucherCode)
                .put("reason", "Nexora Android access request"))
            ProvisionState(response.optString("status", "pending"), response.optString("provisionToken").takeUnless { it.isBlank() })
        }
    }

    suspend fun provision(token: String): Result<ProvisionState> = withContext(Dispatchers.IO) {
        runCatching {
            val response = request("GET", "/api/mobile/provision", token, null)
            val configuration = response.optJSONObject("configuration")
            val network = configuration?.optJSONObject("network")
            val server = configuration?.optJSONObject("server")
            ProvisionState(
                status = response.optString("status", "pending"),
                payload = configuration?.optString("payload")?.takeUnless { it.isBlank() },
                planName = configuration?.optString("name")?.takeUnless { it.isBlank() },
                expiresAt = configuration?.optString("expiresAt")?.takeUnless { it.isBlank() },
                reason = response.optString("reason").takeUnless { it.isBlank() },
                onlineUsers = configuration?.optInt("onlineUsers")?.takeUnless { configuration.isNull("onlineUsers") },
                loadPercent = network?.optInt("loadPercent")?.takeUnless { network.isNull("loadPercent") },
                latencyMs = network?.optInt("latencyMs")?.takeUnless { network.isNull("latencyMs") },
                networkStatus = network?.optString("status")?.takeUnless { it.isBlank() },
                serverName = server?.optString("name")?.takeUnless { it.isBlank() },
            )
        }
    }

    private fun request(method: String, path: String, token: String?, body: JSONObject?): JSONObject {
        require(baseUrl.startsWith("https://")) { "Nexora API must use HTTPS" }
        val connection = (URL(baseUrl + path).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 15000
            readTimeout = 15000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("X-Nexora-App-Version", appVersion)
            if (token != null) setRequestProperty("Authorization", "Bearer $token")
            if (body != null) {
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            }
        }
        val status = connection.responseCode
        val stream = if (status in 200..299) connection.inputStream else connection.errorStream
        val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
        connection.disconnect()
        val json = runCatching { JSONObject(text) }.getOrElse { JSONObject() }
        if (status !in 200..299) throw IllegalStateException(json.optString("error", "Nexora API request failed ($status)"))
        return json
    }
}
