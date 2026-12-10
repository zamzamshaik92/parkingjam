package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.SoundPool
import android.os.Handler
import android.os.Looper
import com.example.R
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

enum class EngineClass {
    SPORT,
    HOTROD,
    BUS_DIESEL,
    SUV,
    LUXURY_V8,
    SEDAN,
    VAN
}

enum class HornClass {
    CAR,
    SPORT,
    HEAVY
}

data class VehicleAudioProfile(
    val engineClass: EngineClass,
    val hornClass: HornClass,
    val basePitch: Float,
    val departurePitch: Float,
    val usesAirBrake: Boolean
)

/**
 * Native Android SoundPool audio engine for ParkGrid 3D.
 * Loads samples asynchronously off the main thread for instant cold startup,
 * and delivers responsive, boosted engine/acceleration audio strictly synchronized
 * with vehicle movement.
 */
class GameSoundManager(context: Context) {

    companion object {
        val VEHICLE_PROFILES: Map<String, VehicleAudioProfile> = mapOf(
            "hotrod" to VehicleAudioProfile(EngineClass.HOTROD, HornClass.SPORT, 1.06f, 1.22f, false),
            "sedan" to VehicleAudioProfile(EngineClass.SEDAN, HornClass.CAR, 1.04f, 1.18f, false),
            "military_vehicle" to VehicleAudioProfile(EngineClass.SUV, HornClass.HEAVY, 0.98f, 1.12f, false),
            "van" to VehicleAudioProfile(EngineClass.VAN, HornClass.CAR, 1.00f, 1.14f, false),
            "delivery_van" to VehicleAudioProfile(EngineClass.LUXURY_V8, HornClass.CAR, 0.94f, 1.08f, false),
            // 8-passenger large vehicles: deep realistic diesel bus/shuttle rumble with zero whistle
            "ice_cream_truck" to VehicleAudioProfile(EngineClass.BUS_DIESEL, HornClass.HEAVY, 0.95f, 1.06f, false),
            "volkswagen_bus" to VehicleAudioProfile(EngineClass.BUS_DIESEL, HornClass.HEAVY, 0.90f, 1.00f, false),
            // Legacy aliases preserved for backward compatibility
            "black_sports_car" to VehicleAudioProfile(EngineClass.SPORT, HornClass.SPORT, 1.08f, 1.24f, false),
            "tuner_coupe_1990s" to VehicleAudioProfile(EngineClass.SPORT, HornClass.SPORT, 1.18f, 1.34f, false),
            "airport_shuttle_bus" to VehicleAudioProfile(EngineClass.BUS_DIESEL, HornClass.HEAVY, 0.90f, 1.02f, false),
            "blue_crossover_suv" to VehicleAudioProfile(EngineClass.SUV, HornClass.CAR, 1.02f, 1.16f, false),
            "all_terrain_station_wagon" to VehicleAudioProfile(EngineClass.SUV, HornClass.CAR, 0.95f, 1.08f, false),
            "black_stretch_limousine" to VehicleAudioProfile(EngineClass.LUXURY_V8, HornClass.HEAVY, 0.94f, 1.06f, false),
            "black_hearse" to VehicleAudioProfile(EngineClass.LUXURY_V8, HornClass.CAR, 0.88f, 1.00f, false)
        )

        private val DEFAULT_PROFILE = VehicleAudioProfile(
            EngineClass.SEDAN,
            HornClass.CAR,
            1.0f,
            1.15f,
            false
        )

        fun profileFor(modelId: String): VehicleAudioProfile =
            VEHICLE_PROFILES[modelId] ?: DEFAULT_PROFILE
    }

    private val soundPool: SoundPool
    private val loadedIds = ConcurrentHashMap<Int, Boolean>()
    private val loadExecutor: ExecutorService = Executors.newSingleThreadExecutor()
    private val accelHandler = Handler(Looper.getMainLooper())

    // Sound resource IDs populated asynchronously off the UI thread
    @Volatile private var engineSportId: Int = 0
    @Volatile private var engineHotrodId: Int = 0
    @Volatile private var engineBusId: Int = 0
    @Volatile private var engineSuvId: Int = 0
    @Volatile private var engineLuxuryId: Int = 0
    @Volatile private var engineSedanId: Int = 0
    @Volatile private var engineVanId: Int = 0

