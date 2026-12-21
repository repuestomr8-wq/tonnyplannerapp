package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.model.AssistantMode
import com.example.model.TonnyState
import com.example.ui.theme.TonnyCyan
import com.example.ui.theme.TonnyEmerald
import com.example.ui.theme.TonnyPurple

/**
 * Scenic pine forest + mountains call stage with Tonny the capybara wearing round glasses.
 * Mouth animates cleanly via isMouthOpen (and accepts optional audioLevel 0f..1f for future RMS).
 */
@Composable
fun TonnyForestCallScene(
    mode: AssistantMode,
    isMouthOpen: Boolean,
    audioLevel: Float = 0f,
    modifier: Modifier = Modifier
) {
    val mouthOpenAmount = when {
        mode == AssistantMode.SPEAKING && audioLevel > 0.05f -> audioLevel.coerceIn(0.35f, 1f)
        mode == AssistantMode.SPEAKING && isMouthOpen -> 0.85f
        mode == AssistantMode.LISTENING -> 0.12f
        else -> 0f
    }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        // Sky gradient matching reference screenshot
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color(0xFF4FA7BD),
                    Color(0xFF62B5A7),
                    Color(0xFF44866A)
                )
            )
        )

        // Distant mountain silhouettes
        val backMtn = Path().apply {
            moveTo(0f, h * 0.62f)
            lineTo(w * 0.18f, h * 0.24f)
            lineTo(w * 0.40f, h * 0.56f)
            lineTo(w * 0.58f, h * 0.30f)
            lineTo(w * 0.82f, h * 0.10f)
            lineTo(w, h * 0.42f)
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }
        drawPath(backMtn, color = Color(0xFF3E7F7C).copy(alpha = 0.72f))

        // Midground rolling hills
        val midHill = Path().apply {
            moveTo(0f, h * 0.78f)
            cubicTo(w * 0.25f, h * 0.56f, w * 0.65f, h * 0.60f, w, h * 0.74f)
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }
        drawPath(midHill, color = Color(0xFF23663D))

        // Background pine trees (left & right clusters)
        drawPineTree(cx = w * 0.06f, baseY = h * 0.96f, treeW = w * 0.16f, treeH = h * 0.88f, foliage = Color(0xFF1A5E2A), trunk = Color(0xFF5D3A22))
        drawPineTree(cx = w * 0.20f, baseY = h * 0.98f, treeW = w * 0.15f, treeH = h * 0.72f, foliage = Color(0xFF287534), trunk = Color(0xFF6B4226))
        drawPineTree(cx = w * 0.32f, baseY = h * 0.96f, treeW = w * 0.12f, treeH = h * 0.54f, foliage = Color(0xFF1D622D), trunk = Color(0xFF52321D))

        drawPineTree(cx = w * 0.68f, baseY = h * 0.96f, treeW = w * 0.13f, treeH = h * 0.58f, foliage = Color(0xFF1D622D), trunk = Color(0xFF52321D))
        drawPineTree(cx = w * 0.82f, baseY = h * 0.98f, treeW = w * 0.17f, treeH = h * 0.76f, foliage = Color(0xFF277232), trunk = Color(0xFF6B4226))
        drawPineTree(cx = w * 0.95f, baseY = h * 0.96f, treeW = w * 0.15f, treeH = h * 0.90f, foliage = Color(0xFF164F23), trunk = Color(0xFF4B2D18))

        // Subtle aura ring behind Tonny when listening or speaking
        if (mode == AssistantMode.LISTENING || mode == AssistantMode.SPEAKING || mode == AssistantMode.THINKING) {
            val auraColor = when (mode) {
                AssistantMode.LISTENING -> TonnyCyan.copy(alpha = 0.28f)
                AssistantMode.SPEAKING -> TonnyEmerald.copy(alpha = 0.26f)
                AssistantMode.THINKING -> Color(0xFFF5B727).copy(alpha = 0.24f)
                else -> Color.Transparent
            }
            drawCircle(
                color = auraColor,
                radius = minOf(w, h) * (0.39f + mouthOpenAmount * 0.04f),
                center = Offset(w * 0.5f, h * 0.58f)
            )
        }

        // Tonny Capybara Body & Head (front center)
        val capyScale = minOf(w, h) * 0.0086f
        drawCapybaraCharacter(
            centerX = w * 0.5f,
            baseY = h * 1.03f,
            scale = capyScale,
            mouthOpenAmount = mouthOpenAmount,
            isListening = mode == AssistantMode.LISTENING,
            isThinking = mode == AssistantMode.THINKING,
            isHappy = false
        )

        // Foreground grass tufts
        drawGrassCluster(w * 0.12f, h, w * 0.14f, h * 0.20f, Color(0xFF165224))
        drawGrassCluster(w * 0.88f, h, w * 0.16f, h * 0.22f, Color(0xFF165224))
        drawGrassCluster(w * 0.28f, h, w * 0.09f, h * 0.12f, Color(0xFF216D30))
        drawGrassCluster(w * 0.72f, h, w * 0.09f, h * 0.12f, Color(0xFF216D30))

        // Bottom dark fade for seamless blend into chat area
        drawRect(
            brush = Brush.verticalGradient(
                colorStops = arrayOf(
                    0.82f to Color.Transparent,
                    1.0f to Color(0xFF0A151D)
                )
            )
        )
    }
}

