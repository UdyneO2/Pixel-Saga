package com.udyneos.pixelsaga.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun Joystick(modifier: Modifier = Modifier, size: Dp = 150.dp, onMove: (Float, Float) -> Unit) {
    var knob by remember { mutableStateOf(Offset.Zero) }
    val density = LocalDensity.current

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(Color(0x33FFFFFF))
            .border(2.dp, Color(0x66FFFFFF), CircleShape)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val center = Offset(this.size.width / 2f, this.size.height / 2f)
                    val radius = this.size.width / 2f

                    fun update(p: Offset) {
                        var d = p - center
                        val len = d.getDistance()
                        if (len > radius) d = d * (radius / len)
                        knob = d
                        onMove(d.x / radius, d.y / radius)
                    }

                    update(down.position)
                    do {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id }
                        if (change != null) {
                            update(change.position)
                            change.consume()
                        }
                    } while (event.changes.any { it.id == down.id && it.pressed })

                    knob = Offset.Zero
                    onMove(0f, 0f)
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .offset(
                    x = with(density) { knob.x.toDp() },
                    y = with(density) { knob.y.toDp() },
                )
                .size(size / 2.6f)
                .clip(CircleShape)
                .background(Color(0x99FFFFFF)),
        )
    }
}

@Composable
fun ActionButton(
    label: String,
    modifier: Modifier = Modifier,
    size: Dp = 76.dp,
    ready: Float = 1f,
    onPress: () -> Unit,
) {
    val enabledColor = if (ready >= 1f) Color(0x88FFFFFF) else Color(0x44FFFFFF)
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(enabledColor)
            .border(2.dp, Color(0xAAFFFFFF), CircleShape)
            .pointerInput(Unit) {
                detectTapGestures(onPress = {
                    onPress()
                    tryAwaitRelease()
                })
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = Color.White,
            fontSize = if (size < 80.dp) 11.sp else 14.sp,
            textAlign = TextAlign.Center,
            maxLines = 2,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
        if (ready < 1f) {
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .size(width = size * 0.7f, height = 4.dp)
                    .background(Color(0x66000000)),
            ) {
                Box(
                    Modifier
                        .size(width = size * 0.7f * ready, height = 4.dp)
                        .background(Color(0xFF8FD3FF)),
                )
            }
        }
    }
}