    @Volatile private var stopBrakeId: Int = 0
    @Volatile private var stopAirBrakeId: Int = 0

    @Volatile private var hornCarId: Int = 0
    @Volatile private var hornSportId: Int = 0
    @Volatile private var hornHeavyId: Int = 0
    @Volatile private var bumpHitId: Int = 0

    @Volatile private var exitSuccessId: Int = 0
    @Volatile private var passengerPopId: Int = 0
    @Volatile private var levelCompleteId: Int = 0

    @Volatile private var btnClickId: Int = 0
    @Volatile private var btnUndoId: Int = 0
    @Volatile private var btnClearId: Int = 0
    @Volatile private var btnSortId: Int = 0
    @Volatile private var btnUnlockId: Int = 0

    private val appContext: Context = context.applicationContext
    private val musicLock = Any()
    private var bgmPlayer: MediaPlayer? = null

    @Volatile
    private var enabled: Boolean = true

    @Volatile
    private var musicEnabled: Boolean = true

    @Volatile
    private var paused: Boolean = false

    @Volatile
    private var released: Boolean = false

    private val engineLock = Any()
    private var activeEngineStreamId: Int = 0
    private var activeEngineVehicleId: String? = null
    private var activeEngineModelId: String? = null
    private var lastHornTimeMs: Long = 0L

    init {
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        soundPool = SoundPool.Builder()
            .setMaxStreams(8)
            .setAudioAttributes(attrs)
            .build()

        soundPool.setOnLoadCompleteListener { _, sampleId, status ->
            if (status == 0) {
                loadedIds[sampleId] = true
            }
        }

        val appCtx = context.applicationContext
        // Load all SFX asynchronously so cold start never blocks the main UI thread
        loadExecutor.execute {
            try {
                if (released) return@execute
                // Load UI clicks first so Homepage taps respond instantaneously
                btnClickId = soundPool.load(appCtx, R.raw.sfx_btn_click, 1)
                btnUnlockId = soundPool.load(appCtx, R.raw.sfx_btn_unlock, 1)
                btnUndoId = soundPool.load(appCtx, R.raw.sfx_btn_undo, 1)
                btnClearId = soundPool.load(appCtx, R.raw.sfx_btn_clear, 1)
                btnSortId = soundPool.load(appCtx, R.raw.sfx_btn_sort, 1)

                if (released) return@execute
                engineSedanId = soundPool.load(appCtx, R.raw.sfx_engine_sedan, 1)
                engineBusId = soundPool.load(appCtx, R.raw.sfx_engine_bus, 1)
                engineVanId = soundPool.load(appCtx, R.raw.sfx_engine_van, 1)
                engineSuvId = soundPool.load(appCtx, R.raw.sfx_engine_suv, 1)
                engineHotrodId = soundPool.load(appCtx, R.raw.sfx_engine_hotrod, 1)
                engineSportId = soundPool.load(appCtx, R.raw.sfx_engine_sport, 1)
                engineLuxuryId = soundPool.load(appCtx, R.raw.sfx_engine_luxury, 1)

                if (released) return@execute
                stopBrakeId = soundPool.load(appCtx, R.raw.sfx_stop_brake, 1)
                stopAirBrakeId = soundPool.load(appCtx, R.raw.sfx_stop_airbrake, 1)

                hornCarId = soundPool.load(appCtx, R.raw.sfx_horn_car, 1)
                hornSportId = soundPool.load(appCtx, R.raw.sfx_horn_sport, 1)
                hornHeavyId = soundPool.load(appCtx, R.raw.sfx_horn_heavy, 1)
                bumpHitId = soundPool.load(appCtx, R.raw.sfx_bump_hit, 1)

                exitSuccessId = soundPool.load(appCtx, R.raw.sfx_exit_success, 1)
                passengerPopId = soundPool.load(appCtx, R.raw.sfx_passenger_pop, 1)
                levelCompleteId = soundPool.load(appCtx, R.raw.sfx_level_complete, 1)
            } catch (_: Throwable) {
                // Gracefully degrade audio if SoundPool resource loading fails on an unusual device
            }
        }
    }

