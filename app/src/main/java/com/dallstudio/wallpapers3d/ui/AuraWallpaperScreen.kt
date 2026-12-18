package com.dallstudio.wallpapers3d.ui

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import com.dallstudio.wallpapers3d.BuildConfig
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.dallstudio.wallpapers3d.R
import com.dallstudio.wallpapers3d.gl.SceneRenderer
import com.dallstudio.wallpapers3d.model.ProPolicy
import com.dallstudio.wallpapers3d.model.SceneRepository
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt

private data class VisualChipOption(
    val id: String,
    @param:StringRes val labelRes: Int,
    val colors: List<Color>
)

private data class FlowerSwatchOption(
    val id: String,
    @param:StringRes val labelRes: Int,
    val colors: List<Color>,
    val isSweep: Boolean = false,
    val darkCheckIcon: Boolean = false
)

private data class FlowerModelChipOption(
    val id: String,
    @param:StringRes val labelRes: Int,
    @param:DrawableRes val iconRes: Int
)

private val FlowerModelOptions = listOf(
    FlowerModelChipOption(
        id = SceneRepository.ID_FLORES,
        labelRes = R.string.element_flores,
        iconRes = R.drawable.ic_flower_bouquet
    ),
    FlowerModelChipOption(
        id = SceneRepository.ID_TULIPAN,
        labelRes = R.string.element_tulip,
        iconRes = R.drawable.ic_flower_tulip
    ),
    FlowerModelChipOption(
        id = SceneRepository.ID_ROSE_PETALS,
        labelRes = R.string.element_rose,
        iconRes = R.drawable.ic_flower_rose
    ),
    FlowerModelChipOption(
        id = SceneRepository.ID_LIRIOS,
        labelRes = R.string.element_lilies,
        iconRes = R.drawable.ic_flower_lily
    ),
    FlowerModelChipOption(
        id = SceneRepository.ID_ORQUIDEA,
        labelRes = R.string.element_orchids,
        iconRes = R.drawable.ic_flower_orchid
    )
)

private val DomePresetOptions = listOf(
    VisualChipOption(
        id = "auto_time_of_day",
        labelRes = R.string.dome_auto_time_of_day,
        colors = listOf(Color(0xFF00B0FF), Color(0xFFFFAB40))
    ),
    VisualChipOption(
        id = "meadow_bokeh",
        labelRes = R.string.dome_meadow_bokeh,
        colors = listOf(Color(0xFF5E9C54), Color(0xFFC7E298))
    ),
    VisualChipOption(
        id = "spring_sky",
        labelRes = R.string.dome_spring_sky,
        colors = listOf(Color(0xFF64B5F6), Color(0xFFE1F5FE))
    ),
    VisualChipOption(
        id = "starry_night",
        labelRes = R.string.dome_starry_night,
        colors = listOf(Color(0xFF0B1B3D), Color(0xFF2C3E6B))
    ),
    VisualChipOption(
        id = "golden_sunset",
        labelRes = R.string.dome_golden_sunset,
        colors = listOf(Color(0xFFE65100), Color(0xFFFFB74D))
    ),
    VisualChipOption(
        id = "pastel_dream",
        labelRes = R.string.dome_pastel_dream,
        colors = listOf(Color(0xFFCE93D8), Color(0xFFF8BBD0))
    ),
    VisualChipOption(
        id = "aurora_boreal",
        labelRes = R.string.dome_aurora_boreal,
        colors = listOf(Color(0xFF0D47A1), Color(0xFF00E676))
    ),
    VisualChipOption(
        id = "biolumi_forest",
        labelRes = R.string.dome_biolumi_forest,
        colors = listOf(Color(0xFF1A237E), Color(0xFFE040FB))
    ),
    VisualChipOption(
        id = "crimson_dusk",
        labelRes = R.string.dome_crimson_dusk,
        colors = listOf(Color(0xFF880E4F), Color(0xFFFF5252))
    ),
    VisualChipOption(
        id = "distant_lightning",
        labelRes = R.string.dome_distant_lightning,
        colors = listOf(Color(0xFF311B92), Color(0xFF7C4DFF))
    )
)

private val FlowerColorSwatches = listOf(
    FlowerSwatchOption(
        id = "multicolor",
        labelRes = R.string.color_multicolor,
        colors = listOf(
            Color(0xFFE53935), Color(0xFFF48FB1), Color(0xFFFDD835),
            Color(0xFF1E88E5), Color(0xFF8E24AA)
        ),
        isSweep = true
    ),
    FlowerSwatchOption(
        id = "red",
        labelRes = R.string.color_red,
        colors = listOf(Color(0xFFD32F2F), Color(0xFFFF6666))
    ),
    FlowerSwatchOption(
        id = "pink",
        labelRes = R.string.color_pink,
        colors = listOf(Color(0xFFE91E63), Color(0xFFF48FB1))
    ),
    FlowerSwatchOption(
        id = "yellow",
        labelRes = R.string.color_yellow,
        colors = listOf(Color(0xFFFBC02D), Color(0xFFFFF176)),
        darkCheckIcon = true
    ),
    FlowerSwatchOption(
        id = "white",
        labelRes = R.string.color_white,
        colors = listOf(Color(0xFFECEFF1), Color(0xFFFFFFFF)),
        darkCheckIcon = true
    ),
    FlowerSwatchOption(
        id = "blue",
        labelRes = R.string.color_blue,
        colors = listOf(Color(0xFF1976D2), Color(0xFF64B5F6))
    ),
    FlowerSwatchOption(
        id = "purple",
        labelRes = R.string.color_purple,
        colors = listOf(Color(0xFF7B1FA2), Color(0xFFBA68C8))
    )
)

