package com.atmacanext.app.domain.model

data class Account(
    val id: String,
    val username: String,
    val displayName: String,
    val followers: String,
    val following: String,
    val engagement: String,
    val health: Int,
    val accent: AccountAccent,
    val active: Boolean = true,
    val isCurrent: Boolean = false,
    val inactiveReason: String? = null,
    val unfollowRevertCount: Int = 0,
    val aiPersona: String = "",
    val aiLanguage: String = "tr",
    val aiTone: String = "doğal",
)

enum class AccountAccent { BLUE, TEAL, PURPLE, ORANGE, NAVY }

enum class TaskType(val title: String) {
    TEXT_TWEET("Tweet"),
    IMAGE_TWEET("Resimli tweet"),
    FOLLOW("Takip"),
    LIKE("Beğeni"),
    RETWEET("Retweet"),
    BOOKMARK("Kaydet"),
    COMMENT("Yorum"),
    QUOTE("Alıntı"),
    COMMENT_QUOTE_TARGETS("Yorum Alıntısı"),
    UNFOLLOW("Takipten çık"),
    UNFOLLOW_NON_FOLLOWERS("Takip Etmeyenleri Çık"),
    VERIFIED_FOLLOW("Onaylı kullanıcı takibi"),
    COMMENTER_FOLLOW("Yorumcu takip etme"),
    RETWEETER_FOLLOW("Retweetçi takip etme"),
    QUOTER_FOLLOW("Alıntıcı takip etme"),
    PUBLISH("Eski içerik paylaşımı"),
    TREND("Trend paylaşımı"),
    COMMUNITY("Topluluk etkileşimi"),
    SYNC("Hesap senkronizasyonu"),
    ACCOUNT_FOLLOW("Hesaplar arası takip"),
    ACCOUNT_ENGAGEMENT("Hesaplar arası etkileşim"),
    LINK_ENGAGEMENT("Gönderi bağlantısıyla etkileşim"),
    PROFILE_FOLLOW("Belirli profilden takip");

    val retired: Boolean
        get() = this == COMMENT_QUOTE_TARGETS || this == COMMENTER_FOLLOW ||
            this == RETWEETER_FOLLOW || this == COMMENT

    val isUnfollowAction: Boolean
        get() = this == UNFOLLOW || this == UNFOLLOW_NON_FOLLOWERS

    val requiresLink: Boolean
        get() = this in setOf(FOLLOW, LIKE, RETWEET, BOOKMARK, COMMENT, QUOTE, LINK_ENGAGEMENT)

    val supportsGemini: Boolean
        get() = this in setOf(TEXT_TWEET, IMAGE_TWEET, COMMENT, QUOTE, COMMENT_QUOTE_TARGETS)

    val isDiscoveryFollow: Boolean
        get() = this in setOf(COMMENTER_FOLLOW, RETWEETER_FOLLOW, QUOTER_FOLLOW)

    val followsFromProfileFollowers: Boolean
        get() = this == ACCOUNT_FOLLOW || this == PROFILE_FOLLOW

    val isFollowLikeAction: Boolean
        get() = this in setOf(FOLLOW, ACCOUNT_FOLLOW, PROFILE_FOLLOW, VERIFIED_FOLLOW, COMMENTER_FOLLOW, RETWEETER_FOLLOW, QUOTER_FOLLOW)
}

enum class TaskStatus { QUEUED, RUNNING, PAUSED, COMPLETED, FAILED }

data class ScheduledTask(
    val id: String,
    val accountId: String,
    val username: String,
    val time: String = "",
    val type: TaskType,
    val status: TaskStatus = TaskStatus.QUEUED,
    val progress: Int = 0,
    val limit: Int = 35,
    val repeatCount: Int = 1,
    val intervalMinutes: Int = 1,
    val targetUrl: String? = null,
    val contentPrompt: String? = null,
    val contentText: String? = null,
    val mediaUri: String? = null,
    val useGemini: Boolean = false,
    val quoteTargets: String? = null,
    val quotePostedKeys: String? = null,
    val quotePendingKey: String? = null,
) {
    val quoteTargetHandles: List<String>
        get() = quoteTargets.orEmpty().lineSequence().map { it.trim().removePrefix("@").lowercase() }
            .filter { it.matches(Regex("[a-z0-9_]{1,15}")) }.distinct().take(5).toList()
    val totalLimit: Int
        get() = limit.coerceAtLeast(1) * repeatCount.coerceAtLeast(1) *
            if (type == TaskType.COMMENT_QUOTE_TARGETS) quoteTargetHandles.size.coerceAtLeast(1) else 1
}

enum class TargetKind { STANDARD, QUOTE }

data class TargetAccount(
    val id: String,
    val ownerAccountId: String,
    val handle: String,
    val active: Boolean = true,
    val kind: TargetKind = TargetKind.STANDARD,
)

data class DashboardMetric(
    val label: String,
    val value: String,
    val delta: String,
)
