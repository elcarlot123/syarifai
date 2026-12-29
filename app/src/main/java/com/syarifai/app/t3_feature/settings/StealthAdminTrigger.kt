package com.syarifai.app.t3_feature.settings

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Tombol samaran 95% (alpha 0.05f) di pojok kiri sejajar aktivasi.
 * Terbuka setelah 8x klik cepat atau tahan 5 detik.
 */
@Composable
fun StealthAdminTrigger(
    onTriggered: () -> Unit,
    modifier: Modifier = Modifier
) {
    var clickCount by remember { mutableIntStateOf(0) }
    var lastClickMs by remember { mutableLongStateOf(0L) }
    val scope = rememberCoroutineScope()
    var holdJob by remember { mutableIntStateOf(0) }

    Box(
        modifier = modifier
            .size(36.dp)
            .alpha(0.05f)
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        val job: Job = scope.launch {
                            delay(5000L)
                            onTriggered()
                        }
                        tryAwaitRelease()
                        job.cancel()
                    },
                    onTap = {
                        val now = System.currentTimeMillis()
                        clickCount = if (now - lastClickMs < 1200L) clickCount + 1 else 1
                        lastClickMs = now
                        if (clickCount >= 8) {
                            clickCount = 0
                            onTriggered()
                        }
                    }
                )
            }
    )
}