private val ColorModeOptions = listOf(
    VisualChipOption(
        id = "natural",
        labelRes = R.string.profile_natural,
        colors = listOf(Color(0xFF4CAF50), Color(0xFF81C784))
    ),
    VisualChipOption(
        id = "vibrant",
        labelRes = R.string.profile_vibrant,
        colors = listOf(Color(0xFFFF5722), Color(0xFFFF9800))
    ),
    VisualChipOption(
        id = "pastel",
        labelRes = R.string.profile_pastel,
        colors = listOf(Color(0xFFB388FF), Color(0xFFFF80AB))
    ),
    VisualChipOption(
        id = "mono_amoled",
        labelRes = R.string.profile_mono_amoled,
        colors = listOf(Color(0xFF212121), Color(0xFFE0E0E0))
    ),
    VisualChipOption(
        id = "warm_gold",
        labelRes = R.string.profile_warm_gold,
        colors = listOf(Color(0xFFFF8F00), Color(0xFFFFD54F))
    )
)



private fun SettingsTab.iconRes(): Int = when (this) {
    SettingsTab.SCENE -> R.string.tab_scene
    SettingsTab.MOVEMENT -> R.string.tab_movement
    SettingsTab.STYLE -> R.string.tab_style
    SettingsTab.ABOUT -> R.string.tab_about
}

