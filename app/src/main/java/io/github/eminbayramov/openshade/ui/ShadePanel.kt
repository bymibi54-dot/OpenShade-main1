package io.github.eminbayramov.openshade.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.material.icons.rounded.BatteryFull
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.BrightnessMedium
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.style.TextAlign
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
)

interface ShadeActions {
    fun onTileClick(id: String)
    fun onTileLongClick(id: String)
    fun onBrightnessChange(value: Float)
    fun onAutoBrightnessToggle()
    fun onVolumeChange(value: Float)
    fun onRingerToggle()
    fun onShortcut(id: String)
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
            PanelSurface(state, opacity, theme, actions)
        }
    }
}

@Composable
private fun PanelSurface(state: ShadeState, opacity: Float, theme: PanelTheme, actions: ShadeActions) {
    val colors = MaterialTheme.colorScheme
    // Fades from fully opaque (while the opening swipe is in progress) to the chosen opacity.
    val backgroundAlpha by animateFloatAsState(opacity, tween(500, easing = FastOutSlowInEasing), label = "panelOpacity")
    Column(
        Modifier
            .fillMaxSize()
            .background(colors.surfaceContainer.copy(alpha = if (theme == PanelTheme.IOS) glassBackgroundAlpha(backgroundAlpha) else backgroundAlpha))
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
        if (theme == PanelTheme.IOS) {
            IosContent(state, actions)
        } else {
            Header(state, actions)
            Spacer(Modifier.height(16.dp))
            BrightnessSlider(state.brightness, state.autoBrightness, sliderStyle(theme), actions)
            Spacer(Modifier.height(16.dp))
            when (theme) {
                PanelTheme.MATERIAL -> TileGrid(state.tiles, actions)
                PanelTheme.HYPEROS -> HyperTileGrid(state.tiles, actions)
                PanelTheme.IOS -> Unit
            }
        }
        Spacer(Modifier.weight(1f))
        Box(
            Modifier
                .align(Alignment.CenterHorizontally)
                .size(width = 36.dp, height = 4.dp)
                .clip(CircleShape)
                .background(colors.onSurfaceVariant.copy(alpha = 0.5f))
        )
    }
}

@Composable
private fun Header(state: ShadeState, actions: ShadeActions) {
    val colors = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(start = 4.dp)) {
            Text(state.time, color = colors.onSurface, fontSize = 44.sp, fontWeight = FontWeight.Normal)
            Text(state.date, color = colors.onSurfaceVariant, fontSize = 15.sp)
        }
        IconButton(onClick = actions::onOpenSettings) {
            Icon(Icons.Rounded.Settings, contentDescription = "Settings", tint = colors.onSurfaceVariant)
        }
    }
}

private data class SliderStyle(val height: Dp, val track: Color, val fill: Color, val onFill: Color, val autoOffIcon: Color)

@Composable
private fun sliderStyle(theme: PanelTheme): SliderStyle {
    val c = MaterialTheme.colorScheme
    return when (theme) {
        PanelTheme.MATERIAL -> SliderStyle(52.dp, c.surfaceContainerHighest, c.primary, c.onPrimary, c.onSurfaceVariant)
        PanelTheme.IOS -> SliderStyle(64.dp, c.surfaceContainerHighest, Color.White.copy(alpha = 0.95f), Color(0xFF3A3A3C), Color.White)
        PanelTheme.HYPEROS -> SliderStyle(56.dp, c.surfaceContainerHighest, c.primary, Color.White, Color.White)
    }
}

