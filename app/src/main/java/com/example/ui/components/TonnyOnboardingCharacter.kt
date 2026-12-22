package com.example.ui.components

import android.annotation.SuppressLint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import com.example.R
import kotlinx.coroutines.delay
import kotlin.random.Random

private enum class TonnyMouthFrame {
    CLOSED,
    MID,
    OPEN
}

/**
 * Resolves an optional drawable resource by name without failing compilation when
 * individual sprite sheets (e.g. mouth_closed, mouth_mid, mouth_open, eyes_blink)
 * have not been extracted as standalone PNGs yet.
 */
@SuppressLint("DiscouragedApi")
@Composable
private fun rememberOptionalDrawableRes(name: String): Int {
    val context = LocalContext.current
    return remember(context, name) {
        context.resources.getIdentifier(name, "drawable", context.packageName)
    }
}
// Ensure drawable fallbacks: if resource not found, returns 0 safely
// Code already checks activeMouthRes != 0 / eyesBlinkRes != 0 before usage

/**
 * Layered animated Tonny character for Onboarding:
 * - Base sprite: R.drawable.tonny_base
 * - Mouth layer: switches between mouth_closed / mouth_mid / mouth_open PNGs when available,
 *   or falls back to aligned Compose Canvas mouth shapes so builds never fail.
 * - Blink layer: triggers a ~150ms blink every 3-5 seconds using eyes_blink PNG if present
 *   or an eyelid-only Canvas overlay inside the glasses lenses (preventing doubled/misaligned frames).
 */
