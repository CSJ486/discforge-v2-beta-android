package com.example.ui.theme

import android.os.Build
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.ui.zIndex

@Immutable
class BackdropCaptureState(
    val layer: GraphicsLayer,
    val rootOriginProvider: () -> Offset
)

val LocalBackdropCapture = staticCompositionLocalOf<BackdropCaptureState?> { null }

val LocalContentBarPadding = staticCompositionLocalOf { PaddingValues(0.dp) }

/**
 * Translucent real-time blurred container for TopAppBar and Bottom NavigationBar.
 * Captures the underlying scrollable content layer and renders a GPU-blurred slice
 * directly beneath a crisp translucent tint (Android 12+ RenderEffect, graceful scrim < 31).
 */
@Composable
fun TranslucentBlurAppBarSurface(
    isDarkTheme: Boolean,
    isTopBar: Boolean,
    modifier: Modifier = Modifier,
    blurRadius: Dp = 24.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val capture = LocalBackdropCapture.current
    val colorScheme = MaterialTheme.colorScheme
    val baseBackground = colorScheme.background
    val tintColor = if (isDarkTheme) {
        colorScheme.surfaceContainerLow.copy(alpha = 0.72f)
    } else {
        colorScheme.surface.copy(alpha = 0.78f)
    }
    val dividerColor = colorScheme.outline.copy(alpha = if (isDarkTheme) 0.28f else 0.22f)

    var barOriginInWindow by remember { mutableStateOf(Offset.Zero) }

    Box(
        modifier = modifier.onGloballyPositioned { coords ->
            if (coords.isAttached) {
                barOriginInWindow = coords.positionInWindow()
            }
        }
    ) {
        if (capture != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clipToBounds()
            ) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .blur(radius = blurRadius, edgeTreatment = BlurredEdgeTreatment.Rectangle)
                        .drawWithContent {
                            drawRect(baseBackground)
                            val layer = capture.layer
                            if (layer.size.width > 0 && layer.size.height > 0) {
                                val rootOrigin = capture.rootOriginProvider()
                                val dx = rootOrigin.x - barOriginInWindow.x
                                val dy = rootOrigin.y - barOriginInWindow.y
                                translate(left = dx, top = dy) {
                                    drawLayer(layer)
                                }
                            }
                        }
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(tintColor)
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        if (isDarkTheme) colorScheme.surfaceContainerLow.copy(alpha = 0.92f)
                        else colorScheme.surface.copy(alpha = 0.94f)
                    )
            )
        }

        // Content wrapper dictates the parent Box size; hairline separator is drawn along the scrollable edge
        Box(
            modifier = Modifier
                .drawWithContent {
                    drawContent()
                    val strokePx = 0.5.dp.toPx().coerceAtLeast(1f)
                    val y = if (isTopBar) size.height - strokePx / 2f else strokePx / 2f
                    drawLine(
                        color = dividerColor,
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = strokePx
                    )
                }
        ) {
            content()
        }
    }
}

/**
 * Full-screen translucent blurred overlay container for modals, progress dialogs, and prompts.
 * Draws the live screen backdrop blurred across the full viewport beneath the centered overlay card.
 */
@Composable
fun TranslucentBlurFullscreenOverlay(
    visible: Boolean,
    isDarkTheme: Boolean,
    onDismiss: (() -> Unit)? = null,
    dismissOnBackdropClick: Boolean = false,
    content: @Composable BoxScope.() -> Unit
) {
    if (!visible) return

    val capture = LocalBackdropCapture.current
    val colorScheme = MaterialTheme.colorScheme
    val scrimColor = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (isDarkTheme) colorScheme.background.copy(alpha = 0.60f)
        else colorScheme.background.copy(alpha = 0.68f)
    } else {
        if (isDarkTheme) colorScheme.background.copy(alpha = 0.84f)
        else colorScheme.background.copy(alpha = 0.88f)
    }

    if (onDismiss != null) {
        BackHandler(onBack = onDismiss)
    }

    var overlayOriginInWindow by remember { mutableStateOf(Offset.Zero) }
    val interactionSource = remember { MutableInteractionSource() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(50f)
            .onGloballyPositioned { coords ->
                if (coords.isAttached) {
                    overlayOriginInWindow = coords.positionInWindow()
                }
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = { if (dismissOnBackdropClick) onDismiss?.invoke() }
            ),
        contentAlignment = Alignment.Center
    ) {
        if (capture != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clipToBounds()
                    .blur(radius = 28.dp, edgeTreatment = BlurredEdgeTreatment.Rectangle)
                    .drawWithContent {
                        drawRect(colorScheme.background)
                        val layer = capture.layer
                        if (layer.size.width > 0 && layer.size.height > 0) {
                            val rootOrigin = capture.rootOriginProvider()
                            val dx = rootOrigin.x - overlayOriginInWindow.x
                            val dy = rootOrigin.y - overlayOriginInWindow.y
                            translate(left = dx, top = dy) {
                                drawLayer(layer)
                            }
                        }
                    }
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(scrimColor)
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp, vertical = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            content()
        }
    }
}

/**
 * Enables native Android 12+ SurfaceFlinger backdrop blur behind standard Dialog / AlertDialog windows.
 */
@Composable
fun ApplyWindowBackdropBlur(blurRadiusPx: Int = 56) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
    val view = LocalView.current
    SideEffect {
        val window = (view.parent as? DialogWindowProvider)?.window ?: return@SideEffect
        runCatching {
            window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
            val attrs = window.attributes
            attrs.blurBehindRadius = blurRadiusPx
            window.attributes = attrs
            window.setDimAmount(0.44f)
        }
    }
}
