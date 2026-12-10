package com.example

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class UmpAndReleaseReadinessTest {

    private fun resolveAppFile(relPath: String): File {
        return listOf(File(relPath), File("app/$relPath")).first { it.exists() }
    }

    private fun resolveRootFile(relPath: String): File {
        return listOf(File(relPath), File("../$relPath")).first { it.exists() }
    }

    @Test
    fun applicationIdAndReleaseShrinkingConfiguredCorrectly() {
        val buildGradle = resolveAppFile("build.gradle.kts").readText()
        assertTrue(
            "applicationId must be updated to com.parkingjam.traffic.escape",
            buildGradle.contains("applicationId = \"com.parkingjam.traffic.escape\"")
        )
        assertTrue(
            "Release build must enable R8 code shrinking (isMinifyEnabled = true)",
            buildGradle.contains("isMinifyEnabled = true")
        )
        assertTrue(
            "Release build must enable resource shrinking (isShrinkResources = true)",
            buildGradle.contains("isShrinkResources = true")
        )
        assertTrue(
            "Must explicitly declare Google UMP SDK dependency",
            buildGradle.contains("implementation(libs.user.messaging.platform)")
        )
    }

    @Test
    fun proguardRulesPreserveJavascriptInterfaceAndSdks() {
        val proguard = resolveAppFile("proguard-rules.pro").readText()
        assertTrue("Must keep JavascriptInterface attribute", proguard.contains("JavascriptInterface"))
        assertTrue(
            "Must keep @JavascriptInterface annotated methods",
            proguard.contains("@android.webkit.JavascriptInterface <methods>;")
        )
        assertTrue("Must keep ThreeJsBridge class", proguard.contains("com.example.ThreeJsBridge"))
        assertTrue("Must keep Google Mobile Ads classes", proguard.contains("com.google.android.gms.ads.**"))
        assertTrue("Must keep Google UMP classes", proguard.contains("com.google.android.ump.**"))
        assertTrue("Must keep Google UMP internal consent_sdk classes", proguard.contains("com.google.android.gms.internal.consent_sdk.**"))
        assertTrue("Must keep RoomDatabase constructors under R8 Full Mode", proguard.contains("-keep class * extends androidx.room.RoomDatabase"))
        assertTrue("Must keep WorkDatabase_Impl for WorkManagerInitializer", proguard.contains("androidx.work.impl.WorkDatabase_Impl"))
        assertTrue("Must keep App Startup Initializer implementations", proguard.contains("implements androidx.startup.Initializer"))
    }

    @Test
    fun downloadableAndBundledLegalHtmlFilesExistWithCorrectPackageName() {
        val rootPrivacy = resolveRootFile("privacy_policy.html")
        val rootTerms = resolveRootFile("Terms_of_Service.html")
        val assetPrivacy = resolveAppFile("src/main/assets/legal/privacy_policy.html")
        val assetTerms = resolveAppFile("src/main/assets/legal/Terms_of_Service.html")

        for (file in listOf(rootPrivacy, rootTerms, assetPrivacy, assetTerms)) {
            assertTrue("Expected legal file to exist: ${file.path}", file.isFile && file.length() > 1000L)
            val text = file.readText()
            assertTrue("Legal file ${file.name} must name Parking Jam: Traffic Escape", text.contains("Parking Jam: Traffic Escape"))
            assertTrue("Legal file ${file.name} must name package com.parkingjam.traffic.escape", text.contains("com.parkingjam.traffic.escape"))
            val mailtoMatches = Regex("mailto:[^\"'<>\\s]+").findAll(text).map { it.value }.toList()
            assertTrue("Legal file ${file.name} must include clickable mailto:eazyontech@gmail.com", mailtoMatches.isNotEmpty() && mailtoMatches.all { it == "mailto:eazyontech@gmail.com" })
        }

        val fgXml = resolveAppFile("src/main/res/drawable/ic_launcher_foreground.xml").readText()
        assertTrue("Adaptive foreground must reference new ic_app_launcher_art", fgXml.contains("@drawable/ic_app_launcher_art"))
        assertTrue("New master icon artwork must exist in drawable-nodpi", resolveAppFile("src/main/res/drawable-nodpi/ic_app_launcher_art.png").isFile)
        for (density in listOf("mdpi", "hdpi", "xhdpi", "xxhdpi", "xxxhdpi")) {
            assertTrue("Missing mipmap-$density/ic_launcher.png", resolveAppFile("src/main/res/mipmap-$density/ic_launcher.png").isFile)
            assertTrue("Missing mipmap-$density/ic_launcher_round.png", resolveAppFile("src/main/res/mipmap-$density/ic_launcher_round.png").isFile)
        }
    }

    @Test
    fun umpConsentFlowGatesMobileAdsAndExposesPrivacyOptions() {
        val consentMgr = resolveAppFile("src/main/java/com/example/ads/GoogleMobileAdsConsentManager.kt").readText()
        assertTrue("Must use requestConsentInfoUpdate", consentMgr.contains("requestConsentInfoUpdate"))
        assertTrue("Must use loadAndShowConsentFormIfRequired", consentMgr.contains("loadAndShowConsentFormIfRequired"))
        assertTrue("Must expose canRequestAds()", consentMgr.contains("consentInformation.canRequestAds()"))
        assertTrue("Must check PrivacyOptionsRequirementStatus.REQUIRED", consentMgr.contains("PrivacyOptionsRequirementStatus.REQUIRED"))
        assertTrue("Must expose showPrivacyOptionsForm", consentMgr.contains("showPrivacyOptionsForm"))

        val adManager = resolveAppFile("src/main/java/com/example/ads/AdManager.kt").readText()
        assertTrue("AdManager must check consentManager.canRequestAds", adManager.contains("consentManager.canRequestAds"))
        assertTrue("AdManager must prevent duplicate MobileAds initialization", adManager.contains("sdkInitialized.compareAndSet(false, true)"))

        val mainActivity = resolveAppFile("src/main/java/com/example/MainActivity.kt").readText()
        assertTrue("MainActivity must call consentManager.gatherConsent on launch", mainActivity.contains("consentManager.gatherConsent(this)"))
        assertTrue("MainActivity must collect isPrivacyOptionsRequired", mainActivity.contains("consentManager.isPrivacyOptionsRequired"))
        assertTrue("MainActivity must wire showPrivacyOptionsForm", mainActivity.contains("consentManager.showPrivacyOptionsForm"))
    }

    @Test
    fun homepageSettingsReplacesGameplayTilesWithoutTouchingInGameSettings() {
        val overlaySheets = resolveAppFile("src/main/java/com/example/ui/components/OverlaySheets.kt").readText()
        assertTrue("Must keep isInGame branch for untouched gameplay settings", overlaySheets.contains("if (isInGame)"))
        assertTrue("Gameplay settings must keep Select Level button", overlaySheets.contains("settings_levels_button"))
        assertTrue("Gameplay settings must keep Restart Level button", overlaySheets.contains("settings_reset_button"))
        assertTrue("Gameplay settings must keep Back to Home button", overlaySheets.contains("settings_home_button"))
        assertTrue("Homepage settings must add Privacy Policy button", overlaySheets.contains("settings_privacy_policy_button"))
        assertTrue("Homepage settings must add Terms of Service button", overlaySheets.contains("settings_terms_of_service_button"))
        assertTrue("Homepage settings must conditionally show Privacy Options button", overlaySheets.contains("if (isPrivacyOptionsRequired)"))
        assertTrue("Homepage settings must open LegalDocumentDialog", overlaySheets.contains("LegalDocumentDialog("))
        assertFalse("LegalDocumentDialog must not enable JavaScript", resolveAppFile("src/main/java/com/example/ui/components/LegalDocumentDialog.kt").readText().contains("javaScriptEnabled = true"))
    }
}
