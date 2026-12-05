package dev.sabti.againandagain.ui.wheel

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.MutatePriority
import androidx.compose.foundation.gestures.DragScope
import androidx.compose.foundation.gestures.DraggableState
import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.foundation.gestures.ScrollableDefaults
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.MotionDurationScale
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/** Continuous slot position, shared by touch, mouse dragging, scrolling and navigation controls. */
internal class WheelMotionState(initialIndex: Int, itemCount: Int) : DraggableState {
    private var count = itemCount.coerceAtLeast(0)
    var position by mutableFloatStateOf(initialIndex.toFloat().coerceIn(0f, lastIndex))
        private set
    var isNavigating by mutableStateOf(false)
        private set
    var spacingPx: Float = 1f
    val selectedIndex: Int get() = position.roundToInt()

    /**
     * The card under the pointer after the user's own movement: dragging, scrolling or a fling. Navigation does not
     * change it, so a wheel still catching up with the keyboard never reports its passing position as a selection.
     */
    var userIndex by mutableStateOf(initialIndex)
        private set

    // The speed of the last navigation, kept when a new target interrupts it, such as a held arrow key.
    private var velocity = 0f
    private val lastIndex: Float get() = (count - 1).coerceAtLeast(0).toFloat()
    val scrollableState = ScrollableState { delta -> consume(delta) }

    fun updateCount(itemCount: Int) {
        count = itemCount.coerceAtLeast(0)
        position = position.coerceIn(0f, lastIndex)
    }

    override suspend fun drag(dragPriority: MutatePriority, block: suspend DragScope.() -> Unit) {
        scrollableState.scroll(dragPriority) {
            val scrollScope = this
            block(object : DragScope {
                override fun dragBy(pixels: Float) {
                    scrollScope.scrollBy(pixels)
                }
            })
        }
    }

    override fun dispatchRawDelta(delta: Float) {
        scrollableState.dispatchRawDelta(delta)
    }

    suspend fun navigateTo(index: Int, animated: Boolean) {
        isNavigating = true
        try {
            val priority = if (animated) MutatePriority.Default else MutatePriority.PreventUserInput
            scrollableState.scroll(priority) {
                val target = index.toFloat().coerceIn(0f, lastIndex)
                // A large jump must not animate through a window whose cards are no longer rendered.
                if (animated && abs(target - position) <= LAST_VISIBLE_POSITION) {
                    animatePosition(target)
                } else {
                    position = target
                }
            }
        } finally {
            isNavigating = false
        }
    }

    suspend fun fling(velocity: Float, behavior: FlingBehavior) {
        scrollableState.scroll {
            with(behavior) { performFling(velocity) }
        }
    }

    suspend fun settle() {
        if (scrollableState.isScrollInProgress || isNavigating || position == selectedIndex.toFloat()) return
        scrollableState.scroll { animatePosition(selectedIndex.toFloat()) }
    }

    private suspend fun animatePosition(target: Float) {
        // A wheel already moving keeps its speed and follows the new target more tightly, so repeated keys glide.
        val stiffness = if (velocity == 0f) SETTLE_STIFFNESS else FOLLOW_STIFFNESS
        animate(
            initialValue = position,
            targetValue = target,
            initialVelocity = velocity,
            animationSpec = spring(stiffness = stiffness),
        ) { value, speed ->
            position = value.coerceIn(0f, lastIndex)
            velocity = speed
        }
        velocity = 0f
    }

    private fun consume(delta: Float): Float {
        velocity = 0f
        val previous = position
        position = (position - delta / spacingPx.coerceAtLeast(1f)).coerceIn(0f, lastIndex)
        userIndex = selectedIndex
        return (previous - position) * spacingPx.coerceAtLeast(1f)
    }

    private companion object {
        const val SETTLE_STIFFNESS = 500f
        const val FOLLOW_STIFFNESS = 1200f
    }
}

@Composable
internal fun rememberWheelMotionState(uiState: WheelUiState, onUiEvent: (WheelUiEvent) -> Unit): WheelMotionState {
    val motion = remember { WheelMotionState(uiState.selectedIndex, uiState.positionCount) }
    val initialRequest = remember { uiState.scrollRequest.sequence }
    val onEvent by rememberUpdatedState(onUiEvent)
    val selectedIndex by rememberUpdatedState(uiState.selectedIndex)
    val scope = rememberCoroutineScope()

    LaunchedEffect(uiState.positionCount) { motion.updateCount(uiState.positionCount) }
    LaunchedEffect(uiState.scrollRequest) {
        val request = uiState.scrollRequest
        if (request.sequence != initialRequest) motion.navigateTo(request.index, animated = request.animated)
    }
    // Only the user's own movement changes the selection from here (D-080); navigation already set it.
    LaunchedEffect(motion) {
        snapshotFlow { motion.userIndex }
            .collect { index -> if (index != selectedIndex) onEvent(WheelUiEvent.Scrolled(index)) }
    }
    LaunchedEffect(motion) {
        snapshotFlow { motion.scrollableState.isScrollInProgress }.collectLatest { scrolling ->
            if (!scrolling) {
                // Let a release start its fling before deciding that the wheel is idle.
                withFrameNanos { }
                if (!motion.scrollableState.isScrollInProgress && !motion.isNavigating) {
                    scope.launch { motion.settle() }
                }
            }
        }
    }
    return motion
}

@Composable
internal fun rememberWheelFlingBehavior(): FlingBehavior {
    val platformFling = ScrollableDefaults.flingBehavior()
    return remember(platformFling) {
        object : FlingBehavior {
            override suspend fun ScrollScope.performFling(initialVelocity: Float): Float =
                if (currentCoroutineContext()[MotionDurationScale]?.scaleFactor == 0f) {
                    0f
                } else {
                    with(platformFling) { performFling(initialVelocity) }
                }
        }
    }
}
