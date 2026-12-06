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
import com.cutedit.app.domain.model.FilterPreset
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

    fun colourEffects(clip: VideoClip): List<Effect> {
        val effects = mutableListOf<Effect>()
        when (clip.filter) {
            FilterPreset.ORIGINAL -> Unit
            FilterPreset.WARM -> effects += RgbAdjustment.Builder()
                .setRedScale(1.10f)
                .setGreenScale(1.02f)
                .setBlueScale(0.90f)
                .build()
            FilterPreset.COOL -> effects += RgbAdjustment.Builder()
                .setRedScale(0.90f)
                .setGreenScale(1.01f)
                .setBlueScale(1.12f)
                .build()
            FilterPreset.VINTAGE -> {
                effects += RgbAdjustment.Builder()
                    .setRedScale(1.08f)
                    .setGreenScale(0.98f)
                    .setBlueScale(0.82f)
                    .build()
                effects += HslAdjustment.Builder().adjustSaturation(-25f).build()
            }
            FilterPreset.CINEMATIC -> {
                effects += RgbAdjustment.Builder()
                    .setRedScale(1.04f)
                    .setGreenScale(0.99f)
                    .setBlueScale(1.03f)
                    .build()
                effects += Contrast(0.18f)
            }
            FilterPreset.MONOCHROME -> effects += HslAdjustment.Builder()
                .adjustSaturation(-100f)
                .build()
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
