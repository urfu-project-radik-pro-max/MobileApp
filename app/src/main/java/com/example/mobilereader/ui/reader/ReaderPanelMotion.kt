package com.example.mobilereader.ui.reader

import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.FloatState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch


internal class ReaderPanelMotion(private val scope: CoroutineScope) {
    private val animatable = Animatable(0f)
    private val mutableHeight = mutableFloatStateOf(0f)
    val height: FloatState get() = mutableHeight
    var targetHeight by mutableFloatStateOf(0f)
        private set
    val isOpen: Boolean get() = targetHeight > 0.5f
    private var job: Job? = null

    fun animateTo(target: Float) {
        job?.cancel()
        targetHeight = target.coerceAtLeast(0f)
        val destination = targetHeight
        job = scope.launch {
            animatable.snapTo(mutableHeight.floatValue)
            animatable.animateTo(destination) {
                mutableHeight.floatValue = value
            }
        }
    }

    fun snapTo(target: Float) {
        job?.cancel()
        job = null
        val destination = target.coerceAtLeast(0f)
        targetHeight = destination
        mutableHeight.floatValue = destination
    }

    fun startDrag() {
        job?.cancel()
        job = null
        targetHeight = mutableHeight.floatValue
    }
}
