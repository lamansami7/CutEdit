package com.cutedit.app.core.media

import androidx.annotation.OptIn
import androidx.media3.common.Effect
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Brightness
import androidx.media3.effect.Contrast
import androidx.media3.effect.Crop
import androidx.media3.effect.HslAdjustment
import androidx.media3.effect.RgbAdjustment
import androidx.media3.effect.ScaleAndRotateTransformation
import com.cutedit.app.domain.model.FilterRecipe
import com.cutedit.app.domain.model.VideoClip

/** Builds the Media3 effect chain used for both live preview and export. */
@OptIn(UnstableApi::class)
object VideoEffectFactory {

    fun previewEffects(clip: VideoClip): List<Effect> {
        val effects = mutableListOf<Effect>()
        cropEffect(clip)?.let(effects::add)
        effects += colourEffects(clip)
        if (clip.rotationDegrees != 0) {
            effects += ScaleAndRotateTransformation.Builder()
                .setRotationDegrees(clip.rotationDegrees.toFloat())
                .build()
        }
        return effects
    }

    fun cropEffect(clip: VideoClip): Crop? {
        if (clip.cropLeft == 0f && clip.cropRight == 0f && clip.cropTop == 0f && clip.cropBottom == 0f) {
            return null
        }
        val left = -1f + 2f * clip.cropLeft.coerceIn(0f, 0.4f)
        val right = 1f - 2f * clip.cropRight.coerceIn(0f, 0.4f)
        val bottom = -1f + 2f * clip.cropBottom.coerceIn(0f, 0.4f)
        val top = 1f - 2f * clip.cropTop.coerceIn(0f, 0.4f)
        if (right - left < 0.2f || top - bottom < 0.2f) return null
        return Crop(left, right, bottom, top)
    }

    /**
     * Preset grade first, then the manual adjustments, both from the shared [FilterRecipe] so the
     * on-screen preview applies the same numbers that reach the encoder. A filter strength below
     * 100% blends every preset value toward neutral.
     */
    fun colourEffects(clip: VideoClip): List<Effect> {
        val effects = mutableListOf<Effect>()
        val recipe = FilterRecipe.of(clip.filter, clip.filterIntensity)
        if (!recipe.isNeutral) {
            if (recipe.redScale != 1f || recipe.greenScale != 1f || recipe.blueScale != 1f) {
                effects += RgbAdjustment.Builder()
                    .setRedScale(recipe.redScale)
                    .setGreenScale(recipe.greenScale)
                    .setBlueScale(recipe.blueScale)
                    .build()
            }
            if (recipe.saturation != 0f) {
                effects += HslAdjustment.Builder().adjustSaturation(recipe.saturation).build()
            }
            if (recipe.brightness != 0f) effects += Brightness(recipe.brightness)
            if (recipe.contrast != 0f) effects += Contrast(recipe.contrast)
        }
        if (clip.brightness != 0f) effects += Brightness(clip.brightness.coerceIn(-1f, 1f))
        if (clip.contrast != 0f) effects += Contrast(clip.contrast.coerceIn(-1f, 1f))
        if (clip.saturation != 0f) {
            effects += HslAdjustment.Builder()
                .adjustSaturation(clip.saturation.coerceIn(-1f, 1f) * 100f)
                .build()
        }
        return effects
    }

    fun rotationEffect(clip: VideoClip): ScaleAndRotateTransformation? =
        if (clip.rotationDegrees == 0) null
        else ScaleAndRotateTransformation.Builder()
            .setRotationDegrees(clip.rotationDegrees.toFloat())
            .build()
}
