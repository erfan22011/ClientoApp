package com.cliento.crm.core.util

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.cliento.crm.data.local.InvoiceEntity
import java.io.File
import java.io.FileOutputStream
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

object InvoiceImageGenerator {

    data class InvoiceThemePalette(
        val nameFa: String,
        val nameEn: String,
        val startColor: Int,
        val midColor: Int,
        val endColor: Int,
        val accentColor: Int,
        val softBoxColor: Int
    )

    val themes = listOf(
        InvoiceThemePalette(
            nameFa = "اقیانوسی",
            nameEn = "Ocean",
            startColor = Color.parseColor("#0A2540"),
            midColor = Color.parseColor("#0F4C81"),
            endColor = Color.parseColor("#0D9488"),
            accentColor = Color.parseColor("#0F4C81"),
            softBoxColor = Color.parseColor("#EFF6FF")
        ),
        InvoiceThemePalette(
            nameFa = "بنفش سلطنتی",
            nameEn = "Royal",
            startColor = Color.parseColor("#1E1B4B"),
            midColor = Color.parseColor("#4338CA"),
            endColor = Color.parseColor("#7C3AED"),
            accentColor = Color.parseColor("#4338CA"),
            softBoxColor = Color.parseColor("#EEF2FF")
        ),
        InvoiceThemePalette(
            nameFa = "زمردی شب",
            nameEn = "Emerald",
            startColor = Color.parseColor("#052E2B"),
            midColor = Color.parseColor("#065F46"),
            endColor = Color.parseColor("#10B981"),
            accentColor = Color.parseColor("#065F46"),
            softBoxColor = Color.parseColor("#ECFDF5")
        )
    )

    fun formatCardNumber(raw: String): String {
        val digits = DigitUtils.toAsciiDigits(raw).filter { it.isDigit() }
        if (digits.isEmpty()) return ""
        return digits.chunked(4).joinToString("  ")
    }

    private fun formatAmountNumber(amount: Long): String {
        val symbols = DecimalFormatSymbols(Locale.US)
        val formatter = DecimalFormat("#,###", symbols)
        return formatter.format(amount.coerceAtLeast(0L))
    }

