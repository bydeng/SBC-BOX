package io.singbox.compose.data

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch

/**
 * Small single-consumer queue used for ordered side effects such as
 * SharedPreferences and file writes. Enqueue never blocks the caller.
 */
internal class SerialActor<T : Any>(
    scope: CoroutineScope,
    dispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val onError: (Throwable) -> Unit = {},
    private val handler: (T) -> Unit,
) {
    private val channel = Channel<T>(capacity = Channel.UNLIMITED)

    init {
        scope.launch(dispatcher) {
            for (item in channel) {
                try {
                    handler(item)
                } catch (error: Throwable) {
                    onError(error)
                }
            }
        }
    }

    fun enqueue(item: T): Boolean = channel.trySend(item).isSuccess

    fun close() {
        channel.close()
    }
}