@Composable
fun AuraWallpaperScreen(
    uiState: WallpaperUiState,
    viewModel: WallpaperViewModel,
    onApplyLiveWallpaper: () -> Unit,
    snackbarHostState: SnackbarHostState
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val configuration = LocalConfiguration.current

    var isSheetExpanded by rememberSaveable { mutableStateOf(true) }
    var showGestureHint by remember { mutableStateOf(true) }

    val sceneRenderer = remember(context) {
        SceneRenderer(context).apply {
            setSheetCoverFraction(0.54f)
        }
    }
    val glView = remember(context, sceneRenderer) {
        InteractiveGlView(context, sceneRenderer)
    }

    // Toast / Snackbar notifications from ProManager or ViewModel
    LaunchedEffect(uiState.toastMessage) {
        uiState.toastMessage?.let { msg ->
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(msg)
            viewModel.clearToastMessage()
        }
    }

    DisposableEffect(glView) {
        glView.setOnUserInteractionListener {
            showGestureHint = false
        }
        onDispose {
            glView.setOnUserInteractionListener(null)
        }
    }

    LaunchedEffect(isSheetExpanded) {
        sceneRenderer.setSheetCoverFraction(if (isSheetExpanded) 0.54f else 0.04f)
    }

    DisposableEffect(lifecycleOwner, sceneRenderer, glView) {
        viewModel.attachRenderer(sceneRenderer)
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    glView.onResume()
                    viewModel.reloadFromDisk()
                }
                Lifecycle.Event.ON_PAUSE -> {
                    glView.onPause()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            viewModel.attachRenderer(null)
        }
    }

    val expandedBodyHeight = (configuration.screenHeightDp * 0.44f).coerceIn(250f, 440f).dp

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // 1. Full-Screen Interactive Live 3D OpenGL ES 2.0 Preview
        AndroidView(
            factory = { glView },
            modifier = Modifier.fillMaxSize()
        )

        // 2a. Floating M3 Top Brand Pill
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .align(Alignment.TopStart),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.84f),
                border = BorderStroke(
                    1.dp,
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                )
            ) {
                Row(
                    modifier = Modifier.padding(
                        start = 10.dp,
                        top = 6.dp,
                        end = 12.dp,
                        bottom = 6.dp
                    ),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_cube),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(19.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.brand_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = stringResource(R.string.brand_badge),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }

        // 2b. Floating PRO Status / Indicator Badge
        if (uiState.isProUnlocked) {
            Surface(
                shape = CircleShape,
                color = Color(0xFFFFB703),
                modifier = Modifier
                    .statusBarsPadding()
                    .padding(end = 16.dp, top = 10.dp)
                    .align(Alignment.TopEnd)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.pro_badge_active),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF000000)
                    )
                }
            }
        } else if (uiState.hasDraftProFeatures) {
            Surface(
                onClick = { viewModel.showProPurchaseDialog() },
                shape = CircleShape,
                color = Color(0xFFFFB703),
                modifier = Modifier
                    .statusBarsPadding()
                    .padding(end = 16.dp, top = 10.dp)
                    .align(Alignment.TopEnd)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.pro_preview_badge),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF000000)
                    )
                }
            }
        }

        // 3. Bottom Stack: Viewport Floating Controls + Collapsible M3 BottomSheet
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
        ) {
            // Viewport Overlay: Auto-fading Gesture Hint (left) + Fullscreen & Recenter Buttons (right)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                androidx.compose.animation.AnimatedVisibility(
                    visible = showGestureHint,
                    enter = fadeIn(animationSpec = tween(250)),
                    exit = fadeOut(animationSpec = tween(420)),
                    modifier = Modifier.align(Alignment.CenterStart)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.82f),
                        border = BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                        )
                    ) {
                        Text(
                            text = stringResource(R.string.hint_gesture_controls),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.align(Alignment.CenterEnd),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val previewBtnContainer by animateColorAsState(
                        targetValue = if (!isSheetExpanded) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.90f)
                        },
                        label = "PreviewToggleBg"
                    )
                    val previewBtnContent by animateColorAsState(
                        targetValue = if (!isSheetExpanded) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        label = "PreviewToggleFg"
                    )

                    FilledTonalIconButton(
                        onClick = { isSheetExpanded = !isSheetExpanded },
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = previewBtnContainer,
                            contentColor = previewBtnContent
                        ),
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            painter = painterResource(
                                if (isSheetExpanded) R.drawable.ic_fullscreen else R.drawable.ic_fullscreen_exit
                            ),
                            contentDescription = stringResource(
                                if (isSheetExpanded) R.string.cd_fullscreen_preview else R.string.cd_show_controls
                            ),
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    FilledTonalIconButton(
                        onClick = {
                            sceneRenderer.resetView()
                            scope.launch {
                                snackbarHostState.currentSnackbarData?.dismiss()
                                snackbarHostState.showSnackbar(context.getString(R.string.msg_view_centered))
                            }
                        },
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.90f),
                            contentColor = MaterialTheme.colorScheme.onSurface
                        ),
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_center),
                            contentDescription = stringResource(R.string.cd_recenter_view),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            // Collapsible Material 3 Dark BottomSheet
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow.copy(
                    alpha = if (isSheetExpanded) 0.98f else 0.92f
                ),
                border = BorderStroke(
                    1.dp,
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                )
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Draggable & Tappable M3 Top Handle
                    CollapsibleSheetHandle(
                        isExpanded = isSheetExpanded,
                        onToggle = { isSheetExpanded = !isSheetExpanded },
                        onSetExpanded = { isSheetExpanded = it }
                    )

                    // Collapsible Controls Body (Navigation Tabs + Scrollable Options)
                    AnimatedVisibility(
                        visible = isSheetExpanded,
                        enter = expandVertically(
                            animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing),
                            expandFrom = Alignment.Top
                        ) + fadeIn(animationSpec = tween(220)),
                        exit = shrinkVertically(
                            animationSpec = tween(durationMillis = 270, easing = FastOutSlowInEasing),
                            shrinkTowards = Alignment.Top
                        ) + fadeOut(animationSpec = tween(170))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(expandedBodyHeight)
                        ) {
                            // Compact Icon + Short Label Navigation Tabs
                            CompactNavigationTabs(
                                selectedTab = uiState.selectedTab,
                                onSelectTab = viewModel::selectTab
                            )

                            Spacer(modifier = Modifier.height(6.dp))

                            // Animated Scrollable Tab Content
                            AnimatedContent(
                                targetState = uiState.selectedTab,
                                transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                                label = "SettingsTabTransition",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                            ) { activeTab ->
                                val scrollState = rememberScrollState()
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .verticalScroll(scrollState)
                                        .padding(top = 6.dp, bottom = 14.dp),
                                    verticalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    when (activeTab) {
                                        SettingsTab.SCENE -> SceneTabContent(uiState, viewModel)
                                        SettingsTab.MOVEMENT -> MovementTabContent(uiState, viewModel)
                                        SettingsTab.STYLE -> StyleTabContent(uiState, viewModel)
                                        SettingsTab.ABOUT -> AboutTabContent(
                                            isProUnlocked = uiState.isProUnlocked,
                                            onOpenUrl = { url ->
                                                try {
                                                    context.startActivity(
                                                        Intent(Intent.ACTION_VIEW, Uri.parse(url))
                                                    )
                                                } catch (_: Exception) {
                                                    scope.launch {
                                                        snackbarHostState.currentSnackbarData?.dismiss()
                                                        snackbarHostState.showSnackbar(
                                                            context.getString(R.string.msg_link_open_error)
                                                        )
                                                    }
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Compact Pinned Bottom Bar for Primary CTA
                    CompactApplyBottomBar(
                        isExpanded = isSheetExpanded,
                        hasProFeatures = uiState.hasDraftProFeatures,
                        isProUnlocked = uiState.isProUnlocked,
                        proPriceText = uiState.proPriceText,
                        onExpandControls = { isSheetExpanded = true },
                        onApply = {
                            viewModel.applyWallpaperToSystem {
                                onApplyLiveWallpaper()
                            }
                        }
                    )
                }
            }
        }

        // PRO Purchase Dialog Modal
        if (uiState.showProPurchaseDialog) {
            ProPurchaseDialog(
                priceText = uiState.proPriceText,
                onBuy = {
                    activity?.let { viewModel.buyPro(it) }
                },
                onRestore = {
                    viewModel.restorePurchases()
                },
                onDismiss = {
                    viewModel.dismissProPurchaseDialog()
                }
            )
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 72.dp)
        )
    }
}

