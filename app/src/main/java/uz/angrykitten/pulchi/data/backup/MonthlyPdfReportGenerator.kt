package uz.angrykitten.pulchi.data.backup

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import uz.angrykitten.pulchi.R
import uz.angrykitten.pulchi.data.fx.CurrencySnapshot
import uz.angrykitten.pulchi.ui.util.defaultNameRes
import uz.angrykitten.pulchi.domain.model.Category
import uz.angrykitten.pulchi.domain.model.Money
import uz.angrykitten.pulchi.domain.model.MoneyFormatter
import uz.angrykitten.pulchi.domain.model.Transaction
import uz.angrykitten.pulchi.domain.model.TransactionType
import uz.angrykitten.pulchi.ui.util.formatShortDate
import java.io.File
import java.io.FileOutputStream

object MonthlyPdfReportGenerator {

    fun generateMonthlyReport(
        context: Context,
        title: String,
        currencySymbol: String,
        transactions: List<Transaction>,
        categoriesById: Map<Long, Category>,
        /** Converts wallet-currency amounts to [currencySymbol]; null = amounts already in base. */
        fx: CurrencySnapshot? = null
    ): Uri {
        // Every figure in the report is labelled with the base symbol, so convert first.
        @Suppress("NAME_SHADOWING")
        val transactions = fx?.toBase(transactions) ?: transactions
        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = doc.startPage(pageInfo)
        val canvas: Canvas = page.canvas

        val titlePaint = Paint().apply {
            color = Color.rgb(20, 20, 32)
            textSize = 22f
            isFakeBoldText = true
        }
        val subtitlePaint = Paint().apply {
            color = Color.rgb(100, 100, 120)
            textSize = 12f
        }
        val headingPaint = Paint().apply {
            color = Color.rgb(103, 83, 224)
            textSize = 14f
            isFakeBoldText = true
        }
        val bodyPaint = Paint().apply {
            color = Color.rgb(32, 32, 42)
            textSize = 11.5f
        }
        val mutedPaint = Paint().apply {
            color = Color.rgb(110, 110, 125)
            textSize = 10.5f
        }

        var y = 52f
        canvas.drawText(context.getString(R.string.nav_pdf_title), 40f, y, titlePaint)
        y += 20f
        canvas.drawText(context.getString(R.string.nav_pdf_subtitle, title), 40f, y, subtitlePaint)
        y += 32f

        val incomeMinor = transactions.filter { it.type == TransactionType.INCOME }.sumOf { it.amountMinor }
        val expenseMinor = transactions.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amountMinor }
        val netMinor = incomeMinor - expenseMinor

        canvas.drawText(context.getString(R.string.nav_pdf_summary), 40f, y, headingPaint)
        y += 20f
        canvas.drawText(context.getString(R.string.nav_pdf_income, MoneyFormatter.format(Money(incomeMinor), currencySymbol)), 40f, y, bodyPaint)
        y += 18f
        canvas.drawText(context.getString(R.string.nav_pdf_expenses, MoneyFormatter.format(Money(expenseMinor), currencySymbol)), 40f, y, bodyPaint)
        y += 18f
        canvas.drawText(context.getString(R.string.nav_pdf_net, MoneyFormatter.format(Money(netMinor), currencySymbol, showPlus = true)), 40f, y, bodyPaint)
        y += 30f

        canvas.drawText(context.getString(R.string.nav_pdf_top_categories), 40f, y, headingPaint)
        y += 20f
        val topCategories = transactions
            .filter { it.type == TransactionType.EXPENSE }
            .groupBy { it.categoryId }
            .mapValues { (_, list) -> list.sumOf { it.amountMinor } }
            .entries
            .sortedByDescending { it.value }
            .take(8)

        for ((catId, totalMinor) in topCategories) {
            val catName = categoryLabel(context, categoriesById[catId]) ?: context.getString(R.string.nav_pdf_uncategorized)
            canvas.drawText(catName, 40f, y, bodyPaint)
            canvas.drawText(MoneyFormatter.format(Money(totalMinor), currencySymbol), 380f, y, bodyPaint)
            y += 18f
        }

        y += 16f
        canvas.drawText(context.getString(R.string.nav_pdf_recent), 40f, y, headingPaint)
        y += 20f
        for (tx in transactions.sortedByDescending { it.date }.take(18)) {
            if (y > 790f) break
            val catName = categoryLabel(context, categoriesById[tx.categoryId]) ?: context.getString(R.string.nav_pdf_item)
            val label = "${formatShortDate(tx.date)}  •  ${tx.note.ifBlank { catName }}"
            val amt = MoneyFormatter.format(tx.money, currencySymbol)
            canvas.drawText(label.take(54), 40f, y, mutedPaint)
            canvas.drawText(amt, 430f, y, bodyPaint)
            y += 16f
        }

        doc.finishPage(page)

        val dir = File(context.cacheDir, "reports").apply { mkdirs() }
        val outFile = File(dir, "pulchi-monthly-report.pdf")
        FileOutputStream(outFile).use { out -> doc.writeTo(out) }
        doc.close()

        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
    }

    /** Built-in categories print in the app language (same rule as the UI's displayName). */
    private fun categoryLabel(context: Context, category: Category?): String? {
        if (category == null) return null
        val res = if (category.isDefault) defaultNameRes(category.name) else null
        return res?.let { context.getString(it) } ?: category.name
    }
}
