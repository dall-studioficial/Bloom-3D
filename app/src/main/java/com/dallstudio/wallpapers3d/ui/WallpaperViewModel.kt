package com.dallstudio.wallpapers3d.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.dallstudio.wallpapers3d.gl.SceneRenderer
import com.dallstudio.wallpapers3d.model.SceneConfig
import com.dallstudio.wallpapers3d.model.SceneRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

import androidx.annotation.StringRes
import com.dallstudio.wallpapers3d.R

enum class SettingsTab(@param:StringRes val titleRes: Int) {
    SCENE(R.string.tab_scene),
    MOVEMENT(R.string.tab_movement),
    STYLE(R.string.tab_style),
    ABOUT(R.string.tab_about)
}

data class SceneElementUi(
    val id: String,
    val displayName: String,
    val visible: Boolean,
    val scale: Float
)

data class WallpaperUiState(
    val selectedTab: SettingsTab = SettingsTab.SCENE,
    val activeFlowerId: String = SceneRepository.ID_FLORES,
    val flowerSkinPath: String = SceneRepository.SKIN_FLOWER_REALISTIC,
    val elements: List<SceneElementUi> = emptyList(),
    val cameraZoom: Float = 1.0f,
    val globalScale: Float = 1.0f,
    val targetYOffset: Float = 0.0f,
    val launcherSwipeEnabled: Boolean = true,
    val touchYawSensitivity: Float = 1.0f,
    val autoRotateEnabled: Boolean = true,
    val autoRotateSpeed: Float = 0.45f,
    val autoRotateReverse: Boolean = false,
    val touchTiltEnabled: Boolean = true,
    val touchTiltSensitivity: Float = 1.0f,
    val defaultPitchDeg: Float = 18.0f,
    val domePreset: String = "meadow_bokeh",
    val flowerColor: String = "multicolor",
    val colorMode: String = "natural",
    val lightIntensity: Float = 1.15f,
    val dynamicM3Theme: Boolean = true
)

class WallpaperViewModel(application: Application) : AndroidViewModel(application) {

    private var config: SceneConfig = SceneRepository.getConfig(application)
    private var rendererRef: SceneRenderer? = null

    private val _uiState = MutableStateFlow(config.toUiState(SettingsTab.SCENE))
    val uiState: StateFlow<WallpaperUiState> = _uiState.asStateFlow()

    fun attachRenderer(renderer: SceneRenderer?) {
        rendererRef = renderer
        renderer?.notifyConfigChanged()
    }

    fun reloadFromDisk() {
        config = SceneRepository.getConfig(getApplication())
        val currentTab = _uiState.value.selectedTab
        _uiState.value = config.toUiState(currentTab)
        rendererRef?.notifyConfigChanged()
    }

    fun selectTab(tab: SettingsTab) {
        _uiState.update { it.copy(selectedTab = tab) }
    }

    fun selectFlowerModel(flowerId: String) {
        val isRose = flowerId == SceneRepository.ID_ROSE_PETALS
        val isTulip = flowerId == SceneRepository.ID_TULIPAN
        val isLirios = flowerId == SceneRepository.ID_LIRIOS
        val isOrquidea = flowerId == SceneRepository.ID_ORQUIDEA
        val isFlores = !isRose && !isTulip && !isLirios && !isOrquidea
        mutateConfig {
            models.firstOrNull { it.id == SceneRepository.ID_FLORES }?.visible = isFlores
            models.firstOrNull { it.id == SceneRepository.ID_ROSE_STEM }?.visible = false
            models.firstOrNull { it.id == SceneRepository.ID_ROSE_PETALS }?.visible = isRose
            models.firstOrNull { it.id == SceneRepository.ID_TULIPAN }?.visible = isTulip
            models.firstOrNull { it.id == SceneRepository.ID_LIRIOS }?.visible = isLirios
            models.firstOrNull { it.id == SceneRepository.ID_ORQUIDEA }?.visible = isOrquidea
        }
    }

    fun selectFlowerSkin(skinPath: String) {
        mutateConfig {
            val flores = models.firstOrNull { it.id == SceneRepository.ID_FLORES }
            if (flores != null) {
                val label = if (skinPath == SceneRepository.SKIN_FLOWER_CLASSIC) "Original" else "Realista"
                flores.addOrSelectSkin(label, skinPath, true)
            }
        }
    }

    fun setElementVisible(elementId: String, visible: Boolean) {
        mutateConfig {
            if (elementId == SceneRepository.ID_ROSE_PETALS) {
                models.firstOrNull { it.id == SceneRepository.ID_ROSE_STEM }?.visible = false
                models.firstOrNull { it.id == SceneRepository.ID_ROSE_PETALS }?.visible = visible
            } else {
                models.firstOrNull { it.id == elementId }?.visible = visible
            }
        }
    }

    fun setElementScale(elementId: String, scale: Float) {
        val clamped = scale.coerceIn(0.50f, 2.00f)
        mutateConfig {
            if (elementId == SceneRepository.ID_ROSE_PETALS) {
                models.firstOrNull { it.id == SceneRepository.ID_ROSE_STEM }?.scale = clamped
                models.firstOrNull { it.id == SceneRepository.ID_ROSE_PETALS }?.scale = clamped
            } else {
                models.firstOrNull { it.id == elementId }?.scale = clamped
            }
        }
    }

    fun setCameraZoom(zoom: Float) = mutateConfig {
        cameraZoom = zoom.coerceIn(1.0f, 60.0f)
    }

