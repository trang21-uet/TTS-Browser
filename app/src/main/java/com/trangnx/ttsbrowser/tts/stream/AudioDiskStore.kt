package com.trangnx.ttsbrowser.tts.stream

import java.io.File
import java.io.IOException
import java.security.MessageDigest

/** Audio stored for one downloaded chapter: [sentences] files, [bytes] on disk. */
data class ChapterAudioUsage(val sentences: Int, val bytes: Long)

/**
 * Sentence audio made ahead for downloaded chapters, one file per [AudioKey] under [dir]. Files are
 * shared by key; each book lists the files it made, with their chapter, in `books/<id>.txt` (one
 * `<file>\t<chapter url>` line each), so deleting a book's downloads removes only files no other book
 * lists. Blocking IO: call off the main thread.
 */
class AudioDiskStore(private val dir: File) {
    private val booksDir = File(dir, "books")
    private val lock = Any()

    internal operator fun get(key: AudioKey): ByteArray? = try {
        fileOf(key).takeIf { it.isFile }?.readBytes()
    } catch (_: IOException) {
        null
    }

    internal fun contains(key: AudioKey) = fileOf(key).isFile

    /** Stores [audio] for [key] and lists it under [bookId] and [chapterUrl]. */
    @Throws(IOException::class)
    internal fun put(bookId: Long, chapterUrl: String, key: AudioKey, audio: ByteArray) {
        val file = fileOf(key)
        synchronized(lock) {
            dir.mkdirs()
            if (!file.isFile) {
                // Write then rename, so a killed process never leaves a cut file that would be played.
                val temp = File(dir, "${file.name}.tmp")
                temp.writeBytes(audio)
                if (!temp.renameTo(file)) throw IOException("Cannot store ${file.name}")
            }
            list(bookId, chapterUrl, file)
        }
    }

    /** Lists the already stored audio of [key] under [bookId] and [chapterUrl] too. */
    @Throws(IOException::class)
    internal fun claim(bookId: Long, chapterUrl: String, key: AudioKey) = synchronized(lock) { list(bookId, chapterUrl, fileOf(key)) }

    /** Chapter URL → the audio stored for it, for book [bookId]. */
    fun usage(bookId: Long): Map<String, ChapterAudioUsage> = synchronized(lock) {
        entriesIn(manifestOf(bookId)).groupBy({ it.second }, { it.first }).mapValues { (_, names) ->
            val files = names.map { File(dir, it) }.filter { it.isFile }
            ChapterAudioUsage(files.size, files.sumOf { it.length() })
        }
    }

    fun deleteForBook(bookId: Long) = synchronized(lock) {
        val manifest = manifestOf(bookId)
        val names = entriesIn(manifest).mapTo(HashSet()) { it.first }
        manifest.delete()
        val kept = booksDir.listFiles().orEmpty().flatMapTo(HashSet()) { other -> entriesIn(other).map { it.first } }
        (names - kept).forEach { File(dir, it).delete() }
    }

    private fun list(bookId: Long, chapterUrl: String, file: File) {
        booksDir.mkdirs()
        manifestOf(bookId).appendText("${file.name}\t$chapterUrl\n")
    }

    /** Distinct (file name, chapter URL) pairs of a manifest. */
    private fun entriesIn(manifest: File): Set<Pair<String, String>> = try {
        if (!manifest.isFile) emptySet()
        else manifest.readLines().mapNotNullTo(LinkedHashSet()) { line ->
            line.split('\t', limit = 2).takeIf { it[0].isNotBlank() }?.let { it[0] to it.getOrElse(1) { "" } }
        }
    } catch (_: IOException) {
        emptySet()
    }

    private fun manifestOf(bookId: Long) = File(booksDir, "$bookId.txt")

    private fun fileOf(key: AudioKey) = File(dir, nameOf(key))

    internal companion object {
        fun nameOf(key: AudioKey): String {
            val digest = MessageDigest.getInstance("SHA-256")
                .digest("${key.voice}\u0000${key.rate}\u0000${key.pitch}\u0000${key.text}".toByteArray())
            return digest.joinToString("") { "%02x".format(it) } + ".audio"
        }
    }
}
