package com.atmacanext.app.domain.engine

import com.atmacanext.app.domain.model.ScheduledTask
import com.atmacanext.app.domain.model.TaskType

internal object ProfileFollowTarget {
    private val handlePattern = Regex("[a-zA-Z0-9_]{1,15}")

    fun handle(input: String?): String? = input?.trim()?.removePrefix("@")
        ?.takeIf(handlePattern::matches)?.lowercase()

    fun sources(task: ScheduledTask): List<String> = when (task.type) {
        TaskType.PROFILE_FOLLOW -> listOfNotNull(handle(task.targetUrl))
        TaskType.ACCOUNT_FOLLOW -> AccountEngagementPolicy.peers(task)
        else -> emptyList()
    }
}
