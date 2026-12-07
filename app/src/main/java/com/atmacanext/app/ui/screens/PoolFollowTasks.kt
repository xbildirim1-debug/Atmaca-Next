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
        val candidates = pool.asSequence().filter { it.handle !in own && actor !in it.reviewedBy }
            .take(allowed)
        for (candidate in candidates) tasks.add(ScheduledTask(
            id = UUID.randomUUID().toString(), accountId = account.id, username = account.username,
            time = "group:$batch:FOLLOW", type = TaskType.FOLLOW, limit = 1,
            targetUrl = "https://x.com/${candidate.handle}", contentPrompt = "atmaca-pool-follow:${candidate.handle}",
        ))
    }
    require(tasks.isNotEmpty()) { "Uygun havuz adayı veya günlük takip hakkı bulunamadı." }
    return tasks
}
