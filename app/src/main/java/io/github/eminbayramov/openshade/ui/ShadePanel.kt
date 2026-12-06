package io.github.eminbayramov.openshade.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import android.graphics.Bitmap
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AirplanemodeActive
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.BatteryFull
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.BrightnessMedium
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CropFree
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.eminbayramov.openshade.AppSettings
import io.github.eminbayramov.openshade.AppSettings.PanelTheme
import io.github.eminbayramov.openshade.tiles.Tile
import io.github.eminbayramov.openshade.tiles.TileController

data class ShadeState(
    val time: String,
    val date: String,
    val tiles: List<Tile>,
    val brightness: Float,
    val autoBrightness: Boolean,
    val volume: Float = 0f,
    /** Battery level in percent, or -1 when unknown. */
    val battery: Int = -1,
    /** True when the ringer is not in normal mode. */
    val vibrate: Boolean = false,
    val tileLayout: List<AppSettings.TileLayoutEntry> = AppSettings.DEFAULT_MATERIAL_LAYOUT,
)

interface ShadeActions {
    fun onTileClick(id: String)
    fun onTileLongClick(id: String)
    fun onBrightnessChange(value: Float)
    fun onAutoBrightnessToggle()
    fun onVolumeChange(value: Float)
    fun onRingerToggle()
    fun onShortcut(id: String)
    fun onGlobalAction(action: String)
    fun onSaveTileLayout(layout: List<AppSettings.TileLayoutEntry>)
    fun onResetTileLayout()
    fun onOpenSettings()
    fun onDismiss()
}

/**
 * Full-height panel. The background uses the surface color at [opacity]; when the
 * window blurs what is behind it, a lower opacity gives a frosted-glass look.
 */
@Composable
fun ShadePanel(
    visibility: MutableTransitionState<Boolean>,
    state: ShadeState,
    colors: ColorScheme,
    opacity: Float,
    theme: PanelTheme,
    backdrop: Bitmap?,
    actions: ShadeActions,
) {
    MaterialTheme(colorScheme = colors) {
        AnimatedVisibility(
            visibility,
            // The panel shows the moment the finger touches the edge, so it has to be
            // on screen within a frame or two to cover the stock shade.
            enter = fadeIn(tween(90)) + slideInVertically(tween(160)) { -it / 12 },
            exit = fadeOut(tween(180)) + slideOutVertically(tween(200)) { -it / 6 },
        ) {
            PanelSurface(state, opacity, theme, backdrop, actions)
        }
    }
}

@Composable
private fun PanelSurface(state: ShadeState, opacity: Float, theme: PanelTheme, backdrop: Bitmap?, actions: ShadeActions) {
    val colors = MaterialTheme.colorScheme
    // Fades from fully opaque (while the opening swipe is in progress) to the chosen opacity.
    val backgroundAlpha by animateFloatAsState(opacity, tween(500, easing = FastOutSlowInEasing), label = "panelOpacity")
    val isIos = theme == PanelTheme.IOS
    val panel: @Composable () -> Unit = {
    Column(
        Modifier
            .fillMaxSize()
            // The iOS style draws its own backdrop (see IosGlassScene).
            .then(if (isIos) Modifier else Modifier.background(colors.surfaceContainer.copy(alpha = backgroundAlpha)))
            // Tapping empty space closes the panel, like the stock shade.
            .clickable(remember { MutableInteractionSource() }, indication = null, onClick = actions::onDismiss)
            // Swipe up anywhere on the panel to close it.
            .pointerInput(Unit) {
                var total = 0f
                detectVerticalDragGestures(
                    onDragStart = { total = 0f },
                    onVerticalDrag = { _, dy -> total += dy },
                    onDragEnd = { if (total < -60f) actions.onDismiss() },
                )
            }
            .statusBarsPadding()
            .padding(horizontal = 16.dp)
            .padding(top = 12.dp, bottom = 12.dp),
    ) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (theme) {
                PanelTheme.IOS -> IosContent(state, actions)
                PanelTheme.HYPEROS -> HyperOsContent(state, actions)
                PanelTheme.MATERIAL -> MaterialExpressiveContent(state, actions)
            }
        }
        Spacer(Modifier.height(8.dp))
        Box(
            Modifier
                .align(Alignment.CenterHorizontally)
                .size(width = 36.dp, height = 4.dp)
                .clip(CircleShape)
                .background(colors.onSurfaceVariant.copy(alpha = 0.5f))
        )
    }
    }
    if (isIos) IosGlassScene(backdrop, glassBackgroundAlpha(backgroundAlpha), panel) else panel()
}

// region Android 16 Material 3 Expressive Quick Settings & Tile Editor

private data class ExpressiveTile(
    val id: String,
    val label: String,
    val subtitle: String,
    val icon: ImageVector,
    val active: Boolean,
    val onClick: () -> Unit,
    val onLongClick: () -> Unit,
)

private val ALL_EXPRESSIVE_TILE_IDS = listOf(
    TileController.WIFI,
    TileController.DATA,
    TileController.BLUETOOTH,
    TileController.DARK_MODE,
    TileController.AIRPLANE,
    TileController.BATTERY_SAVER,
    TileController.LOCATION,
    TileController.FLASHLIGHT,
    TileController.ROTATE,
    "auto_brightness",
    TileController.DND,
    "screenshot",
    TileController.HOTSPOT,
    TileController.SYNC,
    "calculator",
    "ringer",
    "alarm",
    "camera",
    "lock_screen",
    TileController.CAST,
    TileController.NFC,
    TileController.NIGHT_LIGHT,
    "music",
    "home",
)

