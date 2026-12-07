package com.atmacanext.app.ui.screens

import android.content.Context
import com.atmacanext.app.core.AppServices
import com.atmacanext.app.data.settings.SharedFollowPool
import com.atmacanext.app.domain.model.Account
import com.atmacanext.app.domain.model.ScheduledTask
import com.atmacanext.app.domain.model.TaskType
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

internal suspend fun createPoolFollowTasks(
    context: Context, accounts: List<Account>, chosen: List<Account>, requested: Int,
): List<ScheduledTask> {
    val pool = withContext(Dispatchers.IO) { SharedFollowPool.read(context) }
    val own = accounts.mapNotNull { SharedFollowPool.handle(it.username) }.toSet()
    val daily = AppServices.settings.settings.first().dailyFollowLimitPerAccount
    val repo = AppServices.repository
    val batch = UUID.randomUUID()
    val tasks = mutableListOf<ScheduledTask>()
    for (account in chosen) {
        val actor = SharedFollowPool.handle(account.username) ?: continue
        val used = repo.getTodayVerifiedUsage(account.id, TaskType.FOLLOW) +
            repo.getTodayVerifiedUsage(account.id, TaskType.VERIFIED_FOLLOW)
        val allowed = minOf(requested, (daily - used).coerceAtLeast(0))
        val candidates = pool.filter { it.handle !in own && actor !in it.reviewedBy }.map { it.handle }
        if (allowed == 0 || candidates.isEmpty()) continue
        tasks += ScheduledTask(
            id = UUID.randomUUID().toString(), accountId = account.id, username = account.username,
            time = "group:$batch:FOLLOW", type = TaskType.FOLLOW, limit = allowed,
            targetUrl = "https://x.com/${candidates.first()}",
            contentPrompt = "atmaca-pool-follow:*", contentText = candidates.joinToString("\n"),
        )
    }
    require(tasks.isNotEmpty()) { "Uygun havuz adayı veya günlük takip hakkı bulunamadı." }
    return tasks
}