    private fun playSample(
        soundId: Int,
        volume: Float = 0.85f,
        rate: Float = 1.0f,
        loop: Int = 0,
        priority: Int = 1
    ): Int {
        if (!enabled || paused || released || soundId == 0) return 0
        if (loadedIds[soundId] != true) return 0
        val clampedRate = rate.coerceIn(0.5f, 2.0f)
        val clampedVol = volume.coerceIn(0f, 1f)
        return soundPool.play(soundId, clampedVol, clampedVol, priority, loop, clampedRate)
    }

    private fun engineSampleFor(engineClass: EngineClass): Int = when (engineClass) {
        EngineClass.SPORT -> engineSportId
        EngineClass.HOTROD -> engineHotrodId
        EngineClass.BUS_DIESEL -> engineBusId
        EngineClass.SUV -> engineSuvId
        EngineClass.LUXURY_V8 -> engineLuxuryId
        EngineClass.SEDAN -> engineSedanId
        EngineClass.VAN -> engineVanId
    }

    fun setEnabled(isEnabled: Boolean) {
        enabled = isEnabled
        if (!isEnabled) {
            stopEngineImmediate()
        }
    }

    fun setMusicEnabled(isEnabled: Boolean) {
        musicEnabled = isEnabled
        updateBackgroundMusicState()
    }

    private fun updateBackgroundMusicState() {
        synchronized(musicLock) {
            if (released) {
                releaseMusicPlayerLocked()
                return
            }
            if (!musicEnabled || paused) {
                try {
                    bgmPlayer?.let { player ->
                        if (player.isPlaying) {
                            player.pause()
                        }
                    }
                } catch (_: IllegalStateException) {
                    releaseMusicPlayerLocked()
                }
                return
            }
            try {
                val player = bgmPlayer ?: MediaPlayer.create(appContext, R.raw.bgm_airport_lounge)?.apply {
                    isLooping = true
                    setVolume(0.26f, 0.26f)
                }.also { bgmPlayer = it }
                if (player != null && !player.isPlaying) {
                    player.start()
                }
            } catch (_: Exception) {
                releaseMusicPlayerLocked()
            }
        }
    }

    private fun releaseMusicPlayerLocked() {
        try {
            bgmPlayer?.let { player ->
                if (player.isPlaying) {
                    player.stop()
                }
                player.release()
            }
        } catch (_: Exception) {
        } finally {
            bgmPlayer = null
        }
    }

    fun onPause() {
        paused = true
        stopEngineImmediate()
        soundPool.autoPause()
        updateBackgroundMusicState()
    }

    fun onResume() {
        paused = false
        soundPool.autoResume()
        updateBackgroundMusicState()
    }

    private fun scheduleAccelerationRamp(streamId: Int, startRate: Float, targetRate: Float) {
        accelHandler.removeCallbacksAndMessages(null)
        val steps = 4
        for (step in 1..steps) {
            val delayMs = step * 60L
            val frac = step.toFloat() / steps.toFloat()
            val nextRate = (startRate + (targetRate - startRate) * frac).coerceIn(0.5f, 2.0f)
            accelHandler.postDelayed({
                if (!enabled || paused || released) return@postDelayed
                synchronized(engineLock) {
                    if (activeEngineStreamId == streamId && streamId != 0) {
                        soundPool.setRate(streamId, nextRate)
                    }
                }
            }, delayMs)
        }
    }

