package com.cutedit.app.data.export

/**
 * Media3 ExportException error codes. Keeping the mapping in a pure object makes it testable on
 * the JVM and guarantees the export screen never shows a bare exception.
 */
object ExportErrorMessages {

    const val CODE_UNSPECIFIED = 1000
    const val CODE_FAILED_RUNTIME_CHECK = 1001
    const val CODE_IO_UNSPECIFIED = 2000
    const val CODE_IO_FILE_NOT_FOUND = 2005
    const val CODE_IO_NO_PERMISSION = 2006
    const val CODE_DECODER_INIT_FAILED = 3001
    const val CODE_DECODING_FAILED = 3002
    const val CODE_DECODING_FORMAT_UNSUPPORTED = 3003
    const val CODE_ENCODER_INIT_FAILED = 4001
    const val CODE_ENCODING_FAILED = 4002
    const val CODE_ENCODING_FORMAT_UNSUPPORTED = 4003
    const val CODE_VIDEO_FRAME_PROCESSING_FAILED = 5001
    const val CODE_AUDIO_PROCESSING_FAILED = 6001
    const val CODE_MUXING_FAILED = 7001
    const val CODE_MUXING_TIMEOUT = 7002

    fun forCode(errorCode: Int, details: String? = null): String {
        val base = when (errorCode) {
            CODE_IO_FILE_NOT_FOUND -> "One of the media files is missing. Re-import it and try again."
            CODE_IO_NO_PERMISSION -> "CutEdit can't read one of the media files anymore."
            CODE_DECODER_INIT_FAILED,
            CODE_DECODING_FAILED,
            CODE_DECODING_FORMAT_UNSUPPORTED,
            -> "This phone couldn't decode one of the clips. Try a different file or a lower export size."
            CODE_ENCODER_INIT_FAILED,
            CODE_ENCODING_FAILED,
            CODE_ENCODING_FORMAT_UNSUPPORTED,
            -> "This phone's encoder couldn't create the video. Try 720p or 30 fps."
            CODE_VIDEO_FRAME_PROCESSING_FAILED -> "A filter or overlay couldn't be rendered. Reset the " +
                "effects on the clip and try again."
            CODE_AUDIO_PROCESSING_FAILED -> "An audio track couldn't be processed. Check its format " +
                "or remove it and try again."
            CODE_MUXING_FAILED,
            CODE_MUXING_TIMEOUT,
            -> "The video file couldn't be finalized. Make sure there is free storage and try again."
            CODE_IO_UNSPECIFIED -> "There was a problem reading the media. Check the files and try again."
            CODE_FAILED_RUNTIME_CHECK, CODE_UNSPECIFIED -> "The export could not finish on this device."
            else -> "The export failed on this device."
        }
        return if (details.isNullOrBlank()) base else "$base\n\nDetails: ${details.take(180)}"
    }
}
