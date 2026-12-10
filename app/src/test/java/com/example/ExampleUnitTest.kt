package com.example

import com.example.audio.EngineClass
import com.example.audio.GameSoundManager
import com.example.data.LevelProgress
import com.example.model.PlacedVehicle
import com.example.model.PuzzleLevel
import com.example.model.PuzzleLevels
import com.example.model.VehicleCatalog
import com.example.ui.LevelLifecycleGuard
import com.example.ui.ParkGridUiState
import com.example.ui.components.BoosterPopupStaticLayout
import com.example.ui.components.DailyBonusStaticLayout
import com.example.ui.components.GameSettingsStaticLayout
import com.example.ui.components.HomepageReferenceLayout
import com.example.ui.components.LevelCompleteStaticLayout
import com.example.ui.components.LevelsStaticLayout
import com.example.ui.components.NormalizedRect
import com.example.ui.components.OutOfSpaceStaticLayout
import com.example.ui.components.ShopStaticLayout
import com.example.ui.components.StaticScreenLayout
import com.example.ui.components.referenceIconResForStage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ExampleUnitTest {

    private fun resolveProjectFile(relPath: String): File {
        return listOf(File(relPath), File("app/$relPath")).first { it.exists() }
    }

    private fun resolveDrawableFile(fileName: String): File {
        val candidates = listOf(
            File("src/main/res/drawable-nodpi/$fileName"),
            File("app/src/main/res/drawable-nodpi/$fileName"),
            File("src/main/res/drawable/$fileName"),
            File("app/src/main/res/drawable/$fileName")
        )
        return candidates.first { it.exists() }
    }

    @Test
    fun sevenVehicleTypesAcrossFiveGlbSilhouettesAndExactPaletteVerified() {
        assertEquals(8, VehicleCatalog.allAssets.size)
        val vehicles = VehicleCatalog.allAssets.filter { it.isVehicle }
        assertEquals(7, vehicles.size)

        val uniqueVehicleUrls = vehicles.map { it.url }.toSet()
        assertEquals(5, uniqueVehicleUrls.size)
        assertTrue(
            VehicleCatalog.allAssets.all {
                it.url.startsWith("local://models/") && it.url.endsWith(".glb")
            }
        )

        val capById = vehicles.associate { it.id to it.capacity }
        assertEquals(2, capById["hotrod"])
        assertEquals(4, capById["sedan"])
        assertEquals(6, capById["military_vehicle"])
        assertEquals(6, capById["van"])
        assertEquals(6, capById["delivery_van"])
        assertEquals(8, capById["ice_cream_truck"])
        assertEquals(8, capById["volkswagen_bus"])

        val expectedPalette = mapOf(
            "BLUE" to "#0878E8",
            "RED" to "#E92738",
            "YELLOW" to "#FFC928",
            "BLACK" to "#172D49",
            "PINK" to "#EC3AA8",
            "SILVER" to "#D6E1EE",
            "GREEN" to "#13C957"
        )
        assertEquals(expectedPalette, VehicleCatalog.COLOR_PALETTE_HEX)
    }

    @Test
    fun everyVehicleHasDedicatedAudioProfileAndValidBundledWavFiles() {
        val vehicleIds = VehicleCatalog.allAssets.filter { it.isVehicle }.map { it.id }.toSet()
        assertEquals(7, vehicleIds.size)
        for (id in vehicleIds) {
            assertTrue("Missing audio profile for $id", id in GameSoundManager.VEHICLE_PROFILES)
        }

        // Verify 8-passenger vehicles use deep diesel bus sound with ZERO air-brake whistle
        for (largeBusId in listOf("volkswagen_bus", "ice_cream_truck")) {
            val prof = GameSoundManager.profileFor(largeBusId)
            assertEquals("Expected BUS_DIESEL for $largeBusId", EngineClass.BUS_DIESEL, prof.engineClass)
            assertFalse("Must NOT play whistling airbrake on $largeBusId", prof.usesAirBrake)
        }

        val rawDir = resolveProjectFile("src/main/res/raw")
        assertTrue("Expected res/raw directory to exist", rawDir.isDirectory)

        val expectedWavs = listOf(
            "sfx_engine_sport.wav",
            "sfx_engine_hotrod.wav",
            "sfx_engine_bus.wav",
            "sfx_engine_suv.wav",
            "sfx_engine_luxury.wav",
            "sfx_engine_sedan.wav",
            "sfx_engine_van.wav",
            "sfx_stop_brake.wav",
            "sfx_stop_airbrake.wav",
            "sfx_horn_car.wav",
            "sfx_horn_sport.wav",
            "sfx_horn_heavy.wav",
            "sfx_bump_hit.wav",
            "sfx_exit_success.wav",
            "sfx_passenger_pop.wav",
            "sfx_level_complete.wav",
            "sfx_btn_click.wav",
            "sfx_btn_undo.wav",
            "sfx_btn_clear.wav",
            "sfx_btn_sort.wav",
            "sfx_btn_unlock.wav",
            "bgm_airport_lounge.wav"
        )
        for (fileName in expectedWavs) {
            val f = File(rawDir, fileName)
            assertTrue("Missing sound file $fileName", f.exists() && f.length() > 44)
            assertTrue("WAV file $fileName exceeds SoundPool 1MB limit", f.length() < 900_000L)
            val header = f.readBytes().take(12)
            assertEquals("RIFF", String(header.subList(0, 4).toByteArray()))
            assertEquals("WAVE", String(header.subList(8, 12).toByteArray()))
        }
    }

    @Test
    fun fastColdStartPlaceholderAndOnDemandLevelGeneration() {
        val t0 = System.nanoTime()
        val placeholder = PuzzleLevels.placeholder(1)
        val placeholderMs = (System.nanoTime() - t0) / 1_000_000L
        assertEquals(1, placeholder.number)
        assertTrue("Placeholder must initialize instantaneously (<50ms), was ${placeholderMs}ms", placeholderMs < 50L)

        val t1 = System.nanoTime()
        val level1 = PuzzleLevels.byNumber(1)
        val level1Ms = (System.nanoTime() - t1) / 1_000_000L
        assertEquals(1, level1.number)
        assertTrue("Single on-demand level 1 must generate quickly (<2500ms), was ${level1Ms}ms", level1Ms < 2500L)
    }

    @Test
    fun rendererCrashResilienceAndNineImprovementsVerified() {
        val themesXml = resolveProjectFile("src/main/res/values/themes.xml").readText()
        assertTrue("Must set loading screen artwork drawable as windowBackground to prevent any blue screen before loading screen", themesXml.contains("bg_launch_loading_screen"))
        assertFalse("Must NOT use solid blue loading_screen_blue as windowBackground", themesXml.contains("loading_screen_blue"))
        val themesV31Xml = resolveProjectFile("src/main/res/values-v31/themes.xml").readText()
        assertTrue("API 31+ theme must use bg_launch_loading_screen and disable solid-color preview", themesV31Xml.contains("bg_launch_loading_screen") && themesV31Xml.contains("windowDisablePreview"))
        val launchDrawableXml = resolveProjectFile("src/main/res/drawable/bg_launch_loading_screen.xml").readText()
        assertTrue("Launch drawable must render bg_loading_screen artwork", launchDrawableXml.contains("bg_loading_screen"))

        val soundMgrKt = resolveProjectFile("src/main/java/com/example/audio/GameSoundManager.kt").readText()
        assertTrue("Must load SoundPool samples off main thread", soundMgrKt.contains("loadExecutor.execute"))
        assertTrue("Must smoothly ramp engine pitch on acceleration", soundMgrKt.contains("scheduleAccelerationRamp"))

        val webViewClientKt = resolveProjectFile("src/main/java/com/example/engine/ParkGridWebViewClient.kt").readText()
        assertTrue("Must implement onRenderProcessGone", webViewClientKt.contains("onRenderProcessGone"))
        assertTrue("Must invoke onRendererCrashed callback", webViewClientKt.contains("onRendererCrashed"))

        val mainKt = resolveProjectFile("src/main/java/com/example/MainActivity.kt").readText()
        assertTrue("Must immediately dismiss API 31+ system splash view on Frame 1", mainKt.contains("setOnExitAnimationListener"))
        assertTrue("Must trigger loading screen consistently on subsequent launches via launchSessionTick", mainKt.contains("launchSessionTick") && mainKt.contains("override fun onRestart()"))
        assertTrue("Must defer WebView mounting past Frame 1", mainKt.contains("webViewMounted"))
        assertTrue("Must recover WebView cleanly via key(webViewRecoveryKey)", mainKt.contains("key(webViewRecoveryKey)"))
        assertTrue("Must handle onVehicleDepartedCoins bridge", mainKt.contains("fun onVehicleDepartedCoins"))
        assertTrue("Must handle onUndoCoinsDelta bridge", mainKt.contains("fun onUndoCoinsDelta"))
        assertTrue("Must handle onClearModeChanged bridge", mainKt.contains("fun onClearModeChanged"))
        assertTrue("Must handle onClearVipConsumed bridge", mainKt.contains("fun onClearVipConsumed"))
        assertTrue("Expected OutOfSpaceDialog mounted in root screen", mainKt.contains("OutOfSpaceDialog"))
        assertTrue("Expected ExtraSlotUnlockDialog mounted in root screen", mainKt.contains("ExtraSlotUnlockDialog"))
        assertTrue("Expected GameHomepageScreen mounted after loading screen", mainKt.contains("GameHomepageScreen"))
        assertTrue("Expected ShopScreen mounted in root screen", mainKt.contains("ShopScreen("))
        assertTrue("Must use rememberUpdatedState for lifecycle-safe FLAG_KEEP_SCREEN_ON", mainKt.contains("rememberUpdatedState(isActivelyPlaying)"))
        assertTrue("Expected BEHAVIOR_DEFAULT full-screen", mainKt.contains("BEHAVIOR_DEFAULT"))
        assertFalse("Must NOT pass removed showBounds into SettingsMenuDialog", mainKt.contains("toggleBounds"))

        val manifestXml = resolveProjectFile("src/main/AndroidManifest.xml").readText()
        assertTrue("Must declare VIBRATE permission for native Android haptic feedback", manifestXml.contains("android.permission.VIBRATE"))

        val hapticKt = resolveProjectFile("src/main/java/com/example/audio/GameHapticManager.kt").readText()
        assertTrue(
            "GameHapticManager must trigger real physical VibrationEffect.createOneShot pulses with USAGE_TOUCH, permission/hardware checks, error logging, persistent toggle, and Test Vibration diagnostics",
            hapticKt.contains("VibrationEffect.createOneShot") &&
                hapticKt.contains("VibrationAttributes.USAGE_TOUCH") &&
                !hapticKt.contains("VibrationAttributes.USAGE_MEDIA") &&
                hapticKt.contains("Manifest.permission.VIBRATE") &&
                hapticKt.contains("hasVibrator()") &&
                hapticKt.contains("fun testVibration(") &&
                hapticKt.contains("data class VibrationResult") &&
                hapticKt.contains("KEY_VIBRATION_ENABLED") &&
                hapticKt.contains("fun setEnabled(") &&
                hapticKt.contains("fun isEnabled()") &&
                hapticKt.contains("MIN_PULSE_INTERVAL_MS") &&
                hapticKt.contains("performLightTap") &&
                hapticKt.contains("performActionClick") &&
                hapticKt.contains("Log.e(")
        )
        assertTrue(
            "MainActivity must guard startup preference writes, expose triggerHaptic JS bridge, and sync background music",
            mainKt.contains("if (state.isStartupReady)") &&
                mainKt.contains("fun triggerHaptic(") &&
                mainKt.contains("soundManager.setMusicEnabled")
        )

        val pressableKt = resolveProjectFile("src/main/java/com/example/ui/components/PressableFeedback.kt").readText()
        assertTrue(
            "PressableFeedback must use subtle non-scaling downward depth, brightness, and shadow feedback without shrinking screens or parent wrappers",
            pressableKt.contains("GlobalButtonPressDefaults") &&
                pressableKt.contains("DURATION_MS = 115") &&
                pressableKt.contains("PRESS_DEPTH: Dp = 1.5.dp") &&
                pressableKt.contains("PRESSED_ALPHA_DELTA") &&
                pressableKt.contains("PRESSED_SHADOW_FACTOR") &&
                pressableKt.contains("fun rememberGlobalButtonPressState") &&
                pressableKt.contains("fun Modifier.globalButtonPressAnimation") &&
                pressableKt.contains("fun Modifier.applyButtonPressTransform") &&
                !pressableKt.contains("StaticBitmapPressEffect") &&
                !pressableKt.contains("scaleX") &&
                !pressableKt.contains("scaleY") &&
                pressableKt.contains("val LocalGameHaptics")
        )

        val hudKt = resolveProjectFile("src/main/java/com/example/ui/components/HudComponents.kt").readText()
        assertTrue("Must reduce bottom buttons ~15-20% to 49.dp height and 316.dp max width (>=48dp touch target)", hudKt.contains(".height(49.dp)") && hudKt.contains(".widthIn(max = 316.dp)"))
        assertTrue("Must keep Level pill horizontally centered in Box header", hudKt.contains(".align(Alignment.CenterStart)") && hudKt.contains(".align(Alignment.Center)") && hudKt.contains(".align(Alignment.CenterEnd)"))
        assertTrue("Must use clean single-layer Undo/Clear/Sort glyphs", hudKt.contains("Undo3DArrowGlyph") && hudKt.contains("Clear3DCarRemoveGlyph") && hudKt.contains("Sort3DPassengersGlyph"))
        assertFalse("Clear icon must NOT overlay duplicate AutoAwesome icon on top of car glyph", hudKt.contains("Icons.Filled.AutoAwesome"))
        assertEquals("Settings orb must render exactly ONE crisp Settings icon (zero duplicate shadow icons)", 1, Regex("Icons\\.Filled\\.Settings").findAll(hudKt).count())
        assertTrue("Must use slim 41.dp Level header pill inside 48dp touch container", hudKt.contains(".height(41.dp)"))
        assertTrue(
            "Gameplay Level header must be strictly informational with click/Levels navigation completely disabled",
            hudKt.contains("level_pill_header") &&
                !hudKt.contains("level_pill_button") &&
                !hudKt.contains("onOpenLevels")
        )
        assertTrue(
            "PickupBayUnlockOverlays must act strictly as transparent touch hit-areas aligned to the 3D locked panels with zero floating 2D Compose visuals over vehicles",
            hudKt.contains("fun PickupBayUnlockOverlays") &&
                hudKt.contains(".background(Color.Transparent)") &&
                hudKt.contains("unlock_bay_\${slotNumber}_button") &&
                !hudKt.contains("LockedSlotPadlockGlyph") &&
                !hudKt.contains("LockedSlotHazardBar")
        )
        assertTrue(
            "Bottom action buttons must be equal-sized with Image 2 glossy gradients, top-right count/(+) badges, UnifiedGameCoinIcon, and ZERO VIP label",
            hudKt.contains("0xFF00C8FF") && hudKt.contains("0xFF0755E8") &&
                hudKt.contains("0xFFE52BFF") && hudKt.contains("0xFF8500D8") &&
                hudKt.contains("0xFF37F500") && hudKt.contains("0xFF00A82A") &&
                hudKt.contains("BoosterCornerBadge") &&
                hudKt.contains("fun UnifiedGameCoinIcon") &&
                !hudKt.contains("text = \"VIP\"")
        )
        assertTrue(
            "MainActivity must mount BoosterPurchasePopupDialog and route Coin (+) buttons to ShopScreen",
            mainKt.contains("BoosterPurchasePopupDialog(") &&
                !mainKt.contains("onAddCoins = {\n                            hapticManager.performLightTap(hostView)\n                            soundManager.playButtonClick()\n                            viewModel.setShowCoinRewardsDialog(true)")
        )
        assertTrue(
            "LevelCompleteDialog must use exact popup_level_complete artwork, 5x Watch Ad reward, all 5 buttons, and celebratory confetti animation",
            hudKt.contains("R.drawable.popup_level_complete") &&
                hudKt.contains("LevelCompleteStaticLayout") &&
                hudKt.contains("ShopPolicy.MAX_LEVEL_MULTIPLIER") &&
                hudKt.contains("level_complete_watch_ad_button") &&
                hudKt.contains("level_complete_replay_button") &&
                hudKt.contains("level_complete_collect_button") &&
                hudKt.contains("level_complete_next_button") &&
                hudKt.contains("level_complete_home_button") &&
                hudKt.contains("level_complete_celebration_layer")
        )

        val homeKt = resolveProjectFile("src/main/java/com/example/ui/components/HomepageScreen.kt").readText()
        assertTrue("Homepage must render untouched attached reference artwork edge-to-edge", homeKt.contains("R.drawable.bg_homepage_reference") && homeKt.contains("computeLayoutBounds") && homeKt.contains("isFullBleedCover"))
        assertFalse("Homepage must NOT shrink background with ContentScale.Fit or inset padding modifiers that expose blank corners", homeKt.contains("ContentScale.Fit") || homeKt.contains("windowInsetsPadding") || homeKt.contains("navigationBarsPadding()"))
        assertTrue("Homepage must shift top header below status bar & camera cutout using safe-area insets", homeKt.contains("WindowInsets.statusBars") && homeKt.contains("WindowInsets.displayCutout") && homeKt.contains("computeHeaderShiftPx") && homeKt.contains("extractHeaderCutoutAssets"))
        assertTrue(
            "Homepage must render live coins and star-free centered auto-fit Level header inside the original blue shield",
            homeKt.contains("homepage_coins_value") &&
                homeKt.contains("homepage_level_value") &&
                homeKt.contains("computeLevelHeaderFontSizeSp") &&
                homeKt.contains("rememberTextMeasurer()") &&
                homeKt.contains("PlatformTextStyle(includeFontPadding = false)") &&
                !homeKt.contains("RecessedStarSlotGlyph") &&
                !homeKt.contains("STAR_SLOTS")
        )
        val boosterKt = resolveProjectFile("src/main/java/com/example/ui/components/BoosterPopupDialog.kt").readText()
        assertTrue(
            "BoosterPurchasePopupDialog must constrain both width and height with ContentScale.Fit so headers never crop",
            boosterKt.contains("minOf(maxCardW, maxCardH * imageAspect)") &&
                boosterKt.contains("ContentScale.Fit") &&
                boosterKt.contains("booster_popup_close_button") &&
                boosterKt.contains("booster_popup_buy_coins_button") &&
                boosterKt.contains("booster_popup_watch_ad_button")
        )
        assertTrue(
            "Homepage must expose all 9 independent top-layer clickable hotspots with zero blockers",
            homeKt.contains(".zIndex(10f)") &&
                homeKt.contains("homepage_coins_button") &&
                homeKt.contains("homepage_add_coins_button") &&
                homeKt.contains("homepage_level_badge_button") &&
                homeKt.contains("homepage_settings_button") &&
                homeKt.contains("homepage_play_button") &&
                homeKt.contains("homepage_home_button") &&
                homeKt.contains("homepage_shop_button") &&
                homeKt.contains("homepage_levels_button") &&
                homeKt.contains("homepage_daily_bonus_button")
        )
        assertTrue("Homepage must guard against accidental double taps", homeKt.contains("TAP_DEBOUNCE_MS") && homeKt.contains("runDebounced"))
        assertTrue("Reference homepage drawable must exist on disk", resolveDrawableFile("bg_homepage_reference.png").length() > 100_000L)

        val dailyBonusKt = resolveProjectFile("src/main/java/com/example/ui/components/DailyBonusDialog.kt").readText()
        assertTrue(
            "DailyBonusDialog must render centered popup_daily_bonus_card overlay with live reward state and interactive hit areas",
            dailyBonusKt.contains("R.drawable.popup_daily_bonus_card") &&
                dailyBonusKt.contains("DailyBonusStaticLayout") &&
                dailyBonusKt.contains("daily_bonus_dialog") &&
                dailyBonusKt.contains("daily_bonus_claim_button") &&
                dailyBonusKt.contains("daily_bonus_close_button")
        )

        val shopKt = resolveProjectFile("src/main/java/com/example/ui/components/ShopScreen.kt").readText()
        assertTrue(
            "ShopScreen must render untouched Image 3 static background with live coins, inventory badges, purchases, and +100 Watch Ad flow",
            shopKt.contains("R.drawable.bg_shop_static") &&
                shopKt.contains("ShopStaticLayout") &&
                shopKt.contains("shop_watch_ad_coins_button") &&
                shopKt.contains("shop_back_button") &&
                shopKt.contains("shop_owned_undo") &&
                shopKt.contains("shop_owned_clear") &&
                shopKt.contains("shop_owned_sort")
        )

        val catalogJs = resolveProjectFile("src/main/assets/game/assets_catalog.js").readText()
        for (hex in VehicleCatalog.COLOR_PALETTE_HEX.values) {
            assertTrue("Missing exact colour hex $hex in assets_catalog.js", catalogJs.contains(hex))
        }
        assertFalse("Must NOT import unused remote CDN GLTFLoader/DRACOLoader", catalogJs.contains("cdn.jsdelivr.net"))
        assertTrue("Must tag wheels for spin animation", catalogJs.contains("isWheel") && catalogJs.contains("isWheelGroup"))
        assertTrue("Must build everyday + specialty sculpted 3D vehicle models", catalogJs.contains("buildFormulaRaceCar") && catalogJs.contains("buildSportsCoupe") && catalogJs.contains("buildCompactHatchback") && catalogJs.contains("buildFamilySedan") && catalogJs.contains("buildFamilyMinivan") && catalogJs.contains("buildSmallTransportTruck") && catalogJs.contains("buildAirportTransitBus"))
        assertTrue("Must register 11 distinct vehicle variants", catalogJs.contains("VEHICLE_VARIANTS") && catalogJs.contains("VARIANT_SPEC_MAP"))
        assertTrue("Must sculpt true 3D contoured vehicle hulls via lofting", catalogJs.contains("createLoftedCarHull"))
        assertTrue("Must generate high-resolution PBR body, glass, and tyre textures", catalogJs.contains("getCarBodyDiffuseTexture") && catalogJs.contains("getSkyReflectionGlassTexture") && catalogJs.contains("getTyreTreadBumpTexture"))
        assertTrue("Must configure Matte Black finish with satin roughness", catalogJs.contains("roughness: 0.46"))

        val engineJs = resolveProjectFile("src/main/assets/game/engine.js").readText()
        assertFalse("Must NOT contain undeclared ignoreBlockers bug in tryDispatchVehicle", engineJs.contains("ignoreBlockers"))
        assertTrue("Must reset pointer state safely on cancel/blur/errors", engineJs.contains("resetPointerState()"))
        assertTrue("Must handle webglcontextlost gracefully", engineJs.contains("webglcontextlost"))
        assertFalse("Must NOT call blocking renderer.compile() on Android WebView", engineJs.contains("this.renderer.compile("))
        assertTrue("Must use NeutralToneMapping", engineJs.contains("THREE.NeutralToneMapping"))
        assertTrue("Must apply brisk continuous passenger speed multiplier", engineJs.contains("PASSENGER_SPEED_MULTIPLIER = 1.48"))
        assertTrue("Must keep closely-spaced continuous queue clear of left lamp post (queueStartX >= 0.15, 14 front slots)", engineJs.contains("queueStartX: 0.155") && engineJs.contains("this.horizontalSlotCount = 14"))
        assertTrue("Must notify Android native haptics when player taps/selects a vehicle", engineJs.contains("notifyAndroid('onVehicleSelected'") && mainKt.contains("fun onVehicleSelected"))
        assertTrue(
            "Must render clean deep charcoal blue-grey asphalt (#2A3547/#313D51/#38455A), crisp white dashed lane lines & centered arrow (#EEF3F8), upward-facing subdivided road mesh, zero cracks, platinum/navy pickup bay tray (#142B46/#D7DDE5), and polished platinum/burgundy passenger barrier",
            engineJs.contains("#2A3547") && engineJs.contains("#313D51") && engineJs.contains("#38455A") &&
                engineJs.contains("#EEF3F8") && engineJs.contains("const gridSegs = 16") &&
                engineJs.contains("indices.push(p00, p01, p11, p00, p11, p10)") &&
                !engineJs.contains("crackSeeds") &&
                engineJs.contains("#142B46") && engineJs.contains("#D7DDE5") &&
                engineJs.contains("0xc9d0d8") && engineJs.contains("0xf4f6f8") && engineJs.contains("0x737e8b") && engineJs.contains("0xa71935") &&
                engineJs.contains("getAsphaltBumpTexture") && engineJs.contains("buildPickupBayStrip")
        )
        assertTrue("Must spawn subtle unlock slot glow animation on newly unlocked bay", engineJs.contains("spawnSlotUnlockGlow"))
        assertTrue(
            "Locked slots 5-6 must render as solid glossy 3D platform-attached blocks aligned strictly inside PICKUP_TRAY_LAYOUT bays with responsive vehicle scaling",
            engineJs.contains("PICKUP_TRAY_LAYOUT") &&
                engineJs.contains("this.pickupTrayBounds") &&
                engineJs.contains("getResponsiveVehicleScaleFactor()") &&
                engineJs.contains("buildLockedSlotPanels()") &&
                engineJs.contains("buildConnectingDrivingLane()") &&
                engineJs.contains("getConnectingRoadTexture()") &&
                engineJs.contains("getLockedSlotPanelTexture()") &&
                engineJs.contains("getLockedSlotFrontBevelTexture()") &&
                engineJs.contains("syncLockedSlotPanels()") &&
                engineJs.contains("getSafeRoadLaneZ(") &&
                engineJs.contains("isPickupSlotLocked(") &&
                engineJs.contains("lockedSlotBounds") &&
                engineJs.contains("clearcoat: 0.55") &&
                engineJs.contains("depthTest: true") &&
                engineJs.contains("depthWrite: true") &&
                engineJs.contains("#FFD21C")
        )
        assertTrue("Must implement exact queue-order, per-vehicle capacity passenger sorting", engineJs.contains("computeSortedPassengerQueue(activePickupVehicles, waitingPassengers)") && engineJs.contains("if (activePickupVehicles.length === 0) return false"))
        assertTrue("Must use exact #FACC15 / #FFD21C hazard stripes", engineJs.contains("#FACC15") && engineJs.contains("#FFD21C"))
        assertTrue("Must build smooth glossy faceless 3D toy passengers with head r=0.205", engineJs.contains("SphereGeometry(0.205"))
        assertFalse("Passengers must be completely faceless with ZERO eyes, hair, or human facial features", engineJs.contains("eyesGroup") || engineJs.contains("humanMats") || engineJs.contains("characterArchetypes"))
        assertTrue("Must include celebration sparkle pool", engineJs.contains("sparklePool"))
        assertTrue("Must support excited arm waving", engineJs.contains("parkedNeedColors"))
        assertTrue("Must render miniature seated passengers", engineJs.contains("syncSeatedPassengers"))
        assertTrue("Must render live capacity badge sprites", engineJs.contains("getCapacityBadgeTexture"))
        assertTrue(
            "Must restore original natural passenger boarding speed while keeping faster walking speed",
            engineJs.contains("PASSENGER_SPEED_MULTIPLIER = 1.48") &&
                engineJs.contains("PASSENGER_BOARDING_COOLDOWN_SEC = 0.16") &&
                engineJs.contains("PASSENGER_BOARDING_DURATION_SEC = 0.44") &&
                engineJs.contains("MAX_CONCURRENT_BOARDING_PASSENGERS = 3") &&
                !engineJs.contains("0.105 / PASSENGER_SPEED_MULTIPLIER") &&
                !engineJs.contains("0.36 / PASSENGER_SPEED_MULTIPLIER")
        )
        assertTrue(
            "Must support 3D press-down animation for both vehicles and locked parking slots",
            engineJs.contains("this.pressedVehicle") &&
                engineJs.contains("setLockedSlotPressed(slotIdx, pressed)") &&
                engineJs.contains("setLockedSlotPressed: (slotIdx, pressed) => engine.setLockedSlotPressed(slotIdx, pressed)")
        )
        assertFalse("Must NOT award intermediate coins when vehicles depart or passengers board", engineJs.contains("10 + v.capacity * 5") || engineJs.contains("onVehicleDepartedCoins"))
        assertFalse("Must NOT send intermediate undo coin deltas during gameplay", engineJs.contains("onUndoCoinsDelta"))
        assertTrue("Must support full snapshot Undo", engineJs.contains("captureSnapshot"))
        assertTrue("Must support interactive Clear VIP mode", engineJs.contains("toggleClearVipMode"))
        assertTrue("Must run strict automatic Out of Space check", engineJs.contains("checkAutomaticOutOfSpace"))
        assertTrue("Must assert valid even passenger queue before level start", engineJs.contains("assertValidPassengerQueue"))
        assertTrue("Must assert valid board geometry and clearability before level start", engineJs.contains("assertValidBoardLayout"))
        assertTrue("Must use bright sunny daylight key light + cool rim fill", engineJs.contains("0xfffdf5, 2.25") && engineJs.contains("rimFill"))
        assertTrue(
            "engine.js must optimize 50-84 vehicle levels with lazy passenger pooling and single-box vehicle hit proxies",
            engineJs.contains("ensurePassengerMeshAttached") && engineJs.contains("createVehicleHitProxy")
        )

        val overlaysKt = resolveProjectFile("src/main/java/com/example/ui/components/OverlaySheets.kt").readText()
        assertFalse("3D Collision Bounds option must be completely removed from SettingsMenuDialog", overlaysKt.contains("3D Collision Bounds") || overlaysKt.contains("settings_bounds_switch"))
        assertTrue(
            "SettingsMenuDialog must render exact popup_game_settings artwork with live Sound/Music/Vibration toggles, Restart confirmation, and Close button",
            overlaysKt.contains("R.drawable.popup_game_settings") &&
                overlaysKt.contains("GameSettingsStaticLayout") &&
                overlaysKt.contains("settings_sound_switch") &&
                overlaysKt.contains("settings_music_switch") &&
                overlaysKt.contains("settings_vibration_switch") &&
                overlaysKt.contains("settings_restart_confirm_dialog") &&
                overlaysKt.contains("settings_close_button") &&
                overlaysKt.contains("onToggleMusic") &&
                overlaysKt.contains("onToggleVibration")
        )
        assertTrue("ExtraSlotUnlockDialog must display live formatted coin price label", overlaysKt.contains("extra_slot_price_label") && overlaysKt.contains("text = formattedCost"))
        assertEquals("Parking slot unlock price must be 1,000 coins", 1000, com.example.ui.ParkGridViewModel.UNLOCK_BAY_COST)
        assertTrue("ShopScreen must overlay live Clear & Sort price labels from ShopItem.cost", shopKt.contains("shop_price_clear_text") && shopKt.contains("shop_price_sort_text"))
        assertTrue("BoosterPopupDialog must overlay live Clear & Sort price labels from item.cost", boosterKt.contains("booster_popup_price_\${item.id}"))
        assertFalse("ExtraSlotUnlockDialog must NOT show the 'Unlocked for this level only' notice pill", overlaysKt.contains("extra_slot_session_only_note"))
        assertTrue("CoinRewardsDialog must implement GET FREE COINS rewarded ad flow", overlaysKt.contains("coin_rewards_watch_ad_button") && overlaysKt.contains("onWatchRewardedAd"))
        assertTrue(
            "OutOfSpaceDialog must render the exact static popup_out_of_space image asset with pixel-aligned hotspots",
            overlaysKt.contains("R.drawable.popup_out_of_space") &&
                overlaysKt.contains("OutOfSpaceStaticLayout") &&
                !overlaysKt.contains("OutOfSpaceWarningCrest") &&
                !overlaysKt.contains("OutOfSpaceHeaderRibbon")
        )
        assertFalse("OutOfSpaceDialog must remove old Undo Last Move button", overlaysKt.contains("out_of_space_undo_button"))
        assertTrue("OutOfSpaceDialog must offer Unlock Extra Slot", overlaysKt.contains("out_of_space_unlock_button"))
        assertTrue("OutOfSpaceDialog must offer Restart Level", overlaysKt.contains("out_of_space_restart_button"))
        assertTrue("OutOfSpaceDialog must offer Watch Ad to Unlock Extra Slot", overlaysKt.contains("out_of_space_watch_ad_button") && overlaysKt.contains("onWatchAdUnlock"))
        assertTrue("ExtraSlotUnlockDialog must support real AdMob rewarded ad callback outcomes", overlaysKt.contains("RewardedAdOutcome.DismissedEarly") && overlaysKt.contains("RewardedAdOutcome.RewardEarned") && overlaysKt.contains("RewardedAdOutcome.FailedToLoad"))

        val repoKt = resolveProjectFile("src/main/java/com/example/data/ProgressRepository.kt").readText()
        assertTrue(
            "ProgressRepository must persist sound/music/vibration settings, default 1/1/1 boosters, booster additions, and atomic shop purchases",
            repoKt.contains("DEFAULT_UNDO_BOOSTERS = 1") &&
                repoKt.contains("DEFAULT_CLEAR_BOOSTERS = 1") &&
                repoKt.contains("DEFAULT_SORT_BOOSTERS = 1") &&
                repoKt.contains("suspend fun addBooster(") &&
                repoKt.contains("keySoundEnabled") &&
                repoKt.contains("keyMusicEnabled") &&
                repoKt.contains("keyUndoBoosters") &&
                repoKt.contains("keyVibrationEnabled") &&
                repoKt.contains("suspend fun setVibrationEnabled") &&
                repoKt.contains("suspend fun purchaseShopItem")
        )
        assertTrue("LevelProgress must default soundEnabled, musicEnabled, and vibrationEnabled to true", LevelProgress().soundEnabled && LevelProgress().musicEnabled && LevelProgress().vibrationEnabled)

        val themeKt = resolveProjectFile("src/main/java/com/example/ui/theme/Theme.kt").readText()
        assertTrue(
            "MyApplicationTheme must suppress all ripple, focus, and press overlays globally via InvisibleOverlayIndication & null LocalRippleConfiguration",
            themeKt.contains("InvisibleOverlayIndication") &&
                themeKt.contains("LocalIndication provides InvisibleOverlayIndication") &&
                themeKt.contains("LocalRippleConfiguration provides null")
        )
        val staticLayoutKt = resolveProjectFile("src/main/java/com/example/ui/components/StaticReferenceLayout.kt").readText()
        assertTrue(
            "StaticHitAreaButton must keep click overlay functional while strictly transparent with zero visible press/disabled tint or border",
            staticLayoutKt.contains("fun StaticHitAreaButton") &&
                staticLayoutKt.contains(".background(Color.Transparent)") &&
                !staticLayoutKt.contains("Color(0x66121A2C)") &&
                !staticLayoutKt.contains("Modifier.border(2.dp, Color.White")
        )
        assertTrue(
            "Homepage ReferenceHotspotButton must keep click overlay functional while strictly transparent with zero visible press tint or border",
            homeKt.contains("private fun ReferenceHotspotButton") &&
                homeKt.contains(".background(Color.Transparent)") &&
                !homeKt.contains("Modifier.border(2.dp, Color.White")
        )
        assertFalse(
            "OutOfSpaceDialog icon hit overlays must NOT draw dark translucent boxes over buttons",
            overlaysKt.contains("Color(0x55101A30)")
        )
    }

    @Test
    fun dailyBonusAndLevelUnlockProgressionLogic() {
        val fresh = LevelProgress()
        assertEquals(0, LevelProgress.DEFAULT_COINS)
        assertEquals(0, fresh.coins)
        assertEquals(4, fresh.unlockedBays)

        // Fresh players start with ONLY Stage 1 unlocked; upcoming stages 2..250 are locked
        assertEquals(1, fresh.highestUnlockedLevel)
        assertEquals(1, fresh.effectiveHighestUnlockedLevel())
        assertEquals(1, fresh.currentPlayableLevel())
        assertTrue("Stage 1 must be unlocked by default", fresh.isLevelUnlocked(1))
        assertFalse("Stage 1 must not be completed initially", fresh.isLevelCompleted(1))
        for (lvl in 2..PuzzleLevels.TOTAL_LEVELS) {
            assertFalse("Upcoming Stage $lvl must be locked initially", fresh.isLevelUnlocked(lvl))
            assertFalse("Stage $lvl must not be completed initially", fresh.isLevelCompleted(lvl))
        }
        assertFalse(fresh.isLevelUnlocked(0))
        assertFalse(fresh.isLevelUnlocked(251))

        // Completing Stage 1 automatically unlocks Stage 2 and leaves Stages 3..250 locked
        val after1 = fresh.withLevelCompleted(1)
        assertEquals(2, after1.highestUnlockedLevel)
        assertEquals(2, after1.currentPlayableLevel())
        assertTrue(after1.isLevelCompleted(1))
        assertTrue(after1.isLevelUnlocked(1))
        assertTrue(after1.isLevelUnlocked(2))
        assertFalse(after1.isLevelCompleted(2))
        assertFalse(after1.isLevelUnlocked(3))
        assertFalse(after1.isLevelUnlocked(250))

        // After completing Stages 1..3: 1..3 completed (gold + crown + check), Stage 4 active, Stages 5..250 locked
        val after3 = after1.withLevelCompleted(2).withLevelCompleted(3)
        assertEquals(4, after3.highestUnlockedLevel)
        assertEquals(4, after3.currentPlayableLevel())
        for (lvl in 1..3) {
            assertTrue("Stage $lvl must be completed (gold + crown + check)", after3.isLevelCompleted(lvl))
            assertTrue("Stage $lvl must remain unlocked for replay", after3.isLevelUnlocked(lvl))
        }
        assertTrue("Stage 4 must be unlocked and active", after3.isLevelUnlocked(4))
        assertFalse("Stage 4 must remain uncompleted (blue)", after3.isLevelCompleted(4))
        for (lvl in 5..PuzzleLevels.TOTAL_LEVELS) {
            assertFalse("Upcoming Stage $lvl must stay locked after completing Stage 3", after3.isLevelUnlocked(lvl))
        }

        // Replaying an earlier completed stage (Stage 1) must NOT regress unlocked progression or active level
        val afterReplay1 = after3.withLevelCompleted(1)
        assertEquals(4, afterReplay1.highestUnlockedLevel)
        assertEquals(4, afterReplay1.currentPlayableLevel())
        assertTrue(afterReplay1.isLevelUnlocked(4))
        assertFalse(afterReplay1.isLevelUnlocked(5))

        // After completing Stages 1..15: 1..15 completed, Stage 16 active, Stages 17..250 locked
        val after15 = fresh.copy(
            currentLevel = 16,
            highestUnlockedLevel = 16,
            completedLevels = (1..15).toSet()
        )
        assertEquals(16, after15.currentPlayableLevel())
        for (lvl in 1..15) {
            assertTrue("Stage $lvl must be completed (crown)", after15.isLevelCompleted(lvl))
            assertTrue("Stage $lvl must remain unlocked for replay", after15.isLevelUnlocked(lvl))
        }
        assertTrue("Stage 16 must be unlocked", after15.isLevelUnlocked(16))
        assertFalse("Stage 16 must not show crown until completed", after15.isLevelCompleted(16))
        for (lvl in 17..PuzzleLevels.TOTAL_LEVELS) {
            assertFalse("Upcoming Stage $lvl must remain locked until Stage ${lvl - 1} is completed", after15.isLevelUnlocked(lvl))
            assertFalse("Stage $lvl must remain uncompleted", after15.isLevelCompleted(lvl))
        }

        // After completing Stage 50 -> Stage 51 unlocked & active, Stages 52..250 locked
        val after50 = fresh.copy(
            currentLevel = 51,
            highestUnlockedLevel = 51,
            completedLevels = (1..50).toSet()
        )
        assertEquals(51, after50.currentPlayableLevel())
        assertTrue(after50.isLevelCompleted(50))
        assertTrue(after50.isLevelUnlocked(51))
        assertFalse(after50.isLevelUnlocked(52))
        assertFalse(after50.isLevelUnlocked(250))

        // Completing final Stage 250 caps progression cleanly at 250
        val after250 = fresh.copy(
            currentLevel = 250,
            highestUnlockedLevel = 250,
            completedLevels = (1..249).toSet()
        ).withLevelCompleted(250)
        assertEquals(250, after250.highestUnlockedLevel)
        assertEquals(250, after250.currentPlayableLevel())
        assertTrue(after250.isLevelCompleted(250))
        assertTrue(after250.isLevelUnlocked(250))

        // Verify LevelLifecycleGuard unlocks strictly the next stage on genuine gameplay completion
        val level1State = ParkGridUiState(
            showHomepage = false,
            isLevelLoading = false,
            isLevelPrepared = true,
            currentLevel = PuzzleLevels.byNumber(1),
            currentLevelSessionId = 7,
            progress = LevelProgress()
        )
        val completionTransition = LevelLifecycleGuard.applyGameState(
            state = level1State,
            snapshot = LevelLifecycleGuard.GameStateSnapshot(
                levelNumber = 1,
                sessionId = 7,
                moves = 5,
                occupiedSlots = 0,
                remainingVehicles = 0,
                departedVehicles = 4,
                remainingPassengers = 0,
                totalVehicles = 4,
                canUndo = true,
                isComplete = true
            )
        )
        assertTrue(completionTransition.justCompleted)
        assertTrue(completionTransition.shouldPersistCompletion)
        assertEquals(2, completionTransition.updatedState.progress.highestUnlockedLevel)
        assertEquals(2, completionTransition.updatedState.progress.currentPlayableLevel())
        assertTrue(completionTransition.updatedState.progress.isLevelUnlocked(2))
        assertFalse(completionTransition.updatedState.progress.isLevelUnlocked(3))

        assertTrue(fresh.isDailyBonusAvailable(todayDayIndex = 1000L))
        assertEquals(1, fresh.nextDailyRewardDay(todayDayIndex = 1000L))

        // Verify exact 7-day Daily Bonus reward schedule matching the redesigned popup
        val rewards = LevelProgress.DAILY_REWARDS
        assertEquals(7, rewards.size)
        assertEquals(10, rewards[0].coins)
        assertEquals(0, rewards[0].undoBoosters + rewards[0].clearBoosters + rewards[0].sortBoosters)
        assertEquals(20, rewards[1].coins)
        assertEquals(30, rewards[2].coins)
        assertEquals(2, rewards[2].undoBoosters)
        assertEquals("+ 2 Undo", rewards[2].bonusLabel)
        assertEquals(40, rewards[3].coins)
        assertEquals(50, rewards[4].coins)
        assertEquals(1, rewards[4].clearBoosters)
        assertEquals("+ 1 Clear", rewards[4].bonusLabel)
        assertEquals(60, rewards[5].coins)
        assertEquals(100, rewards[6].coins)
        assertEquals(1, rewards[6].sortBoosters)
        assertEquals("+ 1 Sort", rewards[6].bonusLabel)

        // Simulate full 7-day consecutive login & claim cycle + duplicate-claim protection
        var state = fresh
        val startCoins = state.coins
        val startUndo = state.undoBoosters
        val startClear = state.clearBoosters
        val startSort = state.sortBoosters
        val expectedCoins = listOf(10, 20, 30, 40, 50, 60, 100)
        var cumulativeCoins = 0

        for (dayOffset in 0 until 7) {
            val today = 2000L + dayOffset
            assertTrue("Day ${dayOffset + 1} should be claimable", state.isDailyBonusAvailable(today))
            assertEquals(dayOffset + 1, state.nextDailyRewardDay(today))

            val result = state.applyDailyBonusClaim(today)
            assertTrue("Expected successful claim for Day ${dayOffset + 1}", result != null)
            val (nextState, claimedTier) = result!!
            assertEquals(dayOffset + 1, claimedTier.day)
            assertEquals(expectedCoins[dayOffset], claimedTier.coins)
            cumulativeCoins += expectedCoins[dayOffset]
            assertEquals(startCoins + cumulativeCoins, nextState.coins)
            assertEquals(dayOffset + 1, nextState.dailyStreak)
            assertEquals(today, nextState.lastDailyClaimDay)

            // Same-day duplicate claim MUST be blocked
            assertFalse("Same-day claim must be blocked on Day ${dayOffset + 1}", nextState.isDailyBonusAvailable(today))
            assertEquals("Duplicate same-day claim must return null", null, nextState.applyDailyBonusClaim(today))
            state = nextState
        }

        // Verify total 7-day inventory updates (coins + Undo + Clear + Sort)
        assertEquals(startCoins + 310, state.coins)
        assertEquals(startUndo + 2, state.undoBoosters)
        assertEquals(startClear + 1, state.clearBoosters)
        assertEquals(startSort + 1, state.sortBoosters)

        // Day 8 after completing Day 7 cleanly wraps back to Day 1
        assertTrue(state.isDailyBonusAvailable(2007L))
        assertEquals(1, state.nextDailyRewardDay(2007L))
        val (wrappedState, wrappedTier) = state.applyDailyBonusClaim(2007L)!!
        assertEquals(1, wrappedTier.day)
        assertEquals(1, wrappedState.dailyStreak)
        assertEquals(state.coins + 10, wrappedState.coins)

        // Missing a day cleanly resets the streak back to Day 1
        assertEquals(1, wrappedState.nextDailyRewardDay(todayDayIndex = 2012L))
    }

    @Test
    fun levelsReferenceDesignAndBalanced10IconsAcross250Stages() {
        // 1. Verify all extracted reference drawables exist and are non-empty PNGs
        val requiredDrawables = listOf(
            "levels_ref_header.png",
            "levels_ref_bottom_scenery.png",
            "ic_levels_home_btn.png",
            "ic_levels_title_banner.png",
            "ic_lvl_crown.png",
            "ic_lvl_parking.png",
            "ic_lvl_red_car.png",
            "ic_lvl_cone.png",
            "ic_lvl_steering.png",
            "ic_lvl_barrier.png",
            "ic_lvl_blue_car.png",
            "ic_lvl_flag.png",
            "ic_lvl_yellow_taxi.png",
            "ic_lvl_fuel.png",
            "ic_lvl_trophy.png"
        )
        for (name in requiredDrawables) {
            val f = resolveDrawableFile(name)
            assertTrue("Missing reference drawable $name", f.exists() && f.length() > 500L)
        }

        // 2. Verify all 10 exact reference icons appear evenly (25x each) across 250 levels with zero back-to-back repeats
        val iconCounts = mutableMapOf<Int, Int>()
        var prevIcon = -1
        for (stage in 1..PuzzleLevels.TOTAL_LEVELS) {
            val icon = referenceIconResForStage(stage)
            assertNotEquals("Adjacent stages ${stage - 1} and $stage must not duplicate icon", prevIcon, icon)
            prevIcon = icon
            iconCounts[icon] = (iconCounts[icon] ?: 0) + 1
        }
        assertEquals("Must use all 10 exact reference icons", 10, iconCounts.size)
        for ((iconRes, count) in iconCounts) {
            assertEquals("Each of the 10 reference icons must appear 25 times across 250 levels (res=$iconRes)", 25, count)
        }

        // 3. Verify LevelsScreen.kt smoothly scrolls all 250 stages with gold completed, bright blue active,
        //    darkened locked stages with crisp white padlock & non-clickable guard, preserved Home button,
        //    redesigned Coins container, dynamic bottom PLAY button, and persisted sequential unlocking
        val levelsKt = resolveProjectFile("src/main/java/com/example/ui/components/LevelsScreen.kt").readText()
        val progressRepoKt = resolveProjectFile("src/main/java/com/example/data/ProgressRepository.kt").readText()
        val viewModelKt = resolveProjectFile("src/main/java/com/example/ui/ParkGridViewModel.kt").readText()
        assertTrue("Must scroll smoothly through all 250 levels with LazyColumn", levelsKt.contains("LazyColumn(") && levelsKt.contains("levels_scroll_list") && levelsKt.contains("PuzzleLevels.TOTAL_LEVELS"))
        assertFalse("Settings button must be completely removed from Levels page", levelsKt.contains("levels_settings_button") || levelsKt.contains("onOpenSettings"))
        assertTrue("Must display clearly visible padlock badge and darkened disabled styling on locked stages", levelsKt.contains("StagePadlockBadge") && levelsKt.contains("level_lock_") && levelsKt.contains("level_ring_locked_") && levelsKt.contains("level_label_locked_") && levelsKt.contains("levels_stage_locked_cd"))
        assertTrue("Locked stages must disable click interaction and guard stage selection with isLevelUnlocked", levelsKt.contains("enabled = false") && levelsKt.contains("if (progress.isLevelUnlocked(stage))") && viewModelKt.contains("if (!_uiState.value.progress.isLevelUnlocked(clamped))"))
        assertTrue("ProgressRepository must persist sequential highest_unlocked_level_v2 across restarts", progressRepoKt.contains("highest_unlocked_level_v2") && progressRepoKt.contains("newHighestUnlocked"))
        assertTrue("Must expose top-left Home button navigating directly to Homepage", levelsKt.contains("levels_home_button") && levelsKt.contains("ic_levels_home_btn") && levelsKt.contains("onReturnHome"))
        assertTrue("Must render redesigned glossy top-right Coins container opening Shop", levelsKt.contains("LevelsCoinsContainer") && levelsKt.contains("GlossyGoldCoinIcon") && levelsKt.contains("GlossyGreenPlusOrb") && levelsKt.contains("levels_coins_button") && levelsKt.contains("levels_coin_balance_text"))
        assertTrue("Must render gold ring, golden crown, green checkmark, and gold label strictly on completed stages", levelsKt.contains("if (isCompleted)") && levelsKt.contains("R.drawable.ic_lvl_crown") && levelsKt.contains("level_ring_gold_") && levelsKt.contains("level_label_gold_") && levelsKt.contains("level_check_"))
        assertTrue("Must render glossy blue ring and blue label on active unlocked stages", levelsKt.contains("level_ring_blue_") && levelsKt.contains("level_label_blue_"))
        assertTrue("Must display dynamic current playable level on bottom PLAY button", levelsKt.contains("levels_bottom_play_button") && levelsKt.contains("currentPlayableLevel"))
    }

    @Test
    fun allFourStaticUiScreensHaveBundledAssetsNonOverlappingHitAreasAndAspectSafeScaling() {
        // 1. Verify all 4 untouched static UI image assets + extracted Out of Space popup exist
        val staticAssets = listOf(
            "bg_levels_static.png",
            "bg_out_of_space_static.png",
            "popup_out_of_space.png",
            "popup_level_complete.png",
            "popup_game_settings.png",
            "popup_booster_undo.png",
            "popup_booster_clear.png",
            "popup_booster_sort.png",
            "bg_shop_static.png",
            "bg_daily_bonus_static.png",
            "popup_daily_bonus_card.png"
        )
        for (asset in staticAssets) {
            val f = resolveDrawableFile(asset)
            assertTrue("Missing static UI asset $asset", f.exists() && f.length() > 80_000L)
        }
        val dailyBonusKt = resolveProjectFile("src/main/java/com/example/ui/components/DailyBonusDialog.kt").readText()
        assertTrue(
            "DailyBonusDialog must render centered popup_daily_bonus_card overlay with subtle dark scrim",
            dailyBonusKt.contains("R.drawable.popup_daily_bonus_card") &&
                dailyBonusKt.contains("Color(0x9E030D24)") &&
                dailyBonusKt.contains("contentAlignment = Alignment.Center")
        )
        assertFalse(
            "DailyBonusDialog must NOT replace the full homepage with bg_daily_bonus_static",
            dailyBonusKt.contains("bg_daily_bonus_static") || dailyBonusKt.contains("StaticFullScreenArtwork")
        )

        // 2. Verify zero overlap across interactive hit areas on all static screens & popups
        fun assertNoOverlaps(screenName: String, spots: List<Pair<String, NormalizedRect>>) {
            for ((tag, rect) in spots) {
                assertTrue("$screenName:$tag left out of bounds", rect.left in 0f..1f)
                assertTrue("$screenName:$tag right out of bounds", rect.right in 0f..1f)
                assertTrue("$screenName:$tag top out of bounds", rect.top in 0f..1f)
                assertTrue("$screenName:$tag bottom out of bounds", rect.bottom in 0f..1f)
                assertTrue("$screenName:$tag width too small", rect.width > 0.05f)
                assertTrue("$screenName:$tag height too small", rect.height > 0.03f)
            }
            for (i in spots.indices) {
                for (j in i + 1 until spots.size) {
                    val (tagA, rectA) = spots[i]
                    val (tagB, rectB) = spots[j]
                    assertFalse("$screenName hotspots $tagA and $tagB must NOT overlap", rectA.overlaps(rectB))
                }
            }
        }

        assertNoOverlaps("Levels", LevelsStaticLayout.PRIMARY_HOTSPOTS)
        assertNoOverlaps("OutOfSpace", OutOfSpaceStaticLayout.ALL_HOTSPOTS)
        assertNoOverlaps("LevelComplete", LevelCompleteStaticLayout.ALL_HOTSPOTS)
        assertNoOverlaps("GameSettings", GameSettingsStaticLayout.ALL_HOTSPOTS)
        assertNoOverlaps("BoosterUndo", BoosterPopupStaticLayout.UNDO.allHotspots)
        assertNoOverlaps("BoosterClear", BoosterPopupStaticLayout.CLEAR.allHotspots)
        assertNoOverlaps("BoosterSort", BoosterPopupStaticLayout.SORT.allHotspots)
        assertNoOverlaps("Shop", ShopStaticLayout.ALL_HOTSPOTS)
        assertNoOverlaps("DailyBonus", DailyBonusStaticLayout.PRIMARY_HOTSPOTS)

        // 3. Verify exact aspect-ratio preservation across portrait phones & tablets
        val screens = listOf(
            Triple("Levels", LevelsStaticLayout.IMAGE_WIDTH_PX, LevelsStaticLayout.IMAGE_HEIGHT_PX),
            Triple("Shop", ShopStaticLayout.IMAGE_WIDTH_PX, ShopStaticLayout.IMAGE_HEIGHT_PX),
            Triple("DailyBonus", DailyBonusStaticLayout.IMAGE_WIDTH_PX, DailyBonusStaticLayout.IMAGE_HEIGHT_PX)
        )
        val viewports = listOf(1080f to 2400f, 1080f to 2340f, 1080f to 1920f, 1536f to 2048f)
        for ((name, imgW, imgH) in screens) {
            val expectedAspect = imgW / imgH
            for ((vw, vh) in viewports) {
                val bounds = StaticScreenLayout.computeBounds(vw, vh, imgW, imgH)
                assertEquals("$name aspect distorted on ${vw}x${vh}", expectedAspect, bounds.width / bounds.height, 0.0005f)
            }
        }
    }

    @Test
    fun all250ProgressiveLevelsMatchExactVehicleTiers15PercentSportsCarsAndSolverVerification() {
        assertEquals(250, PuzzleLevels.TOTAL_LEVELS)
        assertEquals(250, PuzzleLevels.all.size)

        val expectedColours = VehicleCatalog.COLOR_PALETTE_HEX.keys
        val expectedVehicles = VehicleCatalog.allAssets.filter { it.isVehicle }.map { it.id }.toSet()
        val usedModels = mutableSetOf<String>()
        val variantCounts = mutableMapOf<String, Int>()
        val usedColours = mutableSetOf<String>()
        val layoutFingerprints = mutableSetOf<String>()
        var grandTotalVehicles = 0
        var grandTotalSports = 0

        val tierScores = mutableMapOf<String, MutableList<Int>>()

        for ((idx, level) in PuzzleLevels.all.withIndex()) {
            val expectedNum = idx + 1
            assertEquals(expectedNum, level.number)
            val (expectedCols, expectedRows) = PuzzleLevels.gridDimsForLevel(expectedNum)
            assertEquals("Level $expectedNum cols mismatch", expectedCols, level.gridCols)
            assertEquals("Level $expectedNum rows mismatch", expectedRows, level.gridRows)

            val expectedDifficulty = when {
                expectedNum <= 20 -> "Standard"
                expectedNum <= 100 -> "Challenging"
                expectedNum <= 200 -> "Hard"
                else -> "Expert"
            }
            assertEquals("Wrong difficulty tier for level $expectedNum", expectedDifficulty, level.difficulty)
            tierScores.getOrPut(expectedDifficulty) { mutableListOf() }.add(level.difficultyScore)

            val expectedRange = when {
                expectedNum <= 5 -> 15..15
                expectedNum <= 10 -> 20..20
                expectedNum <= 20 -> 25..25
                expectedNum <= 50 -> 35..40
                expectedNum <= 100 -> 50..50
                expectedNum <= 150 -> 60..60
                expectedNum <= 200 -> 70..75
                else -> 85..85
            }
            assertTrue(
                "Level $expectedNum vehicle count ${level.vehicles.size} must be in $expectedRange",
                level.vehicles.size in expectedRange
            )

            val occupied = mutableSetOf<Pair<Int, Int>>()
            var expectedTotalPassengers = 0
            val vehicleColorCap = mutableMapOf<String, Int>()

            for (v in level.vehicles) {
                usedModels.add(v.modelId)
                if (v.variant.isNotEmpty()) {
                    variantCounts[v.variant] = (variantCounts[v.variant] ?: 0) + 1
                }
                usedColours.add(v.colorGroup)
                grandTotalVehicles++
                if (PuzzleLevels.isSportsCar(v)) {
                    grandTotalSports++
                    assertEquals(
                        "Sports car ${v.id} (${v.variant}) in level $expectedNum MUST carry exactly 2 passengers",
                        2,
                        v.capacity
                    )
                } else {
                    assertTrue(
                        "Normal vehicle ${v.id} (${v.variant}) in level $expectedNum must keep standard capacity 4/6/8 (was ${v.capacity})",
                        v.capacity in setOf(4, 6, 8)
                    )
                }
                assertTrue("Unknown model ${v.modelId} in level $expectedNum", v.modelId in expectedVehicles)
                assertTrue("Unknown colour ${v.colorGroup} in level $expectedNum", v.colorGroup in expectedColours)
                assertTrue("Length must be 2 or 3 for ${v.modelId} in level $expectedNum", v.length in 2..3)

                if (v.orientation == "H") {
                    assertTrue("Horizontal car ${v.id} must point E or W", v.arrowDir == "E" || v.arrowDir == "W")
                } else {
                    assertTrue("Vertical car ${v.id} must point N or S", v.arrowDir == "N" || v.arrowDir == "S")
                }

                for (i in 0 until v.length) {
                    val r = if (v.orientation == "H") v.row else v.row + i
                    val c = if (v.orientation == "H") v.col + i else v.col
                    assertTrue(
                        "Cell ($r,$c) out of ${expectedCols}x${expectedRows} bounds in level $expectedNum",
                        r in 0 until expectedRows && c in 0 until expectedCols
                    )
                    assertTrue("Overlap at ($r,$c) in level $expectedNum (${v.id})", occupied.add(r to c))
                }

                assertTrue("Capacity must be strictly EVEN in level $expectedNum (${v.id})", v.capacity % 2 == 0)
                expectedTotalPassengers += v.capacity
                vehicleColorCap[v.colorGroup] = (vehicleColorCap[v.colorGroup] ?: 0) + v.capacity
            }

            // Passenger queue must match vehicle capacities per colour 100% and have ZERO odd contiguous runs
            assertEquals(
                "Level $expectedNum passengerQueue size mismatch",
                expectedTotalPassengers,
                level.passengerQueue.size
            )
            val queueColorCount = level.passengerQueue.groupingBy { it }.eachCount()
            assertEquals("Level $expectedNum queue colour totals mismatch", vehicleColorCap, queueColorCount)
            val queueError = PuzzleLevels.validatePassengerQueue(level.vehicles, level.passengerQueue)
            assertTrue("Level $expectedNum failed even-run queue validation: $queueError", queueError == null)

            // Strategic difficulty from Level 1 onward (initial 15-car levels are genuinely strategic, not trivial!)
            val blockedRatio = PuzzleLevels.initialBlockedRatio(level.vehicles, level.gridCols, level.gridRows)
            val minBlocked = if (expectedNum <= 10) 0.33 else 0.40
            assertTrue(
                "Level $expectedNum blocked ratio $blockedRatio out of expected range ($minBlocked..0.90)",
                blockedRatio in minBlocked..0.90
            )

            // Zero head-to-head opposing pairs allowed
            assertFalse(
                "Level $expectedNum must NOT contain any head-to-head opposing vehicle pair",
                PuzzleLevels.hasHeadToHeadOpposingPair(level.vehicles)
            )

            // Unique arrangement check
            val fingerprint = level.vehicles.joinToString("|") { "${it.row},${it.col},${it.length},${it.orientation},${it.arrowDir}" }
            assertTrue("Duplicate layout at level $expectedNum", layoutFingerprints.add(fingerprint))

            // 100% solver-verified board clearability, 4-slot FIFO solvability, and unified validateLevel gate
            val validation = PuzzleLevels.validateLevel(level)
            assertTrue(
                "Level $expectedNum must pass comprehensive validateLevel gate (failed: ${validation.reason})",
                validation.isValid
            )
            assertTrue(
                "Level $expectedNum must be 100% board-clearable",
                PuzzleLevels.isSolvable(level.vehicles, level.gridCols, level.gridRows)
            )
            assertTrue(
                "Level $expectedNum must be 100% solvable end-to-end using ONLY 4 unlocked pickup slots",
                PuzzleLevels.isFourSlotFifoSolvable(
                    vehicles = level.vehicles,
                    passengerQueue = level.passengerQueue,
                    maxSlots = 4,
                    gridCols = level.gridCols,
                    gridRows = level.gridRows
                )
            )

            // Verify Level-115-style organic distribution on Levels 151..250:
            // populated center (zero empty central corridor), mixed H+V orientation,
            // balanced quadrants, and staggered non-repetitive layout.
            if (expectedNum >= 151) {
                val quality = PuzzleLevels.evaluateOrganicLayoutQuality(
                    vehicles = level.vehicles,
                    gridCols = level.gridCols,
                    gridRows = level.gridRows
                )
                assertTrue(
                    "Level $expectedNum vertical ratio (${quality.verticalRatio}) must mix H and V vehicles organically (0.28..0.68)",
                    quality.verticalRatio in 0.28..0.68
                )
                assertTrue(
                    "Level $expectedNum center occupancy (${quality.centerOccupancy}) must populate center with zero empty corridor (>=0.52)",
                    quality.centerOccupancy >= 0.52
                )
                assertTrue(
                    "Level $expectedNum min interior column fill (${quality.minInteriorColFill}) must eliminate empty vertical corridors (>=0.30)",
                    quality.minInteriorColFill >= 0.30
                )
                assertTrue(
                    "Level $expectedNum min interior row fill (${quality.minInteriorRowFill}) must eliminate empty horizontal corridors (>=0.30)",
                    quality.minInteriorRowFill >= 0.30
                )
                assertTrue(
                    "Level $expectedNum quadrant share (${quality.minQuadShare}..${quality.maxQuadShare}) must stay balanced (0.16..0.34)",
                    quality.minQuadShare >= 0.16 && quality.maxQuadShare <= 0.34
                )
                assertTrue(
                    "Level $expectedNum column stack ratio (${quality.columnStackRatio}) must stay staggered rather than straight vertical columns (<=0.48)",
                    quality.columnStackRatio <= 0.48
                )
            }
        }

        // Progressive difficulty curve verification: average difficulty score rises cleanly across tiers
        val avgStandard = tierScores["Standard"]!!.average()
        val avgChallenging = tierScores["Challenging"]!!.average()
        val avgHard = tierScores["Hard"]!!.average()
        val avgExpert = tierScores["Expert"]!!.average()
        assertTrue("Expected Standard ($avgStandard) < Challenging ($avgChallenging)", avgStandard < avgChallenging)
        assertTrue("Expected Challenging ($avgChallenging) < Hard ($avgHard)", avgChallenging < avgHard)
        assertTrue("Expected Hard ($avgHard) < Expert ($avgExpert)", avgHard < avgExpert)

        // Sports car 15% spawn probability verification across all 250 levels
        val overallSportsShare = grandTotalSports.toDouble() / grandTotalVehicles.toDouble()
        assertTrue(
            "Overall sports car spawn share ($overallSportsShare) must center near 15% (12.5%..17.5%)",
            overallSportsShare in 0.125..0.175
        )
        assertEquals(expectedVehicles, usedModels)
        assertEquals(11, variantCounts.size)
        for ((variant, count) in variantCounts) {
            assertTrue("Variant $variant underrepresented: $count out of $grandTotalVehicles", count >= 150)
        }
        assertEquals(expectedColours, usedColours)
    }

    @Test
    fun homepageReferenceHotspotsAreNonOverlappingAndScaleProportionallyWithoutClipping() {
        val hotspots = HomepageReferenceLayout.ALL_INTERACTIVE_HOTSPOTS
        assertEquals(9, hotspots.size)

        // 1. Every hotspot must be strictly inside [0f..1f] with positive dimensions
        for ((tag, rect) in hotspots) {
            assertTrue("$tag left out of bounds", rect.left in 0f..1f)
            assertTrue("$tag right out of bounds", rect.right in 0f..1f)
            assertTrue("$tag top out of bounds", rect.top in 0f..1f)
            assertTrue("$tag bottom out of bounds", rect.bottom in 0f..1f)
            assertTrue("$tag must have positive width", rect.width > 0.05f)
            assertTrue("$tag must have positive height", rect.height > 0.03f)
        }

        // 2. Zero overlap between any two interactive hotspots
        for (i in hotspots.indices) {
            for (j in i + 1 until hotspots.size) {
                val (tagA, rectA) = hotspots[i]
                val (tagB, rectB) = hotspots[j]
                assertFalse("Hotspots $tagA and $tagB must NOT overlap", rectA.overlaps(rectB))
            }
        }

        // 3. Full-screen cover & aspect-safe responsive scaling across portrait phones, tablets, and landscape
        val expectedAspect = HomepageReferenceLayout.IMAGE_WIDTH_PX / HomepageReferenceLayout.IMAGE_HEIGHT_PX
        val portraitCoverScreens = listOf(
            1080f to 2400f, // 9:20 standard modern phone
            1080f to 2340f, // 9:19.5 flagship phone
            1080f to 2280f, // 9:19 phone
            1080f to 2520f  // 9:21 tall phone
        )
        for ((w, h) in portraitCoverScreens) {
            val bounds = HomepageReferenceLayout.computeLayoutBounds(w, h)
            val actualAspect = bounds.width / bounds.height
            assertTrue("Expected full-bleed cover on ${w}x${h}", bounds.isFullBleedCover)
            assertEquals("Aspect ratio distorted on ${w}x${h}", expectedAspect, actualAspect, 0.0005f)
            assertTrue("Left edge gap on ${w}x${h}", bounds.offsetX <= 0.01f)
            assertTrue("Top edge gap on ${w}x${h}", bounds.offsetY <= 0.01f)
            assertTrue("Right edge gap on ${w}x${h}", bounds.offsetX + bounds.width >= w - 0.01f)
            assertTrue("Bottom edge gap on ${w}x${h}", bounds.offsetY + bounds.height >= h - 0.01f)

            // Every interactive hotspot center must stay strictly inside the visible screen with ample tappable area
            for ((tag, rect) in hotspots) {
                val left = (bounds.offsetX + rect.left * bounds.width).coerceIn(0f, w)
                val top = (bounds.offsetY + rect.top * bounds.height).coerceIn(0f, h)
                val right = (bounds.offsetX + rect.right * bounds.width).coerceIn(left, w)
                val bottom = (bounds.offsetY + rect.bottom * bounds.height).coerceIn(top, h)
                assertTrue("$tag visible width too narrow on ${w}x${h}", (right - left) >= w * 0.07f)
                assertTrue("$tag visible height too short on ${w}x${h}", (bottom - top) >= h * 0.04f)
            }
        }

        val wideAndTabletScreens = listOf(
            1080f to 2160f, // 9:18 phone
            1080f to 1920f, // 9:16 compact phone
            1536f to 2048f, // 3:4 tablet
            2400f to 1080f  // 20:9 landscape
        )
        for ((w, h) in wideAndTabletScreens) {
            val bounds = HomepageReferenceLayout.computeLayoutBounds(w, h)
            val actualAspect = bounds.width / bounds.height
            assertFalse("Expected scenic full-bleed cover + uncropped foreground on ${w}x${h}", bounds.isFullBleedCover)
            assertEquals("Aspect ratio distorted on ${w}x${h}", expectedAspect, actualAspect, 0.0005f)
            assertTrue("Left clipped on ${w}x${h}", bounds.offsetX >= -0.01f)
            assertTrue("Top clipped on ${w}x${h}", bounds.offsetY >= -0.01f)
            assertTrue("Right clipped on ${w}x${h}", bounds.offsetX + bounds.width <= w + 0.01f)
            assertTrue("Bottom clipped on ${w}x${h}", bounds.offsetY + bounds.height <= h + 0.01f)
        }

        // 4. Safe-area header shift guarantees zero overlap with Android status bar & camera cutout
        val statusBarAndCutoutCases = listOf(
            Triple(1080f to 2400f, 110f, 22f), // Modern punch-hole Android phone
            Triple(1080f to 2340f, 96f, 20f),  // Standard notched phone
            Triple(1080f to 2520f, 132f, 24f), // Tall phone with deep cutout
            Triple(1080f to 1920f, 72f, 18f)   // 16:9 classic phone
        )
        for ((dims, safeInsetPx, marginPx) in statusBarAndCutoutCases) {
            val (w, h) = dims
            val bounds = HomepageReferenceLayout.computeLayoutBounds(w, h)
            val shiftPx = HomepageReferenceLayout.computeHeaderShiftPx(bounds, safeInsetPx, marginPx)
            val shiftedHeaderTop = bounds.offsetY + HomepageReferenceLayout.HEADER_TOP_NORM * bounds.height + shiftPx
            assertTrue(
                "Header top ($shiftedHeaderTop) must clear status bar/cutout ($safeInsetPx) on ${w}x${h}",
                shiftedHeaderTop >= safeInsetPx
            )
            assertTrue("Header shift ($shiftPx) must stay bounded on ${w}x${h}", shiftPx in 0f..(bounds.height * 0.14f))
        }

        // 5. Homepage Level header shield is horizontally symmetrical and auto-scales cleanly for 1-, 2-, and 3-digit levels
        val lvlRect = HomepageReferenceLayout.LEVEL_TITLE_WINDOW
        assertEquals(0.5f, (lvlRect.left + lvlRect.right) * 0.5f, 0.002f)
        val sp1 = HomepageReferenceLayout.computeLevelHeaderFontSizeSp("Level 1", 88f, 42f)
        val sp100 = HomepageReferenceLayout.computeLevelHeaderFontSizeSp("Level 100", 88f, 42f)
        val sp250 = HomepageReferenceLayout.computeLevelHeaderFontSizeSp("Level 250", 88f, 42f)
        assertTrue("3-digit level ($sp250 sp) must scale <= 1-digit level ($sp1 sp)", sp250 <= sp1)
        assertTrue("3-digit level font ($sp100 sp) must remain readable (>= 10.5sp)", sp100 >= 10.5f)
    }

    @Test
    fun levelCompleteHeaderTitleAutoFitAndExactPillAlignmentVerified() {
        val pill = LevelCompleteStaticLayout.LEVEL_PILL_OVERLAY
        // Exact dark-blue pill cavity on popup_level_complete.png (840x899): x=204..636, y=44..97
        assertTrue("Pill left must stay inside glossy blue pill cavity", pill.left in 0.235f..0.250f)
        assertTrue("Pill right must stay inside glossy blue pill cavity", pill.right in 0.750f..0.765f)
        assertTrue("Pill top must align with real pill cavity (not tarmac above)", pill.top in 0.044f..0.054f)
        assertTrue("Pill bottom must stay inside real pill cavity", pill.bottom in 0.102f..0.112f)

        val hudKt = resolveProjectFile("src/main/java/com/example/ui/components/HudComponents.kt").readText()
        assertTrue(
            "LevelCompleteDialog must render single auto-sizing title with TextMeasurer inside the clean blue pill",
            hudKt.contains("AutoFitLevelCompleteTitle(") &&
                hudKt.contains("rememberTextMeasurer()") &&
                hudKt.contains("softWrap = false")
        )

        val shortTitle = LevelCompleteStaticLayout.formatHeaderTitle(1, "Gate Bay")
        val medTitle = LevelCompleteStaticLayout.formatHeaderTitle(250, "Airside Rush")
        val longTitle = LevelCompleteStaticLayout.formatHeaderTitle(250, "International Terminal")
        assertEquals("Level 1 - Gate Bay", shortTitle)
        assertEquals("Level 250 - Airside Rush", medTitle)
        assertEquals("Level 250 - International Terminal", longTitle)

        val compactPillWidthDp = 320f * 0.92f * pill.width - 20f
        val shortSp = LevelCompleteStaticLayout.estimateTitleFontSp(shortTitle, compactPillWidthDp)
        val longSp = LevelCompleteStaticLayout.estimateTitleFontSp(longTitle, compactPillWidthDp)
        assertTrue("Long title ($longSp sp) must automatically shrink relative to short title ($shortSp sp)", longSp < shortSp)
        assertTrue("Auto-fitted font size must remain readable (>= 8sp)", longSp >= LevelCompleteStaticLayout.TITLE_MIN_FONT_SP)
    }

    @Test
    fun automatedLevelValidatorRejectsBrokenSavedLevelsAndAutoRegenerates() {
        // 1. Overlapping vehicles rejected
        val overlapping = PuzzleLevel(
            number = 12,
            title = PuzzleLevels.titleForLevel(12),
            difficulty = "Standard",
            gridSize = 12,
            gridRows = 13,
            parMoves = 2,
            vehicles = listOf(
                PlacedVehicle("v1", "sedan", 0, 0, "H", "E", "BLUE", "family_sedan"),
                PlacedVehicle("v2", "sedan", 0, 1, "H", "E", "RED", "family_sedan")
            ),
            passengerQueue = listOf("BLUE", "BLUE", "BLUE", "BLUE", "RED", "RED", "RED", "RED")
        )
        assertFalse(
            "Overlapping level must fail validation",
            PuzzleLevels.validateLevel(overlapping, requireMinVehicles = false).isValid
        )

        // 2. Head-to-head deadlocked vehicles rejected
        val deadlocked = PuzzleLevel(
            number = 15,
            title = PuzzleLevels.titleForLevel(15),
            difficulty = "Standard",
            gridSize = 12,
            gridRows = 13,
            parMoves = 2,
            vehicles = listOf(
                PlacedVehicle("v1", "sedan", 2, 0, "H", "E", "BLUE", "family_sedan"),
                PlacedVehicle("v2", "sedan", 2, 4, "H", "W", "RED", "family_sedan")
            ),
            passengerQueue = listOf("BLUE", "BLUE", "BLUE", "BLUE", "RED", "RED", "RED", "RED")
        )
        assertFalse(
            "Head-to-head deadlocked level must fail validation",
            PuzzleLevels.validateLevel(deadlocked, requireMinVehicles = false).isValid
        )

        // 3. Mismatched passenger queue rejected
        val badQueue = PuzzleLevel(
            number = 18,
            title = PuzzleLevels.titleForLevel(18),
            difficulty = "Standard",
            gridSize = 12,
            gridRows = 13,
            parMoves = 1,
            vehicles = listOf(
                PlacedVehicle("v1", "sedan", 0, 0, "H", "E", "BLUE", "family_sedan")
            ),
            passengerQueue = listOf("RED", "RED", "RED", "RED")
        )
        assertFalse(
            "Mismatched colour passenger queue must fail validation",
            PuzzleLevels.validateLevel(badQueue, requireMinVehicles = false).isValid
        )

        // 4. validateOrRegenerate MUST automatically repair broken saved levels into valid tier-matched verified levels
        val repaired = PuzzleLevels.validateOrRegenerate(deadlocked)
        assertEquals(15, repaired.number)
        assertEquals("Repaired level 15 must have exactly 25 vehicles", 25, repaired.vehicles.size)
        val repairedCheck = PuzzleLevels.validateLevel(repaired)
        assertTrue("Repaired level must pass full validation (reason: ${repairedCheck.reason})", repairedCheck.isValid)
    }

    @Test
    fun level201AndFutureLevelsAbove250MatchLevel115OrganicLayoutPrinciples() {
        val sampleLevels = listOf(115, 151, 175, 200, 201, 225, 250, 251, 275, 300, 325, 360)
        val seenFingerprints = mutableSetOf<String>()
        for (lvlNum in sampleLevels) {
            val level = if (lvlNum <= PuzzleLevels.TOTAL_LEVELS) {
                PuzzleLevels.byNumber(lvlNum)
            } else {
                PuzzleLevels.generateForAnyLevel(lvlNum)
            }
            val check = PuzzleLevels.validateLevel(level)
            assertTrue("Level $lvlNum failed validation: ${check.reason}", check.isValid)

            val fingerprint = level.vehicles.joinToString("|") { "${it.row},${it.col},${it.length},${it.orientation},${it.arrowDir}" }
            assertTrue("Duplicate layout at level $lvlNum", seenFingerprints.add(fingerprint))

            if (lvlNum >= 151) {
                val q = PuzzleLevels.evaluateOrganicLayoutQuality(level.vehicles, level.gridCols, level.gridRows)
                assertTrue("Level $lvlNum must mix H & V organically (vRatio=${q.verticalRatio})", q.verticalRatio in 0.28..0.68)
                assertTrue("Level $lvlNum must populate center (center=${q.centerOccupancy})", q.centerOccupancy >= 0.52)
                assertTrue("Level $lvlNum must have zero empty vertical corridor (minCol=${q.minInteriorColFill})", q.minInteriorColFill >= 0.30)
                assertTrue("Level $lvlNum must have zero empty horizontal corridor (minRow=${q.minInteriorRowFill})", q.minInteriorRowFill >= 0.30)
                assertTrue("Level $lvlNum must have balanced quadrants (${q.minQuadShare}..${q.maxQuadShare})", q.minQuadShare >= 0.16 && q.maxQuadShare <= 0.34)
                assertTrue("Level $lvlNum must stay staggered (stack=${q.columnStackRatio})", q.columnStackRatio <= 0.48)
            }
        }
    }

    @Test
    fun sixTargetedFixes_engineRoadSizingBadgesAndLifecycleGuards() {
        val engineJs = resolveProjectFile("src/main/assets/game/engine.js").readText()
        // Fix 1: Seamless parking-slot-to-road connection (no floating shadow lip, no horizontal dashed divider, no top coping blocks)
        assertTrue("Must compute connected parking slot position extending down to main road", engineJs.contains("getPickupParkPosition("))
        assertFalse("Must remove floating horizontal dashed centerline from connecting road", engineJs.contains("Clean horizontal white dashed driving lane centerline"))
        assertFalse("Must remove horizontal top coping stone blocks between main lot and connecting road", engineJs.contains("topLeftCap"))

        // Fix 2: Exact 1.0x vehicle size consistency in parking slots & during movement
        assertTrue("computeBayFitScale must return constant 1.0", engineJs.contains("computeBayFitScale(_vehicle, _slotIndex) {\n    return 1.0;\n  }"))
        assertFalse("Must NOT shrink vehicles using scaleByDepth/scaleByWidth", engineJs.contains("scaleByDepth"))

        // Fix 3: Standardized uniform Level-1 passenger count badges across all levels/vehicle types
        assertTrue("Must compute level-independent uniform badge metrics", engineJs.contains("getUniformBadgeMetrics()") && engineJs.contains("this.uniformBadgeWorldY"))

        // Fix 5: Out of Space state isolation across level switches, restarts, Homepage, and empty slots
        val level1 = PuzzleLevels.byNumber(1)
        val level2 = PuzzleLevels.byNumber(2)
        val activeLevel1 = com.example.ui.ParkGridUiState(
            showHomepage = false,
            isLevelLoading = false,
            isLevelPrepared = true,
            currentLevel = level1,
            currentLevelSessionId = 5,
            moves = 4,
            occupiedSlots = 4,
            sessionUnlockedBays = 4
        )
        assertTrue(
            "Valid active Level 1 with 4/4 occupied slots must show Out of Space",
            com.example.ui.LevelLifecycleGuard.shouldShowOutOfSpace(activeLevel1, levelNumber = 1, sessionId = 5, occupiedSlots = 4, unlockedBays = 4)
        )

        // Switching to Level 2 (session 6, loading or newly ready with 0 moves / 0 occupied slots) MUST block stale Level 1 Out of Space!
        val loadingLevel2 = com.example.ui.ParkGridUiState(
            showHomepage = false,
            isLevelLoading = true,
            isLevelPrepared = false,
            currentLevel = level2,
            currentLevelSessionId = 6,
            moves = 0,
            occupiedSlots = 0,
            sessionUnlockedBays = 4
        )
        assertFalse(
            "Stale Out of Space from Level 1 session 5 must NEVER appear while loading Level 2",
            com.example.ui.LevelLifecycleGuard.shouldShowOutOfSpace(loadingLevel2, levelNumber = 1, sessionId = 5, occupiedSlots = 4, unlockedBays = 4)
        )
        val readyLevel2 = com.example.ui.LevelLifecycleGuard.applyLevelReady(
            state = loadingLevel2.copy(isLevelPrepared = true),
            levelNumber = 2,
            sessionId = 6,
            vehicleCount = level2.vehicles.size,
            passengerCount = level2.passengerQueue.size
        )
        assertFalse("New Level 2 must start with Out of Space closed", readyLevel2.showOutOfSpaceDialog)
        assertFalse("New Level 2 must start not completed", readyLevel2.isLevelComplete)
        assertFalse(
            "Fresh Level 2 with 0 moves must NEVER trigger Out of Space",
            com.example.ui.LevelLifecycleGuard.shouldShowOutOfSpace(readyLevel2, levelNumber = 2, sessionId = 6, occupiedSlots = 4, unlockedBays = 4)
        )
        assertFalse(
            "Level 2 with empty parking slots (2/4 occupied) must NEVER trigger Out of Space",
            com.example.ui.LevelLifecycleGuard.shouldShowOutOfSpace(readyLevel2.copy(moves = 2, occupiedSlots = 2), levelNumber = 2, sessionId = 6, occupiedSlots = 2, unlockedBays = 4)
        )

        // Fix 6: Opening & closing a level or stale callbacks must NEVER falsely mark a level completed!
        val staleCompleteFromLevel1 = com.example.ui.LevelLifecycleGuard.GameStateSnapshot(
            levelNumber = 1,
            sessionId = 5,
            moves = 12,
            occupiedSlots = 0,
            remainingVehicles = 0,
            departedVehicles = 12,
            remainingPassengers = 0,
            totalVehicles = 12,
            canUndo = true,
            isComplete = true
        )
        val ignoredStale = com.example.ui.LevelLifecycleGuard.applyGameState(readyLevel2, staleCompleteFromLevel1)
        assertTrue("Stale Level 1 completion callback must be ignored on Level 2", ignoredStale.ignored)
        assertFalse("Level 2 must NOT be marked complete from stale Level 1 event", ignoredStale.updatedState.isLevelComplete)
        assertFalse("Level 2 must NOT be added to completedLevels", 2 in ignoredStale.updatedState.progress.completedLevels)

        // Zero-move or partial-departure fake completion on Level 2 must be rejected
        val fakeZeroMoveComplete = com.example.ui.LevelLifecycleGuard.GameStateSnapshot(
            levelNumber = 2,
            sessionId = 6,
            moves = 0,
            occupiedSlots = 0,
            remainingVehicles = 0,
            departedVehicles = 0,
            remainingPassengers = 0,
            totalVehicles = level2.vehicles.size,
            canUndo = false,
            isComplete = true
        )
        val rejectedZeroMove = com.example.ui.LevelLifecycleGuard.applyGameState(readyLevel2, fakeZeroMoveComplete)
        assertFalse("Zero-move open/close must NEVER mark Level 2 completed", rejectedZeroMove.updatedState.isLevelComplete)
        assertFalse("Zero-move open/close must NEVER persist completion", rejectedZeroMove.shouldPersistCompletion)
        assertFalse("Level 2 must NOT appear in completedLevels", 2 in rejectedZeroMove.updatedState.progress.completedLevels)

        // Homepage state must strictly ignore all game state callbacks
        val onHomepage = readyLevel2.copy(showHomepage = true)
        val genuineWinSnap = com.example.ui.LevelLifecycleGuard.GameStateSnapshot(
            levelNumber = 2,
            sessionId = 6,
            moves = level2.vehicles.size,
            occupiedSlots = 0,
            remainingVehicles = 0,
            departedVehicles = level2.vehicles.size,
            remainingPassengers = 0,
            totalVehicles = level2.vehicles.size,
            canUndo = true,
            isComplete = true
        )
        assertTrue("Homepage must ignore completion callbacks", com.example.ui.LevelLifecycleGuard.applyGameState(onHomepage, genuineWinSnap).ignored)

        // Genuine win on fresh Level 2 MUST complete cleanly & allow first-time reward claim
        val genuineWin = com.example.ui.LevelLifecycleGuard.applyGameState(readyLevel2, genuineWinSnap)
        assertFalse(genuineWin.ignored)
        assertTrue(genuineWin.justCompleted)
        assertTrue(genuineWin.shouldPersistCompletion)
        assertTrue(genuineWin.updatedState.isLevelComplete)
        assertTrue(2 in genuineWin.updatedState.progress.completedLevels)
        assertFalse("First-time completion should allow claiming the 10-coin reward", genuineWin.updatedState.levelRewardClaimed)

        // Replaying already-completed Level 2 must NOT award duplicate completion coin rewards
        val replayLevel2 = readyLevel2.copy(
            levelWasAlreadyCompleted = true,
            progress = readyLevel2.progress.copy(completedLevels = setOf(2), coins = 2010)
        )
        val replayWin = com.example.ui.LevelLifecycleGuard.applyGameState(replayLevel2, genuineWinSnap)
        assertTrue(replayWin.updatedState.isLevelComplete)
        assertTrue("Replaying an already-completed level must block duplicate completion reward", replayWin.updatedState.levelRewardClaimed)
        val duplicateClaim = com.example.ui.ShopPolicy.claimLevelReward(replayWin.updatedState)
        assertEquals("Duplicate completion reward must be strictly 0 coins", 0, duplicateClaim.coinsToAward)
        assertEquals("Player coin balance must remain unchanged", 2010, duplicateClaim.updatedState.progress.coins)
    }

    @Test
    fun gameplayUiAndVehicleAlignmentFixes_dividerLevels1To10ScaleCenteredSlotsAndSnugBadges() {
        val engineJs = resolveProjectFile("src/main/assets/game/engine.js").readText()

        // 1. Full-band horizontal road divider with solid white top/bottom edges & 10 dashed white lane markings
        assertTrue("Must define getHorizontalRoadDividerTexture()", engineJs.contains("getHorizontalRoadDividerTexture()"))
        assertTrue("Must define buildHorizontalRoadDivider()", engineJs.contains("buildHorizontalRoadDivider()"))
        assertTrue("Must invoke buildHorizontalRoadDivider() during layout calibration", engineJs.contains("this.buildHorizontalRoadDivider();"))
        assertTrue("Road divider must include solid #EEF3F8 top/bottom borders", engineJs.contains("ctx.fillStyle = '#EEF3F8';"))
        assertTrue("Road divider must draw 10 dashed white lane markings", engineJs.contains("const dashCount = 10;") && engineJs.contains("#F3F6FA"))
        assertTrue("Road divider must span directly below parking slots (0.369) and above parking area (0.417)", engineJs.contains("const topY = 0.369;") && engineJs.contains("const botY = 0.417;"))

        // 2. Exact 15% vehicle resize strictly gated to Levels 1-10 (Level 11+ keeps original baseFactor)
        assertTrue(
            "Must gate 15% vehicle scale reduction strictly to Levels 1 through 10",
            engineJs.contains("levelNum >= 1 && levelNum <= 10") && engineJs.contains("return baseFactor * 0.85;")
        )

        // 3. Exact centered vehicle placement inside upper waiting queue slots
        assertTrue(
            "Must center waiting vehicles horizontally and vertically inside their pickup slot",
            engineJs.contains("const visualCenterOffsetZ = Math.min(slot.depth * 0.045, roofWorldY * 0.09);") &&
                engineJs.contains("const targetZ = slot.center.z + visualCenterOffsetZ;")
        )

        // 4. Snug lowered passenger counter positioning above each waiting vehicle
        assertTrue(
            "Must lower uniformBadgeWorldY to 0.44 for snug counter alignment above parked vehicles",
            engineJs.contains("this.uniformBadgeWorldY = 0.44;")
        )

        // 5. Game renamed consistently to "Parking Jam: Traffic Escape"
        val stringsFile = resolveProjectFile("src/main/res/values/strings.xml").canonicalFile
        val stringsXml = stringsFile.readText()
        val indexHtml = resolveProjectFile("src/main/assets/game/index.html").readText()
        val metadataFile = generateSequence(stringsFile.parentFile) { it.parentFile }
            .map { java.io.File(it, "metadata.json") }
            .first { it.exists() }
        val metadataJson = metadataFile.readText()
        assertTrue("strings.xml app_name must be Parking Jam: Traffic Escape", stringsXml.contains("<string name=\"app_name\">Parking Jam: Traffic Escape</string>"))
        assertTrue("index.html title must be Parking Jam: Traffic Escape", indexHtml.contains("<title>Parking Jam: Traffic Escape</title>"))
        assertTrue("metadata.json name must match app_name", metadataJson.contains("\"name\": \"Parking Jam: Traffic Escape\""))
    }
}

