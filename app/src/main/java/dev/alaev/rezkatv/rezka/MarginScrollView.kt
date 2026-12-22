package dev.alaev.rezkatv.rezka

import android.content.Context
import android.util.AttributeSet
import android.widget.ScrollView

class MarginScrollView(context: Context, attrs: AttributeSet) : ScrollView(context, attrs) {
    override fun getTopFadingEdgeStrength() = 0f

    override fun getBottomFadingEdgeStrength() = 0f
}
