package com.sanelink.app.core.history

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable

/** Where a cleaned link came from. */
@Serializable
enum class CleanSource(val label: String) {
    AUTO("Copied"),
    TILE("Quick Settings"),
    SHARE("Shared"),
    TEXT_SELECTION("Text selection"),
    OPENED("Opened"),
    IN_APP("In SaneLink")
}

/**
 * One cleaned link, kept only on this device.
 *
 * [id] and [timestamp] are always written: their defaults change on every call, so a link
 * saved in the same millisecond it was made would otherwise lose its time.
 */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class RecentLink(
    @EncodeDefault(EncodeDefault.Mode.ALWAYS)
    val id: String = java.util.UUID.randomUUID().toString(),
    val original: String,
    val clean: String,
    val removed: List<String> = emptyList(),
    val source: CleanSource,
    @EncodeDefault(EncodeDefault.Mode.ALWAYS)
    val timestamp: Long = System.currentTimeMillis()
)

/** Pure list handling for the recent links log. */
object RecentLinks {

    /** "Keep" choices offered in Settings. [UNLIMITED] keeps everything; [OFF] keeps nothing. */
    const val OFF = 0
    const val UNLIMITED = -1
    const val DEFAULT_LIMIT = 20
    val LIMIT_CHOICES = listOf(OFF, 10, 20, 50, UNLIMITED)

    /**
     * Adds [entry] where its timestamp belongs (newest first, so usually the top) and applies
     * [limit]. Links cleaned earlier and logged later (the Shizuku helper's queue) land at their
     * own time. Cleaning the same original link again moves it instead of adding a duplicate;
     * if that link already has a newer entry, [current] is kept as is.
     */
    fun add(current: List<RecentLink>, entry: RecentLink, limit: Int): List<RecentLink> {
        if (limit == OFF) return emptyList()
        if (current.any { it.original == entry.original && it.timestamp > entry.timestamp }) return trim(current, limit)
        val others = current.filterNot { it.original == entry.original }
        val at = others.indexOfFirst { it.timestamp <= entry.timestamp }.let { if (it < 0) others.size else it }
        return trim(others.take(at) + entry + others.drop(at), limit)
    }

    /**
     * Puts a deleted [entry] back where its timestamp belongs (Undo after deleting a recent
     * link) and applies [limit]. If the same original link was cleaned again since, that
     * newer entry wins and [current] is returned unchanged.
     */
    fun restore(current: List<RecentLink>, entry: RecentLink, limit: Int): List<RecentLink> {
        if (limit == OFF) return emptyList()
        if (current.any { it.original == entry.original && it.timestamp > entry.timestamp }) return current
        val others = current.filterNot { it.id == entry.id || it.original == entry.original }
        return trim((others + entry).sortedByDescending { it.timestamp }, limit)
    }

    /** Keeps the newest [limit] entries ([UNLIMITED] keeps all, [OFF] keeps none). */
    fun trim(current: List<RecentLink>, limit: Int): List<RecentLink> = when {
        limit == UNLIMITED -> current
        limit <= OFF -> emptyList()
        else -> current.take(limit)
    }
}
