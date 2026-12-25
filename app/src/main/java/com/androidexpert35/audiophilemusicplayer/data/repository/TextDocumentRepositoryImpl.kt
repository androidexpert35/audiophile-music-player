package com.androidexpert35.audiophilemusicplayer.data.repository

import android.content.Context
import androidx.core.net.toUri
import com.androidexpert35.audiophilemusicplayer.di.IoDispatcher
import com.androidexpert35.audiophilemusicplayer.domain.repository.TextDocumentRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.InputStream
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.IOException
import javax.inject.Inject

/**
 * Reads picked documents through the content resolver, off the main thread and never past the
 * length asked for, so a huge file picked by mistake costs nothing.
 */
class TextDocumentRepositoryImpl @Inject constructor(
    @param:ApplicationContext private val context: Context,
    @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : TextDocumentRepository {

    override suspend fun readText(uri: String, maxChars: Int): String? = withContext(ioDispatcher) {
        try {
            context.contentResolver.openInputStream(uri.toUri())?.use { readTextOf(it, maxChars) }
        } catch (_: IOException) {
            null
        } catch (_: RuntimeException) {
            // The provider is another app: besides refusing access it may fail in any way it likes.
            null
        }
    }
}

/**
 * Reads the start of a text file, in UTF-16 when it is marked so (as Notepad's "Unicode" files are)
 * and in UTF-8 otherwise.
 *
 * @param stream Content of the file; not closed here.
 * @param maxChars Most characters to return.
 */
internal fun readTextOf(stream: InputStream, maxChars: Int): String {
    val input = stream.buffered()
    input.mark(2)
    val mark = input.read() to input.read()
    input.reset()
    val isUtf16 = mark == (0xFF to 0xFE) || mark == (0xFE to 0xFF)
    val reader = input.reader(if (isUtf16) Charsets.UTF_16 else Charsets.UTF_8)
    val buffer = CharArray(maxChars)
    var length = 0
    while (length < maxChars) {
        val read = reader.read(buffer, length, maxChars - length)
        if (read < 0) break
        length += read
    }
    return String(buffer, 0, length)
}