@Composable
private fun ProBadgeChip(modifier: Modifier = Modifier) {
    Surface(
        shape = CircleShape,
        color = Color(0xFFFFB703),
        modifier = modifier
    ) {
        Text(
            text = stringResource(R.string.pro_badge_chip),
            fontSize = 9.sp,
            lineHeight = 11.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF000000),
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun ProPurchaseDialog(
    priceText: String?,
    onBuy: () -> Unit,
    onRestore: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            Button(
                onClick = onBuy,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFFFFB703),
                    contentColor = Color(0xFF000000)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = priceText?.let { stringResource(R.string.pro_btn_unlock_price, it) } ?: stringResource(R.string.pro_btn_unlock_one_time),
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
            }
        },
        dismissButton = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onRestore) {
                    Text(
                        text = stringResource(R.string.pro_btn_restore),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                TextButton(onClick = onDismiss) {
                    Text(
                        text = stringResource(R.string.btn_cancel),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        icon = {
            Surface(
                shape = CircleShape,
                color = Color(0xFFFFB703).copy(alpha = 0.2f),
                modifier = Modifier.size(56.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(text = "✨", fontSize = 28.sp)
                }
            }
        },
        title = {
            Text(
                text = stringResource(R.string.pro_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(top = 8.dp)
            ) {
                Text(
                    text = stringResource(R.string.pro_unlock_description),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                ProFeatureItem(text = stringResource(R.string.pro_feature_models))
                ProFeatureItem(text = stringResource(R.string.pro_feature_atmospheres))
                ProFeatureItem(text = stringResource(R.string.pro_feature_elements))
                ProFeatureItem(text = stringResource(R.string.pro_feature_palettes))
            }
        },
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(24.dp)
    )
}

@Composable
private fun ProFeatureItem(text: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.size(6.dp)
        ) {}
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun CollapsibleSheetHandle(
    isExpanded: Boolean,
    onToggle: () -> Unit,
    onSetExpanded: (Boolean) -> Unit
) {
    var cumulativeDrag by remember { mutableFloatStateOf(0f) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                role = Role.Button,
                onClickLabel = stringResource(
                    if (isExpanded) R.string.cd_collapse_controls else R.string.cd_expand_controls
                ),
                onClick = onToggle
            )
            .pointerInput(isExpanded) {
                detectVerticalDragGestures(
                    onDragStart = { cumulativeDrag = 0f },
                    onVerticalDrag = { change, dragAmount ->
                        change.consume()
                        cumulativeDrag += dragAmount
                        if (isExpanded && cumulativeDrag > 48f) {
                            cumulativeDrag = 0f
                            onSetExpanded(false)
                        } else if (!isExpanded && cumulativeDrag < -36f) {
                            cumulativeDrag = 0f
                            onSetExpanded(true)
                        }
                    }
                )
            }
            .padding(top = 10.dp, bottom = if (isExpanded) 8.dp else 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .width(38.dp)
                .height(4.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.48f))
        )
        if (!isExpanded) {
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = stringResource(R.string.sheet_handle_expand_hint),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.80f)
            )
        }
    }
}

@Composable
private fun CompactNavigationTabs(
    selectedTab: SettingsTab,
    onSelectTab: (SettingsTab) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            SettingsTab.entries.forEach { tab ->
                val isSelected = selectedTab == tab
                val bgColor by animateColorAsState(
                    targetValue = if (isSelected) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        Color.Transparent
                    },
                    animationSpec = tween(180),
                    label = "TabBg"
                )
                val contentColor by animateColorAsState(
                    targetValue = if (isSelected) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    animationSpec = tween(180),
                    label = "TabFg"
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(bgColor)
                        .clickable(
                            role = Role.Tab,
                            onClick = { onSelectTab(tab) }
                        )
                        .semantics { selected = isSelected }
                        .padding(vertical = 7.dp, horizontal = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    val tabIconRes = when (tab) {
                        SettingsTab.SCENE -> R.drawable.ic_flower_bouquet
                        SettingsTab.MOVEMENT -> R.drawable.ic_motion
                        SettingsTab.STYLE -> R.drawable.ic_palette
                        SettingsTab.ABOUT -> R.drawable.ic_info
                    }
                    Icon(
                        painter = painterResource(tabIconRes),
                        contentDescription = null,
                        tint = contentColor,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = stringResource(tab.titleRes),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Clip,
                        fontSize = 11.5.sp,
                        lineHeight = 14.sp,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        color = contentColor
                    )
                }
            }
        }
    }
}

