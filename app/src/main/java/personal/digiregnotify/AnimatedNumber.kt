package personal.digiregnotify

import android.animation.ArgbEvaluator
import android.animation.ValueAnimator
import android.graphics.Color
import android.view.animation.DecelerateInterpolator
import android.widget.TextView
import kotlin.math.abs

/**
 * Lets a number on screen count to its new value instead of jumping, and pulse green when it
 * goes up or red when it goes down, fading back to its normal color as it settles.
 */
object AnimatedNumber {

    private val UP = Color.parseColor("#43A047")
    private val DOWN = Color.parseColor("#EF5350")

    private class State(
        val key: Int,
        var shown: Float,
        val baseColor: Int,
        var animator: ValueAnimator? = null
    )

    /**
     * Shows [value] in [view], formatted by [format]. [key] says what the number is about (a
     * subject, say): the same key counts from the old value to the new one, a different key (the
     * view was re-used for something else) just jumps. No value shows a dash.
     */
    fun set(view: TextView, key: Int, value: Float?, format: (Float) -> String) {
        val old = view.tag as? State
        old?.animator?.cancel()
        val base = old?.baseColor ?: view.currentTextColor
        if (value == null) {
            view.text = "–"
            view.setTextColor(base)
            view.tag = null
            return
        }
        if (old == null || old.key != key || abs(old.shown - value) < 0.005f) {
            view.text = format(value)
            view.setTextColor(base)
            view.tag = State(key, value, base)
            return
        }
        val state = State(key, old.shown, base) // continue from what is on screen right now
        view.tag = state
        val pulse = if (value > old.shown) UP else DOWN
        val evaluator = ArgbEvaluator()
        val animator = ValueAnimator.ofFloat(old.shown, value).apply {
            duration = 700
            interpolator = DecelerateInterpolator()
            addUpdateListener { a ->
                val v = a.animatedValue as Float
                state.shown = v
                view.text = format(v)
                view.setTextColor(evaluator.evaluate(a.animatedFraction, pulse, base) as Int)
            }
        }
        state.animator = animator
        animator.start()
    }
}
