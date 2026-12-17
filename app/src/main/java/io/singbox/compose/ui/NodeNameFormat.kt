package io.singbox.compose.ui

/**
 * Removes national/regional flag emoji from a node's display name without
 * changing the persisted profile name or the values used by search/region
 * detection.
 */
internal fun String.withoutNodeFlagEmoji(): String {
    val output = StringBuilder(length)
    var index = 0
    var removedFlag = false
    while (index < length) {
        val codePoint = codePointAt(index)
        index += Character.charCount(codePoint)
        if (codePoint in 0x1F1E6..0x1F1FF) {
            removedFlag = true
            continue
        }
        if (codePoint == 0xFE0F && removedFlag) {
            removedFlag = false
            continue
        }
        removedFlag = false
        output.appendCodePoint(codePoint)
    }
    return output
        .toString()
        .replace(Regex("\\s+"), " ")
        .trim()
        .trim('|', '-', '·', '/', ':', ' ')
        .trim()
}
