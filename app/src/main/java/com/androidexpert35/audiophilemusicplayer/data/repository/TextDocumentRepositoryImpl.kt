package com.androidexpert35.audiophilemusicplayer.data.repository

import android.content.Context
import androidx.core.net.toUri
import com.androidexpert35.audiophilemusicplayer.di.IoDispatcher
import com.androidexpert35.audiophilemusicplayer.domain.repository.TextDocumentRepository
import dagger.hilt.android.qualifiers.ApplicationContext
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
            context.contentResolver.openInputStream(uri.toUri())?.bufferedReader()?.use { reader ->
                val buffer = CharArray(maxChars)
                var length = 0
                while (length < maxChars) {
                    val read = reader.read(buffer, length, maxChars - length)
                    if (read < 0) break
                    length += read
                }
                String(buffer, 0, length)
            }
        } catch (_: IOException) {
            null
        } catch (_: SecurityException) {
            null
        }
    }
}
