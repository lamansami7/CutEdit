package com.cutedit.app.data.export

import android.graphics.Matrix
import androidx.annotation.OptIn
import androidx.media3.common.util.Size
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.MatrixTransformation
import com.cutedit.app.domain.model.TransitionType

/**
 * A static transition frame used by the segmented export. Each export segment carries one
 * progress value; the final composition therefore has a real slide / zoom animation in the MP4
 * without relying on per-frame timestamps.
 */
@OptIn(UnstableApi::class)
class TransitionMatrixEffect(
    private val type: TransitionType,
    private val progress: Float,
) : MatrixTransformation {

    private val matrix = Matrix().apply {
        when (type) {
            TransitionType.SLIDE -> {
                val clamped = progress.coerceIn(0f, 1f)
                postTranslate((1f - clamped) * 2f, 0f)
            }
            TransitionType.ZOOM -> {
                val clamped = progress.coerceIn(0f, 1f)
                val scale = 1f + 0.30f * (1f - clamped)
                postScale(scale, scale)
            }
            else -> Unit
        }
    }

    override fun configure(inputWidth: Int, inputHeight: Int): Size =
        Size(inputWidth, inputHeight)

    override fun getMatrix(presentationTimeUs: Long): Matrix = matrix

    override fun isNoOp(inputWidth: Int, inputHeight: Int): Boolean =
        type != TransitionType.SLIDE && type != TransitionType.ZOOM
}
