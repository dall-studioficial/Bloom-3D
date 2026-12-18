package com.dallstudio.wallpapers3d.ui

import android.app.Activity
import android.app.Application
import androidx.annotation.StringRes
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.dallstudio.wallpapers3d.R
import com.dallstudio.wallpapers3d.gl.SceneRenderer
import com.dallstudio.wallpapers3d.model.ProPolicy
import com.dallstudio.wallpapers3d.model.SceneConfig
import com.dallstudio.wallpapers3d.model.SceneRepository
import com.dallstudio.wallpapers3d.pro.ProManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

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
    val scale: Float,
    val isPro: Boolean = false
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
    val gyroParallaxEnabled: Boolean = true,
    val gyroSensitivity: Float = 1.0f,
    val autoTimeOfDayDome: Boolean = false,
    val domePreset: String = "meadow_bokeh",
    val flowerColor: String = "multicolor",
    val colorMode: String = "natural",
    val lightIntensity: Float = 1.15f,
    val dynamicM3Theme: Boolean = true,

    // PRO & Billing State
    val isProUnlocked: Boolean = false,
    val hasDraftProFeatures: Boolean = false,
    val proPriceText: String? = null,
    val showProPurchaseDialog: Boolean = false,
    val toastMessage: String? = null
)

class WallpaperViewModel(application: Application) : AndroidViewModel(application) {

    private val proManager = ProManager.getInstance(application)
    private var draftConfig: SceneConfig = SceneRepository.getConfig(application)
    private var rendererRef: SceneRenderer? = null

    private val _uiState = MutableStateFlow(draftConfig.toUiState(SettingsTab.SCENE))
    val uiState: StateFlow<WallpaperUiState> = _uiState.asStateFlow()

    init {
        refreshProState()

        // Collect Pro purchase state changes
        viewModelScope.launch {
            proManager.isProUnlocked.collectLatest { isUnlocked ->
                _uiState.update {
                    it.copy(
                        isProUnlocked = isUnlocked,
                        showProPurchaseDialog = if (isUnlocked) false else it.showProPurchaseDialog
                    )
                }
                if (!isUnlocked && ProPolicy.hasProFeatures(draftConfig)) {
                    draftConfig = ProPolicy.sanitizeForFreeUser(draftConfig)
                    SceneRepository.saveConfig(getApplication(), draftConfig)
                }
                updateUiState()
            }
        }

        // Collect Pro price changes from Google Play
        viewModelScope.launch {
            proManager.proPrice.collectLatest { price ->
                _uiState.update { it.copy(proPriceText = price) }
            }
        }

        // Collect user notifications (e.g. Purchase success, error)
        viewModelScope.launch {
            proManager.userMessage.collectLatest { msg ->
                _uiState.update { it.copy(toastMessage = msg) }
            }
        }
    }

    fun attachRenderer(renderer: SceneRenderer?) {
        rendererRef = renderer
        renderer?.setPreviewConfig(draftConfig)
    }

    fun reloadFromDisk() {
        draftConfig = SceneRepository.getConfig(getApplication())
        updateUiState()
        rendererRef?.setPreviewConfig(draftConfig)
    }

    fun clearToastMessage() {
        _uiState.update { it.copy(toastMessage = null) }
    }

    fun showProPurchaseDialog() {
        _uiState.update { it.copy(showProPurchaseDialog = true) }
    }

    fun dismissProPurchaseDialog() {
        _uiState.update { it.copy(showProPurchaseDialog = false) }
    }

    fun buyPro(activity: Activity) {
        proManager.launchPurchaseFlow(activity)
    }

    fun restorePurchases() {
        proManager.restorePurchases()
    }

    fun refreshProState() {
        proManager.queryExistingPurchases()
    }

    /**
     * Applies the current draft configuration to the active live wallpaper.
     * If user is not PRO and configuration contains PRO features, prompts to unlock PRO.
     */
    fun applyWallpaperToSystem(onSuccess: () -> Unit) {
        val isPro = _uiState.value.isProUnlocked
        val hasPro = ProPolicy.hasProFeatures(draftConfig)

        if (hasPro && !isPro) {
            _uiState.update { it.copy(showProPurchaseDialog = true) }
        } else {
            // Save config to disk for LiveWallpaperService
            SceneRepository.saveConfig(getApplication(), draftConfig)
            rendererRef?.notifyConfigChanged()
            onSuccess()
        }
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
        mutateDraftConfig {
            models.firstOrNull { it.id == SceneRepository.ID_FLORES }?.visible = isFlores
            models.firstOrNull { it.id == SceneRepository.ID_ROSE_STEM }?.visible = false
            models.firstOrNull { it.id == SceneRepository.ID_ROSE_PETALS }?.visible = isRose
            models.firstOrNull { it.id == SceneRepository.ID_TULIPAN }?.visible = isTulip
            models.firstOrNull { it.id == SceneRepository.ID_LIRIOS }?.visible = isLirios
            models.firstOrNull { it.id == SceneRepository.ID_ORQUIDEA }?.visible = isOrquidea
        }
    }

    fun selectFlowerSkin(skinPath: String) {
        mutateDraftConfig {
            val flores = models.firstOrNull { it.id == SceneRepository.ID_FLORES }
            if (flores != null) {
                val label = if (skinPath == SceneRepository.SKIN_FLOWER_CLASSIC) {
                    getApplication<Application>().getString(R.string.skin_label_original)
                } else {
                    getApplication<Application>().getString(R.string.skin_label_realistic)
                }
                flores.addOrSelectSkin(label, skinPath, true)
            }
        }
    }

