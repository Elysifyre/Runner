package com.elysifyre.runner.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class FileKindsTest {
    @Test
    fun extensionsMapToTheirKind() {
        assertEquals(FileKinds.Kind.Video, FileKinds.of("movie.mkv"))
        assertEquals(FileKinds.Kind.Audio, FileKinds.of("song.flac"))
        assertEquals(FileKinds.Kind.Document, FileKinds.of("paper.pdf"))
        assertEquals(FileKinds.Kind.Archive, FileKinds.of("bundle.zip"))
        assertEquals(FileKinds.Kind.Installer, FileKinds.of("app.apk"))
        assertEquals(FileKinds.Kind.Image, FileKinds.of("photo.webp"))
        assertEquals(FileKinds.Kind.Torrent, FileKinds.of("linux.torrent"))
        assertEquals(FileKinds.Kind.Other, FileKinds.of("notes.xyz"))
    }

    @Test
    fun upperCaseExtensionsCount() {
        assertEquals(FileKinds.Kind.Video, FileKinds.of("MOVIE.MP4"))
    }

    @Test
    fun aTorrentFlagWinsOverTheExtension() {
        assertEquals(FileKinds.Kind.Torrent, FileKinds.of("magnet", isTorrent = true))
        assertEquals(FileKinds.Kind.Torrent, FileKinds.of("file.bin", isTorrent = true))
    }

    @Test
    fun aNameWithoutAnExtensionIsOther() {
        assertEquals(FileKinds.Kind.Other, FileKinds.of("noextension"))
        assertEquals(FileKinds.Kind.Other, FileKinds.of(""))
    }

    @Test
    fun everyKindHasADistinctIcon() {
        val icons = FileKinds.Kind.entries.map { FileKinds.icon(it) }
        assertEquals(icons.size, icons.distinct().size)
    }

    @Test
    fun everyKindHasALabel() {
        FileKinds.Kind.entries.forEach { kind ->
            assert(kind.labelRes != 0) { "$kind has no label" }
        }
    }
}