    fun setGlobalScale(scale: Float) = mutateConfig {
        globalScale = scale.coerceIn(1.0f, 5.0f)
    }

    fun setTargetYOffset(offset: Float) = mutateConfig {
        targetYOffset = offset.coerceIn(-1.0f, 1.0f)
    }

    fun setLauncherSwipeEnabled(enabled: Boolean) = mutateConfig {
        launcherSwipeEnabled = enabled
    }

    fun setTouchYawSensitivity(value: Float) = mutateConfig {
        touchYawSensitivity = value.coerceIn(0.2f, 2.5f)
    }

    fun setAutoRotateEnabled(enabled: Boolean) = mutateConfig {
        autoRotateEnabled = enabled
    }

    fun setAutoRotateSpeed(speed: Float) = mutateConfig {
        autoRotateSpeed = speed.coerceIn(0.0f, 2.0f)
    }

    fun setAutoRotateReverse(reverse: Boolean) = mutateConfig {
        autoRotateReverse = reverse
    }

    fun setTouchTiltEnabled(enabled: Boolean) = mutateConfig {
        touchTiltEnabled = enabled
    }

    fun setTouchTiltSensitivity(value: Float) = mutateConfig {
        touchTiltSensitivity = value.coerceIn(0.2f, 2.5f)
    }

    fun setDefaultPitchDeg(deg: Float) = mutateConfig {
        defaultPitchDeg = deg.coerceIn(-14.0f, 78.0f)
    }

    fun setDomePreset(preset: String) = mutateConfig {
        domePreset = preset
    }

    fun setFlowerColor(color: String) = mutateConfig {
        flowerColor = color
    }

    fun setColorMode(mode: String) = mutateConfig {
        colorMode = mode
    }

    fun setLightIntensity(intensity: Float) = mutateConfig {
        lightIntensity = intensity.coerceIn(0.50f, 2.00f)
    }

    fun setDynamicM3Theme(enabled: Boolean) = mutateConfig {
        dynamicM3Theme = enabled
    }

    fun persistNow() {
        SceneRepository.saveConfig(getApplication(), config)
        rendererRef?.notifyConfigChanged()
    }

    private fun mutateConfig(block: SceneConfig.() -> Unit) {
        config.block()
        SceneRepository.saveConfig(getApplication(), config)
        rendererRef?.notifyConfigChanged()
        val currentTab = _uiState.value.selectedTab
        _uiState.value = config.toUiState(currentTab)
    }

    private fun SceneConfig.toUiState(tab: SettingsTab): WallpaperUiState {
        val activeFlower = when {
            models.firstOrNull { it.id == SceneRepository.ID_ROSE_PETALS }?.visible == true -> SceneRepository.ID_ROSE_PETALS
            models.firstOrNull { it.id == SceneRepository.ID_TULIPAN }?.visible == true -> SceneRepository.ID_TULIPAN
            models.firstOrNull { it.id == SceneRepository.ID_LIRIOS }?.visible == true -> SceneRepository.ID_LIRIOS
            models.firstOrNull { it.id == SceneRepository.ID_ORQUIDEA }?.visible == true -> SceneRepository.ID_ORQUIDEA
            else -> SceneRepository.ID_FLORES
        }
        val activeFlowerSkin = models.firstOrNull { it.id == SceneRepository.ID_FLORES }?.activeSkinPath
            ?.takeIf { it.isNotEmpty() }
            ?: SceneRepository.SKIN_FLOWER_REALISTIC
        val interactiveElements = models
            .filter { m ->
                if (SceneRepository.isFixedEnvironment(m)) return@filter false
                if (m.id == SceneRepository.ID_ROSE_STEM) return@filter false
                if (m.id == SceneRepository.ID_FLORES
                    || m.id == SceneRepository.ID_ROSE_PETALS
                    || m.id == SceneRepository.ID_TULIPAN
                    || m.id == SceneRepository.ID_LIRIOS
                    || m.id == SceneRepository.ID_ORQUIDEA
                ) {
                    return@filter m.id == activeFlower
                }
                true
            }
            .map {
                SceneElementUi(
                    id = it.id,
                    displayName = it.displayName,
                    visible = it.visible,
                    scale = it.scale.coerceIn(0.50f, 2.00f)
                )
            }
        return WallpaperUiState(
            selectedTab = tab,
            activeFlowerId = activeFlower,
            flowerSkinPath = activeFlowerSkin,
            elements = interactiveElements,
            cameraZoom = cameraZoom.coerceIn(1.0f, 60.0f),
            globalScale = globalScale.coerceIn(1.0f, 5.0f),
            targetYOffset = targetYOffset.coerceIn(-1.0f, 1.0f),
            launcherSwipeEnabled = launcherSwipeEnabled,
            touchYawSensitivity = touchYawSensitivity.coerceIn(0.2f, 2.5f),
            autoRotateEnabled = autoRotateEnabled,
            autoRotateSpeed = autoRotateSpeed.coerceIn(0.0f, 2.0f),
            autoRotateReverse = autoRotateReverse,
            touchTiltEnabled = touchTiltEnabled,
            touchTiltSensitivity = touchTiltSensitivity.coerceIn(0.2f, 2.5f),
            defaultPitchDeg = defaultPitchDeg.coerceIn(-14.0f, 78.0f),
            domePreset = domePreset ?: "meadow_bokeh",
            flowerColor = flowerColor ?: "multicolor",
            colorMode = colorMode ?: "natural",
            lightIntensity = lightIntensity.coerceIn(0.50f, 2.00f),
            dynamicM3Theme = dynamicM3Theme
        )
    }
}
