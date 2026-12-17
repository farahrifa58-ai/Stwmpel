package com.example.util

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import com.example.data.Customer
import com.example.data.StoreSettings
import kotlin.math.cos
import kotlin.math.sin

object StickerCardGenerator {

    fun generateStickerCardBitmap(
        customer: Customer,
        settings: StoreSettings
    ): Bitmap {
        val width = 1080
        val height = 1380
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // Warm cream card canvas background
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, 0f, height.toFloat(),
                Color.parseColor("#FFF8F1"),
                Color.parseColor("#F7E6D7"),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

        // Outer decorative card frame
        val cardRect = RectF(44f, 44f, width - 44f, height - 44f)
        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FFFDF9")
            setShadowLayer(24f, 0f, 10f, Color.argb(40, 35, 25, 21))
        }
        canvas.drawRoundRect(cardRect, 48f, 48f, cardPaint)

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 4f
            color = Color.parseColor("#E5CFC0")
        }
        canvas.drawRoundRect(cardRect, 48f, 48f, borderPaint)

        // Header banner
        val headerRect = RectF(72f, 72f, width - 72f, 330f)
        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                headerRect.left, headerRect.top, headerRect.right, headerRect.bottom,
                Color.parseColor("#B4431F"),
                Color.parseColor("#8A2B0A"),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(headerRect, 36f, 36f, headerPaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FFFDF9")
            textSize = 48f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(settings.shopName.take(26), 112f, 152f, titlePaint)

        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FFDBD0")
            textSize = 28f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }
        canvas.drawText("KARTU STIKER LOYALITAS", 112f, 202f, subtitlePaint)

        val rewardBannerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F59E0B")
            textSize = 28f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("10 Cap = ${settings.rewardName.take(30)}", 112f, 268f, rewardBannerPaint)

        // Customer details & progress pill
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#6D574C")
            textSize = 26f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#231915")
            textSize = 44f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val waPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#53433B")
            textSize = 28f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
        }

        canvas.drawText("PEMEGANG KARTU", 96f, 400f, labelPaint)
        canvas.drawText(customer.name.take(24), 96f, 456f, namePaint)
        canvas.drawText("WA: ${customer.whatsapp}", 96f, 502f, waPaint)

        // Progress badge on right
        val badgeRect = RectF(width - 332f, 368f, width - 88f, 500f)
        val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (customer.isRewardReady) Color.parseColor("#1F6E43") else Color.parseColor("#FFDBD0")
        }
        canvas.drawRoundRect(badgeRect, 28f, 28f, badgePaint)

        val badgeNumPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (customer.isRewardReady) Color.WHITE else Color.parseColor("#8A2B0A")
            textSize = 48f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(
            "${customer.currentStamps}/${Customer.MAX_STAMPS}",
            badgeRect.centerX(),
            badgeRect.centerY() + 6f,
            badgeNumPaint
        )
        val badgeSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (customer.isRewardReady) Color.parseColor("#A7F3C1") else Color.parseColor("#6D3A29")
            textSize = 22f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("CAP TERKUMPUL", badgeRect.centerX(), badgeRect.bottom - 20f, badgeSubPaint)

        // 10-slot Stamp Grid (2 rows x 5 columns)
        val gridTop = 560f
        val cols = 5
        val cellSize = 156f
        val hGap = 30f
        val vGap = 44f
        val totalGridWidth = cols * cellSize + (cols - 1) * hGap
        val startX = (width - totalGridWidth) / 2f

        val filledCirclePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#B4431F")
        }
        val filledInnerRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 4f
            color = Color.parseColor("#F59E0B")
        }
        val emptyCirclePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FAF0E6")
        }
        val emptyBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 4f
            pathEffect = DashPathEffect(floatArrayOf(12f, 10f), 0f)
            color = Color.parseColor("#C7B0A2")
        }
        val slotNumPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#9C8578")
            textSize = 36f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val starPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FFFDF9")
        }

        for (index in 0 until Customer.MAX_STAMPS) {
            val row = index / cols
            val col = index % cols
            val cx = startX + col * (cellSize + hGap) + cellSize / 2f
            val cy = gridTop + row * (cellSize + vGap) + cellSize / 2f
            val radius = cellSize / 2f - 4f
            val isStamped = index < customer.currentStamps

            if (isStamped) {
                canvas.drawCircle(cx, cy, radius, filledCirclePaint)
                canvas.drawCircle(cx, cy, radius - 10f, filledInnerRingPaint)
                drawStar(canvas, cx, cy, 34f, 16f, starPaint)
            } else {
                canvas.drawCircle(cx, cy, radius, emptyCirclePaint)
                canvas.drawCircle(cx, cy, radius - 2f, emptyBorderPaint)
                val label = if (index == Customer.MAX_STAMPS - 1) "GRATIS" else "${index + 1}"
                val p = Paint(slotNumPaint).apply {
                    if (index == Customer.MAX_STAMPS - 1) {
                        textSize = 24f
                        color = Color.parseColor("#B4431F")
                    }
                }
                canvas.drawText(label, cx, cy + 12f, p)
            }
        }

        // Bottom Reward Status Banner
        val footerRect = RectF(88f, 1008f, width - 88f, 1264f)
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (customer.isRewardReady) Color.parseColor("#1F6E43") else Color.parseColor("#F5E6DC")
        }
        canvas.drawRoundRect(footerRect, 32f, 32f, footerPaint)

        val footerTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (customer.isRewardReady) Color.WHITE else Color.parseColor("#231915")
            textSize = 36f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val footerSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (customer.isRewardReady) Color.parseColor("#D1FAE5") else Color.parseColor("#53433B")
            textSize = 26f
            textAlign = Paint.Align.CENTER
        }

        val statusTitle = if (customer.isRewardReady) {
            "SELAMAT! GRATIS PAKET MENU"
        } else {
            "Kurang ${Customer.MAX_STAMPS - customer.currentStamps} Cap Lagi"
        }
        val statusSub = if (customer.isRewardReady) {
            "Tunjukkan kartu ini ke kasir untuk klaim ${settings.rewardName}"
        } else {
            "Total cap sepanjang waktu: ${customer.totalLifetimeStamps} • Hadiah diklaim: ${customer.redeemedRewards}x"
        }

        canvas.drawText(statusTitle, footerRect.centerX(), footerRect.top + 96f, footerTitlePaint)
        canvas.drawText(statusSub, footerRect.centerX(), footerRect.top + 152f, footerSubPaint)

        val watermarkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#85736A")
            textSize = 22f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(
            "Kartu Resmi ${settings.shopName} • Disimpan melalui StempelKu",
            width / 2f,
            height - 72f,
            watermarkPaint
        )

        return bitmap
    }

    private fun drawStar(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        outerRadius: Float,
        innerRadius: Float,
        paint: Paint
    ) {
        val path = Path()
        val angleStep = Math.PI / 5.0
        for (i in 0 until 10) {
            val r = if (i % 2 == 0) outerRadius else innerRadius
            val angle = i * angleStep - Math.PI / 2.0
            val x = (cx + r * cos(angle)).toFloat()
            val y = (cy + r * sin(angle)).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        canvas.drawPath(path, paint)
    }
}
