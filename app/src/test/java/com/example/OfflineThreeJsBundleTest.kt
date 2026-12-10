package com.example

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class OfflineThreeJsBundleTest {

    private fun resolveProjectFile(relPath: String): File {
        return listOf(File(relPath), File("app/$relPath")).first { it.exists() }
    }

    @Test
    fun bundledThreeJsVersion01690IsPresentAndSelfContained() {
        val threeJsFile = resolveProjectFile("src/main/assets/game/three.module.js")
        assertTrue("Bundled three.module.js must exist in assets/game/", threeJsFile.isFile)
        assertTrue("Bundled three.module.js must be full module (> 500 KB)", threeJsFile.length() > 500_000L)

        val content = threeJsFile.readText()
        assertTrue(
            "Bundled Three.js must be exact revision 169 (v0.169.0)",
            content.contains("const REVISION = '169'")
        )

        // Ensure three.module.js does not have unresolved external or relative imports
        val importLines = content.lineSequence()
            .filter { it.trimStart().startsWith("import ") || it.trimStart().startsWith("export ") && it.contains(" from ") }
            .toList()
        assertTrue(
            "three.module.js (v0.169.0) must be self-contained with no external imports, found: $importLines",
            importLines.isEmpty()
        )
    }

    @Test
    fun indexHtmlImportMapResolvesThreeLocallyWithoutExternalCdn() {
        val indexHtml = resolveProjectFile("src/main/assets/game/index.html").readText()

        assertTrue(
            "Importmap must map 'three' to local './three.module.js'",
            indexHtml.contains("\"three\": \"./three.module.js\"")
        )
        assertFalse(
            "index.html must not reference cdn.jsdelivr.net",
            indexHtml.contains("cdn.jsdelivr.net", ignoreCase = true)
        )
        assertFalse(
            "index.html must not contain any external http:// or https:// asset URLs",
            Regex("https?://").containsMatchIn(indexHtml)
        )
    }

    @Test
    fun gameJavaScriptModulesOnlyUseLocalImportsAndZeroRuntimeNetworkFetches() {
        val gameDir = resolveProjectFile("src/main/assets/game")
        val engineJs = File(gameDir, "engine.js").readText()
        val catalogJs = File(gameDir, "assets_catalog.js").readText()

        for ((name, source) in listOf("engine.js" to engineJs, "assets_catalog.js" to catalogJs)) {
            assertFalse("$name must not reference cdn.jsdelivr.net", source.contains("cdn.jsdelivr.net"))
            assertFalse("$name must not import three/addons/", source.contains("three/addons/"))
            assertFalse("$name must not call fetch() at runtime", source.contains("fetch("))
            assertFalse("$name must not use XMLHttpRequest at runtime", source.contains("XMLHttpRequest"))
            assertFalse("$name must not use GLTFLoader at runtime", source.contains("GLTFLoader"))
        }

        // Confirm every relative module import in engine.js exists locally in assets/game/
        val relativeImports = Regex("""from\s+['"](\./[^'"]+)['"]""")
            .findAll(engineJs)
            .map { it.groupValues[1].removePrefix("./") }
            .toList()
        assertEquals(listOf("assets_catalog.js"), relativeImports)
        for (rel in relativeImports) {
            assertTrue("Missing local imported JS module: $rel", File(gameDir, rel).isFile)
        }
    }

    @Test
    fun webViewClientRemovesExternalCdnAndRemoteProxyLogic() {
        val clientKt = resolveProjectFile("src/main/java/com/example/engine/ParkGridWebViewClient.kt").readText()

        assertFalse("Must remove cdn.jsdelivr.net from ParkGridWebViewClient", clientKt.contains("cdn.jsdelivr.net"))
        assertFalse("Must remove CDN_HOST from ParkGridWebViewClient", clientKt.contains("CDN_HOST"))
        assertFalse("Must remove persistentCdnDir from ParkGridWebViewClient", clientKt.contains("persistentCdnDir"))
        assertFalse("Must remove proxyAndCacheRemoteAsset from ParkGridWebViewClient", clientKt.contains("proxyAndCacheRemoteAsset"))
        assertFalse("Must remove OkHttpClient from ParkGridWebViewClient", clientKt.contains("OkHttpClient"))
        assertFalse("Must remove vehicle-game-assets.netlify.app from ParkGridWebViewClient", clientKt.contains("vehicle-game-assets.netlify.app"))

        assertTrue("Must serve local assets via appassets.androidplatform.net", clientKt.contains("appassets.androidplatform.net"))
        assertTrue("Must preserve onRenderProcessGone crash recovery", clientKt.contains("onRenderProcessGone"))
        assertTrue("Must block path traversal in serveLocalAsset", clientKt.contains("assetPath.contains(\"..\")"))
    }

    @Test
    fun allGameAssetsAreBundledOfflineAndStartupBitmapsLiveInNoDpi() {
        val bgAirport = resolveProjectFile("src/main/assets/game/bg_airport.jpg")
        assertTrue("assets/game/bg_airport.jpg must be packaged directly in APK assets", bgAirport.isFile && bgAirport.length() > 50_000L)
        val header = bgAirport.readBytes().take(3)
        assertEquals(0xFF.toByte(), header[0])
        assertEquals(0xD8.toByte(), header[1])
        assertEquals(0xFF.toByte(), header[2])

        val catalogJs = resolveProjectFile("src/main/assets/game/assets_catalog.js").readText()
        val engineJs = resolveProjectFile("src/main/assets/game/engine.js").readText()
        val vehicleCatalogKt = resolveProjectFile("src/main/java/com/example/model/VehicleCatalog.kt").readText()
        assertFalse("assets_catalog.js must not reference external netlify host", catalogJs.contains("vehicle-game-assets.netlify.app"))
        assertFalse("engine.js must not reference external netlify host", engineJs.contains("vehicle-game-assets.netlify.app"))
        assertFalse("VehicleCatalog.kt must not reference external netlify host", vehicleCatalogKt.contains("vehicle-game-assets.netlify.app"))

        for (largeBitmap in listOf("bg_loading_screen.png", "bg_homepage_reference.png", "bg_shop_static.png")) {
            val nodpiFile = resolveProjectFile("src/main/res/drawable-nodpi/$largeBitmap")
            assertTrue("$largeBitmap must be in drawable-nodpi to avoid high-DPI OOM/too-large-bitmap crashes", nodpiFile.isFile)
            val mdpiCandidates = listOf(
                File("src/main/res/drawable/$largeBitmap"),
                File("app/src/main/res/drawable/$largeBitmap")
            )
            assertTrue("$largeBitmap must not remain in mdpi drawable/", mdpiCandidates.none { it.exists() })
        }
    }
}
