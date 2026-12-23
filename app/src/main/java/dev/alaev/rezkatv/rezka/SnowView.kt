package dev.alaev.rezkatv.rezka

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import dev.alaev.rezkatv.R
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
        requireNotNull(context.getDrawable(R.drawable.snowflake)).apply {
            setBounds(0, 0, CRYSTAL_SIZE, CRYSTAL_SIZE)
            draw(Canvas(bitmap))
        }
        return bitmap
    }

    private companion object {
        const val FLAKES = 60
        const val CRYSTAL_SIZE = 96
        const val OPAQUE = 255
        const val NANOS_IN_SECOND = 1_000_000_000f
    }
}