    fun render(invoice: InvoiceEntity): Bitmap {
        val width = 1080
        val height = 1440
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val palette = themes.getOrElse(invoice.themeIndex) { themes.first() }

        // 1. Dynamic gradient background
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, width.toFloat(), height.toFloat(),
                intArrayOf(palette.startColor, palette.midColor, palette.endColor),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

        // 2. Subtle dynamic glow orbs for visual depth
        val orbPaint1 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(38, 255, 255, 255)
        }
        canvas.drawCircle(width * 0.88f, height * 0.11f, 240f, orbPaint1)
        val orbPaint2 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(26, 255, 255, 255)
        }
        canvas.drawCircle(width * 0.08f, height * 0.84f, 290f, orbPaint2)
        val orbPaint3 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(18, 255, 255, 255)
        }
        canvas.drawCircle(width * 0.18f, height * 0.18f, 120f, orbPaint3)

        // 3. Brand Header: "Cliento | کلاینتو"
        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 62f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("Cliento | کلاینتو", width / 2f, 155f, brandPaint)

        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(215, 255, 255, 255)
            textSize = 30f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("فاکتور پرداخت", width / 2f, 210f, subtitlePaint)

        // 4. Pill badge for Invoice # and Date
        val dateText = DateUtils.formatDateTime(invoice.createdAt, false)
        val metaText = "#${invoice.invoiceNumber}   •   $dateText"
        val pillRect = RectF(width / 2f - 280f, 240f, width / 2f + 280f, 304f)
        val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(46, 255, 255, 255)
        }
        canvas.drawRoundRect(pillRect, 32f, 32f, pillPaint)
        val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 27f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(metaText, width / 2f, 282f, metaPaint)

        // 5. Floating White Card with Soft Shadow
        val cardLeft = 72f
        val cardRight = width - 72f
        val cardTop = 360f
        val cardBottom = 1230f
        val cardRect = RectF(cardLeft, cardTop, cardRight, cardBottom)

        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(65, 0, 0, 0)
        }
        canvas.drawRoundRect(
            RectF(cardLeft + 4f, cardTop + 16f, cardRight + 4f, cardBottom + 16f),
            48f, 48f, shadowPaint
        )

        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
        }
        canvas.drawRoundRect(cardRect, 48f, 48f, cardPaint)

        // Accent top stripe inside card
        val stripePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.accentColor
        }
        canvas.drawRoundRect(
            RectF(width / 2f - 85f, cardTop + 34f, width / 2f + 85f, cardTop + 44f),
            5f, 5f, stripePaint
        )

        // Customer Section
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#64748B")
            textSize = 28f
            textAlign = Paint.Align.CENTER
        }
        val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 48f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }

        canvas.drawText("مشتری گرامی", width / 2f, cardTop + 125f, labelPaint)
        val displayName = invoice.customerName.trim().ifEmpty { "—" }
        val safeName = if (displayName.length > 28) displayName.take(26) + "..." else displayName
        canvas.drawText(safeName, width / 2f, cardTop + 195f, valuePaint)

        var yCursor = cardTop + 260f
        if (invoice.description.isNotBlank()) {
            val descPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#475569")
                textSize = 31f
                textAlign = Paint.Align.CENTER
            }
            val safeDesc = if (invoice.description.length > 42) invoice.description.take(40) + "..." else invoice.description
            canvas.drawText(safeDesc, width / 2f, yCursor, descPaint)
            yCursor += 65f
        } else {
            yCursor += 20f
        }

        // Amount Highlight Box
        val amountBoxTop = yCursor
        val amountBoxBottom = amountBoxTop + 190f
        val amountRect = RectF(cardLeft + 52f, amountBoxTop, cardRight - 52f, amountBoxBottom)
        val amountBoxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.softBoxColor
        }
        canvas.drawRoundRect(amountRect, 32f, 32f, amountBoxPaint)
        val amountBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f
            color = Color.argb(60, Color.red(palette.accentColor), Color.green(palette.accentColor), Color.blue(palette.accentColor))
        }
        canvas.drawRoundRect(amountRect, 32f, 32f, amountBorderPaint)

        canvas.drawText("مبلغ قابل پرداخت", width / 2f, amountBoxTop + 58f, labelPaint)
        val amountPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.accentColor
            textSize = 62f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val formattedAmt = "${formatAmountNumber(invoice.amount)} ${invoice.currencyLabel}"
        canvas.drawText(formattedAmt, width / 2f, amountBoxTop + 140f, amountPaint)

        // Dashed divider
        val dashY = amountBoxBottom + 65f
        val dashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CBD5E1")
            strokeWidth = 3f
            style = Paint.Style.STROKE
            pathEffect = DashPathEffect(floatArrayOf(16f, 12f), 0f)
        }
        canvas.drawLine(cardLeft + 56f, dashY, cardRight - 56f, dashY, dashPaint)

        // Bank Card Section
        canvas.drawText("شماره کارت جهت واریز", width / 2f, dashY + 72f, labelPaint)

        val cardNumBoxTop = dashY + 98f
        val cardNumRect = RectF(cardLeft + 52f, cardNumBoxTop, cardRight - 52f, cardNumBoxTop + 118f)
        val cardNumBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F8FAFC")
        }
        canvas.drawRoundRect(cardNumRect, 24f, 24f, cardNumBg)

        val cardNumPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 46f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(formatCardNumber(invoice.cardNumber), width / 2f, cardNumBoxTop + 76f, cardNumPaint)

        val holderParts = listOf(invoice.cardHolder, invoice.bankName).filter { it.isNotBlank() }
        if (holderParts.isNotEmpty()) {
            val holderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#334155")
                textSize = 31f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText(holderParts.joinToString("  •  "), width / 2f, cardNumBoxTop + 170f, holderPaint)
        }

        // 6. Footer
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(230, 255, 255, 255)
            textSize = 30f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("با تشکر از اعتماد و همراهی شما", width / 2f, 1320f, footerPaint)

        val footerBrandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(170, 255, 255, 255)
            textSize = 24f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("Cliento | کلاینتو", width / 2f, 1372f, footerBrandPaint)

        return bitmap
    }

    fun saveBitmapToGallery(context: Context, bitmap: Bitmap, fileName: String): Result<String> = runCatching {
        val safeName = fileName.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        val fullName = "$safeName.png"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fullName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Cliento")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("Unable to create image entry in Gallery.")
            try {
                resolver.openOutputStream(uri)?.use { out ->
                    if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                        throw IllegalStateException("Failed to encode PNG.")
                    }
                } ?: throw IllegalStateException("Unable to open Gallery output stream.")
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            } catch (e: Exception) {
                resolver.delete(uri, null, null)
                throw e
            }
            "Pictures/Cliento/$fullName"
        } else {
            val dir = File(context.getExternalFilesDir(Environment.DIRECTORY_PICTURES), "Cliento")
            if (!dir.exists()) dir.mkdirs()
            val file = File(dir, fullName)
            FileOutputStream(file).use { out ->
                if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                    throw IllegalStateException("Failed to encode PNG.")
                }
            }
            file.absolutePath
        }
    }
}
