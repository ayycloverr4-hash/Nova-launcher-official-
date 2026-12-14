package io.github.uraniummc

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.os.SystemClock
import android.util.AttributeSet
import android.view.View
import kotlin.math.sin
import kotlin.random.Random

/** Soft crimson flakes drifting down over the launcher. Never takes touches and never runs in game. */
class FlakesView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {
    private class Flake(val x: Float, val y: Float, val radius: Float, val speed: Float, val phase: Float, val alpha: Int)

    private val density = resources.displayMetrics.density
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val flakes = List(45) {
        Flake(Random.nextFloat(), Random.nextFloat(), 1f + Random.nextFloat() * 2.5f,
            0.03f + Random.nextFloat() * 0.07f, Random.nextFloat() * 6.28f, 70 + Random.nextInt(110))
    }

    override fun onDraw(canvas: Canvas) {
        // Respect the phone's "remove animations" setting.
        if (!ValueAnimator.areAnimatorsEnabled()) return
        val time = (SystemClock.uptimeMillis() % 1_000_000L) / 1000f
        for (flake in flakes) {
            val x = flake.x * width + sin(time + flake.phase) * 12 * density
            val y = (flake.y + time * flake.speed) % 1f * height
            paint.color = 0xFF3A5C.toInt()
            paint.alpha = flake.alpha / 4
            canvas.drawCircle(x, y, flake.radius * 2.5f * density, paint)
            paint.alpha = flake.alpha
            canvas.drawCircle(x, y, flake.radius * density, paint)
        }
        postInvalidateDelayed(33)
    }
}