@Composable
private fun CompactApplyBottomBar(
    isExpanded: Boolean,
    hasProFeatures: Boolean,
    isProUnlocked: Boolean,
    proPriceText: String?,
    onExpandControls: () -> Unit,
    onApply: () -> Unit
) {
    val isUnpaidPro = hasProFeatures && !isProUnlocked

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        HorizontalDivider(
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (!isExpanded) {
                FilledTonalButton(
                    onClick = onExpandControls,
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 14.dp),
                    modifier = Modifier.height(42.dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_palette),
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.btn_settings),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            Button(
                onClick = onApply,
                shape = CircleShape,
                contentPadding = PaddingValues(horizontal = 18.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isUnpaidPro) Color(0xFFFFB703) else MaterialTheme.colorScheme.primary,
                    contentColor = if (isUnpaidPro) Color(0xFF000000) else MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(42.dp)
            ) {
                Icon(
                    painter = painterResource(if (isUnpaidPro) R.drawable.ic_cube else R.drawable.ic_wallpaper),
                    contentDescription = null,
                    modifier = Modifier.size(17.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isUnpaidPro) {
                        proPriceText?.let { stringResource(R.string.pro_btn_unlock_price, it) } ?: stringResource(R.string.pro_btn_unlock_apply)
                    } else {
                        stringResource(R.string.btn_apply_wallpaper)
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun IconOptionChip(
    option: FlowerModelChipOption,
    selected: Boolean,
    isPro: Boolean,
    onClick: () -> Unit
) {
    val containerColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = tween(160),
        label = "IconChipBg"
    )
    val labelColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.onSecondaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = tween(160),
        label = "IconChipFg"
    )
    val iconTint by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = tween(160),
        label = "IconChipTint"
    )
    val borderColor = if (selected) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.85f)
    } else {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
    }

    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = containerColor,
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier.padding(start = 10.dp, end = 12.dp, top = 7.dp, bottom = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                painter = painterResource(option.iconRes),
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(7.dp))
            Text(
                text = stringResource(option.labelRes),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = labelColor,
                maxLines = 1
            )
            if (isPro) {
                Spacer(modifier = Modifier.width(6.dp))
                ProBadgeChip()
            }
        }
    }
}

@Composable
private fun VisualOptionChip(
    option: VisualChipOption,
    selected: Boolean,
    isPro: Boolean,
    onClick: () -> Unit
) {
    val containerColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = tween(160),
        label = "ChipBg"
    )
    val labelColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.onSecondaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = tween(160),
        label = "ChipFg"
    )
    val borderColor = if (selected) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.85f)
    } else {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
    }

    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = containerColor,
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier.padding(start = 10.dp, end = 12.dp, top = 7.dp, bottom = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(option.colors))
                    .border(
                        width = 1.dp,
                        color = Color.White.copy(alpha = 0.32f),
                        shape = CircleShape
                    )
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(option.labelRes),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = labelColor,
                maxLines = 1
            )
            if (isPro) {
                Spacer(modifier = Modifier.width(6.dp))
                ProBadgeChip()
            }
        }
    }
}

@Composable
private fun FlowerColorSwatch(
    option: FlowerSwatchOption,
    selected: Boolean,
    isPro: Boolean,
    onClick: () -> Unit
) {
    val label = stringResource(option.labelRes)
    val ringWidth by animateDpAsState(
        targetValue = if (selected) 2.5.dp else 0.dp,
        animationSpec = tween(160),
        label = "SwatchRing"
    )
    val brush = remember(option.id) {
        if (option.isSweep) {
            Brush.sweepGradient(option.colors)
        } else {
            Brush.linearGradient(option.colors)
        }
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(46.dp)
            .clip(CircleShape)
            .then(
                if (selected) {
                    Modifier.border(
                        width = ringWidth,
                        color = MaterialTheme.colorScheme.primary,
                        shape = CircleShape
                    )
                } else {
                    Modifier
                }
            )
            .clickable(onClick = onClick)
            .semantics {
                contentDescription = label
                role = Role.RadioButton
                this.selected = selected
            }
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(if (selected) 35.dp else 38.dp)
                .clip(CircleShape)
                .background(brush)
                .border(
                    width = 1.dp,
                    color = Color.White.copy(alpha = if (selected) 0.55f else 0.24f),
                    shape = CircleShape
                )
        ) {
            if (selected) {
                Icon(
                    painter = painterResource(R.drawable.ic_check),
                    contentDescription = null,
                    tint = if (option.darkCheckIcon) Color(0xFF151821) else Color.White,
                    modifier = Modifier.size(17.dp)
                )
            }
        }
        if (isPro) {
            ProBadgeChip(
                modifier = Modifier
                    .align(Alignment.TopEnd)
            )
        }
    }
}

