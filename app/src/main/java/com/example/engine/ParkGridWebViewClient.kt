package com.example.engine

import android.content.Context
import android.net.Uri
import android.util.Log
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebResourceError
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
    private val onRendererCrashed: () -> Unit = {},
    private val onPageError: (String) -> Unit = {}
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

    override fun onReceivedError(
        view: WebView?,
        request: WebResourceRequest?,
        error: WebResourceError?
    ) {
        val url = request?.url?.toString().orEmpty()
        val desc = error?.description?.toString() ?: "Unknown WebView load error"
        Log.e(TAG, "WebView resource error on $url: $desc")
        if (request?.isForMainFrame == true) {
            onPageError("Unable to load game engine ($desc). Please tap Retry.")
        }
    }

    override fun onReceivedHttpError(
        view: WebView?,
        request: WebResourceRequest?,
        errorResponse: WebResourceResponse?
    ) {
        val url = request?.url?.toString().orEmpty()
        val code = errorResponse?.statusCode ?: 0
        Log.w(TAG, "WebView HTTP $code on $url")
        if (request?.isForMainFrame == true) {
            onPageError("Unable to load game assets (HTTP $code). Please tap Retry.")
        }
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

        try {
            val stream = context.assets.open(assetPath)
            val (mime, encoding) = mimeForPath(assetPath)
            val cacheHeader = if (assetPath.endsWith(".jpg", ignoreCase = true) ||
                assetPath.endsWith(".jpeg", ignoreCase = true) ||
                assetPath.endsWith(".png", ignoreCase = true)
            ) {
                "public, max-age=31536000"
            } else {
                "no-cache"
            }
            return WebResourceResponse(
                mime,
                encoding,
                200,
                "OK",
                mapOf(
                    "Access-Control-Allow-Origin" to "*",
                    "Cache-Control" to cacheHeader
                ),
                stream
            )
        } catch (e: IOException) {
            // Fallback to drawable resource if bg_airport.jpg is ever missing from assets/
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
                } catch (resErr: Exception) {
                    Log.w(TAG, "Background image fallback failed", resErr)
                    WebResourceResponse(
                        "text/plain",
                        "UTF-8",
                        404,
                        "Not Found",
                        mapOf("Access-Control-Allow-Origin" to "*"),
                        ByteArrayInputStream("Background image missing: ${resErr.message}".toByteArray())
                    )
                }
            }
            Log.w(TAG, "Local asset not found: $assetPath", e)
            return WebResourceResponse(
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