private fun resolveExpressiveTile(id: String, state: ShadeState, actions: ShadeActions): ExpressiveTile? {
    state.tiles.firstOrNull { it.id == id }?.let { tile ->
        val label = if (tile.id == TileController.WIFI) "Wi-Fi" else tile.label
        return ExpressiveTile(
            id = tile.id,
            label = label,
            subtitle = tile.subtitle,
            icon = tile.icon,
            active = tile.active,
            onClick = { actions.onTileClick(tile.id) },
            onLongClick = { actions.onTileLongClick(tile.id) },
        )
    }
    return when (id) {
        "ringer" -> ExpressiveTile(
            id = id,
            label = if (state.vibrate) "Vibrate" else "Ring",
            subtitle = if (state.vibrate) "Vibrate" else "Normal",
            icon = if (state.vibrate) Icons.Rounded.Vibration else Icons.Rounded.Notifications,
            active = state.vibrate,
            onClick = actions::onRingerToggle,
            onLongClick = { actions.onShortcut("sound_settings") },
        )
        "auto_brightness" -> ExpressiveTile(
            id = id,
            label = "Auto brightness",
            subtitle = if (state.autoBrightness) "On" else "Off",
            icon = if (state.autoBrightness) Icons.Rounded.BrightnessAuto else Icons.Rounded.WbSunny,
            active = state.autoBrightness,
            onClick = actions::onAutoBrightnessToggle,
            onLongClick = { actions.onTileLongClick(TileController.ROTATE) },
        )
        "screenshot" -> ExpressiveTile(
            id = id,
            label = "Screenshot",
            subtitle = "Capture",
            icon = Icons.Rounded.CropFree,
            active = false,
            onClick = { actions.onGlobalAction("screenshot") },
            onLongClick = { actions.onGlobalAction("screenshot") },
        )
        "calculator" -> ExpressiveTile(
            id = id,
            label = "Calculator",
            subtitle = "Open",
            icon = Icons.Rounded.Calculate,
            active = false,
            onClick = { actions.onShortcut("calculator") },
            onLongClick = { actions.onShortcut("calculator") },
        )
        "music" -> ExpressiveTile(
            id = id,
            label = "Sound",
            subtitle = "Settings",
            icon = Icons.Rounded.MusicNote,
            active = false,
            onClick = { actions.onShortcut("sound_settings") },
            onLongClick = { actions.onShortcut("sound_settings") },
        )
        "alarm" -> ExpressiveTile(
            id = id,
            label = "Alarms",
            subtitle = "Clock",
            icon = Icons.Rounded.Alarm,
            active = false,
            onClick = { actions.onShortcut("alarms") },
            onLongClick = { actions.onShortcut("timer") },
        )
        "camera" -> ExpressiveTile(
            id = id,
            label = "Camera",
            subtitle = "Open",
            icon = Icons.Rounded.CameraAlt,
            active = false,
            onClick = { actions.onShortcut("camera") },
            onLongClick = { actions.onShortcut("camera") },
        )
        "lock_screen" -> ExpressiveTile(
            id = id,
            label = "Lock screen",
            subtitle = "Lock",
            icon = Icons.Rounded.Lock,
            active = false,
            onClick = { actions.onGlobalAction("lock") },
            onLongClick = { actions.onGlobalAction("lock") },
        )
        "home" -> ExpressiveTile(
            id = id,
            label = "Home",
            subtitle = "Launcher",
            icon = Icons.Rounded.Home,
            active = false,
            onClick = { actions.onGlobalAction("home") },
            onLongClick = { actions.onGlobalAction("home") },
        )
        else -> null
    }
}

private fun packTileRows(entries: List<AppSettings.TileLayoutEntry>, columns: Int = 4): List<List<AppSettings.TileLayoutEntry>> {
    val rows = mutableListOf<List<AppSettings.TileLayoutEntry>>()
    var current = mutableListOf<AppSettings.TileLayoutEntry>()
    var used = 0
    for (entry in entries) {
        val span = entry.span.coerceIn(1, 2)
        if (used + span > columns && current.isNotEmpty()) {
            rows += current
            current = mutableListOf()
            used = 0
        }
        current += entry.copy(span = span)
        used += span
    }
    if (current.isNotEmpty()) rows += current
    return rows
}

@Composable
private fun MaterialExpressiveContent(state: ShadeState, actions: ShadeActions) {
    var isEditing by remember { mutableStateOf(false) }

    if (isEditing) {
        ExpressiveTileEditor(
            state = state,
            actions = actions,
            onDone = { isEditing = false },
        )
    } else {
        ExpressiveShadeBody(
            state = state,
            actions = actions,
            onEditClick = { isEditing = true },
        )
    }
}

@Composable
private fun ExpressiveShadeBody(
    state: ShadeState,
    actions: ShadeActions,
    onEditClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val gap = 10.dp

    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val cell = ((maxWidth - gap * 3) / 4).coerceAtMost(72.dp)
        val rows = remember(state.tileLayout) { packTileRows(state.tileLayout) }

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ExpressiveHeader(state)

            ExpressiveBrightnessSlider(
                value = state.brightness,
                auto = state.autoBrightness,
                onChange = actions::onBrightnessChange,
                onAutoToggle = actions::onAutoBrightnessToggle,
            )

            Column(verticalArrangement = Arrangement.spacedBy(gap)) {
                rows.forEach { row ->
                    val usedSpan = row.sumOf { it.span }
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(gap),
                    ) {
                        row.forEach { entry ->
                            val item = resolveExpressiveTile(entry.id, state, actions)
                            if (item != null) {
                                if (entry.span >= 2) {
                                    ExpressiveWideTile(
                                        item = item,
                                        height = cell,
                                        modifier = Modifier.weight(2f),
                                    )
                                } else {
                                    Box(
                                        Modifier.weight(1f),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        ExpressiveSmallTile(item = item, size = cell)
                                    }
                                }
                            } else {
                                Spacer(Modifier.weight(entry.span.toFloat()))
                            }
                        }
                        if (usedSpan < 4) Spacer(Modifier.weight((4 - usedSpan).toFloat()))
                    }
                }
            }

            // Page indicator and Edit pencil icon.
            Box(Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
                Row(
                    Modifier.align(Alignment.Center),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(width = 12.dp, height = 4.dp).clip(CircleShape).background(colors.onSurface))
                    Box(Modifier.size(4.dp).clip(CircleShape).background(colors.onSurface.copy(alpha = 0.35f)))
                }
                Box(
                    Modifier
                        .align(Alignment.CenterEnd)
                        .size(32.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onEditClick),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Edit tiles", tint = colors.onSurface, modifier = Modifier.size(19.dp))
                }
            }

            ExpressiveFooter(state, actions, onEditClick)
        }
    }
}