/**
 * Compact Tonny capybara avatar used in chat bubbles, Progreso banner, Onboarding, and bottom bar.
 */
@Composable
fun TonnyMiniAvatar(
    state: TonnyState = TonnyState.IDLE,
    size: Dp = 40.dp,
    withBackgroundCircle: Boolean = true,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        if (withBackgroundCircle) {
            drawCircle(
                color = Color(0xFF1B3A4B),
                radius = minOf(w, h) * 0.5f,
                center = Offset(w / 2f, h / 2f)
            )
            drawCircle(
                color = when (state) {
                    TonnyState.HAPPY -> Color(0xFF22C55E).copy(alpha = 0.45f)
                    TonnyState.LEVEL_UP -> Color(0xFFF5B727).copy(alpha = 0.55f)
                    TonnyState.FOCUSED -> Color(0xFF29A8FF).copy(alpha = 0.45f)
                    TonnyState.IDLE -> Color(0xFF2D536B)
                },
                radius = minOf(w, h) * 0.48f,
                center = Offset(w / 2f, h / 2f),
                style = Stroke(width = minOf(w, h) * 0.05f)
            )
        }
        drawCapybaraHeadIcon(
            cx = w * 0.5f,
            cy = h * 0.54f,
            r = minOf(w, h) * 0.36f,
            isHappy = state == TonnyState.HAPPY || state == TonnyState.LEVEL_UP
        )
    }
}

private fun DrawScope.drawPineTree(
    cx: Float,
    baseY: Float,
    treeW: Float,
    treeH: Float,
    foliage: Color,
    trunk: Color
) {
    val trunkW = treeW * 0.16f
    drawRect(
        color = trunk,
        topLeft = Offset(cx - trunkW / 2f, baseY - treeH * 0.45f),
        size = Size(trunkW, treeH * 0.45f)
    )
    // 3 layered triangles
    val layers = listOf(
        Triple(0.0f, 0.34f, 0.65f),
        Triple(0.20f, 0.56f, 0.85f),
        Triple(0.42f, 0.78f, 1.0f)
    )
    layers.forEach { (topFrac, botFrac, widthFrac) ->
        val path = Path().apply {
            moveTo(cx, baseY - treeH * (1f - topFrac))
            lineTo(cx - (treeW * widthFrac) / 2f, baseY - treeH * (1f - botFrac))
            lineTo(cx + (treeW * widthFrac) / 2f, baseY - treeH * (1f - botFrac))
            close()
        }
        drawPath(path, color = foliage)
    }
}

private fun DrawScope.drawGrassCluster(cx: Float, baseY: Float, width: Float, height: Float, color: Color) {
    val blades = listOf(-0.4f to 0.7f, -0.15f to 1.0f, 0.15f to 0.85f, 0.4f to 0.65f)
    blades.forEach { (xOff, hFrac) ->
        val path = Path().apply {
            moveTo(cx + xOff * width - width * 0.1f, baseY)
            quadraticTo(cx + xOff * width, baseY - height * hFrac, cx + xOff * width * 1.45f, baseY - height * hFrac)
            quadraticTo(cx + xOff * width + width * 0.1f, baseY - height * hFrac * 0.5f, cx + xOff * width + width * 0.12f, baseY)
            close()
        }
        drawPath(path, color = color)
    }
}