@Composable
private fun SceneTabContent(
    uiState: WallpaperUiState,
    viewModel: WallpaperViewModel
) {
    Column {
        SectionHeader(stringResource(R.string.section_garden_elements))
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(FlowerModelOptions, key = { it.id }) { option ->
                IconOptionChip(
                    option = option,
                    selected = uiState.activeFlowerId == option.id,
                    isPro = ProPolicy.isFlowerPro(option.id),
                    onClick = { viewModel.selectFlowerModel(option.id) }
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        SettingsCard {
            uiState.elements.forEachIndexed { index, element ->
                if (index > 0) {
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                }
                val elementTitle = when (element.id) {
                    SceneRepository.ID_FLORES -> stringResource(R.string.element_flores)
                    SceneRepository.ID_ROSE_PETALS -> stringResource(R.string.element_rose)
                    SceneRepository.ID_TULIPAN -> stringResource(R.string.element_tulip)
                    SceneRepository.ID_LIRIOS -> stringResource(R.string.element_lilies)
                    SceneRepository.ID_ORQUIDEA -> stringResource(R.string.element_orchids)
                    SceneRepository.ID_MUSGO -> stringResource(R.string.element_moss)
                    SceneRepository.ID_CLUMP -> stringResource(R.string.element_wildflowers)
                    SceneRepository.ID_HONGOS -> stringResource(R.string.element_mushrooms)
                    else -> element.displayName
                }
                SwitchSettingRow(
                    title = elementTitle,
                    subtitle = stringResource(R.string.element_visibility_subtitle),
                    checked = element.visible,
                    isPro = element.isPro,
                    onCheckedChange = { viewModel.setElementVisible(element.id, it) }
                )
                val sizeLabel = stringResource(
                    when (element.id) {
                        SceneRepository.ID_FLORES -> R.string.size_flores
                        SceneRepository.ID_ROSE_PETALS -> R.string.size_rose
                        SceneRepository.ID_TULIPAN -> R.string.size_tulip
                        SceneRepository.ID_LIRIOS -> R.string.size_lilies
                        SceneRepository.ID_ORQUIDEA -> R.string.size_orchids
                        SceneRepository.ID_MUSGO -> R.string.size_moss
                        SceneRepository.ID_CLUMP -> R.string.size_wildflowers
                        SceneRepository.ID_HONGOS -> R.string.size_mushrooms
                        else -> R.string.size_default
                    }
                )
                SliderSettingRow(
                    title = sizeLabel,
                    valueLabel = String.format(Locale.US, "%.2fx", element.scale),
                    value = element.scale,
                    valueRange = 0.50f..2.00f,
                    onValueChange = { viewModel.setElementScale(element.id, it) }
                )
            }
        }
    }

    Column {
        SectionHeader(stringResource(R.string.section_dome_atmosphere))
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(DomePresetOptions, key = { it.id }) { option ->
                val isSelected = if (option.id == "auto_time_of_day") {
                    uiState.autoTimeOfDayDome
                } else {
                    !uiState.autoTimeOfDayDome && uiState.domePreset == option.id
                }
                VisualOptionChip(
                    option = option,
                    selected = isSelected,
                    isPro = ProPolicy.isDomePro(option.id),
                    onClick = {
                        if (option.id == "auto_time_of_day") {
                            viewModel.setAutoTimeOfDayDome(true)
                        } else {
                            viewModel.setAutoTimeOfDayDome(false)
                            viewModel.setDomePreset(option.id)
                        }
                    }
                )
            }
        }
    }

    Column {
        SectionHeader(stringResource(R.string.section_camera_framing))
        SettingsCard {
            val zoomNorm = (ln(uiState.cameraZoom.coerceIn(1.0f, 60.0f).toDouble()) / ln(60.0)).toFloat()
            SliderSettingRow(
                title = stringResource(R.string.setting_camera_zoom),
                valueLabel = String.format(Locale.US, "%.1fx", uiState.cameraZoom),
                value = zoomNorm,
                valueRange = 0f..1f,
                onValueChange = { p ->
                    viewModel.setCameraZoom(60.0.pow(p.toDouble()).toFloat())
                }
            )
            SliderSettingRow(
                title = stringResource(R.string.setting_scene_scale),
                valueLabel = String.format(Locale.US, "%.2fx", uiState.globalScale),
                value = uiState.globalScale,
                valueRange = 1.0f..5.0f,
                onValueChange = { viewModel.setGlobalScale(it) }
            )
            SliderSettingRow(
                title = stringResource(R.string.setting_focus_height),
                valueLabel = String.format(Locale.US, "%+.2f", uiState.targetYOffset),
                value = uiState.targetYOffset,
                valueRange = -1.0f..1.0f,
                onValueChange = { viewModel.setTargetYOffset(it) }
            )
        }
    }
}

@Composable
private fun MovementTabContent(
    uiState: WallpaperUiState,
    viewModel: WallpaperViewModel
) {
    Column {
        SectionHeader(stringResource(R.string.section_horizontal_rotation))
        SettingsCard {
            SwitchSettingRow(
                title = stringResource(R.string.setting_launcher_swipe_title),
                subtitle = stringResource(R.string.setting_launcher_swipe_subtitle),
                checked = uiState.launcherSwipeEnabled,
                onCheckedChange = { viewModel.setLauncherSwipeEnabled(it) }
            )
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                modifier = Modifier.padding(vertical = 4.dp)
            )
            SliderSettingRow(
                title = stringResource(R.string.setting_touch_yaw_sensitivity),
                valueLabel = String.format(Locale.US, "%.1fx", uiState.touchYawSensitivity),
                value = uiState.touchYawSensitivity,
                valueRange = 0.2f..2.5f,
                onValueChange = { viewModel.setTouchYawSensitivity(it) }
            )
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                modifier = Modifier.padding(vertical = 4.dp)
            )
            SwitchSettingRow(
                title = stringResource(R.string.setting_auto_rotate_title),
                subtitle = stringResource(R.string.setting_auto_rotate_subtitle),
                checked = uiState.autoRotateEnabled,
                onCheckedChange = { viewModel.setAutoRotateEnabled(it) }
            )
            SliderSettingRow(
                title = stringResource(R.string.setting_auto_rotate_speed),
                valueLabel = "${(uiState.autoRotateSpeed * 100f).roundToInt()}%",
                value = uiState.autoRotateSpeed,
                valueRange = 0.0f..2.0f,
                onValueChange = { viewModel.setAutoRotateSpeed(it) }
            )
            SwitchSettingRow(
                title = stringResource(R.string.setting_auto_rotate_reverse_title),
                subtitle = stringResource(R.string.setting_auto_rotate_reverse_subtitle),
                checked = uiState.autoRotateReverse,
                isPro = true,
                onCheckedChange = { viewModel.setAutoRotateReverse(it) }
            )
        }
    }

    Column {
        SectionHeader(stringResource(R.string.section_vertical_tilt))
        SettingsCard {
            SwitchSettingRow(
                title = stringResource(R.string.setting_touch_tilt_title),
                subtitle = stringResource(R.string.setting_touch_tilt_subtitle),
                checked = uiState.touchTiltEnabled,
                onCheckedChange = { viewModel.setTouchTiltEnabled(it) }
            )
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                modifier = Modifier.padding(vertical = 4.dp)
            )
            SliderSettingRow(
                title = stringResource(R.string.setting_touch_tilt_sensitivity),
                valueLabel = String.format(Locale.US, "%.1fx", uiState.touchTiltSensitivity),
                value = uiState.touchTiltSensitivity,
                valueRange = 0.2f..2.5f,
                onValueChange = { viewModel.setTouchTiltSensitivity(it) }
            )
            SliderSettingRow(
                title = stringResource(R.string.setting_default_pitch),
                valueLabel = "${uiState.defaultPitchDeg.roundToInt()}°",
                value = uiState.defaultPitchDeg,
                valueRange = -14.0f..78.0f,
                onValueChange = { viewModel.setDefaultPitchDeg(it) }
            )
        }
    }

    Column {
        SectionHeader(stringResource(R.string.setting_gyro_parallax))
        SettingsCard {
            SwitchSettingRow(
                title = stringResource(R.string.setting_gyro_parallax),
                subtitle = stringResource(R.string.setting_gyro_parallax_desc),
                checked = uiState.gyroParallaxEnabled,
                onCheckedChange = { viewModel.setGyroParallaxEnabled(it) }
            )
            if (uiState.gyroParallaxEnabled) {
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                    modifier = Modifier.padding(vertical = 4.dp)
                )
                SliderSettingRow(
                    title = stringResource(R.string.setting_touch_tilt_sensitivity),
                    valueLabel = String.format(Locale.US, "%.1fx", uiState.gyroSensitivity),
                    value = uiState.gyroSensitivity,
                    valueRange = 0.2f..2.5f,
                    onValueChange = { viewModel.setGyroSensitivity(it) }
                )
            }
        }
    }
}