@Composable
private fun ExpressiveHeader(state: ShadeState) {
    val colors = MaterialTheme.colorScheme
    val wifiOn = state.tiles.firstOrNull { it.id == TileController.WIFI }?.active == true
    val dataOn = state.tiles.firstOrNull { it.id == TileController.DATA }?.active == true
    val airplaneOn = state.tiles.firstOrNull { it.id == TileController.AIRPLANE }?.active == true

    Column(Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
        Text(
            state.time,
            color = colors.onSurface,
            fontSize = 36.sp,
            fontWeight = FontWeight.Medium,
            style = TextStyle(fontFeatureSettings = "tnum"),
        )
        Spacer(Modifier.height(2.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(state.date, color = colors.onSurface, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.weight(1f))
            if (dataOn) {
                Icon(Icons.Rounded.SignalCellularAlt, contentDescription = null, tint = colors.onSurface, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(5.dp))
            }
            if (wifiOn) {
                Icon(Icons.Rounded.Wifi, contentDescription = null, tint = colors.onSurface, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(5.dp))
            }
            if (airplaneOn) {
                Icon(Icons.Rounded.AirplanemodeActive, contentDescription = null, tint = colors.onSurface, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(5.dp))
            }
            if (state.battery >= 0) {
                Box(
                    Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(colors.onSurface)
                        .padding(horizontal = 6.dp, vertical = 1.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        "${state.battery}",
                        color = colors.surface,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                    )
                }
            }
        }
    }
}

@Composable
private fun ExpressiveBrightnessSlider(
    value: Float,
    auto: Boolean,
    onChange: (Float) -> Unit,
    onAutoToggle: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val trackHeight = 46.dp
    val thumbWidth = 4.dp
    val thumbGap = 4.dp
    var widthPx by remember { mutableFloatStateOf(1f) }
    var local by remember(value) { mutableFloatStateOf(value) }

    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .height(52.dp)
            .onSizeChanged { widthPx = it.width.toFloat().coerceAtLeast(1f) }
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        event.changes.firstOrNull()?.let { change ->
                            if (change.pressed) {
                                local = (change.position.x / widthPx).coerceIn(0.05f, 1f)
                                onChange(local)
                                change.consume()
                            }
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        val usable = (maxWidth - thumbWidth - thumbGap * 2).coerceAtLeast(48.dp)
        val fraction = local.coerceIn(0.06f, 0.94f)
        val leftW = usable * fraction
        val rightW = usable - leftW

        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .width(leftW)
                    .height(trackHeight)
                    .clip(RoundedCornerShape(topStart = 23.dp, bottomStart = 23.dp, topEnd = 6.dp, bottomEnd = 6.dp))
                    .background(colors.primary),
            )
            Spacer(Modifier.width(thumbGap))
            Box(
                Modifier
                    .size(width = thumbWidth, height = 52.dp)
                    .clip(CircleShape)
                    .background(colors.primary),
            )
            Spacer(Modifier.width(thumbGap))
            Box(
                Modifier
                    .width(rightW)
                    .height(trackHeight)
                    .clip(RoundedCornerShape(topStart = 6.dp, bottomStart = 6.dp, topEnd = 23.dp, bottomEnd = 23.dp))
                    .background(colors.surfaceContainerHighest),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Box(
                    Modifier
                        .padding(end = 4.dp)
                        .size(38.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onAutoToggle),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        if (auto) Icons.Rounded.BrightnessAuto else Icons.Rounded.BrightnessMedium,
                        contentDescription = "Adaptive brightness",
                        tint = colors.onSurface,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ExpressiveWideTile(
    item: ExpressiveTile,
    height: Dp,
    modifier: Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val cardBg by animateColorAsState(
        if (item.active) colors.surfaceContainerLow.copy(alpha = 0.88f) else colors.surfaceContainerHighest.copy(alpha = 0.55f),
        tween(180),
        label = "wideCardBg",
    )
    val badgeBg by animateColorAsState(
        if (item.active) colors.primary else Color.Transparent,
        tween(180),
        label = "wideBadgeBg",
    )
    val iconTint by animateColorAsState(
        if (item.active) colors.onPrimary else colors.onSurfaceVariant,
        tween(180),
        label = "wideIconTint",
    )
    val source = remember { MutableInteractionSource() }

    Row(
        modifier
            .height(height)
            .liquidPress(source, pressedScale = 0.96f)
            .clip(RoundedCornerShape(height / 2))
            .background(cardBg)
            .combinedClickable(
                interactionSource = source,
                indication = null,
                onClick = item.onClick,
                onLongClick = item.onLongClick,
            )
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size((height - 20.dp).coerceAtLeast(36.dp))
                .clip(RoundedCornerShape(14.dp))
                .background(badgeBg),
            contentAlignment = Alignment.Center,
        ) {
            Icon(item.icon, contentDescription = item.label, tint = iconTint, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(10.dp))
        Column {
            Text(
                item.label,
                color = if (item.active) colors.onSurface else colors.onSurfaceVariant,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                item.subtitle,
                color = colors.onSurfaceVariant.copy(alpha = if (item.active) 0.9f else 0.75f),
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ExpressiveSmallTile(
    item: ExpressiveTile,
    size: Dp,
) {
    val colors = MaterialTheme.colorScheme
    val corner by animateDpAsState(
        if (item.active) 18.dp else size / 2,
        spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMedium),
        label = "tileMorph",
    )
    val bg by animateColorAsState(
        if (item.active) colors.primary else colors.surfaceContainerHighest,
        tween(180),
        label = "smallTileBg",
    )
    val tint by animateColorAsState(
        if (item.active) colors.onPrimary else colors.onSurface,
        tween(180),
        label = "smallTileTint",
    )
    val source = remember { MutableInteractionSource() }

    Box(
        Modifier
            .size(size)
            .liquidPress(source, pressedScale = 0.92f)
            .clip(RoundedCornerShape(corner))
            .background(bg)
            .combinedClickable(
                interactionSource = source,
                indication = null,
                onClick = item.onClick,
                onLongClick = item.onLongClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(item.icon, contentDescription = item.label, tint = tint, modifier = Modifier.size(24.dp))
    }
}

@Composable
private fun ExpressiveFooter(
    state: ShadeState,
    actions: ShadeActions,
    onEditClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val activeCount = state.tiles.count { it.active } + (if (state.autoBrightness) 1 else 0) + (if (state.vibrate) 1 else 0)
    val statusText = if (activeCount > 0) "$activeCount active · Edit tiles" else "Tap to edit tiles"

    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier
                .weight(1f)
                .height(44.dp)
                .clip(CircleShape)
                .background(colors.surfaceContainerHighest)
                .clickable(onClick = onEditClick)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.Info, contentDescription = null, tint = colors.onSurface, modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                statusText,
                color = colors.onSurface,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = colors.onSurfaceVariant, modifier = Modifier.size(18.dp))
        }
        Box(
            Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(colors.surfaceContainerHighest)
                .clickable(onClick = actions::onOpenSettings),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.Settings, contentDescription = "Settings", tint = colors.onSurface, modifier = Modifier.size(20.dp))
        }
        Box(
            Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(colors.primary)
                .clickable { actions.onGlobalAction("power") },
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.PowerSettingsNew, contentDescription = "Power", tint = colors.onPrimary, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun ExpressiveTileEditor(
    state: ShadeState,
    actions: ShadeActions,
    onDone: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    var selectedId by remember { mutableStateOf<String?>(null) }
    val activeEntries = state.tileLayout
    val activeIds = remember(activeEntries) { activeEntries.map { it.id }.toSet() }
    val availableIds = remember(activeIds) { ALL_EXPRESSIVE_TILE_IDS.filter { it !in activeIds } }
    val selectedIndex = activeEntries.indexOfFirst { it.id == selectedId }

    fun updateLayout(next: List<AppSettings.TileLayoutEntry>) {
        actions.onSaveTileLayout(next)
    }

    fun toggleSpan(id: String) {
        updateLayout(activeEntries.map { if (it.id == id) it.copy(span = if (it.span >= 2) 1 else 2) else it })
    }

    fun moveSelected(delta: Int) {
        if (selectedIndex < 0) return
        val target = selectedIndex + delta
        if (target !in activeEntries.indices) return
        val copy = activeEntries.toMutableList()
        val item = copy.removeAt(selectedIndex)
        copy.add(target, item)
        updateLayout(copy)
    }

    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .clickable(remember { MutableInteractionSource() }, indication = null) { selectedId = null },
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Editor Top Bar: Back arrow, optional reorder arrows, and Remove/Reset pill.
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onDone),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Done", tint = colors.onSurface, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.weight(1f))
            if (selectedIndex >= 0) {
                Box(
                    Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(colors.surfaceContainerHighest)
                        .clickable(enabled = selectedIndex > 0) { moveSelected(-1) },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Rounded.ChevronLeft,
                        contentDescription = "Move earlier",
                        tint = colors.onSurface.copy(alpha = if (selectedIndex > 0) 1f else 0.3f),
                        modifier = Modifier.size(20.dp),
                    )
                }
                Spacer(Modifier.width(6.dp))
                Box(
                    Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(colors.surfaceContainerHighest)
                        .clickable(enabled = selectedIndex < activeEntries.lastIndex) { moveSelected(1) },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Rounded.ChevronRight,
                        contentDescription = "Move later",
                        tint = colors.onSurface.copy(alpha = if (selectedIndex < activeEntries.lastIndex) 1f else 0.3f),
                        modifier = Modifier.size(20.dp),
                    )
                }
                Spacer(Modifier.width(8.dp))
                Box(
                    Modifier
                        .clip(CircleShape)
                        .background(colors.primary)
                        .clickable {
                            val id = selectedId
                            selectedId = null
                            if (id != null && activeEntries.size > 1) {
                                updateLayout(activeEntries.filterNot { it.id == id })
                            }
                        }
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Text("Remove", color = colors.onPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                }
            } else {
                Box(
                    Modifier
                        .clip(CircleShape)
                        .background(colors.surfaceContainerHighest)
                        .clickable { actions.onResetTileLayout() }
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Text("Reset", color = colors.onSurface, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                }
            }
        }

        Column(Modifier.padding(horizontal = 4.dp)) {
            Text("Edit tiles", color = colors.onSurface, fontSize = 26.sp, fontWeight = FontWeight.Normal)
            Spacer(Modifier.height(2.dp))
            Text(
                "Select tiles to rearrange and resize",
                color = colors.onSurfaceVariant,
                fontSize = 13.sp,
            )
        }

        // Active tiles bordered container matching the left panel in the screenshot.
        BoxWithConstraints(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .border(1.2.dp, colors.onSurface.copy(alpha = 0.55f), RoundedCornerShape(24.dp))
                .padding(10.dp),
        ) {
            val gap = 8.dp
            val cell = ((maxWidth - gap * 3) / 4).coerceAtMost(62.dp)
            val rows = remember(activeEntries) { packTileRows(activeEntries) }

            Column(verticalArrangement = Arrangement.spacedBy(gap)) {
                rows.forEach { row ->
                    val usedSpan = row.sumOf { it.span }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                        row.forEach { entry ->
                            val item = resolveExpressiveTile(entry.id, state, actions)
                            val isSelected = entry.id == selectedId
                            if (item != null) {
                                Box(
                                    Modifier
                                        .weight(entry.span.toFloat())
                                        .height(cell),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    EditorActiveTile(
                                        item = item,
                                        span = entry.span,
                                        cell = cell,
                                        selected = isSelected,
                                        onSelect = { selectedId = if (isSelected) null else entry.id },
                                        onToggleSpan = { toggleSpan(entry.id) },
                                    )
                                }
                            } else {
                                Spacer(Modifier.weight(entry.span.toFloat()))
                            }
                        }
                        if (usedSpan < 4) Spacer(Modifier.weight((4 - usedSpan).toFloat()))
                    }
                }
            }
        }

        // Bottom Available Tiles tray (with '+' badge to add back).
        if (availableIds.isNotEmpty()) {
            BoxWithConstraints(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(colors.surfaceContainerHighest.copy(alpha = 0.65f))
                    .padding(14.dp),
            ) {
                val gap = 10.dp
                val cell = ((maxWidth - gap * 3) / 4).coerceAtMost(60.dp)
                val availRows = remember(availableIds) { availableIds.chunked(4) }

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Add, contentDescription = null, tint = colors.onSurface, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Available tiles", color = colors.onSurface, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    }
                    availRows.forEach { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                            row.forEach { id ->
                                val item = resolveExpressiveTile(id, state, actions)
                                if (item != null) {
                                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                                        Box(
                                            Modifier
                                                .size(cell)
                                                .clickable {
                                                    updateLayout(activeEntries + AppSettings.TileLayoutEntry(id, 1))
                                                    selectedId = id
                                                },
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Box(
                                                Modifier
                                                    .size(cell)
                                                    .clip(CircleShape)
                                                    .background(colors.surfaceContainerHighest),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Icon(item.icon, contentDescription = item.label, tint = colors.onSurface, modifier = Modifier.size(22.dp))
                                            }
                                            Box(
                                                Modifier
                                                    .align(Alignment.TopEnd)
                                                    .size(18.dp)
                                                    .clip(CircleShape)
                                                    .background(colors.primary),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Icon(Icons.Rounded.Add, contentDescription = "Add", tint = colors.onPrimary, modifier = Modifier.size(12.dp))
                                            }
                                        }
                                    }
                                } else {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                            repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EditorActiveTile(
    item: ExpressiveTile,
    span: Int,
    cell: Dp,
    selected: Boolean,
    onSelect: () -> Unit,
    onToggleSpan: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val shape = if (span >= 2) RoundedCornerShape(cell / 2) else CircleShape
    var dragAccum by remember { mutableFloatStateOf(0f) }

    Box(
        Modifier
            .then(if (span >= 2) Modifier.fillMaxWidth() else Modifier.size(cell))
            .height(cell),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier
                .fillMaxSize()
                .clip(shape)
                .background(colors.surfaceContainerHighest.copy(alpha = 0.78f))
                .then(if (selected) Modifier.border(1.6.dp, colors.primary, shape) else Modifier)
                .clickable(onClick = onSelect)
                .padding(horizontal = if (span >= 2) 10.dp else 0.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = if (span >= 2) Arrangement.Start else Arrangement.Center,
        ) {
            if (span >= 2) {
                Box(
                    Modifier
                        .size((cell - 18.dp).coerceAtLeast(32.dp))
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.45f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(item.icon, contentDescription = item.label, tint = colors.onSurface, modifier = Modifier.size(19.dp))
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    item.label,
                    color = colors.onSurface,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            } else {
                Icon(item.icon, contentDescription = item.label, tint = colors.onSurface, modifier = Modifier.size(22.dp))
            }
        }

        // Signature resize dot on the right edge when selected: tap or drag horizontally to toggle 1x1 <-> 2x1.
        if (selected) {
            Box(
                Modifier
                    .align(Alignment.CenterEnd)
                    .size(18.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onToggleSpan)
                    .pointerInput(span) {
                        detectHorizontalDragGestures(
                            onDragStart = { dragAccum = 0f },
                            onHorizontalDrag = { _, dx -> dragAccum += dx },
                            onDragEnd = {
                                if ((span == 1 && dragAccum > 18f) || (span == 2 && dragAccum < -18f)) {
                                    onToggleSpan()
                                }
                            },
                        )
                    },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(colors.primary)
                        .border(1.dp, Color.White, CircleShape),
                )
            }
        }
    }
}

// endregion

/** Per-tile accent used by the iOS style (iOS colors each Control Center toggle by function). */
private fun iosAccent(id: String): Color = when (id) {
    TileController.WIFI, TileController.BLUETOOTH -> Color(0xFF0A84FF)
    TileController.DATA -> Color(0xFF30D158)
    TileController.DND -> Color(0xFF5E5CE6)
    TileController.ROTATE, TileController.AIRPLANE -> Color(0xFFFF9F0A)
    else -> Color.White
}

// region HyperOS Control Center

private val HyperBlue = Color(0xFF0D84FF)
private val HyperTrack = Color.White.copy(alpha = 0.14f)
private val HyperSliderTrack = Color.White.copy(alpha = 0.16f)
private val HyperBorder = Color.White.copy(alpha = 0.08f)
private val HyperActiveBorder = Color.White.copy(alpha = 0.18f)

@Composable
private fun HyperOsContent(state: ShadeState, actions: ShadeActions) {
    val gap = 12.dp
    fun tile(id: String) = state.tiles.firstOrNull { it.id == id }

    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val half = (maxWidth - gap) / 2
        val circle = (half - gap) / 2
        val tileSize = (circle * 0.76f).coerceIn(52.dp, 62.dp)
        val middleHeight = maxOf(circle * 2 + gap, (tileSize + 20.dp) * 2 + gap)

        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                HyperStatusRow(state)
                HyperHeader(state, actions)
            }

            // Top two wide connectivity cards: Mobile data & Wi-Fi.
            Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                HyperBigCard(
                    tile = tile(TileController.DATA),
                    labelOverride = null,
                    modifier = Modifier.width(half),
                    actions = actions,
                )
                HyperBigCard(
                    tile = tile(TileController.WIFI),
                    labelOverride = "Wi-Fi",
                    modifier = Modifier.width(half),
                    actions = actions,
                )
            }

            // Middle split: 2x2 quick toggles on the left, Brightness & Volume vertical pills on the right.
            Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                Column(
                    Modifier.width(half).height(middleHeight),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                        HyperTileCircle(
                            tile = tile(TileController.BLUETOOTH),
                            size = tileSize,
                            modifier = Modifier.weight(1f),
                            actions = actions,
                        )
                        HyperTileCircle(
                            tile = tile(TileController.FLASHLIGHT),
                            size = tileSize,
                            modifier = Modifier.weight(1f),
                            actions = actions,
                        )
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                        HyperTileCircle(
                            tile = tile(TileController.DND),
                            labelOverride = "DND",
                            size = tileSize,
                            modifier = Modifier.weight(1f),
                            actions = actions,
                        )
                        HyperCircleButton(
                            icon = if (state.vibrate) Icons.Rounded.Vibration else Icons.Rounded.Notifications,
                            label = if (state.vibrate) "Vibrate" else "Ring",
                            active = state.vibrate,
                            size = tileSize,
                            modifier = Modifier.weight(1f),
                            onClick = actions::onRingerToggle,
                        )
                    }
                }

                Row(
                    Modifier.width(half).height(middleHeight),
                    horizontalArrangement = Arrangement.spacedBy(gap),
                ) {
                    HyperVerticalSlider(
                        value = state.brightness,
                        icon = if (state.autoBrightness) Icons.Rounded.BrightnessAuto else Icons.Rounded.WbSunny,
                        width = circle,
                        height = middleHeight,
                        description = "Brightness",
                        onChange = actions::onBrightnessChange,
                    )
                    HyperVerticalSlider(
                        value = state.volume,
                        icon = Icons.Rounded.VolumeUp,
                        width = circle,
                        height = middleHeight,
                        description = "Volume",
                        onChange = actions::onVolumeChange,
                    )
                }
            }

            // Bottom 4-column circular tile row.
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                HyperTileCircle(
                    tile = tile(TileController.ROTATE),
                    size = tileSize,
                    modifier = Modifier.weight(1f),
                    actions = actions,
                )
                HyperTileCircle(
                    tile = tile(TileController.AIRPLANE),
                    labelOverride = "Airplane",
                    size = tileSize,
                    modifier = Modifier.weight(1f),
                    actions = actions,
                )
                HyperCircleButton(
                    icon = Icons.Rounded.BrightnessAuto,
                    label = "Auto",
                    active = state.autoBrightness,
                    size = tileSize,
                    modifier = Modifier.weight(1f),
                    onClick = actions::onAutoBrightnessToggle,
                )
                HyperCircleButton(
                    icon = Icons.Rounded.CameraAlt,
                    label = "Camera",
                    active = false,
                    size = tileSize,
                    modifier = Modifier.weight(1f),
                    onClick = { actions.onShortcut("camera") },
                )
            }
        }
    }
}

@Composable
private fun HyperStatusRow(state: ShadeState) {
    val wifiOn = state.tiles.firstOrNull { it.id == TileController.WIFI }?.active == true
    val dataOn = state.tiles.firstOrNull { it.id == TileController.DATA }?.active == true
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (dataOn) {
            Icon(Icons.Rounded.SignalCellularAlt, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
        }
        if (wifiOn) {
            Icon(Icons.Rounded.Wifi, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
        }
        Spacer(Modifier.weight(1f))
        if (state.battery >= 0) {
            HyperBatteryPill(state.battery)
        }
    }
}

@Composable
private fun HyperBatteryPill(level: Int) {
    val pct = level.coerceIn(0, 100)
    val fillColor = when {
        pct <= 15 -> Color(0xFFFF453A)
        pct <= 25 -> Color(0xFFFF9F0A)
        else -> Color.White.copy(alpha = 0.92f)
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            "$pct%",
            color = Color.White.copy(alpha = 0.9f),
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            style = TextStyle(fontFeatureSettings = "tnum"),
        )
        Spacer(Modifier.width(5.dp))
        Box(
            Modifier
                .size(width = 24.dp, height = 12.dp)
                .clip(RoundedCornerShape(3.5.dp))
                .border(1.dp, Color.White.copy(alpha = 0.5f), RoundedCornerShape(3.5.dp))
                .padding(2.dp),
        ) {
            Box(
                Modifier
                    .fillMaxHeight()
                    .fillMaxWidth((pct / 100f).coerceIn(0.08f, 1f))
                    .clip(RoundedCornerShape(1.5.dp))
                    .background(fillColor),
            )
        }
        Spacer(Modifier.width(1.5.dp))
        Box(
            Modifier
                .size(width = 2.dp, height = 5.dp)
                .clip(RoundedCornerShape(topEnd = 1.dp, bottomEnd = 1.dp))
                .background(Color.White.copy(alpha = 0.5f)),
        )
    }
}

@Composable
private fun HyperHeader(state: ShadeState, actions: ShadeActions) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                state.time,
                color = Color.White,
                fontSize = 46.sp,
                fontWeight = FontWeight.Light,
                style = TextStyle(fontFeatureSettings = "tnum"),
            )
            Text(
                state.date,
                color = Color.White.copy(alpha = 0.65f),
                fontSize = 14.sp,
                fontWeight = FontWeight.Normal,
            )
        }
        Box(
            Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(HyperTrack)
                .border(0.8.dp, HyperBorder, CircleShape)
                .clickable(onClick = actions::onOpenSettings),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.Settings, contentDescription = "Settings", tint = Color.White, modifier = Modifier.size(20.dp))
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HyperBigCard(
    tile: Tile?,
    labelOverride: String?,
    modifier: Modifier,
    actions: ShadeActions,
) {
    if (tile == null) {
        Spacer(modifier.height(80.dp))
        return
    }
    val shape = RoundedCornerShape(22.dp)
    val bg by animateColorAsState(if (tile.active) HyperBlue else HyperTrack, tween(200), label = "hyperCardBg")
    val borderColor = if (tile.active) HyperActiveBorder else HyperBorder
    val source = remember { MutableInteractionSource() }

    Row(
        modifier
            .height(80.dp)
            .liquidPress(source, pressedScale = 0.96f)
            .clip(shape)
            .background(bg)
            .border(0.8.dp, borderColor, shape)
            .combinedClickable(
                interactionSource = source,
                indication = null,
                onClick = { actions.onTileClick(tile.id) },
                onLongClick = { actions.onTileLongClick(tile.id) },
            )
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = if (tile.active) 0.22f else 0.10f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(tile.icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(10.dp))
        Column {
            Text(
                labelOverride ?: tile.label,
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                tile.subtitle,
                color = Color.White.copy(alpha = if (tile.active) 0.88f else 0.56f),
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun HyperTileCircle(
    tile: Tile?,
    size: Dp,
    modifier: Modifier,
    actions: ShadeActions,
    labelOverride: String? = null,
) {
    if (tile == null) {
        Spacer(modifier)
        return
    }
    HyperCircleButton(
        icon = tile.icon,
        label = labelOverride ?: tile.label,
        active = tile.active,
        size = size,
        modifier = modifier,
        onLongClick = { actions.onTileLongClick(tile.id) },
        onClick = { actions.onTileClick(tile.id) },
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HyperCircleButton(
    icon: ImageVector,
    label: String,
    active: Boolean,
    size: Dp,
    modifier: Modifier,
    onLongClick: () -> Unit = {},
    onClick: () -> Unit,
) {
    val bg by animateColorAsState(if (active) HyperBlue else HyperTrack, tween(200), label = "hyperTileBg")
    val borderColor = if (active) HyperActiveBorder else HyperBorder
    val source = remember { MutableInteractionSource() }

    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .size(size)
                .liquidPress(source, pressedScale = 0.93f)
                .clip(CircleShape)
                .background(bg)
                .border(0.8.dp, borderColor, CircleShape)
                .combinedClickable(
                    interactionSource = source,
                    indication = null,
                    onClick = onClick,
                    onLongClick = onLongClick,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(size * 0.43f))
        }
        Spacer(Modifier.height(5.dp))
        Text(
            label,
            color = Color.White.copy(alpha = 0.78f),
            fontSize = 11.sp,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun HyperVerticalSlider(
    value: Float,
    icon: ImageVector,
    width: Dp,
    height: Dp,
    description: String,
    onChange: (Float) -> Unit,
) {
    val shape = RoundedCornerShape(22.dp)
    var trackHeight by remember { mutableFloatStateOf(1f) }
    var local by remember(value) { mutableFloatStateOf(value) }
    val iconTint by animateColorAsState(
        if (local > 0.24f) Color(0xFF1A1C20) else Color.White,
        tween(150),
        label = "hyperSliderIcon",
    )

    Box(
        Modifier
            .size(width, height)
            .clip(shape)
            .background(HyperSliderTrack)
            .border(0.8.dp, HyperBorder, shape)
            .onSizeChanged { trackHeight = it.height.toFloat().coerceAtLeast(1f) }
            .verticalSliderInput({ trackHeight }) { v ->
                local = v
                onChange(v)
            },
        contentAlignment = Alignment.BottomCenter,
    ) {
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .fillMaxHeight(local.coerceIn(0.04f, 1f))
                .background(Color.White.copy(alpha = 0.94f)),
        )
        Icon(
            icon,
            contentDescription = description,
            tint = iconTint,
            modifier = Modifier.padding(bottom = 16.dp).size(26.dp),
        )
    }
}

// endregion

// region iOS 26 "Liquid Glass" control center

/** Keeps the panel fully opaque while it covers the stock shade, then lets the wallpaper show through. */
private fun glassBackgroundAlpha(alpha: Float): Float = (1f - (1f - alpha) * 2.5f).coerceIn(0.12f, 1f)

private val WarmGlassFill = Color(0xFFFFD60A).copy(alpha = 0.28f)

/** Springy press animation: scales slightly while held. */
@Composable
private fun Modifier.liquidPress(source: MutableInteractionSource, pressedScale: Float = 0.92f): Modifier {
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (pressed) pressedScale else 1f,
        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "press",
    )
    return graphicsLayer { scaleX = scale; scaleY = scale }
}

private fun Modifier.verticalSliderInput(
    trackHeight: () -> Float,
    onValue: (Float) -> Unit,
): Modifier = pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) {
            val event = awaitPointerEvent()
            event.changes.firstOrNull()?.let { change ->
                if (change.pressed) {
                    val h = trackHeight().coerceAtLeast(1f)
                    onValue((1f - change.position.y / h).coerceIn(0f, 1f))
                    change.consume()
                }
            }
        }
    }
}

@Composable
private fun IosContent(state: ShadeState, actions: ShadeActions) {
    val gap = 12.dp
    fun tile(id: String) = state.tiles.firstOrNull { it.id == id }

    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val half = (maxWidth - gap) / 2
        val circle = (half - gap) / 2
        val quarter = (maxWidth - gap * 3) / 4

        Column(verticalArrangement = Arrangement.spacedBy(gap)) {
            IosStatusRow(state, actions)

            // Connectivity module and clock card.
            Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                val inner = (half - 24.dp - 8.dp) / 2
                GlassColumn(Modifier.size(half), 36.dp, 12.dp, Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        IosTileButton(tile(TileController.AIRPLANE), inner, actions)
                        IosTileButton(tile(TileController.DATA), inner, actions)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        IosTileButton(tile(TileController.WIFI), inner, actions)
                        IosTileButton(tile(TileController.BLUETOOTH), inner, actions)
                    }
                }
                GlassColumn(Modifier.size(half), 36.dp, 18.dp, Arrangement.SpaceBetween) {
                    Text(state.time, color = Color.White, fontSize = 40.sp, fontWeight = FontWeight.Light)
                    Text(state.date, color = Color.White.copy(alpha = 0.7f), fontSize = 15.sp)
                }
            }

            // Rotation / sound / focus on the left, brightness and volume on the right.
            Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                Column(Modifier.width(half), verticalArrangement = Arrangement.spacedBy(gap)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                        IosTileButton(tile(TileController.ROTATE), circle, actions)
                        IosButton(
                            icon = if (state.vibrate) Icons.Rounded.Vibration else Icons.Rounded.Notifications,
                            description = "Sound",
                            active = state.vibrate,
                            accent = Color.White,
                            size = circle,
                            onClick = actions::onRingerToggle,
                        )
                    }
                    tile(TileController.DND)?.let { IosFocusPill(it, half, circle, actions) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                    IosVerticalSlider(
                        value = state.brightness,
                        icon = if (state.autoBrightness) Icons.Rounded.BrightnessAuto else Icons.Rounded.WbSunny,
                        iconTint = Color(0xFFFFB300),
                        width = circle,
                        height = circle * 2 + gap,
                        description = "Brightness",
                        onChange = actions::onBrightnessChange,
                    )
                    IosVerticalSlider(
                        value = state.volume,
                        icon = Icons.Rounded.VolumeUp,
                        iconTint = Color(0xFF0A84FF),
                        width = circle,
                        height = circle * 2 + gap,
                        description = "Volume",
                        onChange = actions::onVolumeChange,
                    )
                }
            }

            // Shortcuts.
            Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                IosTileButton(tile(TileController.FLASHLIGHT), quarter, actions)
                IosButton(Icons.Rounded.Timer, "Timer", false, Color.White, quarter, onClick = { actions.onShortcut("timer") })
                IosButton(
                    Icons.Rounded.Calculate, "Calculator", false, Color.White, quarter,
                    fill = WarmGlassFill, onClick = { actions.onShortcut("calculator") },
                )
                IosButton(
                    Icons.Rounded.CameraAlt, "Camera", false, Color.White, quarter,
                    fill = WarmGlassFill, onClick = { actions.onShortcut("camera") },
                )
            }
        }
    }
}