private fun DrawScope.drawCapybaraCharacter(
    centerX: Float,
    baseY: Float,
    scale: Float,
    mouthOpenAmount: Float,
    isListening: Boolean,
    isThinking: Boolean,
    isHappy: Boolean
) {
    val furMain = Color(0xFFBA7331)
    val furShadow = Color(0xFF965620)
    val furLight = Color(0xFFD18A46)
    val snoutColor = Color(0xFF8C5529)
    val innerEar = Color(0xFF7B431E)
    val glassFrame = Color(0xFF232931)

    // Ears
    listOf(-26f, 26f).forEach { dx ->
        drawCircle(
            color = furShadow,
            radius = 9.5f * scale,
            center = Offset(centerX + dx * scale, baseY - 90f * scale)
        )
        drawCircle(
            color = innerEar,
            radius = 5.5f * scale,
            center = Offset(centerX + dx * scale, baseY - 89f * scale)
        )
    }

    // Shoulders & torso + head unified organic capybara silhouette
    val bodyPath = Path().apply {
        moveTo(centerX - 64f * scale, baseY)
        cubicTo(
            centerX - 60f * scale, baseY - 38f * scale,
            centerX - 38f * scale, baseY - 56f * scale,
            centerX - 36f * scale, baseY - 76f * scale
        )
        cubicTo(
            centerX - 34f * scale, baseY - 98f * scale,
            centerX - 18f * scale, baseY - 102f * scale,
            centerX, baseY - 102f * scale
        )
        cubicTo(
            centerX + 18f * scale, baseY - 102f * scale,
            centerX + 34f * scale, baseY - 98f * scale,
            centerX + 36f * scale, baseY - 76f * scale
        )
        cubicTo(
            centerX + 38f * scale, baseY - 56f * scale,
            centerX + 60f * scale, baseY - 38f * scale,
            centerX + 64f * scale, baseY
        )
        close()
    }
    drawPath(
        path = bodyPath,
        brush = Brush.verticalGradient(
            colors = listOf(furLight, furMain, furShadow),
            startY = baseY - 102f * scale,
            endY = baseY
        )
    )

    // Snout oval
    drawOval(
        color = snoutColor,
        topLeft = Offset(centerX - 15f * scale, baseY - 71f * scale),
        size = Size(30f * scale, 26f * scale)
    )

    // Nostrils
    drawOval(
        color = Color(0xFF3A2010),
        topLeft = Offset(centerX - 7.5f * scale, baseY - 64.5f * scale),
        size = Size(4.2f * scale, 6.2f * scale)
    )
    drawOval(
        color = Color(0xFF3A2010),
        topLeft = Offset(centerX + 3.3f * scale, baseY - 64.5f * scale),
        size = Size(4.2f * scale, 6.2f * scale)
    )

    // Animated Mouth (closed smile vs open speech toggle)
    if (mouthOpenAmount > 0.15f) {
        val mouthH = (3.5f + mouthOpenAmount * 7.5f) * scale
        val mouthW = (11f + mouthOpenAmount * 3f) * scale
        drawOval(
            color = Color(0xFF421C14),
            topLeft = Offset(centerX - mouthW / 2f, baseY - 56f * scale),
            size = Size(mouthW, mouthH)
        )
        // Little tongue peek
        drawOval(
            color = Color(0xFFE07A7A),
            topLeft = Offset(centerX - mouthW * 0.28f, baseY - 56f * scale + mouthH * 0.48f),
            size = Size(mouthW * 0.56f, mouthH * 0.45f)
        )
    } else {
        val smilePath = Path().apply {
            val y = baseY - 52f * scale
            moveTo(centerX - 6f * scale, y)
            quadraticTo(centerX, y + (if (isHappy) 5.5f else 3f) * scale, centerX + 6f * scale, y)
        }
        drawPath(
            path = smilePath,
            color = Color(0xFF3A2010),
            style = Stroke(width = 2.1f * scale, cap = StrokeCap.Round)
        )
    }

    // Round glasses + expressive chill eyes
    val eyeY = baseY - 78f * scale
    val lensR = 11.5f * scale
    val leftLensX = centerX - 15.5f * scale
    val rightLensX = centerX + 15.5f * scale

    // Side temples
    drawLine(
        color = glassFrame,
        start = Offset(leftLensX - lensR, eyeY),
        end = Offset(centerX - 35f * scale, eyeY - 4f * scale),
        strokeWidth = 3f * scale,
        cap = StrokeCap.Round
    )
    drawLine(
        color = glassFrame,
        start = Offset(rightLensX + lensR, eyeY),
        end = Offset(centerX + 35f * scale, eyeY - 4f * scale),
        strokeWidth = 3f * scale,
        cap = StrokeCap.Round
    )

    // Lens fill & pupils
    val pupilOffsetY = when {
        isThinking -> -2.2f * scale
        isListening -> 0f
        else -> 0.5f * scale
    }
    listOf(leftLensX, rightLensX).forEach { lx ->
        drawCircle(
            color = Color(0xFFF3F6F9),
            radius = lensR * 0.88f,
            center = Offset(lx, eyeY)
        )
        drawCircle(
            color = Color(0xFF1A1F24),
            radius = 4.2f * scale,
            center = Offset(lx, eyeY + pupilOffsetY)
        )
        drawCircle(
            color = Color.White,
            radius = 1.4f * scale,
            center = Offset(lx + 1.4f * scale, eyeY + pupilOffsetY - 1.4f * scale)
        )
        // Signature chill capybara half-closed eyelid
        if (!isListening && !isHappy) {
            val lidPath = Path().apply {
                moveTo(lx - lensR * 0.88f, eyeY - 1f * scale)
                cubicTo(
                    lx - lensR * 0.7f, eyeY - lensR * 0.95f,
                    lx + lensR * 0.7f, eyeY - lensR * 0.95f,
                    lx + lensR * 0.88f, eyeY - 1f * scale
                )
                lineTo(lx - lensR * 0.88f, eyeY - 1f * scale)
                close()
            }
            drawPath(lidPath, color = furShadow.copy(alpha = 0.92f))
        }
        // Glass rim
        drawCircle(
            color = glassFrame,
            radius = lensR,
            center = Offset(lx, eyeY),
            style = Stroke(width = 3.2f * scale)
        )
    }

    // Bridge between glasses
    drawLine(
        color = glassFrame,
        start = Offset(leftLensX + lensR, eyeY),
        end = Offset(rightLensX - lensR, eyeY),
        strokeWidth = 3f * scale,
        cap = StrokeCap.Round
    )
}