@Composable
private fun StyleTabContent(
    uiState: WallpaperUiState,
    viewModel: WallpaperViewModel
) {
    Column {
        SectionHeader(stringResource(R.string.section_dome_atmosphere))
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(DomePresetOptions, key = { it.id }) { option ->
                val isSelected = if (option.id == "auto_time_of_day") {
                    uiState.autoTimeOfDayDome
                } else {
                    !uiState.autoTimeOfDayDome && uiState.domePreset == option.id
                }
                VisualOptionChip(
                    option = option,
                    selected = isSelected,
                    isPro = ProPolicy.isDomePro(option.id),
                    onClick = {
                        if (option.id == "auto_time_of_day") {
                            viewModel.setAutoTimeOfDayDome(true)
                        } else {
                            viewModel.setAutoTimeOfDayDome(false)
                            viewModel.setDomePreset(option.id)
                        }
                    }
                )
            }
        }
    }

    Column {
        val activeSwatchRes = FlowerColorSwatches
            .firstOrNull { it.id == uiState.flowerColor }?.labelRes ?: R.string.color_multicolor
        SectionHeader(
            title = stringResource(R.string.section_flower_color),
            trailingBadge = stringResource(activeSwatchRes)
        )
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(FlowerColorSwatches, key = { it.id }) { swatch ->
                FlowerColorSwatch(
                    option = swatch,
                    selected = uiState.flowerColor == swatch.id,
                    isPro = ProPolicy.isFlowerColorPro(swatch.id),
                    onClick = { viewModel.setFlowerColor(swatch.id) }
                )
            }
        }
    }

    Column {
        SectionHeader(stringResource(R.string.section_color_profile))
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(ColorModeOptions, key = { it.id }) { option ->
                VisualOptionChip(
                    option = option,
                    selected = uiState.colorMode == option.id,
                    isPro = ProPolicy.isColorModePro(option.id),
                    onClick = { viewModel.setColorMode(option.id) }
                )
            }
        }
    }

    Column {
        SectionHeader(stringResource(R.string.section_lighting_theme))
        SettingsCard {
            SliderSettingRow(
                title = stringResource(R.string.setting_light_intensity),
                valueLabel = String.format(Locale.US, "%.2fx", uiState.lightIntensity),
                value = uiState.lightIntensity,
                valueRange = 0.50f..2.00f,
                onValueChange = { viewModel.setLightIntensity(it) }
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                    modifier = Modifier.padding(vertical = 4.dp)
                )
                SwitchSettingRow(
                    title = stringResource(R.string.setting_dynamic_theme_title),
                    subtitle = stringResource(R.string.setting_dynamic_theme_subtitle),
                    checked = uiState.dynamicM3Theme,
                    onCheckedChange = { viewModel.setDynamicM3Theme(it) }
                )
            }
        }
    }
}

