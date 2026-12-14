package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.print.PrintAttributes
import android.print.PrintManager
import android.webkit.WebView
import android.webkit.WebViewClient
import com.example.model.Shop
import com.example.model.ShopTransaction
import com.example.model.TransactionType
import java.io.OutputStream
import java.net.URLEncoder
import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

object BanglaUtils {
    private val banglaDigits = charArrayOf('০', '১', '২', '৩', '৪', '৫', '৬', '৭', '৮', '৯')

    private val banglaMonths = arrayOf(
        "জানুয়ারি", "ফেব্রুয়ারি", "মার্চ", "এপ্রিল", "মে", "জুন",
        "জুলাই", "আগস্ট", "সেপ্টেম্বর", "অক্টোবর", "নভেম্বর", "ডিসেম্বর"
    )

    fun toBanglaDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            if (ch in '0'..'9') {
                sb.append(banglaDigits[ch - '0'])
            } else {
                sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun toBanglaNumber(number: Long): String = toBanglaDigits(number.toString())

    fun toBanglaNumber(number: Int): String = toBanglaDigits(number.toString())

    fun toBanglaDecimal(value: Double): String {
        val formatted = if (abs(value - value.roundToLong()) < 0.001) {
            DecimalFormat("#,##0").format(value.roundToLong())
        } else {
            DecimalFormat("#,##0.##").format(value)
        }
        return toBanglaDigits(formatted)
    }

    fun formatTaka(amount: Double): String = "৳${toBanglaDecimal(amount)}"

    fun formatTaka(amount: Long): String = "৳${toBanglaDigits(DecimalFormat("#,##0").format(amount))}"

    fun toAsciiDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            val idx = banglaDigits.indexOf(ch)
            if (idx >= 0) sb.append(('0' + idx)) else sb.append(ch)
        }
        return sb.toString()
    }

    fun parseDoubleInput(input: String): Double {
        val cleaned = toAsciiDigits(input).replace(",", "").trim()
        return cleaned.toDoubleOrNull() ?: 0.0
    }

    fun parseIntInput(input: String): Int? {
        val cleaned = toAsciiDigits(input).replace(",", "").trim()
        return cleaned.toIntOrNull()
    }

    fun formatCustomerId(number: Long): String {
        val padded = number.coerceIn(0L, 9999L).toString().padStart(4, '0')
        return toBanglaDigits(padded)
    }

    fun formatBanglaDate(epochMillis: Long): String {
        if (epochMillis <= 0L) return "নির্ধারিত নয়"
        val cal = Calendar.getInstance().apply { timeInMillis = epochMillis }
        val day = toBanglaNumber(cal.get(Calendar.DAY_OF_MONTH))
        val month = banglaMonths[cal.get(Calendar.MONTH)]
        val year = toBanglaNumber(cal.get(Calendar.YEAR))
        return "$day $month $year"
    }

    fun formatBanglaDateTime(epochMillis: Long): String {
        if (epochMillis <= 0L) return ""
        val cal = Calendar.getInstance().apply { timeInMillis = epochMillis }
        val timeFmt = SimpleDateFormat("hh:mm a", Locale.US).format(Date(epochMillis))
            .replace("AM", "সকাল")
            .replace("PM", "বিকাল/রাত")
        return "${formatBanglaDate(epochMillis)}, ${toBanglaDigits(timeFmt)}"
    }

    fun isSameDay(millisA: Long, millisB: Long): Boolean {
        if (millisA <= 0L || millisB <= 0L) return false
        val calA = Calendar.getInstance().apply { timeInMillis = millisA }
        val calB = Calendar.getInstance().apply { timeInMillis = millisB }
        return calA.get(Calendar.YEAR) == calB.get(Calendar.YEAR) &&
            calA.get(Calendar.DAY_OF_YEAR) == calB.get(Calendar.DAY_OF_YEAR)
    }

    fun daysUntil(expiryMillis: Long, nowMillis: Long = System.currentTimeMillis()): Long {
        val startToday = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val endExpiry = Calendar.getInstance().apply {
            timeInMillis = expiryMillis
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }.timeInMillis
        val diff = endExpiry - startToday
        return if (diff < 0L) -1L else diff / 86_400_000L
    }

    fun normalizeBdPhoneForWhatsApp(phone: String): String {
        val digits = toAsciiDigits(phone).filter { it.isDigit() }
        return when {
            digits.startsWith("880") -> digits
            digits.startsWith("0") && digits.length >= 10 -> "88$digits"
            else -> digits
        }
    }

    fun launchDialer(context: Context, phone: String) {
        val clean = toAsciiDigits(phone).filter { it.isDigit() || it == '+' }
        if (clean.isBlank()) return
        runCatching {
            context.startActivity(
                Intent(Intent.ACTION_DIAL, Uri.parse("tel:$clean"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    fun launchSms(context: Context, phone: String, body: String) {
        val clean = toAsciiDigits(phone).filter { it.isDigit() || it == '+' }
        runCatching {
            val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$clean")).apply {
                putExtra("sms_body", body)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    fun launchWhatsApp(context: Context, phone: String, message: String) {
        val encoded = URLEncoder.encode(message, "UTF-8")
        val waPhone = normalizeBdPhoneForWhatsApp(phone)
        val url = if (waPhone.isNotBlank()) {
            "https://wa.me/$waPhone?text=$encoded"
        } else {
            "https://wa.me/?text=$encoded"
        }
        runCatching {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(url))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    fun buildReceiptMessage(shop: Shop, tx: ShopTransaction): String {
        val sb = StringBuilder()
        sb.appendLine("🏪 *${shop.shopName}*")
        sb.appendLine("রসিদ নং: ${toBanglaDigits(tx.id.takeLast(6).uppercase())}")
        val txMillis = tx.createdAt?.toDate()?.time ?: System.currentTimeMillis()
        sb.appendLine("তারিখ: ${formatBanglaDateTime(txMillis)}")
        if (tx.customerNumber >= 0L) {
            sb.appendLine("ক্রেতা: ${tx.customerName} (আইডি: ${formatCustomerId(tx.customerNumber)})")
        } else {
            sb.appendLine("ক্রেতা: ${tx.customerName}")
        }
        sb.appendLine("ধরন: ${tx.transactionType().labelBn}")
        if (tx.items.isNotEmpty()) {
            sb.appendLine("----------------")
            tx.items.forEachIndexed { idx, item ->
                sb.appendLine(
                    "${toBanglaNumber(idx + 1)}. ${item.productName}: ${toBanglaDecimal(item.quantity)} ${item.unit} × ${formatTaka(item.unitPrice)} = ${formatTaka(item.lineTotal)}"
                )
            }
        }
        sb.appendLine("----------------")
        if (tx.subtotal > 0.0) sb.appendLine("মোট বিল: ${formatTaka(tx.subtotal)}")
        if (tx.discount > 0.0) sb.appendLine("ছাড়: -${formatTaka(tx.discount)}")
        if (tx.previousDue != 0.0) sb.appendLine("আগের বাকি: ${formatTaka(tx.previousDue)}")
        if (tx.paidAmount > 0.0) sb.appendLine("জমা/পরিশোধ: ${formatTaka(tx.paidAmount)}")
        sb.appendLine("*সর্বমোট পাওনা: ${formatTaka(tx.grandTotal)}*")
        if (tx.promisedDateMillis > 0L) {
            sb.appendLine("টাকা দেওয়ার সম্ভাব্য তারিখ: ${formatBanglaDate(tx.promisedDateMillis)}")
        }
        sb.appendLine("ধন্যবাদ! — ${shop.shopName}")
        return sb.toString()
    }

    fun buildVoucherHtml(shop: Shop, tx: ShopTransaction, thermal58mm: Boolean = false): String {
        val txMillis = tx.createdAt?.toDate()?.time ?: System.currentTimeMillis()
        val widthCss = if (thermal58mm) "58mm" else "100%"
        val rowsHtml = if (tx.items.isEmpty()) {
            "<tr><td colspan='4'>${tx.transactionType().labelBn}${if (tx.note.isNotBlank()) " — ${tx.note}" else ""}</td></tr>"
        } else {
            tx.items.joinToString("") { item ->
                """
                <tr>
                  <td>${escapeHtml(item.productName)}</td>
                  <td style="text-align:center">${toBanglaDecimal(item.quantity)} ${escapeHtml(item.unit)}</td>
                  <td style="text-align:right">${formatTaka(item.unitPrice)}</td>
                  <td style="text-align:right"><b>${formatTaka(item.lineTotal)}</b></td>
                </tr>
                """.trimIndent()
            }
        }
        val customerIdText = if (tx.customerNumber >= 0L) " (আইডি: ${formatCustomerId(tx.customerNumber)})" else ""
        return """
        <!DOCTYPE html>
        <html lang="bn">
        <head>
          <meta charset="UTF-8" />
          <style>
            @page { margin: ${if (thermal58mm) "2mm" else "10mm"}; }
            body { font-family: sans-serif; color: #111; margin: 0 auto; width: $widthCss; font-size: ${if (thermal58mm) "11px" else "14px"}; }
            .header { text-align: center; border-bottom: 2px dashed #0B7A4B; padding-bottom: 8px; margin-bottom: 8px; }
            .shop-name { font-size: ${if (thermal58mm) "15px" else "20px"}; font-weight: bold; color: #0B7A4B; }
            .meta { margin-bottom: 8px; line-height: 1.5; }
            table { width: 100%; border-collapse: collapse; margin: 8px 0; }
            th, td { border-bottom: 1px solid #ddd; padding: 5px 2px; }
            th { background: #E8F5EE; color: #065A36; text-align: left; }
            .totals { margin-top: 8px; border-top: 2px dashed #0B7A4B; padding-top: 6px; }
            .row { display: flex; justify-content: space-between; margin: 3px 0; }
            .grand { font-size: ${if (thermal58mm) "14px" else "17px"}; font-weight: bold; color: #0B7A4B; }
            .footer { text-align: center; margin-top: 12px; font-size: 11px; color: #555; }
          </style>
        </head>
        <body>
          <div class="header">
            <div class="shop-name">${escapeHtml(shop.shopName)}</div>
            <div>ফোন: ${toBanglaDigits(escapeHtml(shop.ownerPhone))} | ক্যাশ মেমো</div>
          </div>
          <div class="meta">
            <div><b>মেমো নং:</b> ${toBanglaDigits(tx.id.takeLast(6).uppercase())} | <b>ধরন:</b> ${tx.transactionType().labelBn}</div>
            <div><b>তারিখ:</b> ${formatBanglaDateTime(txMillis)}</div>
            <div><b>ক্রেতা:</b> ${escapeHtml(tx.customerName)}$customerIdText</div>
            <div><b>প্রস্তুতকারক:</b> ${escapeHtml(tx.staffName)}</div>
          </div>
          <table>
            <thead>
              <tr>
                <th>পণ্য</th>
                <th style="text-align:center">পরিমাণ</th>
                <th style="text-align:right">দর</th>
                <th style="text-align:right">মোট</th>
              </tr>
            </thead>
            <tbody>
              $rowsHtml
            </tbody>
          </table>
          <div class="totals">
            ${if (tx.subtotal > 0.0) "<div class='row'><span>মোট বিল:</span><span>${formatTaka(tx.subtotal)}</span></div>" else ""}
            ${if (tx.discount > 0.0) "<div class='row'><span>ছাড়:</span><span>-${formatTaka(tx.discount)}</span></div>" else ""}
            ${if (tx.previousDue != 0.0) "<div class='row'><span>আগের বাকি:</span><span>${formatTaka(tx.previousDue)}</span></div>" else ""}
            ${if (tx.paidAmount > 0.0) "<div class='row'><span>জমা / নগদ প্রদান:</span><span>${formatTaka(tx.paidAmount)}</span></div>" else ""}
            <div class="row grand"><span>সর্বমোট পাওনা:</span><span>${formatTaka(tx.grandTotal)}</span></div>
            ${if (tx.promisedDateMillis > 0L) "<div class='row'><span>টাকা দেওয়ার তারিখ:</span><span>${formatBanglaDate(tx.promisedDateMillis)}</span></div>" else ""}
          </div>
          <div class="footer">ব্যবসার খাতা সফটওয়্যার দ্বারা প্রস্তুত • ধন্যবাদ</div>
        </body>
        </html>
        """.trimIndent()
    }

    fun printHtmlDocument(context: Context, jobName: String, htmlContent: String) {
        val webView = WebView(context)
        webView.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView?, url: String?) {
                val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager
                    ?: return
                val adapter = webView.createPrintDocumentAdapter(jobName)
                printManager.print(
                    jobName,
                    adapter,
                    PrintAttributes.Builder().build()
                )
            }
        }
        webView.loadDataWithBaseURL(null, htmlContent, "text/HTML", "UTF-8", null)
    }

    fun writeVoucherPdf(shop: Shop, tx: ShopTransaction, outputStream: OutputStream) {
        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = doc.startPage(pageInfo)
        val canvas = page.canvas

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0B7A4B")
            textSize = 22f
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 14f
        }
        val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
        }
        val linePaint = Paint().apply {
            color = Color.parseColor("#0B7A4B")
            strokeWidth = 2f
        }

        var y = 60f
        canvas.drawText(shop.shopName, 297f, y, titlePaint)
        y += 24f
        bodyPaint.textAlign = Paint.Align.CENTER
        canvas.drawText("ফোন: ${toBanglaDigits(shop.ownerPhone)}  |  ক্যাশ মেমো", 297f, y, bodyPaint)
        y += 18f
        canvas.drawLine(40f, y, 555f, y, linePaint)
        y += 26f

        bodyPaint.textAlign = Paint.Align.LEFT
        val txMillis = tx.createdAt?.toDate()?.time ?: System.currentTimeMillis()
        canvas.drawText("মেমো নং: ${toBanglaDigits(tx.id.takeLast(6).uppercase())}   (${tx.transactionType().labelBn})", 40f, y, boldPaint)
        y += 22f
        canvas.drawText("তারিখ: ${formatBanglaDateTime(txMillis)}", 40f, y, bodyPaint)
        y += 22f
        val cid = if (tx.customerNumber >= 0L) " (আইডি: ${formatCustomerId(tx.customerNumber)})" else ""
        canvas.drawText("ক্রেতা: ${tx.customerName}$cid", 40f, y, bodyPaint)
        y += 22f
        canvas.drawText("প্রস্তুতকারক: ${tx.staffName}", 40f, y, bodyPaint)
        y += 16f
        canvas.drawLine(40f, y, 555f, y, linePaint)
        y += 24f

        canvas.drawText("পণ্য", 40f, y, boldPaint)
        canvas.drawText("পরিমাণ", 260f, y, boldPaint)
        canvas.drawText("দর", 370f, y, boldPaint)
        canvas.drawText("মোট", 470f, y, boldPaint)
        y += 12f
        canvas.drawLine(40f, y, 555f, y, linePaint)
        y += 22f

        if (tx.items.isEmpty()) {
            canvas.drawText("${tx.transactionType().labelBn} ${tx.note}", 40f, y, bodyPaint)
            y += 24f
        } else {
            for (item in tx.items) {
                if (y > 760f) break
                canvas.drawText(item.productName.take(26), 40f, y, bodyPaint)
                canvas.drawText("${toBanglaDecimal(item.quantity)} ${item.unit}", 260f, y, bodyPaint)
                canvas.drawText(formatTaka(item.unitPrice), 370f, y, bodyPaint)
                canvas.drawText(formatTaka(item.lineTotal), 470f, y, boldPaint)
                y += 24f
            }
        }

        y += 8f
        canvas.drawLine(40f, y, 555f, y, linePaint)
        y += 24f
        if (tx.subtotal > 0.0) {
            canvas.drawText("মোট বিল: ${formatTaka(tx.subtotal)}", 340f, y, bodyPaint)
            y += 22f
        }
        if (tx.discount > 0.0) {
            canvas.drawText("ছাড়: -${formatTaka(tx.discount)}", 340f, y, bodyPaint)
            y += 22f
        }
        if (tx.previousDue != 0.0) {
            canvas.drawText("আগের বাকি: ${formatTaka(tx.previousDue)}", 340f, y, bodyPaint)
            y += 22f
        }
        if (tx.paidAmount > 0.0) {
            canvas.drawText("জমা/পরিশোধ: ${formatTaka(tx.paidAmount)}", 340f, y, bodyPaint)
            y += 22f
        }
        titlePaint.textAlign = Paint.Align.LEFT
        titlePaint.textSize = 18f
        canvas.drawText("সর্বমোট পাওনা: ${formatTaka(tx.grandTotal)}", 340f, y + 6f, titlePaint)

        doc.finishPage(page)
        doc.writeTo(outputStream)
        doc.close()
    }

    fun writeVoucherImage(shop: Shop, tx: ShopTransaction, outputStream: OutputStream) {
        val width = 800
        val height = (520 + tx.items.size * 44).coerceAtLeast(620)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)

        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0B7A4B")
            textSize = 32f
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
        }
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#111111")
            textSize = 22f
        }
        val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#111111")
            textSize = 22f
            typeface = Typeface.DEFAULT_BOLD
        }
        val linePaint = Paint().apply {
            color = Color.parseColor("#0B7A4B")
            strokeWidth = 3f
        }

        var y = 64f
        canvas.drawText(shop.shopName, width / 2f, y, headerPaint)
        y += 34f
        textPaint.textAlign = Paint.Align.CENTER
        canvas.drawText("ক্যাশ মেমো • ফোন: ${toBanglaDigits(shop.ownerPhone)}", width / 2f, y, textPaint)
        y += 20f
        canvas.drawLine(40f, y, width - 40f, y, linePaint)
        y += 36f

        textPaint.textAlign = Paint.Align.LEFT
        val cid = if (tx.customerNumber >= 0L) " (${formatCustomerId(tx.customerNumber)})" else ""
        canvas.drawText("ক্রেতা: ${tx.customerName}$cid", 40f, y, boldPaint)
        y += 32f
        canvas.drawText("ধরন: ${tx.transactionType().labelBn} | কর্মী: ${tx.staffName}", 40f, y, textPaint)
        y += 24f
        canvas.drawLine(40f, y, width - 40f, y, linePaint)
        y += 36f

        for (item in tx.items) {
            canvas.drawText(
                "${item.productName} (${toBanglaDecimal(item.quantity)} ${item.unit} × ${formatTaka(item.unitPrice)})",
                40f, y, textPaint
            )
            boldPaint.textAlign = Paint.Align.RIGHT
            canvas.drawText(formatTaka(item.lineTotal), width - 40f, y, boldPaint)
            boldPaint.textAlign = Paint.Align.LEFT
            y += 40f
        }

        canvas.drawLine(40f, y, width - 40f, y, linePaint)
        y += 42f
        headerPaint.textAlign = Paint.Align.LEFT
        headerPaint.textSize = 28f
        canvas.drawText("সর্বমোট পাওনা: ${formatTaka(tx.grandTotal)}", 40f, y, headerPaint)

        bitmap.compress(Bitmap.CompressFormat.PNG, 100, outputStream)
        bitmap.recycle()
    }

    private fun escapeHtml(raw: String): String =
        raw.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
}