private fun DrawScope.drawCapybaraHeadIcon(
    cx: Float,
    cy: Float,
    r: Float,
    isHappy: Boolean
) {
    val fur = Color(0xFFC47931)
    val furDark = Color(0xFF935420)
    val frame = Color(0xFF1F2730)

    // Ears
    drawCircle(color = furDark, radius = r * 0.28f, center = Offset(cx - r * 0.65f, cy - r * 0.68f))
    drawCircle(color = furDark, radius = r * 0.28f, center = Offset(cx + r * 0.65f, cy - r * 0.68f))

    // Head
    drawRoundRect(
        color = fur,
        topLeft = Offset(cx - r * 0.92f, cy - r * 0.75f),
        size = Size(r * 1.84f, r * 1.62f),
        cornerRadius = CornerRadius(r * 0.72f, r * 0.72f)
    )

    // Snout
    drawOval(
        color = furDark,
        topLeft = Offset(cx - r * 0.44f, cy + r * 0.04f),
        size = Size(r * 0.88f, r * 0.68f)
    )
    drawCircle(color = Color(0xFF331B0E), radius = r * 0.08f, center = Offset(cx - r * 0.16f, cy + r * 0.30f))
    drawCircle(color = Color(0xFF331B0E), radius = r * 0.08f, center = Offset(cx + r * 0.16f, cy + r * 0.30f))

    // Glasses
    val ly = cy - r * 0.16f
    val lr = r * 0.31f
    listOf(cx - r * 0.38f, cx + r * 0.38f).forEach { lx ->
        drawCircle(color = Color(0xFFF3F6F9), radius = lr * 0.88f, center = Offset(lx, ly))
        drawCircle(color = Color(0xFF14181D), radius = lr * 0.36f, center = Offset(lx, ly))
        drawCircle(color = frame, radius = lr, center = Offset(lx, ly), style = Stroke(width = r * 0.11f))
    }
    drawLine(
        color = frame,
        start = Offset(cx - r * 0.07f, ly),
        end = Offset(cx + r * 0.07f, ly),
        strokeWidth = r * 0.11f
    )
    if (isHappy) {
        val smile = Path().apply {
            moveTo(cx - r * 0.18f, cy + r * 0.50f)
            quadraticTo(cx, cy + r * 0.66f, cx + r * 0.18f, cy + r * 0.50f)
        }
        drawPath(smile, color = Color(0xFF331B0E), style = Stroke(width = r * 0.08f, cap = StrokeCap.Round))
    }
}

// --- Custom Bottom Navigation Bar & Header Icons matching the 4 reference screenshots ---

