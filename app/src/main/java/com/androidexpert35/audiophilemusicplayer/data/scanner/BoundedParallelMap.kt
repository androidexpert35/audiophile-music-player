package com.androidexpert35.audiophilemusicplayer.data.scanner

import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.coroutineContext

/**
 * Tag reads run this many at a time. Each read is mostly waiting on the media framework and the
 * storage provider, so a few concurrent reads hide that latency, while a small bound keeps slow
 * providers (USB drives, SD cards) from being flooded and memory flat on huge libraries.
 */
internal const val DOCUMENT_READ_PARALLELISM = 4

/**
 * Maps every element with at most [parallelism] transforms running at once and returns the
 * results **in input order**, whatever order they finish in.
 *
 * A fixed set of workers pulls the next index, so the number of coroutines stays at
 * [parallelism] even for hundreds of thousands of elements. Workers inherit the caller's
 * dispatcher (inject it with `withContext`); a failure or cancellation of one cancels the others
 * and is rethrown, as with any `coroutineScope`.
 *
 * @param parallelism Maximum concurrent transforms, at least 1.
 * @param transform Work for one element; may be called from several threads at once.
 * @return The transformed elements, same size and order as the receiver.
 */
internal suspend fun <T, R> List<T>.mapBounded(
    parallelism: Int = DOCUMENT_READ_PARALLELISM,
    transform: suspend (T) -> R,
): List<R> {
    if (isEmpty()) return emptyList()
    val source = this
    val results = arrayOfNulls<Any?>(size)
    val next = AtomicInteger(0)
    coroutineScope {
        List(parallelism.coerceIn(1, size)) {
            launch {
                while (true) {
                    val index = next.getAndIncrement()
                    if (index >= source.size) break
                    coroutineContext.ensureActive()
                    results[index] = transform(source[index])
                }
            }
        }.joinAll()
    }
    // joinAll() orders every write to [results] before this read.
    @Suppress("UNCHECKED_CAST")
    return results.asList() as List<R>
}