@Composable
private fun IosStatusRow(state: ShadeState, actions: ShadeActions) {
    val wifiOn = state.tiles.firstOrNull { it.id == TileController.WIFI }?.active == true
    val dataOn = state.tiles.firstOrNull { it.id == TileController.DATA }?.active == true
    Row(Modifier.fillMaxWidth().padding(start = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        if (dataOn) Icon(Icons.Rounded.SignalCellularAlt, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
        if (wifiOn) {
            Spacer(Modifier.width(6.dp))
            Icon(Icons.Rounded.Wifi, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.weight(1f))
        if (state.battery >= 0) {
            Text("${state.battery}%", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.width(4.dp))
            Icon(Icons.Rounded.BatteryFull, contentDescription = "Battery", tint = Color.White, modifier = Modifier.size(20.dp))
        }
        IconButton(onClick = actions::onAutoBrightnessToggle) {
            Icon(
                Icons.Rounded.BrightnessAuto,
                contentDescription = "Adaptive brightness",
                tint = if (state.autoBrightness) Color(0xFF0A84FF) else Color.White.copy(alpha = 0.7f),
            )
        }
        IconButton(onClick = actions::onOpenSettings) {
            Icon(Icons.Rounded.Settings, contentDescription = "Settings", tint = Color.White)
        }
    }
}

@Composable
private fun IosTileButton(tile: Tile?, size: Dp, actions: ShadeActions) {
    if (tile == null) {
        Spacer(Modifier.size(size))
        return
    }
    IosButton(
        icon = tile.icon,
        description = tile.label,
        active = tile.active,
        accent = iosAccent(tile.id),
        size = size,
        onClick = { actions.onTileClick(tile.id) },
        onLongClick = { actions.onTileLongClick(tile.id) },
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun IosButton(
    icon: ImageVector,
    description: String,
    active: Boolean,
    accent: Color,
    size: Dp,
    fill: Color = Color.Transparent,
    onLongClick: () -> Unit = {},
    onClick: () -> Unit,
) {
    val onAccent = if (accent == Color.White) Color(0xFF1C1C1E) else Color.White
    val source = remember { MutableInteractionSource() }
    LiquidGlassSurface(
        Modifier
            .size(size)
            .liquidPress(source)
            .combinedClickable(interactionSource = source, indication = null, onClick = onClick, onLongClick = onLongClick),
        cornerRadius = 999.dp,
        tint = if (active) accent.copy(alpha = 0.92f) else fill,
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = description, tint = if (active) onAccent else Color.White, modifier = Modifier.size(size * 0.42f))
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun IosFocusPill(tile: Tile, width: Dp, height: Dp, actions: ShadeActions) {
    val purple = Color(0xFF5E5CE6)
    val source = remember { MutableInteractionSource() }
    LiquidGlassSurface(
        Modifier
            .size(width, height)
            .liquidPress(source)
            .combinedClickable(
                interactionSource = source,
                indication = null,
                onClick = { actions.onTileClick(tile.id) },
                onLongClick = { actions.onTileLongClick(tile.id) },
            ),
        cornerRadius = 999.dp,
        tint = if (tile.active) purple.copy(alpha = 0.9f) else Color.Transparent,
    ) {
    Row(
        Modifier.fillMaxSize().padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(height - 16.dp).clip(CircleShape).background(Color.White.copy(alpha = if (tile.active) 0.25f else 0.16f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(tile.icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(24.dp))
        }
        Spacer(Modifier.width(10.dp))
        Text("Focus", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }
    }
}

/** Tall pill slider: the white fill rises from the bottom as in iOS Control Center. */
@Composable
private fun IosVerticalSlider(
    value: Float,
    icon: ImageVector,
    iconTint: Color,
    width: Dp,
    height: Dp,
    description: String,
    onChange: (Float) -> Unit,
) {
    var trackHeight by remember { mutableFloatStateOf(1f) }
    var local by remember(value) { mutableFloatStateOf(value) }
    LiquidGlassSurface(
        Modifier
            .size(width, height)
            .clip(RoundedCornerShape(width / 2))
            .onSizeChanged { trackHeight = it.height.toFloat().coerceAtLeast(1f) }
            .verticalSliderInput({ trackHeight }) { v ->
                local = v
                onChange(v)
            },
        cornerRadius = 999.dp,
        contentAlignment = Alignment.BottomCenter,
    ) {
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .fillMaxHeight(local.coerceIn(0.03f, 1f))
                .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.98f), Color.White.copy(alpha = 0.82f))))
                .drawBehind {
                    // Bright line along the top of the fill, like light catching the surface of the liquid.
                    drawLine(
                        Color.White,
                        Offset(0f, 0f),
                        Offset(size.width, 0f),
                        strokeWidth = 2.dp.toPx(),
                    )
                }
        )
        Icon(
            icon,
            contentDescription = description,
            tint = iconTint,
            modifier = Modifier.padding(bottom = 18.dp).size(28.dp),
        )
    }
}

@Composable
private fun GlassColumn(
    modifier: Modifier,
    cornerRadius: Dp,
    padding: Dp,
    verticalArrangement: Arrangement.Vertical,
    content: @Composable ColumnScope.() -> Unit,
) {
    LiquidGlassSurface(modifier, cornerRadius) {
        Column(Modifier.fillMaxSize().padding(padding), verticalArrangement = verticalArrangement, content = content)
    }
}

// endregion