@Composable
fun InboxTrayIcon(size: Dp = 26.dp, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        // Blue tray body
        val tray = Path().apply {
            moveTo(w * 0.18f, h * 0.44f)
            lineTo(w * 0.82f, h * 0.44f)
            lineTo(w * 0.92f, h * 0.80f)
            lineTo(w * 0.08f, h * 0.80f)
            close()
        }
        drawPath(tray, color = Color(0xFF47B7FF))
        drawRoundRect(
            color = Color(0xFF1C7FD6),
            topLeft = Offset(w * 0.08f, h * 0.66f),
            size = Size(w * 0.84f, h * 0.24f),
            cornerRadius = CornerRadius(w * 0.10f, w * 0.10f)
        )
        // Inner white tray cutout
        drawRoundRect(
            color = Color(0xFFD8F0FF),
            topLeft = Offset(w * 0.30f, h * 0.60f),
            size = Size(w * 0.40f, h * 0.14f),
            cornerRadius = CornerRadius(w * 0.06f, w * 0.06f)
        )
        // Red downward arrow
        val arrow = Path().apply {
            moveTo(w * 0.41f, h * 0.10f)
            lineTo(w * 0.59f, h * 0.10f)
            lineTo(w * 0.59f, h * 0.34f)
            lineTo(w * 0.72f, h * 0.34f)
            lineTo(w * 0.50f, h * 0.58f)
            lineTo(w * 0.28f, h * 0.34f)
            lineTo(w * 0.41f, h * 0.34f)
            close()
        }
        drawPath(arrow, color = Color(0xFFFF4D4F))
    }
}

@Composable
fun ColorfulCalendarIcon(size: Dp = 26.dp, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        // White page
        drawRoundRect(
            color = Color(0xFFEAF3F9),
            topLeft = Offset(w * 0.12f, h * 0.18f),
            size = Size(w * 0.76f, h * 0.70f),
            cornerRadius = CornerRadius(w * 0.14f, w * 0.14f)
        )
        // Red header band
        drawRoundRect(
            color = Color(0xFFFF4D5A),
            topLeft = Offset(w * 0.12f, h * 0.18f),
            size = Size(w * 0.76f, h * 0.23f),
            cornerRadius = CornerRadius(w * 0.12f, w * 0.12f)
        )
        drawRect(
            color = Color(0xFFFF4D5A),
            topLeft = Offset(w * 0.12f, h * 0.30f),
            size = Size(w * 0.76f, h * 0.12f)
        )
        // Rings
        drawRoundRect(color = Color(0xFFBBD0DE), topLeft = Offset(w * 0.28f, h * 0.08f), size = Size(w * 0.11f, h * 0.18f), cornerRadius = CornerRadius(4f, 4f))
        drawRoundRect(color = Color(0xFFBBD0DE), topLeft = Offset(w * 0.61f, h * 0.08f), size = Size(w * 0.11f, h * 0.18f), cornerRadius = CornerRadius(4f, 4f))
        // Grid dots
        val dotColors = listOf(Color(0xFF9EB3C2), Color(0xFF9EB3C2), Color(0xFF29A8FF))
        for (row in 0..1) {
            for (col in 0..2) {
                drawRoundRect(
                    color = dotColors[(row + col) % dotColors.size],
                    topLeft = Offset(w * (0.24f + col * 0.19f), h * (0.50f + row * 0.16f)),
                    size = Size(w * 0.12f, h * 0.10f),
                    cornerRadius = CornerRadius(3f, 3f)
                )
            }
        }
    }
}

@Composable
fun ColorfulBarsChartIcon(size: Dp = 26.dp, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        // Left short coral bar
        drawRoundRect(
            color = Color(0xFFFF5E57),
            topLeft = Offset(w * 0.14f, h * 0.50f),
            size = Size(w * 0.20f, h * 0.38f),
            cornerRadius = CornerRadius(w * 0.06f, w * 0.06f)
        )
        // Middle taller amber bar
        drawRoundRect(
            color = Color(0xFFF5B727),
            topLeft = Offset(w * 0.40f, h * 0.30f),
            size = Size(w * 0.20f, h * 0.58f),
            cornerRadius = CornerRadius(w * 0.06f, w * 0.06f)
        )
        // Right tallest green-cyan bar
        drawRoundRect(
            brush = Brush.verticalGradient(listOf(Color(0xFF29A8FF), Color(0xFF22C55E))),
            topLeft = Offset(w * 0.66f, h * 0.14f),
            size = Size(w * 0.20f, h * 0.74f),
            cornerRadius = CornerRadius(w * 0.06f, w * 0.06f)
        )
    }
}

@Composable
fun MoreDotsCircleIcon(size: Dp = 26.dp, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        drawCircle(
            brush = Brush.linearGradient(listOf(Color(0xFFC06CFF), TonnyPurple)),
            radius = minOf(w, h) * 0.44f,
            center = Offset(w / 2f, h / 2f)
        )
        val dotR = minOf(w, h) * 0.07f
        listOf(-0.18f, 0f, 0.18f).forEach { dx ->
            drawCircle(
                color = Color.White,
                radius = dotR,
                center = Offset(w / 2f + w * dx, h / 2f)
            )
        }
    }
}
