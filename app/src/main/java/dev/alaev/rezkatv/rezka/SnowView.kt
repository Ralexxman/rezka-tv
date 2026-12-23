package dev.alaev.rezkatv.rezka

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import kotlin.random.Random

class SnowView(context: Context, attrs: AttributeSet) : View(context, attrs) {

    private val density = resources.displayMetrics.density
    private val flakes = List(FLAKES) { Snowflake(Random) }
    private val crystal by lazy(::drawCrystal)
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
    private val bounds = RectF()
    private val startedAt = System.nanoTime()

    init {
        visibility = if (Settings(context).snow) VISIBLE else GONE
    }

    override fun onDraw(canvas: Canvas) {
        val seconds = (System.nanoTime() - startedAt) / NANOS_IN_SECOND
        flakes.forEach { drawFlake(canvas, it, seconds) }
        postInvalidateOnAnimation()
    }

    private fun drawFlake(canvas: Canvas, flake: Snowflake, seconds: Float) {
        val x = flake.x(seconds, width / density) * density
        val y = flake.y(seconds, height / density) * density
        val radius = flake.radius * density
        paint.alpha = (flake.alpha * OPAQUE).toInt()
        if (!flake.isCrystal) return canvas.drawCircle(x, y, radius, paint)
        bounds.set(-radius, -radius, radius, radius)
        canvas.save()
        canvas.translate(x, y)
        canvas.rotate(flake.rotation(seconds))
        canvas.drawBitmap(crystal, null, bounds, paint)
        canvas.restore()
    }

    private fun drawCrystal(): Bitmap {
        val bitmap = Bitmap.createBitmap(CRYSTAL_SIZE, CRYSTAL_SIZE, Bitmap.Config.ARGB_8888)
        val pen = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            strokeWidth = CRYSTAL_SIZE * 0.05f
            strokeCap = Paint.Cap.ROUND
        }
        val centre = CRYSTAL_SIZE / 2f
        val canvas = Canvas(bitmap)
        canvas.translate(centre, centre)
        repeat(ARMS) {
            canvas.drawLine(0f, 0f, 0f, -centre * 0.92f, pen)
            canvas.drawBranches(centre * 0.4f, centre * 0.22f, pen)
            canvas.drawBranches(centre * 0.65f, centre * 0.2f, pen)
            canvas.rotate(360f / ARMS)
        }
        return bitmap
    }

    private fun Canvas.drawBranches(from: Float, length: Float, pen: Paint) {
        drawLine(0f, -from, -length, -from - length, pen)
        drawLine(0f, -from, length, -from - length, pen)
    }

    private companion object {
        const val FLAKES = 60
        const val ARMS = 6
        const val CRYSTAL_SIZE = 96
        const val OPAQUE = 255
        const val NANOS_IN_SECOND = 1_000_000_000f
    }
}