    fun startEngine(vehicleId: String, modelId: String, isDeparture: Boolean) {
        if (!enabled || paused || released) return
        val profile = profileFor(modelId)
        val sampleId = engineSampleFor(profile.engineClass)
        val targetPitch = if (isDeparture) profile.departurePitch else profile.basePitch
        // Begin slightly lower and smoothly accelerate up to cruise pitch as the vehicle pulls away
        val startPitch = (targetPitch * 0.88f).coerceIn(0.5f, 2.0f)

        var startedStreamId = 0
        synchronized(engineLock) {
            accelHandler.removeCallbacksAndMessages(null)
            // Prevent overlapping engine loops by immediately stopping any previous active engine
            if (activeEngineStreamId != 0) {
                soundPool.stop(activeEngineStreamId)
                activeEngineStreamId = 0
            }
            val streamId = playSample(
                soundId = sampleId,
                volume = 1.0f,
                rate = startPitch,
                loop = -1,
                priority = 2
            )
            activeEngineStreamId = streamId
            activeEngineVehicleId = vehicleId
            activeEngineModelId = modelId
            startedStreamId = streamId
        }
        if (startedStreamId != 0) {
            scheduleAccelerationRamp(startedStreamId, startPitch, targetPitch)
        }
    }

    fun stopEngine(vehicleId: String, withBrakeSound: Boolean) {
        var modelForBrake: String? = null
        synchronized(engineLock) {
            if (activeEngineStreamId != 0 && (activeEngineVehicleId == null || activeEngineVehicleId == vehicleId)) {
                accelHandler.removeCallbacksAndMessages(null)
                soundPool.stop(activeEngineStreamId)
                activeEngineStreamId = 0
                modelForBrake = activeEngineModelId
                activeEngineVehicleId = null
                activeEngineModelId = null
            }
        }
        if (withBrakeSound && enabled && !paused && !released) {
            val profile = modelForBrake?.let { profileFor(it) }
            val isBus = profile?.engineClass == EngineClass.BUS_DIESEL
            val usesAirBrake = profile?.usesAirBrake ?: false
            playSample(
                soundId = if (usesAirBrake) stopAirBrakeId else stopBrakeId,
                volume = if (isBus) 0.72f else 0.82f,
                rate = if (isBus) 0.78f else 1.0f,
                priority = 2
            )
        }
    }

    fun stopEngineImmediate() {
        synchronized(engineLock) {
            accelHandler.removeCallbacksAndMessages(null)
            if (activeEngineStreamId != 0) {
                soundPool.stop(activeEngineStreamId)
                activeEngineStreamId = 0
            }
            activeEngineVehicleId = null
            activeEngineModelId = null
        }
    }

    fun playBlockedHorn(modelId: String) {
        if (!enabled || paused || released) return
        val now = System.currentTimeMillis()
        if (now - lastHornTimeMs < 140L) return
        lastHornTimeMs = now

        val profile = profileFor(modelId)
        val hornId = when (profile.hornClass) {
            HornClass.SPORT -> hornSportId
            HornClass.HEAVY -> hornHeavyId
            HornClass.CAR -> hornCarId
        }
        playSample(bumpHitId, volume = 0.95f, rate = 1.0f, priority = 2)
        playSample(hornId, volume = 0.95f, rate = 1.0f, priority = 2)
    }

    fun playExitSuccess() {
        playSample(exitSuccessId, volume = 0.82f, rate = 1.0f)
    }

    fun playPassengerPop(stepIndex: Int) {
        val pitch = (1.0f + (stepIndex % 6) * 0.06f).coerceIn(0.9f, 1.45f)
        playSample(passengerPopId, volume = 0.58f, rate = pitch)
    }

    fun playLevelComplete() {
        stopEngineImmediate()
        playSample(levelCompleteId, volume = 0.92f, rate = 1.0f)
    }

    fun playButtonClick() {
        playSample(btnClickId, volume = 0.70f, rate = 1.0f)
    }

    fun playUndo() {
        playSample(btnUndoId, volume = 0.80f, rate = 1.0f)
    }

    fun playClearVip() {
        playSample(btnClearId, volume = 0.85f, rate = 1.0f)
    }

    fun playSort() {
        playSample(btnSortId, volume = 0.80f, rate = 1.0f)
    }

    fun playUnlock() {
        playSample(btnUnlockId, volume = 0.88f, rate = 1.0f)
    }

    fun release() {
        released = true
        stopEngineImmediate()
        synchronized(musicLock) {
            releaseMusicPlayerLocked()
        }
        loadExecutor.shutdownNow()
        soundPool.release()
    }
}
