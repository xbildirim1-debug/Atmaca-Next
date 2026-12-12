package com.atmacanext.app.automation

/** Only an unapplied action can release its attempt budget and restart the task. */
internal object UnfollowRecoveryPolicy {
    enum class Next { READ, RESTART, REVIEW }

    // Never let a missing or oscillating row keep the task alive indefinitely.
    fun unconfirmed(follow: Boolean, following: Boolean, elapsedMs: Long, stableMs: Long): Next = when {
        shouldRestart(false, false, follow, following, elapsedMs, stableMs) -> Next.RESTART
        elapsedMs >= 12_000L -> Next.REVIEW
        else -> Next.READ
    }

    fun shouldRestart(confirmed: Boolean, followWasObserved: Boolean, follow: Boolean,
                      following: Boolean, elapsedMs: Long, stableMs: Long): Boolean =
        !confirmed && !followWasObserved && !follow && following && elapsedMs >= 10_000L && stableMs >= 1_000L
}
