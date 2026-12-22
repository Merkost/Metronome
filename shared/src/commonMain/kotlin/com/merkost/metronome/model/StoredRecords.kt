package com.merkost.metronome.model

internal class StoredRecords<T>(
    val readable: List<T>,
    val unreadable: List<String>,
    val ids: Set<String>,
) {
    fun preserveUnreadable(encoded: String): String {
        if (unreadable.isEmpty()) return encoded
        return buildString {
            append(encoded)
            for (record in unreadable) {
                if (isNotEmpty()) append('\n')
                append(record)
            }
        }
    }
}

internal fun <T : Any> readStoredRecords(
    raw: String?,
    decode: (String) -> T?,
    unescape: (String) -> String,
): StoredRecords<T> {
    val readable = mutableListOf<T>()
    val unreadable = mutableListOf<String>()
    val ids = mutableSetOf<String>()
    for (line in raw.orEmpty().lineSequence()) {
        if (line.isEmpty()) continue
        val id = line.substringAfter('\t', "").substringBefore('\t')
        if (id.isNotEmpty()) ids += unescape(id)
        val record = decode(line)
        if (record == null) unreadable += line else readable += record
    }
    return StoredRecords(readable, unreadable, ids)
}