    fun setElementVisible(elementId: String, visible: Boolean) {
        mutateDraftConfig {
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
        mutateDraftConfig {
            if (elementId == SceneRepository.ID_ROSE_PETALS) {
                models.firstOrNull { it.id == SceneRepository.ID_ROSE_STEM }?.scale = clamped
                models.firstOrNull { it.id == SceneRepository.ID_ROSE_PETALS }?.scale = clamped
            } else {
                models.firstOrNull { it.id == elementId }?.scale = clamped
            }
        }
    }

    fun setCameraZoom(zoom: Float) = mutateDraftConfig {
        cameraZoom = zoom.coerceIn(1.0f, 60.0f)
    }

    fun setGlobalScale(scale: Float) = mutateDraftConfig {
        globalScale = scale.coerceIn(1.0f, 5.0f)
    }

    fun setTargetYOffset(offset: Float) = mutateDraftConfig {
        targetYOffset = offset.coerceIn(-1.0f, 1.0f)
    }

    fun setLauncherSwipeEnabled(enabled: Boolean) = mutateDraftConfig {
        launcherSwipeEnabled = enabled
    }

    fun setTouchYawSensitivity(value: Float) = mutateDraftConfig {
        touchYawSensitivity = value.coerceIn(0.2f, 2.5f)
    }

    fun setAutoRotateEnabled(enabled: Boolean) = mutateDraftConfig {
        autoRotateEnabled = enabled
        if (enabled) {
            gyroParallaxEnabled = false
        }
    }

    fun setAutoRotateSpeed(speed: Float) = mutateDraftConfig {
        autoRotateSpeed = speed.coerceIn(0.0f, 2.0f)
    }

    fun setAutoRotateReverse(reverse: Boolean) = mutateDraftConfig {
        autoRotateReverse = reverse
    }

    fun setTouchTiltEnabled(enabled: Boolean) = mutateDraftConfig {
        touchTiltEnabled = enabled
    }

    fun setTouchTiltSensitivity(value: Float) = mutateDraftConfig {
        touchTiltSensitivity = value.coerceIn(0.2f, 2.5f)
    }

    fun setDefaultPitchDeg(deg: Float) = mutateDraftConfig {
        defaultPitchDeg = deg.coerceIn(-14.0f, 78.0f)
    }

    fun setGyroParallaxEnabled(enabled: Boolean) = mutateDraftConfig {
        gyroParallaxEnabled = enabled
        if (enabled) {
            autoRotateEnabled = false
        }
    }

    fun setGyroSensitivity(value: Float) = mutateDraftConfig {
        gyroSensitivity = value.coerceIn(0.2f, 2.5f)
    }

    fun setAutoTimeOfDayDome(enabled: Boolean) = mutateDraftConfig {
        autoTimeOfDayDome = enabled
    }

    fun setDomePreset(preset: String) = mutateDraftConfig {
        domePreset = preset
    }

    fun setFlowerColor(color: String) = mutateDraftConfig {
        flowerColor = color
    }

    fun setColorMode(mode: String) = mutateDraftConfig {
        colorMode = mode
    }

    fun setLightIntensity(intensity: Float) = mutateDraftConfig {
        lightIntensity = intensity.coerceIn(0.50f, 2.00f)
    }

    fun setDynamicM3Theme(enabled: Boolean) = mutateDraftConfig {
        dynamicM3Theme = enabled
    }

    private fun mutateDraftConfig(block: SceneConfig.() -> Unit) {
        draftConfig.block()
        updateUiState()
        rendererRef?.setPreviewConfig(draftConfig)
    }

    private fun updateUiState() {
        val currentTab = _uiState.value.selectedTab
        val isPro = _uiState.value.isProUnlocked
        val priceText = _uiState.value.proPriceText
        val showDialog = _uiState.value.showProPurchaseDialog
        val toast = _uiState.value.toastMessage

        val newState = draftConfig.toUiState(
            tab = currentTab,
            isProUnlocked = isPro,
            proPriceText = priceText,
            showProDialog = showDialog,
            toast = toast
        )
        _uiState.value = newState
    }

    private fun SceneConfig.toUiState(
        tab: SettingsTab,
        isProUnlocked: Boolean = false,
        proPriceText: String? = null,
        showProDialog: Boolean = false,
        toast: String? = null
    ): WallpaperUiState {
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
                    scale = it.scale.coerceIn(0.50f, 2.00f),
                    isPro = ProPolicy.isFlowerPro(it.id) || ProPolicy.isElementPro(it.id)
                )
            }

        val hasProFeatures = ProPolicy.hasProFeatures(this)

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
            gyroParallaxEnabled = gyroParallaxEnabled,
            gyroSensitivity = gyroSensitivity.coerceIn(0.2f, 2.5f),
            autoTimeOfDayDome = autoTimeOfDayDome,
            domePreset = domePreset ?: "meadow_bokeh",
            flowerColor = flowerColor ?: "multicolor",
            colorMode = colorMode ?: "natural",
            lightIntensity = lightIntensity.coerceIn(0.50f, 2.00f),
            dynamicM3Theme = dynamicM3Theme,
            isProUnlocked = isProUnlocked,
            hasDraftProFeatures = hasProFeatures,
            proPriceText = proPriceText,
            showProPurchaseDialog = showProDialog,
            toastMessage = toast
        )
    }
}
