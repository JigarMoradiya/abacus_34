package com.jigar.me.data.local

import java.io.File
import java.util.UUID

/**
 * "The History list must fetch again": kept in a small file so it survives the app being closed. It was in memory only, so
 * a result sent just before the app was closed waited up to 30 minutes to show in Results (owner, 2026-12-07). Each mark
 * is a new id, so a fetch that was already running when a new result went does not remove the newer mark.
 */
class StaleMark(private val file: File) {
    /** A new result was sent. */
    fun set() {
        runCatching { file.writeText(UUID.randomUUID().toString()) }
    }

    /** The current mark, null when there is none. */
    fun read(): String? = runCatching { if (file.exists()) file.readText() else null }.getOrNull()?.takeIf { it.isNotBlank() }

    /** A fetch that began when [seen] was the mark is done: the mark goes, unless a newer one came meanwhile. */
    fun settle(seen: String?) {
        if (seen != null && read() == seen) clear()
    }

    /** Log out. */
    fun clear() {
        runCatching { file.delete() }
    }
}
