package com.example.playback

import android.content.Context
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import com.example.data.local.EqualizerPreferences
import com.example.data.local.PlaybackPreferencesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class EqualizerBand(
    val index: Int,
    val centerFreqHz: Int,
    val levelMb: Int,
)

data class EqualizerUiState(
    val isSupported: Boolean = true,
    val isAttached: Boolean = false,
    val audioSessionId: Int = 0,
    val enabled: Boolean = false,
    val bands: List<EqualizerBand> = DEFAULT_PLACEHOLDER_BANDS,
    val minBandLevelMb: Int = -1500,
    val maxBandLevelMb: Int = 1500,
    val presets: List<String> = emptyList(),
    val selectedPresetIndex: Int = -1, // -1 = Custom
    val bassBoostSupported: Boolean = true,
    val bassBoostStrength: Int = 0, // 0..1000
) {
    companion object {
        val DEFAULT_PLACEHOLDER_BANDS = listOf(
            EqualizerBand(index = 0, centerFreqHz = 60, levelMb = 0),
            EqualizerBand(index = 1, centerFreqHz = 230, levelMb = 0),
            EqualizerBand(index = 2, centerFreqHz = 910, levelMb = 0),
            EqualizerBand(index = 3, centerFreqHz = 3600, levelMb = 0),
            EqualizerBand(index = 4, centerFreqHz = 14000, levelMb = 0),
        )
    }
}

