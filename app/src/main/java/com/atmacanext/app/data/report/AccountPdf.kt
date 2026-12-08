package com.atmacanext.app.data.report

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.atmacanext.app.core.AppServices
import com.atmacanext.app.data.settings.AccountGoals
import com.atmacanext.app.data.settings.ActivityStats
import com.atmacanext.app.data.settings.GoalMetric
import com.atmacanext.app.data.settings.GoalPeriod
import com.atmacanext.app.data.settings.SharedFollowPool
import kotlinx.coroutines.flow.first
import java.io.OutputStream
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

internal object AccountPdf {
    private const val WIDTH = 595
    private const val HEIGHT = 842
    private val ink = Color.rgb(17, 35, 54)
    private val teal = Color.rgb(0, 109, 101)
    private val soft = Color.rgb(232, 246, 243)
    private val pale = Color.rgb(241, 246, 250)
    private val muted = Color.rgb(68, 87, 107)
    private val tr = Locale.forLanguageTag("tr-TR")

    suspend fun write(context: Context, output: OutputStream) {
        val repository = AppServices.repository
        val accounts = repository.accounts.first()
        require(accounts.isNotEmpty()) { "Raporlanacak hesap yok." }
        val now = ZonedDateTime.now()
        val date = now.format(DateTimeFormatter.ofPattern("dd MMM yyyy • HH:mm", tr))
        val day = now.toLocalDate()
        val progress = ActivityStats.goalProgress(context, accounts.map { it.username }, day)
        val pool = accounts.associate { it.id to SharedFollowPool.followStats(context, it.username) }
        val history = accounts.associate { it.id to repository.accountCompletions(it.username).first() }
        val goals = accounts.associate { account ->
            account.id to AccountGoals.read(context, account.id, GoalMetric.FOLLOWERS)
        }
        val document = PdfDocument()
        try {
            fun page(number: Int, title: String, subtitle: String, body: Sheet.() -> Unit) {
                val page = document.startPage(PdfDocument.PageInfo.Builder(WIDTH, HEIGHT, number).create())
                try {
                    Sheet(page.canvas).apply {
                        box(0f, 0f, WIDTH.toFloat(), 148f, ink, 0f)
                        text("ATMACA NEXT", 38f, 39f, 12f, Color.WHITE, true)
                        text(title, 38f, 87f, 30f, Color.WHITE, true)
                        text(subtitle, 38f, 119f, 11f, Color.WHITE)
                        body()
                        text("Veri kaynağı  ·  Son kayıtlı X taramaları ve Atmaca işlem kayıtları", 38f, 799f, 9f, muted)
                        text("$date  •  $number / ${accounts.size + 1}", 38f, 817f, 9f, muted)
                    }
                } finally {
                    document.finishPage(page)
                }
            }
            page(1, "Hesap istatistikleri", "Tüm hesaplar  ·  $date") {
                metric("${accounts.size}", "Kayıtlı hesap", 38f, 174f)
                metric("${accounts.count { it.active }}", "Aktif hesap", 213f, 174f)
                metric("${history.values.sumOf { it.size }}", "Kayıtlı tamamlanan görev", 388f, 174f)
                text("Hesap", 48f, 289f, 11f, muted, true)
                text("Takipçi", 271f, 289f, 11f, muted, true)
                text("Takip edilen", 366f, 289f, 11f, muted, true)
                text("Haftalık net", 472f, 289f, 11f, muted, true)
                accounts.forEachIndexed { index, account ->
                    val y = 304f + index * 40
                    box(38f, y, 557f, y + 33f, if (index % 2 == 0) pale else soft)
                    text(account.username, 48f, y + 21f, 12f, ink, true)
                    text(account.followers.ifBlank { "—" }, 271f, y + 21f, 12f)
                    text(account.following.ifBlank { "—" }, 366f, y + 21f, 12f)
                    text(progress[account.username]?.get(GoalPeriod.WEEK)?.followers?.toString() ?: "—",
                        472f, y + 21f, 12f, teal, true)
                }
            }
            accounts.forEachIndexed { index, account ->
                val list = pool.getValue(account.id)
                val records = history.getValue(account.id)
                val targets = goals.getValue(account.id)
                page(index + 2, account.username, account.displayName.ifBlank { "Hesap ayrıntıları" }) {
                    metric(account.followers.ifBlank { "—" }, "Takipçi", 38f, 174f)
                    metric(account.following.ifBlank { "—" }, "Takip edilen", 213f, 174f)
                    metric(records.size.toString(), "Kayıtlı tamamlanan görev", 388f, 174f)
                    text("Takipçi hareketi ve yayınlar", 38f, 282f, 17f, ink, true)
                    val columns = listOf(46f, 153f, 228f, 306f, 388f, 466f)
                    listOf("Dönem", "Net", "Artış", "Azalış", "Tweet", "Yorum").zip(columns)
                        .forEach { (label, x) -> text(label, x, 310f, 10f, muted, true) }
                    GoalPeriod.entries.forEachIndexed { i, period ->
                        val data = progress[account.username]?.get(period)
                        val y = 321f + i * 34f
                        box(38f, y, 557f, y + 28f, pale)
                        listOf(period.title, data?.followers, data?.movement?.increases, data?.movement?.decreases,
                            data?.tweets, data?.comments).zip(columns)
                            .forEach { (value, x) -> text(value?.toString() ?: "—", x, y + 18f, 11f) }
                    }
                    text("Net takipçi hedefi", 38f, 455f, 17f, ink, true)
                    GoalPeriod.entries.forEachIndexed { i, period ->
                        val x = 38f + i * 175f
                        val actual = progress[account.username]?.get(period)?.followers
                        val target = targets.target(period, day)
                        metric("${actual ?: "—"} / $target", period.title, x, 469f)
                        if (actual != null && target > 0) {
                            val amount = (actual.toFloat() / target.toFloat()).coerceIn(0f, 1f)
                            box(x + 12, 528f, x + 151, 532f, Color.LTGRAY, 2f)
                            if (amount > 0f) box(x + 12, 528f, x + 12 + amount * 139, 532f, teal, 2f)
                        }
                    }
                    text("Listeden takip", 38f, 579f, 17f, ink, true)
                    metric("${list.followed}", "Doğrulanan takip", 38f, 595f)
                    metric("${list.returned}", "Doğrulanan geri dönüş", 213f, 595f)
                    val rate = if (list.followed == 0) "—" else String.format(tr, "%%%1.1f", 100.0 * list.returned / list.followed)
                    metric(rate, "Geri dönüş oranı", 388f, 595f)
                    text("—  Ölçüm için yeterli kayıt bulunmuyor.", 38f, 704f, 10f, muted)
                    text("Listeden takip sayaçları tüm kayıtlı dönemi kapsar.", 38f, 725f, 10f, muted)
                }
            }
            document.writeTo(output)
        } finally {
            document.close()
        }
    }

    private class Sheet(private val canvas: Canvas) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        fun box(left: Float, top: Float, right: Float, bottom: Float, color: Int, radius: Float = 8f) {
            paint.color = color
            canvas.drawRoundRect(left, top, right, bottom, radius, radius, paint)
        }

        fun text(value: String, x: Float, y: Float, size: Float, color: Int = ink, bold: Boolean = false,
                 limit: Float = 557f - x) {
            paint.color = color
            paint.textSize = size
            paint.typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            val end = paint.breakText(value, true, limit - size, null)
            val fitted = if (end == value.length) value else value.take(end) + "…"
            canvas.drawText(fitted, x, y, paint)
        }

        fun metric(value: String, label: String, x: Float, top: Float) {
            box(x, top, x + 163f, top + 72f, soft)
            text(value, x + 12f, top + 28f, 20f, teal, true, 145f)
            text(label, x + 12f, top + 49f, 9.5f, muted, limit = 145f)
        }
    }
}
