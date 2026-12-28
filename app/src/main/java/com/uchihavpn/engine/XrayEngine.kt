package com.uchihavpn.engine

import libXray.LibXray
import org.json.JSONObject

/**
 * Small, typed boundary around the official libXray API v3.
 * No server configuration or credentials are stored here.
 */
object XrayEngine {
    private const val API_VERSION = 3

    data class InvokeResult(
        val success: Boolean,
        val error: String?,
        val data: JSONObject?
    )

    fun validate(xrayJson: String): Result<Unit> = runCatching {
        val response = invoke(
            method = "testXray",
            payload = JSONObject().put("xrayJson", xrayJson)
        )
        check(response.success) { response.error ?: "libXray rejected the configuration" }
    }

    fun start(xrayJson: String): Result<Unit> = runCatching {
        val response = invoke(
            method = "runXray",
            payload = JSONObject().put("xrayJson", xrayJson)
        )
        check(response.success) { response.error ?: "libXray failed to start Xray" }
    }

    fun stop(): Result<Unit> = runCatching {
        val response = invoke("stopXray")
        check(response.success) { response.error ?: "libXray failed to stop Xray" }
    }

    fun isRunning(): Result<Boolean> = runCatching {
        val response = invoke("getXrayState")
        check(response.success) { response.error ?: "libXray state query failed" }
        response.data?.optBoolean("running") ?: false
    }

    /** Adds the runtime Android TUN descriptor as documented by libXray. */
    fun withTunFileDescriptor(xrayJson: String, fd: Int): String {
        val root = JSONObject(xrayJson)
        val env = root.optJSONObject("env") ?: JSONObject().also { root.put("env", it) }
        env.put("xray.tun.fd", fd)
        return root.toString()
    }

    private fun invoke(method: String, payload: JSONObject? = null): InvokeResult {
        val request = JSONObject()
            .put("apiVersion", API_VERSION)
            .put("method", method)
        if (payload != null) request.put("payload", payload)

        val raw = LibXray.invoke(request.toString())
        val response = JSONObject(raw)
        return InvokeResult(
            success = response.optBoolean("success", false),
            error = response.optString("error").takeUnless { it.isBlank() },
            data = response.optJSONObject("data")
        )
    }
}
