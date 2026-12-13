package io.singbox.compose.core

object AppForegroundState {
    @Volatile
    var isForeground: Boolean = false
}