@Composable
private fun BrightnessSlider(value: Float, auto: Boolean, style: SliderStyle, actions: ShadeActions) {
    val colors = MaterialTheme.colorScheme
    val radius = style.height / 2
    var width by remember { mutableFloatStateOf(1f) }
    var local by remember(value) { mutableFloatStateOf(value) }

    fun update(offset: Offset) {
        local = (offset.x / width).coerceIn(0.04f, 1f)
        actions.onBrightnessChange(local)
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .weight(1f)
                .height(style.height)
                .clip(RoundedCornerShape(radius))
                .background(style.track)
                .onSizeChanged { width = it.width.toFloat().coerceAtLeast(1f) }
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent()
                            event.changes.firstOrNull()?.let { change ->
                                if (change.pressed) {
                                    update(change.position)
                                    change.consume()
                                }
                            }
                        }
                    }
                },
        ) {
            Box(
                Modifier
                    .fillMaxWidth(local.coerceIn(0.1f, 1f))
                    .height(style.height)
                    .clip(RoundedCornerShape(radius))
                    .background(style.fill),
                contentAlignment = Alignment.CenterStart,
            ) {
                Icon(
                    Icons.Rounded.BrightnessMedium,
                    contentDescription = null,
                    tint = style.onFill,
                    modifier = Modifier.padding(start = 16.dp).size(22.dp),
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        Box(
            Modifier
                .size(style.height)
                .clip(CircleShape)
                .background(if (auto) style.fill else style.track)
                .clickable(onClick = actions::onAutoBrightnessToggle),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Rounded.BrightnessAuto,
                contentDescription = "Adaptive brightness",
                tint = if (auto) style.onFill else style.autoOffIcon,
            )
        }
    }
}

