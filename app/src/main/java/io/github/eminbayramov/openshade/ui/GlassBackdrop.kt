package io.github.eminbayramov.openshade.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.liquidglass.LiquidGlassView

/**
 * The view that every [LiquidGlassSurface] samples as its backdrop.
 *
 * LiquidGlassView can only refract views drawn in the same window, and the panel is an overlay
 * above other apps, so the screen behind it is not available to the library. This layer stands in
 * for it: a downscaled screenshot taken by the accessibility service while the panel was hidden
 * (or a plain gradient when none is available), with a dim layer on top. The dim lives inside this
 * view so the glass samples the dimmed result and does not look brighter than its surroundings.
 */
internal class BackdropLayer(context: Context) : FrameLayout(context) {
    private val image = ImageView(context).apply { scaleType = ImageView.ScaleType.CENTER_CROP }
    private val dim = View(context).apply { setBackgroundColor(0xFF000000.toInt()) }
    private var current: Bitmap? = null

    init {
        addView(image, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        addView(dim, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        image.setImageDrawable(fallback())
    }

    fun setBackdrop(bitmap: Bitmap?) {
        if (bitmap === current) return
        current = bitmap
        if (bitmap == null) image.setImageDrawable(fallback()) else image.setImageBitmap(bitmap)
    }

    fun setDim(alpha: Float) {
        dim.alpha = alpha.coerceIn(0f, 1f)
    }

    private fun fallback(): Drawable = GradientDrawable(
        GradientDrawable.Orientation.TL_BR,
        intArrayOf(0xFF1B2A4A.toInt(), 0xFF3B1F4B.toInt(), 0xFF0F3B3B.toInt()),
    )
}

internal val LocalGlassBackdrop = compositionLocalOf<MutableState<View?>> { mutableStateOf(null) }

/** Hosts [content] over a [BackdropLayer] and makes that layer available to every glass surface inside. */
@Composable
internal fun IosGlassScene(backdrop: Bitmap?, dim: Float, content: @Composable () -> Unit) {
    val holder = remember { mutableStateOf<View?>(null) }
    CompositionLocalProvider(LocalGlassBackdrop provides holder) {
        Box(Modifier.fillMaxSize()) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx -> BackdropLayer(ctx).also { holder.value = it } },
                update = {
                    it.setBackdrop(backdrop)
                    it.setDim(dim)
                },
            )
            content()
        }
    }
}

/**
 * A piece of glass drawn by the LiquidGlass library (https://github.com/QWEA0/Liquid-Glass-Android).
 * [content] is laid out on top of it. [tint] colours the glass; its alpha is the strength.
 */
@Composable
internal fun LiquidGlassSurface(
    modifier: Modifier,
    cornerRadius: Dp,
    tint: Color = Color.Transparent,
    contentAlignment: Alignment = Alignment.TopStart,
    content: @Composable BoxScope.() -> Unit = {},
) {
    val backdrop = LocalGlassBackdrop.current
    val radiusPx = with(LocalDensity.current) { cornerRadius.toPx() }
    Box(modifier, contentAlignment) {
        AndroidView(
            modifier = Modifier.matchParentSize(),
            factory = { ctx ->
                LiquidGlassView(ctx).apply {
                    // The backdrop is replaced every time the panel opens, so keep re-capturing it.
                    enableDynamicBackground = true
                    // Press feedback is done in Compose, together with the content on top.
                    enablePressEffect = false
                    // Cheaper blur on devices without the GPU lens pipeline (below Android 13).
                    downsampleScale = 4
                    isClickable = false
                    isFocusable = false
                }
            },
            update = { view ->
                view.cornerRadius = radiusPx
                view.backdropSource = backdrop.value
                view.glassTint = tint.toArgb()
            },
        )
        content()
    }
}
