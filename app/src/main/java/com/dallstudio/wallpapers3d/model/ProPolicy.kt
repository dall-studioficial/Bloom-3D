package com.dallstudio.wallpapers3d.model

object ProPolicy {

    public const val PRODUCT_ID_PRO = "bloom-3d-pro"

    // Pro Flower Models
    val PRO_FLOWER_IDS = setOf(
        SceneRepository.ID_ROSE_PETALS,
        SceneRepository.ID_LIRIOS,
        SceneRepository.ID_ORQUIDEA
    )

    // Pro Secondary Elements
    val PRO_ELEMENT_IDS = setOf(
        SceneRepository.ID_HONGOS
    )

    // Pro Dome Atmospheres
    val PRO_DOME_PRESETS = setOf(
        "starry_night",
        "golden_sunset",
        "pastel_dream",
        "aurora_boreal",
        "biolumi_forest",
        "crimson_dusk",
        "distant_lightning"
    )

    // Pro Flower Colors
    val PRO_FLOWER_COLORS = setOf(
        "white",
        "blue",
        "purple"
    )

    // Pro Color Profiles
    val PRO_COLOR_MODES = setOf(
        "pastel",
        "mono_amoled",
        "warm_gold"
    )

    @JvmStatic fun isFlowerPro(flowerId: String): Boolean = PRO_FLOWER_IDS.contains(flowerId)
    @JvmStatic fun isElementPro(elementId: String): Boolean = PRO_ELEMENT_IDS.contains(elementId)
    @JvmStatic fun isDomePro(preset: String): Boolean = PRO_DOME_PRESETS.contains(preset)
    @JvmStatic fun isFlowerColorPro(color: String): Boolean = PRO_FLOWER_COLORS.contains(color)
    @JvmStatic fun isColorModePro(mode: String): Boolean = PRO_COLOR_MODES.contains(mode)
    @JvmStatic fun isAutoRotateReversePro(reverse: Boolean): Boolean = reverse

    /**
     * Returns true if the given SceneConfig contains any PRO features.
     */
    @JvmStatic
    fun hasProFeatures(config: SceneConfig): Boolean {
        // Check flower model
        val activeFlowerId = config.models.firstOrNull {
            it.visible && (it.id == SceneRepository.ID_FLORES
                    || it.id == SceneRepository.ID_ROSE_PETALS
                    || it.id == SceneRepository.ID_TULIPAN
                    || it.id == SceneRepository.ID_LIRIOS
                    || it.id == SceneRepository.ID_ORQUIDEA)
        }?.id
        if (activeFlowerId != null && isFlowerPro(activeFlowerId)) {
            return true
        }

        // Check secondary elements
        for (m in config.models) {
            if (m.visible && isElementPro(m.id)) {
                return true
            }
        }

        // Check dome preset
        if (config.domePreset != null && isDomePro(config.domePreset)) {
            return true
        }

        // Check flower color
        if (config.flowerColor != null && isFlowerColorPro(config.flowerColor)) {
            return true
        }

        // Check color mode
        if (config.colorMode != null && isColorModePro(config.colorMode)) {
            return true
        }

        // Check auto rotate reverse
        if (config.autoRotateReverse) {
            return true
        }

        return false
    }

    /**
     * Sanitizes a SceneConfig for non-PRO users before persisting to live wallpaper.
     * Reverts any PRO selections to free defaults.
     */
    @JvmStatic
    fun sanitizeForFreeUser(config: SceneConfig): SceneConfig {
        val sanitized = config.copy()

        // Sanitize flower selection if PRO
        val activeFlower = sanitized.models.firstOrNull {
            it.visible && (it.id == SceneRepository.ID_FLORES
                    || it.id == SceneRepository.ID_ROSE_PETALS
                    || it.id == SceneRepository.ID_TULIPAN
                    || it.id == SceneRepository.ID_LIRIOS
                    || it.id == SceneRepository.ID_ORQUIDEA)
        }
        if (activeFlower != null && isFlowerPro(activeFlower.id)) {
            for (m in sanitized.models) {
                if (m.id == SceneRepository.ID_FLORES) {
                    m.visible = true
                } else if (m.id == SceneRepository.ID_ROSE_PETALS
                    || m.id == SceneRepository.ID_ROSE_STEM
                    || m.id == SceneRepository.ID_TULIPAN
                    || m.id == SceneRepository.ID_LIRIOS
                    || m.id == SceneRepository.ID_ORQUIDEA
                ) {
                    m.visible = false
                }
            }
        }

        // Sanitize secondary PRO elements
        for (m in sanitized.models) {
            if (isElementPro(m.id)) {
                m.visible = false
            }
        }

        // Sanitize dome
        if (sanitized.domePreset != null && isDomePro(sanitized.domePreset)) {
            sanitized.domePreset = "meadow_bokeh"
        }

        // Sanitize flower color
        if (sanitized.flowerColor != null && isFlowerColorPro(sanitized.flowerColor)) {
            sanitized.flowerColor = "multicolor"
        }

        // Sanitize color mode
        if (sanitized.colorMode != null && isColorModePro(sanitized.colorMode)) {
            sanitized.colorMode = "natural"
        }

        // Sanitize reverse rotation
        if (sanitized.autoRotateReverse) {
            sanitized.autoRotateReverse = false
        }

        return sanitized
    }
}
