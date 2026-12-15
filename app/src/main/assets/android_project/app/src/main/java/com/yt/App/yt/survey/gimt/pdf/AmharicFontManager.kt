package com.yt.App.yt.survey.gimt.pdf

import android.content.Context
import android.graphics.Typeface
import java.io.File

/**
 * Loads crisp Unicode Ethiopic TTF fonts for A4 PDF rendering without garbled Amharic glyphs.
 * Priority: bundled assets/fonts -> system NotoSansEthiopic -> Typeface.DEFAULT.
 */
object AmharicFontManager {
    @Volatile
    private var cachedRegular: Typeface? = null

    @Volatile
    private var cachedBold: Typeface? = null

    fun regularTypeface(context: Context): Typeface {
        cachedRegular?.let { return it }
        val loaded = loadFont(
            context = context,
            assetPath = "fonts/NotoSansEthiopic-Regular.ttf",
            systemPaths = listOf(
                "/system/fonts/NotoSansEthiopic-Regular.ttf",
                "/system/fonts/NotoSerifEthiopic-Regular.ttf"
            ),
            fallback = Typeface.DEFAULT
        )
        cachedRegular = loaded
        return loaded
    }

    fun boldTypeface(context: Context): Typeface {
        cachedBold?.let { return it }
        val loaded = loadFont(
            context = context,
            assetPath = "fonts/NotoSansEthiopic-Bold.ttf",
            systemPaths = listOf(
                "/system/fonts/NotoSansEthiopic-Bold.ttf",
                "/system/fonts/NotoSerifEthiopic-Bold.ttf"
            ),
            fallback = Typeface.create(regularTypeface(context), Typeface.BOLD)
        )
        cachedBold = loaded
        return loaded
    }

    private fun loadFont(
        context: Context,
        assetPath: String,
        systemPaths: List<String>,
        fallback: Typeface
    ): Typeface {
        runCatching {
            return Typeface.createFromAsset(context.assets, assetPath)
        }
        for (path in systemPaths) {
            val file = File(path)
            if (file.exists()) {
                runCatching { return Typeface.createFromFile(file) }
            }
        }
        return fallback
    }
}