@Composable
private fun AboutTabContent(
    isProUnlocked: Boolean,
    onOpenUrl: (String) -> Unit
) {
    Column {
        SectionHeader(stringResource(R.string.section_developer))
        SettingsCard {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            painter = painterResource(R.drawable.ic_cube),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = stringResource(R.string.about_dev_name),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Text(
                                text = stringResource(R.string.about_app_version, BuildConfig.VERSION_NAME),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                        if (isProUnlocked) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                shape = CircleShape,
                                color = Color(0xFFFFB703)
                            ) {
                                Text(
                                    text = stringResource(R.string.pro_badge_active),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF000000),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = stringResource(R.string.about_dev_tagline),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = stringResource(R.string.about_dev_bio),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(12.dp))

            Button(
                onClick = { onOpenUrl("https://dall-studio.web.app") },
                shape = CircleShape,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = stringResource(R.string.about_visit_website),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }

    Column {
        SectionHeader(stringResource(R.string.section_links_contact))
        SettingsCard {
            AboutLinkRow(
                title = stringResource(R.string.about_link_portfolio_title),
                subtitle = stringResource(R.string.about_link_portfolio_subtitle),
                onClick = { onOpenUrl("https://dall-studio.web.app") }
            )
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                modifier = Modifier.padding(vertical = 4.dp)
            )
            AboutLinkRow(
                title = stringResource(R.string.about_link_playstore_title),
                subtitle = stringResource(R.string.about_link_playstore_subtitle),
                onClick = { onOpenUrl("https://play.google.com/store/apps/dev?id=7787263335758620240") }
            )
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                modifier = Modifier.padding(vertical = 4.dp)
            )
            AboutLinkRow(
                title = stringResource(R.string.about_link_telegram_title),
                subtitle = stringResource(R.string.about_link_telegram_subtitle),
                onClick = { onOpenUrl("https://t.me/dall_studioficial") }
            )
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                modifier = Modifier.padding(vertical = 4.dp)
            )
            AboutLinkRow(
                title = stringResource(R.string.about_link_facebook_title),
                subtitle = stringResource(R.string.about_link_facebook_subtitle),
                onClick = { onOpenUrl("https://facebook.com") }
            )
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                modifier = Modifier.padding(vertical = 4.dp)
            )
            AboutLinkRow(
                title = stringResource(R.string.about_link_email_title),
                subtitle = stringResource(R.string.about_link_email_subtitle),
                onClick = { onOpenUrl("mailto:dall.studioficial@gmail.com") }
            )
        }
    }

    Column {
        SectionHeader(stringResource(R.string.section_app_tech))
        SettingsCard {
            Text(
                text = stringResource(R.string.about_tech_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.about_tech_summary),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = stringResource(R.string.about_copyright),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.outline
            )
        }
    }
}

@Composable
private fun AboutLinkRow(
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Icon(
            painter = painterResource(R.drawable.ic_fullscreen),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
            modifier = Modifier.size(16.dp)
        )
    }
}

@Composable
private fun SectionHeader(
    title: String,
    trailingBadge: String? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            letterSpacing = 0.8.sp
        )
        if (trailingBadge != null) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh
            ) {
                Text(
                    text = trailingBadge,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }
        }
    }
}

@Composable
private fun SettingsCard(
    content: @Composable (ColumnScope.() -> Unit)
) {
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        ),
        border = BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            content = content
        )
    }
}

@Composable
private fun SwitchSettingRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    isPro: Boolean = false
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (isPro) {
                    Spacer(modifier = Modifier.width(6.dp))
                    ProBadgeChip()
                }
            }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}

@Composable
private fun SliderSettingRow(
    title: String,
    valueLabel: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp, bottom = 2.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.secondaryContainer
            ) {
                Text(
                    text = valueLabel,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                )
            }
        }
        Slider(
            value = value,
            valueRange = valueRange,
            onValueChange = onValueChange,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
