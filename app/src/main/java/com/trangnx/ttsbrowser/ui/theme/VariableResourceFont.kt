package com.trangnx.ttsbrowser.ui.theme

import android.content.Context
import android.graphics.Typeface
import android.os.Build
import androidx.annotation.FontRes
import androidx.annotation.RequiresApi
import androidx.compose.ui.text.font.AndroidFont
import androidx.compose.ui.text.font.FontLoadingStrategy
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.core.content.res.ResourcesCompat
import android.graphics.fonts.Font as PlatformFont
import android.graphics.fonts.FontFamily as PlatformFontFamily
import android.graphics.fonts.FontStyle as PlatformFontStyle

/**
 * One [weight] of a variable font in res/font. Compose's own `Font(resId, weight, variationSettings)`
 * applies the axis through `Paint.setFontVariationSettings`, which leaves resource typefaces at their
 * default instance on recent Android (every Literata title drew at 400). Here the typeface is built
 * with its `wght` axis already set (API 29+); older versions keep the default instance.
 */
internal class VariableResourceFont(@param:FontRes val resId: Int, override val weight: FontWeight) :
    AndroidFont(FontLoadingStrategy.Blocking, Loader, FontVariation.Settings()) {

    override val style: FontStyle = FontStyle.Normal

    fun load(context: Context): Typeface? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) loadWithAxis(context) else ResourcesCompat.getFont(context, resId)

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun loadWithAxis(context: Context): Typeface {
        val font = PlatformFont.Builder(context.resources, resId)
            .setFontVariationSettings("'wght' ${weight.weight}")
            .setWeight(weight.weight)
            .build()
        return Typeface.CustomFallbackBuilder(PlatformFontFamily.Builder(font).build())
            .setStyle(PlatformFontStyle(weight.weight, PlatformFontStyle.FONT_SLANT_UPRIGHT))
            .build()
    }

    override fun toString() = "VariableResourceFont(resId=$resId, weight=$weight)"

    private object Loader : TypefaceLoader {
        override fun loadBlocking(context: Context, font: AndroidFont): Typeface? = (font as VariableResourceFont).load(context)

        override suspend fun awaitLoad(context: Context, font: AndroidFont): Typeface? = loadBlocking(context, font)
    }
}
