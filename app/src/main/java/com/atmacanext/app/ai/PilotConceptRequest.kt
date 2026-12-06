package com.atmacanext.app.ai

internal data class PilotConceptRequest(val handle: String?, val topic: String?, val reassess: Boolean) {
    companion object {
        private val handlePrefix = Regex("""^@([A-Za-z0-9_]{1,15})(?=\s|['’])(?:['’](?:nin|nın|nun|nün|in|ın|un|ün))?\s+(?:(?:için|icin|hesabının|hesabinin)\s+)?""", RegexOption.IGNORE_CASE)
        private val subject = Regex("""^(?:(?:bu |seçili |secili )?hesab(?:ın|in|ımın|imin) )?(?:yayın |yayin )?konsept(?:ini|imi|i|im|in)?\s+""", RegexOption.IGNORE_CASE)
        private val review = Regex("""(?:(?:yeniden|tekrar|baştan|bastan) )?(?:değerlendir|degerlendir|analiz et|belirle)""", RegexOption.IGNORE_CASE)
        private val change = Regex("""(?:değiştir|degistir)""", RegexOption.IGNORE_CASE)
        private val set = Regex("""(.+?)\s+(?:olarak\s+)?(?:değiştir|degistir|kaydet|ayarla|belirle|yap)""", RegexOption.IGNORE_CASE)
        private val label = Regex("""(?:değiştir|degistir|kaydet)\s*:\s*(.+)""", RegexOption.IGNORE_CASE)

        fun parse(raw: String): PilotConceptRequest? {
            val input = raw.trim().trimEnd('.', '!').trimEnd()
            if ('?' in input) return null
            val target = handlePrefix.find(input)
            val command = input.substring(target?.range?.last?.plus(1) ?: 0)
            val prefix = subject.find(command) ?: return null
            val body = command.substring(prefix.range.last + 1).trim()
            val handle = target?.groupValues?.get(1)
            if (review.matches(body)) return PilotConceptRequest(handle, null, true)
            if (change.matches(body)) return PilotConceptRequest(handle, null, false)
            val topic = (label.matchEntire(body) ?: set.matchEntire(body))?.groupValues?.get(1)?.trim() ?: return null
            return PilotConceptRequest(handle, topic, false)
        }
    }
}