@Composable
private fun TileGrid(tiles: List<Tile>, actions: ShadeActions) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        tiles.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { tile -> TileView(tile, actions, Modifier.weight(1f)) }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TileView(tile: Tile, actions: ShadeActions, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    val background = if (tile.active) colors.primary else colors.surfaceContainerHighest
    val content = if (tile.active) colors.onPrimary else colors.onSurface
    val secondary = if (tile.active) colors.onPrimary.copy(alpha = 0.8f) else colors.onSurfaceVariant

    Row(
        modifier
            .height(72.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(background)
            .combinedClickable(
                onClick = { actions.onTileClick(tile.id) },
                onLongClick = { actions.onTileLongClick(tile.id) },
            )
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(tile.icon, contentDescription = null, tint = content, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(12.dp))
        Column {
            Text(tile.label, color = content, fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(tile.subtitle, color = secondary, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Per-tile accent used by the iOS style (iOS colors each Control Center toggle by function). */
private fun iosAccent(id: String): Color = when (id) {
    TileController.WIFI, TileController.BLUETOOTH -> Color(0xFF0A84FF)
    TileController.DATA -> Color(0xFF30D158)
    TileController.DND -> Color(0xFF5E5CE6)
    TileController.ROTATE, TileController.AIRPLANE -> Color(0xFFFF9F0A)
    else -> Color.White
}

/** HyperOS style: two wide cards for the first tiles, then round icon buttons, four per row. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HyperTileGrid(tiles: List<Tile>, actions: ShadeActions) {
    val colors = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            tiles.take(2).forEach { tile ->
                val bg = if (tile.active) colors.primary else colors.surfaceContainerHighest
                Row(
                    Modifier
                        .weight(1f)
                        .height(76.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(bg)
                        .combinedClickable(
                            onClick = { actions.onTileClick(tile.id) },
                            onLongClick = { actions.onTileLongClick(tile.id) },
                        )
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier.size(40.dp).clip(CircleShape).background(Color.White.copy(alpha = if (tile.active) 0.22f else 0.12f)),
                        contentAlignment = Alignment.Center,
                    ) { Icon(tile.icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp)) }
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(tile.label, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(tile.subtitle, color = Color.White.copy(alpha = 0.65f), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
        tiles.drop(2).chunked(4).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { tile ->
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            Modifier
                                .size(60.dp)
                                .clip(CircleShape)
                                .background(if (tile.active) colors.primary else colors.surfaceContainerHighest)
                                .combinedClickable(
                                    onClick = { actions.onTileClick(tile.id) },
                                    onLongClick = { actions.onTileLongClick(tile.id) },
                                ),
                            contentAlignment = Alignment.Center,
                        ) { Icon(tile.icon, contentDescription = tile.label, tint = Color.White, modifier = Modifier.size(26.dp)) }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            tile.label,
                            color = colors.onSurfaceVariant,
                            fontSize = 11.sp,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

// region iOS 26 "Liquid Glass" control center

/** Keeps the panel fully opaque while it covers the stock shade, then lets the wallpaper show through. */
private fun glassBackgroundAlpha(alpha: Float): Float = (1f - (1f - alpha) * 2.5f).coerceIn(0.12f, 1f)

private val GlassFill = Color.White.copy(alpha = 0.14f)
private val WarmGlassFill = Color(0xFFFFD60A).copy(alpha = 0.26f)

/**
 * Draws a piece of "liquid glass": a soft drop shadow, a translucent body that is lighter at the top,
 * a thick bright inner edge (the glass thickness), a diagonal specular rim and a sheen in the corner.
 * The wallpaper is blurred by the window itself, so this only has to paint the glass on top of it.
 */
private fun Modifier.glass(shape: Shape, fill: Color = GlassFill): Modifier = this
    .shadow(14.dp, shape, clip = false, ambientColor = Color.Black.copy(alpha = 0.25f), spotColor = Color.Black.copy(alpha = 0.35f))
    .clip(shape)
    .background(fill)
    .drawBehind {
        val outline = shape.createOutline(size, layoutDirection, this)
        val w = size.width
        val h = size.height

        // Lighter top, slightly darker bottom: gives the body some volume.
        drawOutline(
            outline,
            Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.16f), Color.Transparent, Color.Black.copy(alpha = 0.10f))),
        )
        // Thick inner edge that fades inwards (the bright "lip" where glass refracts light).
        for ((width, alpha) in listOf(14.dp to 0.05f, 9.dp to 0.07f, 5.dp to 0.10f)) {
            drawOutline(outline, Color.White.copy(alpha = alpha), style = Stroke(width.toPx() * 2))
        }
        // Sheen in the top-left corner.
        drawOutline(
            outline,
            Brush.radialGradient(
                listOf(Color.White.copy(alpha = 0.30f), Color.Transparent),
                center = Offset(w * 0.22f, h * 0.10f),
                radius = maxOf(w, h) * 0.75f,
            ),
        )
        // Specular rim, bright on the top-left and bottom-right edges.
        drawOutline(
            outline,
            Brush.linearGradient(
                0f to Color.White.copy(alpha = 0.95f),
                0.30f to Color.White.copy(alpha = 0.12f),
                0.70f to Color.White.copy(alpha = 0.10f),
                1f to Color.White.copy(alpha = 0.70f),
                start = Offset.Zero,
                end = Offset(w, h),
            ),
            style = Stroke(1.5.dp.toPx() * 2),
        )
    }

/** Springy "liquid" press: the glass squishes slightly while it is held. */
@Composable
private fun Modifier.liquidPress(source: MutableInteractionSource): Modifier {
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (pressed) 0.92f else 1f,
        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "press",
    )
    return graphicsLayer { scaleX = scale; scaleY = scale }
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
                Column(
                    Modifier.size(half).glass(RoundedCornerShape(36.dp)).padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        IosTileButton(tile(TileController.AIRPLANE), inner, actions)
                        IosTileButton(tile(TileController.DATA), inner, actions)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        IosTileButton(tile(TileController.WIFI), inner, actions)
                        IosTileButton(tile(TileController.BLUETOOTH), inner, actions)
                    }
                }
                Column(
                    Modifier.size(half).glass(RoundedCornerShape(36.dp)).padding(18.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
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
    fill: Color = GlassFill,
    onLongClick: () -> Unit = {},
    onClick: () -> Unit,
) {
    val onAccent = if (accent == Color.White) Color(0xFF1C1C1E) else Color.White
    val source = remember { MutableInteractionSource() }
    Box(
        Modifier
            .size(size)
            .liquidPress(source)
            .glass(CircleShape, if (active) accent.copy(alpha = 0.92f) else fill)
            .combinedClickable(interactionSource = source, indication = null, onClick = onClick, onLongClick = onLongClick),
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
    Row(
        Modifier
            .size(width, height)
            .liquidPress(source)
            .glass(RoundedCornerShape(height / 2), if (tile.active) purple.copy(alpha = 0.9f) else GlassFill)
            .combinedClickable(
                interactionSource = source,
                indication = null,
                onClick = { actions.onTileClick(tile.id) },
                onLongClick = { actions.onTileLongClick(tile.id) },
            )
            .padding(8.dp),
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
    Box(
        Modifier
            .size(width, height)
            .glass(RoundedCornerShape(width / 2))
            .onSizeChanged { trackHeight = it.height.toFloat().coerceAtLeast(1f) }
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        event.changes.firstOrNull()?.let { change ->
                            if (change.pressed) {
                                local = (1f - change.position.y / trackHeight).coerceIn(0f, 1f)
                                onChange(local)
                                change.consume()
                            }
                        }
                    }
                }
            },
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

// endregion
