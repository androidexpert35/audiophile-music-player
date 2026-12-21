package com.androidexpert35.audiophilemusicplayer.data.quality

import android.content.Context
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.Spectrogram
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.IOException
import java.util.zip.DeflaterOutputStream
import java.util.zip.InflaterInputStream
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Keeps one compressed spectrogram file per analysed track so the result sheet can draw its
 * picture again without decoding the audio (SPEC §7.2).
 *
 * Files live in `cacheDir/quality-spectrograms/<trackId>.aqs`. The folder is capped at
 * [MAX_BYTES]: after every write the least recently used files are deleted until it fits. Reading
 * refreshes a file's modification time, which is what "recently used" means here. A missing,
 * truncated or outdated file is never an error: [read] returns `null` and the caller re-analyses.
 *
 * All methods block on file I/O; call them from an IO dispatcher.
 *
 * Header: magic `AQS1`, format version (u8), columns, rows, average length (u16 each), nyquist
 * (i32), duration (i64), analyzer version (i32); then the cells (column-major) and the average,
 * deflate-compressed.
 *
 * @property directory Folder holding the `.aqs` files; created on first write.
 * @property maxBytes Size cap of [directory].
 */
@Singleton
class SpectrogramFileCache internal constructor(
    private val directory: File,
    private val maxBytes: Long
) {

    /** Production constructor: `cacheDir/quality-spectrograms`, capped at [MAX_BYTES]. */
    @Inject
    constructor(@ApplicationContext context: Context) :
        this(File(context.cacheDir, DIRECTORY_NAME), MAX_BYTES)

    private val lock = Any()

    /**
     * Writes [spectrogram] for [trackId] through a temp file and a rename, then enforces the cap.
     *
     * @param trackId Library track id.
     * @param spectrogram The picture to store.
     * @param analyzerVersion Version stamped in the header; [read] rejects other versions.
     * @throws IOException when the file cannot be written.
     */
    fun write(trackId: Long, spectrogram: Spectrogram, analyzerVersion: Int) {
        synchronized(lock) {
            if (!directory.isDirectory && !directory.mkdirs()) throw IOException("Cannot create cache folder")
            val target = fileFor(trackId)
            val temp = File(directory, "$trackId$TEMP_SUFFIX")
            try {
                DataOutputStream(BufferedOutputStream(temp.outputStream())).use { out ->
                    out.write(MAGIC)
                    out.writeByte(FORMAT_VERSION)
                    out.writeShort(spectrogram.columns)
                    out.writeShort(spectrogram.rows)
                    out.writeShort(spectrogram.average.size)
                    out.writeInt(spectrogram.nyquistHz)
                    out.writeLong(spectrogram.durationMs)
                    out.writeInt(analyzerVersion)
                    val payload = DeflaterOutputStream(out)
                    payload.write(spectrogram.cells)
                    payload.write(spectrogram.average)
                    payload.finish()
                }
                if (!temp.renameTo(target)) {
                    target.delete()
                    if (!temp.renameTo(target)) throw IOException("Cannot publish spectrogram file")
                }
            } finally {
                temp.delete()
            }
            enforceCap()
        }
    }

    /**
     * Reads the spectrogram of [trackId] and marks the file as recently used.
     *
     * @param trackId Library track id.
     * @param analyzerVersion Version the file must carry.
     * @return The spectrogram, or `null` when the file is missing, corrupt or from another version
     *   (a corrupt or outdated file is deleted).
     */
    fun read(trackId: Long, analyzerVersion: Int): Spectrogram? = synchronized(lock) {
        val file = fileFor(trackId)
        if (!file.isFile) return null
        val spectrogram = try {
            decode(file, analyzerVersion)
        } catch (_: IOException) {
            null
        }
        if (spectrogram == null) {
            file.delete()
            return null
        }
        file.setLastModified(System.currentTimeMillis())
        spectrogram
    }

    /** Deletes the file of [trackId], if any. */
    fun delete(trackId: Long) {
        synchronized(lock) { fileFor(trackId).delete() }
    }

    /**
     * Deletes every spectrogram file whose track id is not in [trackIds].
     *
     * @param trackIds Ids that still have a stored report.
     */
    fun retainOnly(trackIds: Set<Long>) {
        synchronized(lock) {
            files().forEach { file ->
                val id = file.name.removeSuffix(EXTENSION).toLongOrNull()
                if (id == null || id !in trackIds) file.delete()
            }
        }
    }

    private fun decode(file: File, analyzerVersion: Int): Spectrogram? =
        DataInputStream(file.inputStream().buffered()).use { input ->
            val magic = ByteArray(MAGIC.size).also { input.readFully(it) }
            if (!magic.contentEquals(MAGIC) || input.readUnsignedByte() != FORMAT_VERSION) return null
            val columns = input.readUnsignedShort()
            val rows = input.readUnsignedShort()
            val averageLength = input.readUnsignedShort()
            val nyquistHz = input.readInt()
            val durationMs = input.readLong()
            if (input.readInt() != analyzerVersion) return null
            if (columns == 0 || rows == 0 || columns * rows > MAX_CELLS) return null
            val payload = DataInputStream(InflaterInputStream(input))
            val cells = ByteArray(columns * rows).also { payload.readFully(it) }
            val average = ByteArray(averageLength).also { payload.readFully(it) }
            Spectrogram(columns, rows, cells, average, nyquistHz, durationMs)
        }

    private fun enforceCap() {
        val all = files().sortedWith(compareBy({ it.lastModified() }, { it.name }))
        var total = all.sumOf { it.length() }
        for (file in all) {
            if (total <= maxBytes) break
            val size = file.length()
            if (file.delete()) total -= size
        }
    }

    private fun files(): List<File> =
        directory.listFiles { file -> file.isFile && file.name.endsWith(EXTENSION) }?.toList().orEmpty()

    private fun fileFor(trackId: Long) = File(directory, "$trackId$EXTENSION")

    companion object {
        /** Production size cap of the spectrogram folder, 50 MB. */
        const val MAX_BYTES: Long = 50L * 1024L * 1024L

        private const val DIRECTORY_NAME = "quality-spectrograms"
        private const val EXTENSION = ".aqs"
        private const val TEMP_SUFFIX = ".tmp"
        private const val FORMAT_VERSION = 1
        private const val MAX_CELLS = 1 shl 20
        private val MAGIC = byteArrayOf('A'.code.toByte(), 'Q'.code.toByte(), 'S'.code.toByte(), '1'.code.toByte())
    }
}