@Composable
fun TonnyOnboardingCharacter(
    isTalking: Boolean,
    modifier: Modifier = Modifier
) {
    val mouthClosedRes = rememberOptionalDrawableRes("mouth_closed")
    val mouthMidRes = rememberOptionalDrawableRes("mouth_mid")
    val mouthOpenRes = rememberOptionalDrawableRes("mouth_open")
    val eyesBlinkRes = rememberOptionalDrawableRes("eyes_blink")

    var mouthPhase by remember { mutableIntStateOf(0) }
    var isBlinking by remember { mutableStateOf(false) }

    LaunchedEffect(isTalking) {
        if (!isTalking) {
            mouthPhase = 0
        } else {
            val sequence = intArrayOf(1, 2, 1, 0, 2, 1)
            var idx = 0
            while (true) {
                mouthPhase = sequence[idx % sequence.size]
                idx++
                delay(125L)
            }
        }
    }

    LaunchedEffect(Unit) {
        while (true) {
            delay(Random.nextLong(3000L, 4800L))
            isBlinking = true
            delay(150L)
            isBlinking = false
        }
    }

    val activeMouthFrame = when {
        !isTalking -> TonnyMouthFrame.CLOSED
        mouthPhase == 2 -> TonnyMouthFrame.OPEN
        mouthPhase == 1 -> TonnyMouthFrame.MID
        else -> TonnyMouthFrame.CLOSED
    }

    val activeMouthRes = when (activeMouthFrame) {
        TonnyMouthFrame.CLOSED -> mouthClosedRes
        TonnyMouthFrame.MID -> mouthMidRes
        TonnyMouthFrame.OPEN -> mouthOpenRes
    }

    BoxWithConstraints(
        modifier = modifier.aspectRatio(1f),
        contentAlignment = Alignment.Center
    ) {
        val spriteSize = minOf(maxWidth, maxHeight)

        // Base layer: Tonny character illustration
        Image(
            painter = painterResource(id = R.drawable.tonny_base),
            contentDescription = "Tonny",
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize()
        )

        // Blink layer (~150 ms every 3-5 s) aligned strictly within the glasses lenses
        if (isBlinking) {
            if (eyesBlinkRes != 0) {
                Image(
                    painter = painterResource(id = eyesBlinkRes),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .offset(x = spriteSize * 0.255f, y = spriteSize * 0.262f)
                        .size(width = spriteSize * 0.50f, height = spriteSize * 0.21f)
                )
            } else {
                // Eyelid-only Canvas fallback so tonny_base glasses frames are never duplicated
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    val leftEyeCenter = Offset(w * 0.402f, h * 0.372f)
                    val rightEyeCenter = Offset(w * 0.630f, h * 0.362f)
                    val lidRadius = w * 0.095f
                    val lidColor = Color(0xFFC0732E)
                    val lashColor = Color(0xFF3A1D12)

                    listOf(leftEyeCenter, rightEyeCenter).forEach { center ->
                        drawCircle(
                            color = lidColor,
                            radius = lidRadius,
                            center = center
                        )
                        val blinkArc = Path().apply {
                            moveTo(center.x - lidRadius * 0.58f, center.y + lidRadius * 0.04f)
                            quadraticTo(
                                center.x,
                                center.y + lidRadius * 0.52f,
                                center.x + lidRadius * 0.58f,
                                center.y + lidRadius * 0.04f
                            )
                        }
                        drawPath(
                            path = blinkArc,
                            color = lashColor,
                            style = Stroke(width = w * 0.011f, cap = StrokeCap.Round)
                        )
                    }
                }
            }
        }

        // Mouth layer aligned to the lower half of Tonny's snout
        if (activeMouthRes != 0) {
            Image(
                painter = painterResource(id = activeMouthRes),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .offset(x = spriteSize * 0.455f, y = spriteSize * 0.560f)
                    .size(width = spriteSize * 0.13f, height = spriteSize * 0.085f)
            )
        } else {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val mouthCx = w * 0.525f
                val mouthCy = h * 0.598f
                val strokeColor = Color(0xFF3A1D12)
                val innerMouthColor = Color(0xFF61261E)
                val tongueColor = Color(0xFFD66B5B)

                when (activeMouthFrame) {
                    TonnyMouthFrame.CLOSED -> {
                        val smile = Path().apply {
                            moveTo(mouthCx - w * 0.036f, mouthCy - h * 0.004f)
                            quadraticTo(
                                mouthCx,
                                mouthCy + h * 0.022f,
                                mouthCx + w * 0.036f,
                                mouthCy - h * 0.004f
                            )
                        }
                        drawPath(
                            path = smile,
                            color = strokeColor,
                            style = Stroke(width = w * 0.009f, cap = StrokeCap.Round)
                        )
                    }
                    TonnyMouthFrame.MID -> {
                        val mw = w * 0.072f
                        val mh = h * 0.034f
                        drawOval(
                            color = innerMouthColor,
                            topLeft = Offset(mouthCx - mw / 2f, mouthCy - mh * 0.35f),
                            size = Size(mw, mh)
                        )
                        drawOval(
                            color = tongueColor,
                            topLeft = Offset(mouthCx - mw * 0.28f, mouthCy + mh * 0.18f),
                            size = Size(mw * 0.56f, mh * 0.38f)
                        )
                        drawOval(
                            color = strokeColor,
                            topLeft = Offset(mouthCx - mw / 2f, mouthCy - mh * 0.35f),
                            size = Size(mw, mh),
                            style = Stroke(width = w * 0.008f)
                        )
                    }
                    TonnyMouthFrame.OPEN -> {
                        val mw = w * 0.084f
                        val mh = h * 0.052f
                        drawOval(
                            color = innerMouthColor,
                            topLeft = Offset(mouthCx - mw / 2f, mouthCy - mh * 0.32f),
                            size = Size(mw, mh)
                        )
                        drawOval(
                            color = tongueColor,
                            topLeft = Offset(mouthCx - mw * 0.30f, mouthCy + mh * 0.22f),
                            size = Size(mw * 0.60f, mh * 0.40f)
                        )
                        drawOval(
                            color = strokeColor,
                            topLeft = Offset(mouthCx - mw / 2f, mouthCy - mh * 0.32f),
                            size = Size(mw, mh),
                            style = Stroke(width = w * 0.0085f)
                        )
                    }
                }
            }
        }
    }
}
