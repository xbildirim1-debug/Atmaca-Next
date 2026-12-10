package com.atmacanext.app.data.report

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Shader
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.atmacanext.app.core.AppServices
import com.atmacanext.app.data.settings.AccountAvatarStore
import com.atmacanext.app.data.settings.AccountGoals
import com.atmacanext.app.data.settings.ActivityStats
import com.atmacanext.app.data.settings.GoalMetric
import com.atmacanext.app.data.settings.GoalPeriod
import com.atmacanext.app.data.settings.followReturnRate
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
    private val mint = Color.rgb(113, 238, 207)
    private val headerShade = Color.rgb(26, 54, 72)
    private val rule = Color.rgb(216, 228, 235)
    private val negative = Color.rgb(162, 50, 49)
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
        val followCounts = repository.followCountsByPeriod(day)
        val history = accounts.associate { it.id to repository.accountCompletions(it.username).first() }
        val goals = accounts.associate { account ->
            account.id to AccountGoals.read(context, account.id, GoalMetric.FOLLOWERS)
        }
        val avatars = accounts.associate { account ->
            val file = AccountAvatarStore.file(context, account.username)
            account.id to BitmapFactory.decodeFile(file.absolutePath)
        }
        val document = PdfDocument()
        try {
            fun page(number: Int, title: String, subtitle: String, identity: String? = null,
                     photo: Bitmap? = null, body: Sheet.() -> Unit) {
                val page = document.startPage(PdfDocument.PageInfo.Builder(WIDTH, HEIGHT, number).create())
                try {
                    Sheet(page.canvas).apply {
                        box(0f, 0f, WIDTH.toFloat(), 148f, ink, 0f)
                        box(0f, 148f, WIDTH.toFloat(), 151f, mint, 0f)
                        text("ATMACA NEXT", 38f, 37f, 11f, mint, true)
                        if (identity != null) avatar(photo, identity, 74f, 94f, 30f, headerShade, mint)
                        val headingX = if (identity == null) 38f else 120f
                        text(title, headingX, 88f, 29f, Color.WHITE, true)
                        text(subtitle, headingX, 113f, 12f, Color.WHITE)
                        body()
                        box(38f, 778f, 557f, 779f, rule, 0f)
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
                text("Hesap karşılaştırması", 38f, 272f, 17f, ink, true)
                box(38f, 286f, 557f, 313f, ink)
                text("Hesap", 52f, 304f, 10f, Color.WHITE, true)
                text("Takipçi", 271f, 304f, 10f, Color.WHITE, true)
                text("Takip edilen", 366f, 304f, 10f, Color.WHITE, true)
                text("Haftalık net", 472f, 304f, 10f, Color.WHITE, true)
                accounts.forEachIndexed { index, account ->
                    val y = 320f + index * 44f
                    box(38f, y, 557f, y + 40f, if (index % 2 == 0) pale else soft)
                    avatar(avatars[account.id], account.username, 61f, y + 20f, 14f, Color.WHITE, teal)
                    val name = account.displayName.ifBlank { account.username }
                    text(name, 84f, y + 17f, 11f, ink, true, 172f)
                    text(account.username, 84f, y + 31f, 9f, muted, limit = 172f)
                    text(account.followers.ifBlank { "—" }, 271f, y + 25f, 12f, limit = 86f)
                    text(account.following.ifBlank { "—" }, 366f, y + 25f, 12f, limit = 96f)
                    val net = progress[account.username]?.get(GoalPeriod.WEEK)?.followers
                    val netLabel = when {
                        net == null -> "—"
                        net > 0 -> "+$net"
                        else -> net.toString()
                    }
                    text(netLabel, 472f, y + 25f, 12f,
                        when { net == null || net == 0L -> muted; net > 0 -> teal; else -> negative }, true)
                }
            }
            accounts.forEachIndexed { index, account ->
                val records = history.getValue(account.id)
                val targets = goals.getValue(account.id)
                val name = account.displayName.ifBlank { account.username }
                val status = if (account.active) "Aktif hesap" else "Pasif hesap"
                val subtitle = if (name == account.username) status else "${account.username}  ·  $status"
                page(index + 2, name, subtitle, account.username, avatars[account.id]) {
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
                    text("Takip ve takipçi kazanımı", 38f, 579f, 17f, ink, true)
                    val comparisonColumns = listOf(46f, 142f, 243f, 358f, 467f)
                    listOf("Dönem", "Yapılan takip", "Net takipçi", "Takip edilen Δ", "Net / takip")
                        .zip(comparisonColumns).forEach { (label, x) -> text(label, x, 607f, 10f, muted, true) }
                    GoalPeriod.entries.forEachIndexed { i, period ->
                        val data = progress[account.username]?.get(period)
                        val follows = followCounts[account.id]?.get(period) ?: 0L
                        val y = 616f + i * 30f
                        box(38f, y, 557f, y + 25f, pale)
                        listOf(period.title, follows, data?.followers, data?.followingChange, followReturnRate(data?.followers, follows))
                            .zip(comparisonColumns).forEach { (value, x) -> text(value?.toString() ?: "—", x, y + 17f, 10f) }
                    }
                    text("Oran tüm net takipçi değişimini içerir.", 38f, 732f, 10f, muted)

                }
            }
            document.writeTo(output)
        } finally {
            document.close()
            avatars.values.forEach { it?.recycle() }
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

        fun avatar(bitmap: Bitmap?, handle: String, x: Float, y: Float, radius: Float, fill: Int, accent: Int) {
            paint.color = accent
            canvas.drawCircle(x, y, radius + 1.5f, paint)
            if (bitmap == null) {
                paint.color = fill
                canvas.drawCircle(x, y, radius, paint)
                val initial = handle.removePrefix("@").firstOrNull()?.uppercaseChar()?.toString() ?: "?"
                paint.textSize = radius * .88f
                paint.typeface = Typeface.DEFAULT_BOLD
                text(initial, x - paint.measureText(initial) / 2f, y + radius * .31f, radius * .88f, accent, true)
                return
            }
            val scale = radius * 2 / minOf(bitmap.width, bitmap.height)
            val matrix = Matrix().apply {
                setScale(scale, scale)
                postTranslate(x - bitmap.width * scale / 2, y - bitmap.height * scale / 2)
            }
            paint.color = Color.WHITE
            paint.isFilterBitmap = true
            paint.shader = BitmapShader(bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply { setLocalMatrix(matrix) }
            try {
                canvas.drawCircle(x, y, radius, paint)
            } finally {
                paint.shader = null
            }
        }

        fun metric(value: String, label: String, x: Float, top: Float) {
            box(x, top, x + 163f, top + 72f, soft)
            text(value, x + 12f, top + 28f, 20f, teal, true, 145f)
            text(label, x + 12f, top + 49f, 9.5f, muted, limit = 145f)
        }
    }
}
