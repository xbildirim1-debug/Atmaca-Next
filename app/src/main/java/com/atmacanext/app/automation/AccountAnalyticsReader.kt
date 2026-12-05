package com.atmacanext.app.automation

import android.view.accessibility.AccessibilityNodeInfo
import java.util.Locale

data class AnalyticsValues(val impressions: String, val engagementRate: String)

internal object AnalyticsLabels {
    private val whitespace = Regex("\\s+")
    fun normalize(s: String) = s.lowercase(Locale.ROOT).replace("i\u0307", "i").trim().replace(whitespace, " ")
    private val period = Regex("(?i)^(?:3\\s*(?:m|mo|months?|ay)|90\\s*(?:d|days?|g|gün))(?:\\s*[,·-]?\\s*(?:selected|seçili))?$")
    fun quarter(s: String) = period.matches(normalize(s).removePrefix("last ").removePrefix("son "))
    private val otherPeriod = Regex("(?:son |last )?(?:1|2|4|7|12|14|28|30|365)\\s*(?:g|gün|d|days?|w|weeks?|hafta|m|ay|months?|y|year)")
    fun shorter(s: String) = otherPeriod.matches(normalize(s))
    fun title(s: String) = normalize(s) in setOf("account analytics", "analytics", "hesap analizleri", "analizler", "hesap istatistikleri", "hesap analizi")
    private val numbers = Regex("""^\d+(?:[., \u00a0]\d+)*(?:\s*(?:k|m|b|bn|mn|bin|milyon|milyar))?$""", RegexOption.IGNORE_CASE)
    private val percent = Regex("""^(?:%\s*\d+(?:[.,]\d+)?|\d+(?:[.,]\d+)?\s*%)$""")
    private val impressions = listOf("impressions", "post impressions", "gösterimler", "gösterim sayısı", "görüntülenmeler", "gösterim", "görüntülenme")
    private val rates = listOf("engagement rate", "etkileşim oranı")
    fun values(labels: List<String>): AnalyticsValues? {
        fun metric(names: List<String>, pattern: Regex): String? {
            for ((index, text) in labels.withIndex()) {
                val label = normalize(text)
                for (name in names) {
                    val value = when {
                        label == name -> labels.getOrNull(index + 1)?.trim()
                        label.startsWith(name) && label.getOrNull(name.length) in listOf(' ', ':', ',') ->
                            text.trim().drop(name.length).trim(' ', ':', ',')
                        else -> null
                    }
                    if (value != null && pattern.matches(value)) return value
                }
            }
            return null
        }
        return AnalyticsValues(metric(impressions, numbers) ?: return null, metric(rates, percent) ?: return null)
    }
}

internal class AccountAnalyticsReader {
    private var openedRange = false
    private var choseQuarter = false
    private var stable: AnalyticsValues? = null
    fun read(service: AtmacaAccessibilityService, root: AccessibilityNodeInfo?, owner: String): AnalyticsValues? {
        val nodes = AccessibilityTree.nodes(root, 320).filter { it.isVisibleToUser }
        fun labels(node: AccessibilityNodeInfo) = listOfNotNull(node.text?.toString(), node.contentDescription?.toString())
            .filter { it.isNotBlank() }.distinct()
        val texts = nodes.flatMap(::labels).flatMap { it.lines() }
        if (texts.none(AnalyticsLabels::title)) return null
        // A header explicitly identifying another account invalidates the whole sample.
        if (texts.any { it.matches(Regex("@[A-Za-z0-9_]{1,15}")) && !it.removePrefix("@").equals(owner, true) }) return null
        val range = nodes.firstOrNull { labels(it).any(AnalyticsLabels::quarter) }
        if (range == null) {
            if (!openedRange) nodes.firstOrNull { labels(it).any(AnalyticsLabels::shorter) }?.let {
                openedRange = GestureClick.click(service, it)
            }
            stable = null
            return null
        }
        val selected = range.isSelected || range.isChecked || range.parent?.isSelected == true ||
            labels(range).any { it.contains("selected", true) || it.contains("seçili", true) }
        val alternatives = nodes.any { labels(it).any(AnalyticsLabels::shorter) }
        if (!selected && !choseQuarter && (alternatives || openedRange)) {
            choseQuarter = GestureClick.click(service, range)
            return null
        }
        // With several choices visible an unselected 3M label is only an option in a menu.
        if (!selected && alternatives) return null
        val sample = AnalyticsLabels.values(texts)
        val result = sample?.takeIf { it == stable }
        stable = sample
        return result
    }
}
