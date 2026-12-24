package com.andatunes.app.data

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import java.io.File

/** Describes an audio file opened from outside the app. */
object FileTracks {
    fun read(context: Context, uri: Uri): Track {
        var title: String? = null
        var artist: String? = null
        var duration = 0L
        var cover: String? = null
        val id = "file-" + uri.toString().hashCode()
        runCatching {
            val info = MediaMetadataRetriever()
            try {
                info.setDataSource(context, uri)
                title = info.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                artist = info.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                duration = (info.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0) / 1000
                info.embeddedPicture?.let {
                    val file = File(context.cacheDir, "$id.cover")
                    file.writeBytes(it)
                    cover = Uri.fromFile(file).toString()
                }
            } finally {
                info.release()
            }
        }
        val name = title?.takeIf { it.isNotBlank() } ?: runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
                if (it.moveToFirst()) it.getString(0).substringBeforeLast('.') else null
            }
        }.getOrNull() ?: uri.lastPathSegment?.substringBeforeLast('.') ?: "Audio file"
        return Track(id, name, artist ?: "<unknown>", duration, cover, uri.toString(), Source.PHONE)
    }
}
