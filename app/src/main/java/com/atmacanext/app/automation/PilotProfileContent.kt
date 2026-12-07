package com.atmacanext.app.automation

internal data class PilotProfileContent(val bio: String, val posts: List<String>) {
    companion object {
        const val MAX_POSTS = 16
        fun read(nodes: List<NodeSnapshot>, handle: String): PilotProfileContent? {
            val profile = ProfileSurfaceEvidence.read(nodes) ?: return null
            if (profile.handle != XIdentityDetector.normalizeUsername(handle)) return null
            val statsTop = minOf(nodes[profile.followersIndex].bounds.top, nodes[profile.followingIndex].bounds.top)
            val bio = nodes.firstOrNull { n -> n.visible && !n.editable && n.bounds.bottom <= statsTop &&
                n.viewId.orEmpty().substringAfterLast('/') in setOf("bio", "user_bio", "user_description", "profile_description") }
                ?.let { it.text ?: it.contentDescription }.orEmpty().trim().take(500)
            val posts = FeedRowEvidence.rows(nodes, includePinned = true, useIdentityCache = false)
                .filter { !it.authorTruncated && it.author == profile.handle }
                .mapNotNull { it.bodyIndex?.let(nodes::get) }.mapNotNull { it.text ?: it.contentDescription }
                .map { it.trim().take(280) }.filter(String::isNotBlank).distinct().take(MAX_POSTS)
            return if (bio.isEmpty() && posts.isEmpty()) null else PilotProfileContent(bio, posts)
        }
    }
}
