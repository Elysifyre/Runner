package com.elysifyre.runner.domain

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.elysifyre.runner.R
import io.github.suqi8.coui.kmp.icon.COUIIcons
import io.github.suqi8.coui.kmp.icon.extended.File
import io.github.suqi8.coui.kmp.icon.extended.Folder
import io.github.suqi8.coui.kmp.icon.extended.Image
import io.github.suqi8.coui.kmp.icon.extended.Music
import io.github.suqi8.coui.kmp.icon.extended.Phone
import io.github.suqi8.coui.kmp.icon.extended.Playlist
import io.github.suqi8.coui.kmp.icon.extended.Promotions
import io.github.suqi8.coui.kmp.icon.extended.Update
import io.github.suqi8.coui.kmp.theme.Colors

/**
 * The eight file kinds a task card can show (docs/DESIGN.md 搂5.9).
 *
 * The kind comes from the file name's extension; a torrent or a magnet link is always [Kind.Torrent].
 * The icon and the semantic tint live here so the card and the detail page agree.
 */
object FileKinds {
    enum class Kind(
        val labelRes: Int,
    ) {
        Video(R.string.file_kind_video),
        Audio(R.string.file_kind_audio),
        Document(R.string.file_kind_document),
        Archive(R.string.file_kind_archive),
        Installer(R.string.file_kind_installer),
        Image(R.string.file_kind_image),
        Torrent(R.string.file_kind_torrent),
        Other(R.string.file_kind_other),
    }

    private val EXTENSIONS: Map<Kind, Set<String>> =
        mapOf(
            Kind.Video to setOf("mp4", "mkv", "webm", "avi", "mov", "flv", "ts", "m4v", "wmv"),
            Kind.Audio to setOf("mp3", "flac", "aac", "m4a", "ogg", "opus", "wav", "ape", "wma"),
            Kind.Document to
                setOf("pdf", "epub", "mobi", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "md", "srt", "azw3"),
            Kind.Archive to setOf("zip", "rar", "7z", "tar", "gz", "bz2", "xz", "tgz"),
            Kind.Installer to setOf("apk", "apks", "xapk", "exe", "msi", "dmg"),
            Kind.Image to setOf("jpg", "jpeg", "png", "gif", "webp", "bmp", "svg", "heic"),
            Kind.Torrent to setOf("torrent"),
        )

    /** The kind of a file called [name]; [isTorrent] wins over the extension (a magnet has none). */
    fun of(
        name: String,
        isTorrent: Boolean = false,
    ): Kind {
        if (isTorrent) return Kind.Torrent
        val extension = name.substringAfterLast('.', "").lowercase()
        return EXTENSIONS.entries.firstOrNull { extension in it.value }?.key ?: Kind.Other
    }

    /** The glyph for a kind (COUI icons; no self-drawn vectors yet). */
    fun icon(kind: Kind): ImageVector =
        when (kind) {
            Kind.Video -> COUIIcons.Playlist
            Kind.Audio -> COUIIcons.Music
            Kind.Document -> COUIIcons.File
            Kind.Archive -> COUIIcons.Promotions
            Kind.Installer -> COUIIcons.Phone
            Kind.Image -> COUIIcons.Image
            Kind.Torrent -> COUIIcons.Update
            Kind.Other -> COUIIcons.Folder
        }

    /** The semantic colour of a kind (docs/DESIGN.md D6: semantic colours, not one grey). */
    fun tint(
        kind: Kind,
        colors: Colors,
    ): Color =
        when (kind) {
            Kind.Video -> colors.blue
            Kind.Audio -> colors.purple
            Kind.Document -> colors.orange
            Kind.Archive -> colors.yellow
            Kind.Installer -> colors.green
            Kind.Image -> colors.cyan
            Kind.Torrent -> colors.violet
            Kind.Other -> colors.labelSecondary
        }
}
