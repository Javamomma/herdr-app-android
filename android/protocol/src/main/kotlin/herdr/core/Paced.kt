package herdr.core

/** What to do with a status the app wants to show (the watching notification, the widget). */
sealed interface Pace {
    /** Show it now. */
    data object Post : Pace
    /** It is already shown (or a later post is already due and will show the latest): nothing to do. */
    data object Skip : Pace
    /** Shown too recently: offer the latest again after [ms], then [Paced.waited]. */
    data class Wait(val ms: Long) : Pace
}

/**
 * Posts a status only when what it shows changes, and at most once per [gapMs].
 * A change inside the gap is not dropped: the caller waits and offers the latest
 * value again. Android sheds an app's notifications above 5 posts a second, and
 * agent events arrive far faster than that, so every post must be worth it.
 */
class Paced<T>(private val gapMs: Long = 1_000) {
    private var shown: T? = null
    private var any = false
    private var at = 0L
    private var due = false

    /** [force]: post even if it looks the same (the service just started and posted its own). */
    fun offer(value: T, now: Long, force: Boolean = false): Pace {
        if (force) return post(value, now)
        if (any && value == shown) return Pace.Skip
        if (due) return Pace.Skip
        val since = now - at
        if (any && since in 0 until gapMs) {
            due = true
            return Pace.Wait(gapMs - since)
        }
        return post(value, now)
    }

    /** The wait asked for by [Pace.Wait] is over: the next offer decides again. */
    fun waited() { due = false }

    /** What was shown is gone (the service stopped): the next offer posts. */
    fun forget() { any = false; shown = null }

    private fun post(value: T, now: Long): Pace {
        shown = value
        any = true
        at = now
        return Pace.Post
    }
}
