package com.example.engine

import android.content.Context
import android.net.Uri
import android.util.Log
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import java.io.ByteArrayInputStream
import java.io.IOException

/**
 * Serves all local Three.js HTML/JS modules (including bundled Three.js 0.169.0) and game artwork
 * strictly from packaged app assets over a secure virtual HTTPS origin with zero external CDN
 * or network dependencies, while handling Chromium renderer crash recovery cleanly.
 */
class ParkGridWebViewClient(
    private val context: Context,
    private val onRendererCrashed: () -> Unit = {}
) : WebViewClient() {

    companion object {
        private const val TAG = "ParkGridWebViewClient"
        const val LOCAL_HOST = "appassets.androidplatform.net"
        const val LOCAL_ORIGIN = "https://$LOCAL_HOST"
        const val GAME_ENTRY_URL = "$LOCAL_ORIGIN/assets/game/index.html"
    }

    override fun onRenderProcessGone(
        view: WebView?,
        detail: RenderProcessGoneDetail?
    ): Boolean {
        val didCrash = detail?.didCrash() ?: false
        Log.e(
            TAG,
            "WebView render process gone (didCrash=$didCrash). Triggering clean WebView recovery."
        )
        onRendererCrashed()
        return true
    }

    override fun shouldInterceptRequest(
        view: WebView?,
        request: WebResourceRequest?
    ): WebResourceResponse? {
        val uri = request?.url ?: return super.shouldInterceptRequest(view, request)

        // Serve all local app assets over https://appassets.androidplatform.net/assets/...
        if (uri.host.equals(LOCAL_HOST, ignoreCase = true) && uri.path?.startsWith("/assets/") == true) {
            return serveLocalAsset(uri)
        }

        // Prevent unexpected external network/CDN requests from the offline 3D game WebView
        if (uri.scheme.equals("http", ignoreCase = true) || uri.scheme.equals("https", ignoreCase = true)) {
            Log.w(TAG, "Blocked external WebView request in offline game engine: $uri")
            return WebResourceResponse(
                "text/plain",
                "UTF-8",
                404,
                "External Requests Disabled",
                mapOf("Access-Control-Allow-Origin" to "*"),
                ByteArrayInputStream("External asset requests are disabled.".toByteArray())
            )
        }

        return super.shouldInterceptRequest(view, request)
    }

    private fun serveLocalAsset(uri: Uri): WebResourceResponse {
        val assetPath = uri.path!!.removePrefix("/assets/")
        if (assetPath.isBlank() || assetPath.contains("..") || assetPath.startsWith("/")) {
            return WebResourceResponse(
                "text/plain",
                "UTF-8",
                403,
                "Forbidden",
                mapOf("Access-Control-Allow-Origin" to "*"),
                ByteArrayInputStream("Invalid asset path".toByteArray())
            )
        }

        if (assetPath == "game/bg_airport.jpg") {
            return try {
                val stream = context.resources.openRawResource(
                    com.example.R.drawable.img_airport_parking_bg_1796482839889
                )
                WebResourceResponse(
                    "image/jpeg",
                    null,
                    200,
                    "OK",
                    mapOf(
                        "Access-Control-Allow-Origin" to "*",
                        "Cache-Control" to "public, max-age=31536000"
                    ),
                    stream
                )
            } catch (e: Exception) {
                WebResourceResponse(
                    "text/plain",
                    "UTF-8",
                    404,
                    "Not Found",
                    mapOf("Access-Control-Allow-Origin" to "*"),
                    ByteArrayInputStream("Background image missing: ${e.message}".toByteArray())
                )
            }
        }

        return try {
            val stream = context.assets.open(assetPath)
            val (mime, encoding) = mimeForPath(assetPath)
            WebResourceResponse(
                mime,
                encoding,
                200,
                "OK",
                mapOf(
                    "Access-Control-Allow-Origin" to "*",
                    "Cache-Control" to "no-cache"
                ),
                stream
            )
        } catch (e: IOException) {
            Log.w(TAG, "Local asset not found: $assetPath", e)
            WebResourceResponse(
                "text/plain",
                "UTF-8",
                404,
                "Not Found",
                mapOf("Access-Control-Allow-Origin" to "*"),
                ByteArrayInputStream("Asset not found: $assetPath".toByteArray())
            )
        }
    }

    private fun mimeForPath(path: String): Pair<String, String?> = when {
        path.endsWith(".html", ignoreCase = true) -> "text/html" to "UTF-8"
        path.endsWith(".js", ignoreCase = true) || path.endsWith(".mjs", ignoreCase = true) ->
            "application/javascript" to "UTF-8"
        path.endsWith(".css", ignoreCase = true) -> "text/css" to "UTF-8"
        path.endsWith(".json", ignoreCase = true) -> "application/json" to "UTF-8"
        path.endsWith(".wasm", ignoreCase = true) -> "application/wasm" to null
        path.endsWith(".png", ignoreCase = true) -> "image/png" to null
        path.endsWith(".jpg", ignoreCase = true) || path.endsWith(".jpeg", ignoreCase = true) ->
            "image/jpeg" to null
        path.endsWith(".webp", ignoreCase = true) -> "image/webp" to null
        else -> "application/octet-stream" to null
    }
}