class AudioEffectsManager private constructor(
    private val context: Context,
) {
    private val preferencesRepository = PlaybackPreferencesRepository(context.applicationContext)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _uiState = MutableStateFlow(EqualizerUiState())
    val uiState: StateFlow<EqualizerUiState> = _uiState.asStateFlow()

    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var currentSessionId: Int = 0
    private var hasLoadedPrefs = false
    private var pendingUserModification = false
    private var saveJob: Job? = null

    init {
        scope.launch {
            val saved = preferencesRepository.getEqualizerPreferences()
            hasLoadedPrefs = true
            if (!pendingUserModification) {
                applyPreferencesToStateAndHardware(saved)
            }
        }
    }

    fun attachToSession(audioSessionId: Int) {
        if (audioSessionId <= 0) return
        if (currentSessionId == audioSessionId && equalizer != null) {
            syncHardwareFromState()
            return
        }

        releaseEffects()
        currentSessionId = audioSessionId

        val eqResult = runCatching { Equalizer(0, audioSessionId) }
        val eq = eqResult.getOrNull()
        if (eq == null) {
            _uiState.update {
                it.copy(
                    isSupported = false,
                    isAttached = false,
                    audioSessionId = audioSessionId,
                )
            }
            return
        }
        equalizer = eq

        val bb = runCatching { BassBoost(0, audioSessionId) }.getOrNull()
        bassBoost = bb

        scope.launch {
            val prefs = if (!hasLoadedPrefs && !pendingUserModification) {
                preferencesRepository.getEqualizerPreferences().also { hasLoadedPrefs = true }
            } else {
                currentStateAsPreferences()
            }

            if (equalizer !== eq) return@launch

            val numBands = runCatching { eq.numberOfBands.toInt() }.getOrDefault(0)
            val range = runCatching { eq.bandLevelRange }.getOrNull()
            val minMb = range?.getOrNull(0)?.toInt() ?: -1500
            val maxMb = range?.getOrNull(1)?.toInt() ?: 1500

            val numPresets = runCatching { eq.numberOfPresets.toInt() }.getOrDefault(0)
            val presetNames = (0 until numPresets).map { idx ->
                runCatching { eq.getPresetName(idx.toShort()) }.getOrDefault("Preset ${idx + 1}")
            }

            var resolvedPresetIndex = prefs.presetIndex
            if (resolvedPresetIndex in 0 until numPresets) {
                runCatching { eq.usePreset(resolvedPresetIndex.toShort()) }
            } else {
                resolvedPresetIndex = -1
            }

            val bands = (0 until numBands).map { idx ->
                val centerFreqHz = runCatching { eq.getCenterFreq(idx.toShort()) / 1000 }
                    .getOrDefault(0)
                val targetLevel = if (resolvedPresetIndex >= 0) {
                    runCatching { eq.getBandLevel(idx.toShort()).toInt() }.getOrDefault(0)
                } else {
                    val savedLevel = prefs.bandLevelsMb.getOrNull(idx) ?: 0
                    val clamped = savedLevel.coerceIn(minMb, maxMb)
                    runCatching { eq.setBandLevel(idx.toShort(), clamped.toShort()) }
                    clamped
                }
                EqualizerBand(
                    index = idx,
                    centerFreqHz = centerFreqHz,
                    levelMb = targetLevel,
                )
            }

            runCatching { eq.enabled = prefs.enabled }

            val bbSupported = runCatching { bb?.strengthSupported == true }.getOrDefault(false)
            val clampedBass = prefs.bassBoostStrength.coerceIn(0, 1000)
            if (bb != null && bbSupported) {
                runCatching {
                    bb.setStrength(clampedBass.toShort())
                    bb.enabled = prefs.enabled
                }
            }

            _uiState.value = EqualizerUiState(
                isSupported = true,
                isAttached = true,
                audioSessionId = audioSessionId,
                enabled = prefs.enabled,
                bands = bands.ifEmpty { EqualizerUiState.DEFAULT_PLACEHOLDER_BANDS },
                minBandLevelMb = minMb,
                maxBandLevelMb = maxMb,
                presets = presetNames,
                selectedPresetIndex = resolvedPresetIndex,
                bassBoostSupported = bbSupported,
                bassBoostStrength = clampedBass,
            )
        }
    }

    fun setEnabled(enabled: Boolean) {
        pendingUserModification = true
        runCatching { equalizer?.enabled = enabled }
        runCatching {
            val bb = bassBoost
            if (bb != null && bb.strengthSupported) {
                bb.enabled = enabled
            }
        }
        _uiState.update { it.copy(enabled = enabled) }
        scheduleSave(immediate = true)
    }

    fun selectPreset(presetIndex: Int) {
        pendingUserModification = true
        val state = _uiState.value
        if (presetIndex !in state.presets.indices) return

        val eq = equalizer
        val updatedBands = if (eq != null) {
            runCatching { eq.usePreset(presetIndex.toShort()) }
            state.bands.map { band ->
                val newLevel = runCatching { eq.getBandLevel(band.index.toShort()).toInt() }
                    .getOrDefault(band.levelMb)
                    .coerceIn(state.minBandLevelMb, state.maxBandLevelMb)
                band.copy(levelMb = newLevel)
            }
        } else {
            state.bands
        }

        _uiState.update {
            it.copy(
                selectedPresetIndex = presetIndex,
                bands = updatedBands,
            )
        }
        scheduleSave(immediate = true)
    }

    fun setBandLevel(bandIndex: Int, levelMb: Int) {
        pendingUserModification = true
        val state = _uiState.value
        val clamped = levelMb.coerceIn(state.minBandLevelMb, state.maxBandLevelMb)
        runCatching {
            equalizer?.setBandLevel(bandIndex.toShort(), clamped.toShort())
        }
        val updatedBands = state.bands.map { band ->
            if (band.index == bandIndex) band.copy(levelMb = clamped) else band
        }
        _uiState.update {
            it.copy(
                selectedPresetIndex = -1,
                bands = updatedBands,
            )
        }
        scheduleSave(immediate = false)
    }

    fun setBassBoostStrength(strength: Int) {
        pendingUserModification = true
        val clamped = strength.coerceIn(0, 1000)
        runCatching {
            val bb = bassBoost
            if (bb != null && bb.strengthSupported) {
                bb.setStrength(clamped.toShort())
            }
        }
        _uiState.update { it.copy(bassBoostStrength = clamped) }
        scheduleSave(immediate = false)
    }

    fun resetToFlat() {
        pendingUserModification = true
        val state = _uiState.value
        val flatLevel = 0.coerceIn(state.minBandLevelMb, state.maxBandLevelMb)
        val flatPresetIndex = state.presets.indexOfFirst { it.equals("Flat", ignoreCase = true) }

        val eq = equalizer
        val updatedBands = if (eq != null && flatPresetIndex >= 0) {
            runCatching { eq.usePreset(flatPresetIndex.toShort()) }
            state.bands.map { band ->
                val level = runCatching { eq.getBandLevel(band.index.toShort()).toInt() }
                    .getOrDefault(flatLevel)
                band.copy(levelMb = level)
            }
        } else {
            state.bands.map { band ->
                runCatching { eq?.setBandLevel(band.index.toShort(), flatLevel.toShort()) }
                band.copy(levelMb = flatLevel)
            }
        }

        runCatching {
            val bb = bassBoost
            if (bb != null && bb.strengthSupported) {
                bb.setStrength(0)
            }
        }

        _uiState.update {
            it.copy(
                selectedPresetIndex = if (flatPresetIndex >= 0) flatPresetIndex else -1,
                bands = updatedBands,
                bassBoostStrength = 0,
            )
        }
        scheduleSave(immediate = true)
    }

    fun detachSession() {
        releaseEffects()
        currentSessionId = 0
        _uiState.update {
            it.copy(
                isAttached = false,
                audioSessionId = 0,
            )
        }
    }

    private fun applyPreferencesToStateAndHardware(prefs: EqualizerPreferences) {
        _uiState.update { state ->
            val updatedBands = if (state.bands.isNotEmpty() && prefs.bandLevelsMb.size == state.bands.size) {
                state.bands.mapIndexed { idx, band ->
                    band.copy(
                        levelMb = prefs.bandLevelsMb[idx].coerceIn(state.minBandLevelMb, state.maxBandLevelMb),
                    )
                }
            } else {
                state.bands
            }
            state.copy(
                enabled = prefs.enabled,
                selectedPresetIndex = prefs.presetIndex,
                bands = updatedBands,
                bassBoostStrength = prefs.bassBoostStrength.coerceIn(0, 1000),
            )
        }
        syncHardwareFromState()
    }

    private fun syncHardwareFromState() {
        val state = _uiState.value
        val eq = equalizer
        if (eq != null) {
            if (state.selectedPresetIndex in state.presets.indices) {
                runCatching { eq.usePreset(state.selectedPresetIndex.toShort()) }
            } else {
                state.bands.forEach { band ->
                    runCatching { eq.setBandLevel(band.index.toShort(), band.levelMb.toShort()) }
                }
            }
            runCatching { eq.enabled = state.enabled }
        }
        val bb = bassBoost
        if (bb != null) {
            runCatching {
                if (bb.strengthSupported) {
                    bb.setStrength(state.bassBoostStrength.coerceIn(0, 1000).toShort())
                    bb.enabled = state.enabled
                }
            }
        }
    }

    private fun currentStateAsPreferences(): EqualizerPreferences {
        val state = _uiState.value
        return EqualizerPreferences(
            enabled = state.enabled,
            presetIndex = state.selectedPresetIndex,
            bandLevelsMb = state.bands.map { it.levelMb },
            bassBoostStrength = state.bassBoostStrength,
        )
    }

    private fun scheduleSave(immediate: Boolean) {
        saveJob?.cancel()
        saveJob = scope.launch(Dispatchers.IO) {
            if (!immediate) {
                delay(120L)
            }
            preferencesRepository.saveEqualizerPreferences(currentStateAsPreferences())
        }
    }

    private fun releaseEffects() {
        runCatching { equalizer?.release() }
        runCatching { bassBoost?.release() }
        equalizer = null
        bassBoost = null
    }

    companion object {
        @Volatile
        private var INSTANCE: AudioEffectsManager? = null

        fun getInstance(context: Context): AudioEffectsManager {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: AudioEffectsManager(context.applicationContext).also { INSTANCE = it }
            }
        }
    }
}
