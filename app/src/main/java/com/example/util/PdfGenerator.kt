package com.example.util

import android.app.Activity
import android.content.ClipData
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.graphics.*
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import androidx.core.content.FileProvider
import com.example.R
import com.example.data.local.*
import com.example.domain.PeriodFinancialReport
import com.example.domain.UnitConverter
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object PdfGenerator {

    private const val PAGE_WIDTH = 595 // A4 width in pt
    private const val PAGE_HEIGHT = 842 // A4 height in pt
    private const val MARGIN = 36f

    fun generateSalesInvoicePdf(
        context: Context,
        profile: StoreProfileEntity,
        invoice: SaleInvoiceEntity,
        items: List<SaleItemEntity>
    ): File {
        val file = outFile(context, "Invoice_${invoice.invoiceNumber}.pdf")
        val receiptW = if (profile.printerWidthMm >= 80) 400f else 340f
        val receiptH = measureKaryanaReceiptHeight(profile, invoice, items, receiptW)
        var doc: PdfDocument? = null
        try {
            doc = PdfDocument()
            val pageInfo = PdfDocument.PageInfo.Builder(receiptW.toInt(), receiptH.toInt(), 1).create()
            val page = doc.startPage(pageInfo)
            drawKaryanaReceiptCanvas(
                context = context,
                canvas = page.canvas,
                pageW = receiptW,
                pageH = receiptH,
                profile = profile,
                invoice = invoice,
                items = items
            )
            doc.finishPage(page)
            FileOutputStream(file).use { doc.writeTo(it) }
        } catch (_: Throwable) {
            val rows = items.map { item ->
                listOf(
                    item.productName,
                    "${UnitConverter.formatQuantity(item.quantitySold)} ${item.unitUsed}",
                    UnitConverter.formatMoney(item.unitPrice, profile.currency),
                    UnitConverter.formatMoney(item.lineTotal, profile.currency)
                )
            }
            val summary = buildList {
                add("Subtotal" to UnitConverter.formatMoney(invoice.subtotal, profile.currency))
                if (invoice.discountAmount > 0) add("Discount" to "-${UnitConverter.formatMoney(invoice.discountAmount, profile.currency)}")
                if (invoice.additionalCharges > 0) add("Extra Charges" to UnitConverter.formatMoney(invoice.additionalCharges, profile.currency))
                add("GRAND TOTAL" to UnitConverter.formatMoney(invoice.netTotal, profile.currency))
                add("Paid / Received" to UnitConverter.formatMoney(invoice.paidAmount, profile.currency))
                if (invoice.remainingBalance > 0) add("Balance Due" to UnitConverter.formatMoney(invoice.remainingBalance, profile.currency))
            }
            val dateText = formatWithPattern(invoice.saleDate, profile.printerDateTimeFormat)
            val custLine = if (invoice.customerPhone.isNotBlank()) "${invoice.customerName} (${invoice.customerPhone})" else invoice.customerName
            val sellerLine = invoice.createdBy.ifBlank { profile.adminName.ifBlank { "Owner" } }
            val warrantyText = if (invoice.hasWarranty) "YES (${invoice.warrantyMonths}M)" else "NO WARRANTY"
            val meta = buildList {
                add("Bill #: ${invoice.invoiceNumber}   |   Payment: ${invoice.paymentMode}")
                if (profile.printerShowDateTime) add("Date: $dateText")
                if (profile.printerShowCustomerName) add("Customer: $custLine")
                if (profile.printerShowSellerName) add("Seller: $sellerLine")
                if (profile.printerShowOwnerPhone && profile.ownerName.isNotBlank()) add("Owner: ${profile.ownerName}")
                if (profile.printerShowWarranty) add("Warranty: $warrantyText")
            }
            writeFallbackTextPdf(
                file = file,
                profile = profile,
                docTitle = "SALES RECEIPT",
                metaLines = meta,
                headers = listOf("Item", "Qty / Unit", "Rate", "Total"),
                rows = rows,
                summaryPairs = summary,
                footerNote = if (profile.printerShowFooter) profile.invoiceFooter else ""
            )
        } finally {
            runCatching { doc?.close() }
        }
        return file
    }

    fun generateSalesReceiptImage(
        context: Context,
        profile: StoreProfileEntity,
        invoice: SaleInvoiceEntity,
        items: List<SaleItemEntity>
    ): File {
        val dir = File(context.filesDir, "pdfs").apply { if (!exists()) mkdirs() }
        val file = File(dir, "Receipt_${invoice.invoiceNumber}.png")
        val logicalW = if (profile.printerWidthMm >= 80) 400f else 340f
        val logicalH = measureKaryanaReceiptHeight(profile, invoice, items, logicalW)
        val scale = 2.4f
        val bmp = Bitmap.createBitmap((logicalW * scale).toInt(), (logicalH * scale).toInt(), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.scale(scale, scale)
        drawKaryanaReceiptCanvas(
            context = context,
            canvas = canvas,
            pageW = logicalW,
            pageH = logicalH,
            profile = profile,
            invoice = invoice,
            items = items
        )
        FileOutputStream(file).use { out ->
            bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
            out.flush()
        }
        bmp.recycle()
        return file
    }

    private fun measureKaryanaReceiptHeight(
        profile: StoreProfileEntity,
        invoice: SaleInvoiceEntity,
        items: List<SaleItemEntity>,
        pageW: Float
    ): Float {
        var h = 36f // top + bottom outer padding
        if (profile.printerShowLogo) h += 68f
        h += 24f // store name
        if (profile.printerShowHeader && profile.invoiceHeader.isNotBlank()) h += 16f
        if (profile.printerShowAddress && (profile.address.isNotBlank() || profile.city.isNotBlank())) h += 16f
        if (profile.printerShowOwnerPhone && profile.phone.isNotBlank()) h += 16f
        h += 18f // top divider
        h += 18f // Bill # / CASH row
        if (profile.printerShowDateTime) h += 16f
        if (profile.printerShowCustomerName) {
            h += 16f
            if (invoice.customerPhone.isNotBlank()) h += 16f
        }
        if (profile.printerShowSellerName) h += 16f
        if (profile.printerShowOwnerPhone && profile.ownerName.isNotBlank()) h += 16f
        if (profile.printerShowWarranty) h += 16f
        h += 38f // Item | Total header + dividers
        h += items.size * 34f
        h += 16f // items divider
        h += 18f // subtotal
        if (invoice.discountAmount > 0.0) h += 16f
        if (invoice.additionalCharges > 0.0) h += 16f
        h += 24f // GRAND TOTAL
        h += 18f // Paid / Received
        if (invoice.remainingBalance > 0.0) h += 18f
        h += 18f // bottom divider
        if (profile.printerShowWarranty && invoice.hasWarranty && invoice.warrantyTerms.isNotBlank()) h += 34f
        if (profile.printerShowFooter && profile.invoiceFooter.isNotBlank()) h += 38f
        if (profile.printerShowBarcode) h += 64f
        val minW = if (pageW > 360f) 540f else 480f
        return h.coerceAtLeast(minW)
    }

    private fun drawKaryanaReceiptCanvas(
        context: Context,
        canvas: Canvas,
        pageW: Float,
        pageH: Float,
        profile: StoreProfileEntity,
        invoice: SaleInvoiceEntity,
        items: List<SaleItemEntity>
    ) {
        val emeraldColor = Color.parseColor("#0A5C36")
        val inkDark = Color.parseColor("#0F172A")
        val inkMuted = Color.parseColor("#475569")
        val borderLight = Color.parseColor("#CBD5E1")
        val dividerSoft = Color.parseColor("#94A3B8")

        // Crisp pure white paper background with subtle outer frame
        canvas.drawColor(Color.WHITE)
        val framePaint = Paint().apply {
            color = borderLight
            style = Paint.Style.STROKE
            strokeWidth = 1.2f
            isAntiAlias = true
        }
        canvas.drawRect(8f, 8f, pageW - 8f, pageH - 8f, framePaint)

        val padX = 22f
        val rightX = pageW - 22f
        val centerX = pageW / 2f
        val currency = profile.currency.ifBlank { "PKR" }

        val boldCenterPaint = Paint().apply {
            color = inkDark
            textSize = 15.5f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val mutedCenterPaint = Paint().apply {
            color = inkMuted
            textSize = 9.8f
            textAlign = Paint.Align.CENTER
            isAntiAlias = true
        }
        val metaLabelPaint = Paint().apply {
            color = inkMuted
            textSize = 10.2f
            textAlign = Paint.Align.LEFT
            isAntiAlias = true
        }
        val metaValPaint = Paint().apply {
            color = inkDark
            textSize = 10.2f
            textAlign = Paint.Align.RIGHT
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val metaValRegularPaint = Paint().apply {
            color = inkDark
            textSize = 10.2f
            textAlign = Paint.Align.RIGHT
            isAntiAlias = true
        }
        val boldLeftPaint = Paint().apply {
            color = inkDark
            textSize = 11f
            textAlign = Paint.Align.LEFT
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val boldRightPaint = Paint().apply {
            color = inkDark
            textSize = 11f
            textAlign = Paint.Align.RIGHT
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val grandLeftPaint = Paint().apply {
            color = inkDark
            textSize = 13.5f
            textAlign = Paint.Align.LEFT
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val grandRightPaint = Paint().apply {
            color = inkDark
            textSize = 13.5f
            textAlign = Paint.Align.RIGHT
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val darkRulePaint = Paint().apply {
            color = inkDark
            strokeWidth = 1.2f
        }
        val softRulePaint = Paint().apply {
            color = dividerSoft
            strokeWidth = 0.8f
        }

        var y = 24f

        // 1. Centered Circular Store Logo inside Emerald Ring
        if (profile.printerShowLogo) {
            val radius = 23f
            val cy = y + radius
            val circleBg = Paint().apply { color = Color.parseColor("#031738"); isAntiAlias = true }
            val ringPaint = Paint().apply { color = emeraldColor; style = Paint.Style.STROKE; strokeWidth = 1.8f; isAntiAlias = true }
            canvas.drawCircle(centerX, cy, radius, circleBg)
            loadLogoBitmap(context, profile.logoPath)?.let { logo ->
                val bmpSize = (radius * 1.82f).toInt().coerceAtLeast(24)
                val scaled = Bitmap.createScaledBitmap(logo, bmpSize, bmpSize, true)
                val saveCount = canvas.save()
                val clipPath = Path().apply { addCircle(centerX, cy, radius - 1.5f, Path.Direction.CW) }
                canvas.clipPath(clipPath)
                canvas.drawBitmap(scaled, centerX - bmpSize / 2f, cy - bmpSize / 2f, null)
                canvas.restoreToCount(saveCount)
            }
            canvas.drawCircle(centerX, cy, radius, ringPaint)
            y += (radius * 2f) + 16f
        }

        // 2. Store Name, Header, Address, Tel
        canvas.drawText(profile.storeName.ifBlank { "TASAWAR ELECTRIC STORE" }, centerX, y, boldCenterPaint)
        y += 16f
        if (profile.printerShowHeader && profile.invoiceHeader.isNotBlank()) {
            canvas.drawText(profile.invoiceHeader.take(56), centerX, y, mutedCenterPaint)
            y += 14f
        }
        if (profile.printerShowAddress && (profile.address.isNotBlank() || profile.city.isNotBlank())) {
            val addr = listOf(profile.address, profile.city).filter { it.isNotBlank() }.joinToString(", ")
            canvas.drawText(addr.take(58), centerX, y, mutedCenterPaint)
            y += 14f
        }
        if (profile.printerShowOwnerPhone && profile.phone.isNotBlank()) {
            canvas.drawText("Tel: ${profile.phone}", centerX, y, mutedCenterPaint)
            y += 14f
        }

        y += 4f
        canvas.drawLine(padX, y, rightX, y, darkRulePaint)
        y += 16f

        // 3. Bill # & Payment Mode Row
        canvas.drawText("Bill #: ${invoice.invoiceNumber}", padX, y, boldLeftPaint)
        canvas.drawText(invoice.paymentMode, rightX, y, boldRightPaint)
        y += 16f

        if (profile.printerShowDateTime) {
            canvas.drawText("Date:", padX, y, metaLabelPaint)
            canvas.drawText(formatWithPattern(invoice.saleDate, profile.printerDateTimeFormat), rightX, y, metaValRegularPaint)
            y += 15f
        }
        if (profile.printerShowCustomerName) {
            canvas.drawText("Customer:", padX, y, metaLabelPaint)
            canvas.drawText(invoice.customerName.ifBlank { "Walk-in Customer" }, rightX, y, metaValPaint)
            y += 15f
            if (invoice.customerPhone.isNotBlank()) {
                canvas.drawText("Phone:", padX, y, metaLabelPaint)
                canvas.drawText(invoice.customerPhone, rightX, y, metaValRegularPaint)
                y += 15f
            }
        }
        if (profile.printerShowSellerName) {
            val seller = invoice.createdBy.ifBlank { profile.adminName.ifBlank { "Owner" } }
            canvas.drawText("Seller:", padX, y, metaLabelPaint)
            canvas.drawText(seller, rightX, y, metaValRegularPaint)
            y += 15f
        }
        if (profile.printerShowOwnerPhone && profile.ownerName.isNotBlank()) {
            canvas.drawText("Owner:", padX, y, metaLabelPaint)
            canvas.drawText(profile.ownerName, rightX, y, metaValRegularPaint)
            y += 15f
        }
        if (profile.printerShowWarranty) {
            val warText = if (invoice.hasWarranty) {
                val exp = invoice.warrantyExpiryDate?.let { SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(it)) }
                when {
                    exp != null && invoice.warrantyMonths > 0 -> "YES • ${invoice.warrantyMonths}M (Till $exp)"
                    exp != null -> "YES (Till $exp)"
                    invoice.warrantyMonths > 0 -> "YES (${invoice.warrantyMonths} Months)"
                    else -> "YES (Covered)"
                }
            } else {
                "NO Warranty"
            }
            val warPaint = Paint(if (invoice.hasWarranty) metaValPaint else metaValRegularPaint).apply {
                color = if (invoice.hasWarranty) emeraldColor else inkMuted
            }
            canvas.drawText("Warranty:", padX, y, metaLabelPaint)
            canvas.drawText(warText, rightX, y, warPaint)
            y += 15f
        }

        // 4. Item | Total Header
        canvas.drawLine(padX, y, rightX, y, darkRulePaint)
        y += 15f
        canvas.drawText("Item", padX, y, boldLeftPaint)
        canvas.drawText("Total", rightX, y, boldRightPaint)
        y += 8f
        canvas.drawLine(padX, y, rightX, y, softRulePaint)
        y += 15f

        // 5. Line Items (Bold item name, indented qty x rate left + bold amount right)
        val itemSubPaint = Paint().apply { color = inkMuted; textSize = 9.8f; isAntiAlias = true }
        items.forEach { item ->
            val title = if (profile.printerShowItemSku && item.sku.isNotBlank()) {
                "${item.productName} (${item.sku})"
            } else item.productName
            canvas.drawText(title.take(44), padX, y, boldLeftPaint)
            y += 14f
            val rateLine = "  ${UnitConverter.formatQuantity(item.quantitySold)} ${item.unitUsed} x ${UnitConverter.formatMoney(item.unitPrice, currency)}"
            canvas.drawText(rateLine, padX, y, itemSubPaint)
            canvas.drawText(UnitConverter.formatMoney(item.lineTotal, currency), rightX, y, boldRightPaint)
            y += 18f
        }

        canvas.drawLine(padX, y - 4f, rightX, y - 4f, softRulePaint)
        y += 12f

        // 6. Totals Section
        canvas.drawText("Subtotal:", padX, y, metaLabelPaint)
        canvas.drawText(UnitConverter.formatMoney(invoice.subtotal, currency), rightX, y, metaValRegularPaint)
        y += 15f
        if (invoice.discountAmount > 0.0) {
            canvas.drawText("Discount:", padX, y, metaLabelPaint)
            canvas.drawText("-${UnitConverter.formatMoney(invoice.discountAmount, currency)}", rightX, y, metaValRegularPaint)
            y += 15f
        }
        if (invoice.additionalCharges > 0.0) {
            canvas.drawText("Extra Charges:", padX, y, metaLabelPaint)
            canvas.drawText(UnitConverter.formatMoney(invoice.additionalCharges, currency), rightX, y, metaValRegularPaint)
            y += 15f
        }
        canvas.drawText("GRAND TOTAL:", padX, y + 2f, grandLeftPaint)
        canvas.drawText(UnitConverter.formatMoney(invoice.netTotal, currency), rightX, y + 2f, grandRightPaint)
        y += 20f
        canvas.drawText("Paid / Received:", padX, y, metaLabelPaint)
        canvas.drawText(UnitConverter.formatMoney(invoice.paidAmount, currency), rightX, y, metaValRegularPaint)
        y += 16f
        if (invoice.remainingBalance > 0.0) {
            val duePaint = Paint(metaValPaint).apply { color = Color.parseColor("#B45309") }
            canvas.drawText("Balance Due:", padX, y, metaLabelPaint)
            canvas.drawText(UnitConverter.formatMoney(invoice.remainingBalance, currency), rightX, y, duePaint)
            y += 16f
        }

        canvas.drawLine(padX, y, rightX, y, darkRulePaint)
        y += 14f

        // 7. Warranty Note pill + Footer + Barcode
        if (profile.printerShowWarranty && invoice.hasWarranty && invoice.warrantyTerms.isNotBlank()) {
            val boxBg = Paint().apply { color = Color.parseColor("#ECFDF5") }
            val boxTxt = Paint().apply { color = emeraldColor; textSize = 9.2f; textAlign = Paint.Align.CENTER; isAntiAlias = true }
            canvas.drawRoundRect(RectF(padX, y - 4f, rightX, y + 16f), 6f, 6f, boxBg)
            canvas.drawText("Warranty: ${invoice.warrantyTerms.take(50)}", centerX, y + 9f, boxTxt)
            y += 28f
        }

        if (profile.printerShowFooter && profile.invoiceFooter.isNotBlank()) {
            val footerPaint = Paint().apply { color = inkMuted; textSize = 9.8f; textAlign = Paint.Align.CENTER; isAntiAlias = true }
            val footerLines = profile.invoiceFooter.chunked(48).take(2)
            footerLines.forEach { fl ->
                canvas.drawText(fl, centerX, y + 6f, footerPaint)
                y += 13f
            }
            y += 4f
        }

        if (profile.printerShowBarcode) {
            val bcW = (pageW - 84f).toInt().coerceAtLeast(160)
            val barcodeBmp = BarcodeHelper.createBarcodeBitmap(invoice.invoiceNumber, bcW, 38)
            canvas.drawBitmap(barcodeBmp, centerX - bcW / 2f, y, null)
            y += 48f
            val codePaint = Paint().apply { color = inkDark; textSize = 8.8f; textAlign = Paint.Align.CENTER; isAntiAlias = true }
            canvas.drawText(invoice.invoiceNumber, centerX, y, codePaint)
        }
    }

    fun generatePurchaseInvoicePdf(
        context: Context,
        profile: StoreProfileEntity,
        invoice: PurchaseInvoiceEntity,
        items: List<PurchaseItemEntity>
    ): File {
        val rows = items.map { item ->
            listOf(
                item.productName,
                "${UnitConverter.formatQuantity(item.quantityPurchased)} ${item.unitUsed}",
                UnitConverter.formatMoney(item.unitCost, profile.currency),
                UnitConverter.formatMoney(item.lineTotal, profile.currency)
            )
        }
        val summary = listOf(
            "Subtotal" to UnitConverter.formatMoney(invoice.subtotal, profile.currency),
            "Discount" to "-${UnitConverter.formatMoney(invoice.discountAmount, profile.currency)}",
            "Extra Expenses" to UnitConverter.formatMoney(invoice.additionalExpenses, profile.currency),
            "Tax" to UnitConverter.formatMoney(invoice.taxAmount, profile.currency),
            "TOTAL PURCHASE" to UnitConverter.formatMoney(invoice.netTotal, profile.currency),
            "Paid" to UnitConverter.formatMoney(invoice.paidAmount, profile.currency),
            "Balance" to UnitConverter.formatMoney(invoice.remainingBalance, profile.currency)
        )
        return renderTablePdf(
            context = context,
            fileName = "Purchase_${invoice.invoiceNumber}.pdf",
            profile = profile,
            docTitle = "PURCHASE INVOICE",
            metaLines = listOf(
                "Bill #: ${invoice.invoiceNumber}",
                "Date: ${formatDate(invoice.purchaseDate)}",
                "Supplier: ${invoice.supplierName}",
                "Mode: ${invoice.paymentMode}"
            ),
            headers = listOf("Product", "Qty / Unit", "Cost", "Total"),
            colWeights = listOf(0.42f, 0.20f, 0.18f, 0.20f),
            rows = rows,
            summaryPairs = summary,
            footerNote = profile.invoiceFooter
        )
    }

    fun generateCustomerStatementPdf(
        context: Context,
        profile: StoreProfileEntity,
        customer: CustomerEntity,
        entries: List<LedgerEntryEntity>
    ): File {
        val rows = entries.map { e ->
            listOf(
                formatDateShort(e.date),
                "${e.entryType} (${e.referenceNumber})",
                if (e.debit > 0) UnitConverter.formatMoney(e.debit, profile.currency) else "-",
                if (e.credit > 0) UnitConverter.formatMoney(e.credit, profile.currency) else "-",
                UnitConverter.formatMoney(e.balanceAfter, profile.currency)
            )
        }
        return renderTablePdf(
            context = context,
            fileName = "Customer_Statement_${customer.name.replace(" ", "_")}.pdf",
            profile = profile,
            docTitle = "CUSTOMER LEDGER STATEMENT",
            metaLines = listOf(
                "Customer: ${customer.name}",
                "Phone: ${customer.phone} | City: ${customer.city}",
                "Address: ${customer.address}",
                "Generated: ${formatDate(System.currentTimeMillis())}"
            ),
            headers = listOf("Date", "Particulars", "Debit", "Credit", "Balance"),
            colWeights = listOf(0.14f, 0.34f, 0.17f, 0.17f, 0.18f),
            rows = rows,
            summaryPairs = listOf(
                "Total Purchases" to UnitConverter.formatMoney(customer.totalPurchases, profile.currency),
                "Current Outstanding" to UnitConverter.formatMoney(customer.currentBalance, profile.currency)
            ),
            footerNote = profile.invoiceFooter
        )
    }

    fun generateSupplierStatementPdf(
        context: Context,
        profile: StoreProfileEntity,
        supplier: SupplierEntity,
        entries: List<LedgerEntryEntity>
    ): File {
        val rows = entries.map { e ->
            listOf(
                formatDateShort(e.date),
                "${e.entryType} (${e.referenceNumber})",
                if (e.debit > 0) UnitConverter.formatMoney(e.debit, profile.currency) else "-",
                if (e.credit > 0) UnitConverter.formatMoney(e.credit, profile.currency) else "-",
                UnitConverter.formatMoney(e.balanceAfter, profile.currency)
            )
        }
        return renderTablePdf(
            context = context,
            fileName = "Supplier_Statement_${supplier.name.replace(" ", "_")}.pdf",
            profile = profile,
            docTitle = "SUPPLIER LEDGER STATEMENT",
            metaLines = listOf(
                "Supplier: ${supplier.name} (${supplier.company})",
                "Phone: ${supplier.phone}",
                "Address: ${supplier.address}",
                "Generated: ${formatDate(System.currentTimeMillis())}"
            ),
            headers = listOf("Date", "Particulars", "Paid", "Bill", "Payable"),
            colWeights = listOf(0.14f, 0.34f, 0.17f, 0.17f, 0.18f),
            rows = rows,
            summaryPairs = listOf(
                "Total Supplied" to UnitConverter.formatMoney(supplier.totalSupplied, profile.currency),
                "Remaining Payable" to UnitConverter.formatMoney(supplier.currentBalance, profile.currency)
            ),
            footerNote = profile.invoiceFooter
        )
    }

    fun generateFinancialReportPdf(
        context: Context,
        profile: StoreProfileEntity,
        reportTitle: String,
        report: PeriodFinancialReport
    ): File {
        val rows = listOf(
            listOf("Gross Sales", UnitConverter.formatMoney(report.grossSales, profile.currency)),
            listOf("Less: Sales Returns", UnitConverter.formatMoney(report.salesReturns, profile.currency)),
            listOf("Net Sales Revenue", UnitConverter.formatMoney(report.netSales, profile.currency)),
            listOf("Less: Cost of Goods Sold (COGS)", UnitConverter.formatMoney(report.costOfGoodsSold, profile.currency)),
            listOf("GROSS PROFIT", UnitConverter.formatMoney(report.grossProfit, profile.currency)),
            listOf("Less: Operating Expenses", UnitConverter.formatMoney(report.operatingExpenses, profile.currency)),
            listOf("NET PROFIT / LOSS", UnitConverter.formatMoney(report.netProfit, profile.currency)),
            listOf("Inventory Purchases (Asset)", UnitConverter.formatMoney(report.totalPurchases, profile.currency)),
            listOf("Cash Received (Sales + Collections)", UnitConverter.formatMoney(report.cashReceivedFromSales + report.customerCollections, profile.currency)),
            listOf("Cash Paid (Purchases + Suppliers + Exp + Ref)", UnitConverter.formatMoney(report.cashPaidForPurchases + report.supplierPayments + report.cashExpenses + report.cashRefunds, profile.currency)),
            listOf("NET CASH FLOW", UnitConverter.formatMoney(report.netCashFlow, profile.currency)),
            listOf("Closing Stock Purchase Value", UnitConverter.formatMoney(report.closingStockPurchaseValue, profile.currency)),
            listOf("Closing Stock Selling Value", UnitConverter.formatMoney(report.closingStockSellingValue, profile.currency)),
            listOf("Customer Outstanding", UnitConverter.formatMoney(report.customerOutstanding, profile.currency)),
            listOf("Supplier Outstanding", UnitConverter.formatMoney(report.supplierOutstanding, profile.currency))
        )
        return renderTablePdf(
            context = context,
            fileName = "${reportTitle.replace(" ", "_")}_${System.currentTimeMillis() % 10000}.pdf",
            profile = profile,
            docTitle = reportTitle.uppercase(),
            metaLines = listOf(
                "Period: ${formatDateShort(report.startMillis)} to ${formatDateShort(report.endMillis)}",
                "Generated: ${formatDate(System.currentTimeMillis())}"
            ),
            headers = listOf("Accounting Line Item", "Amount"),
            colWeights = listOf(0.68f, 0.32f),
            rows = rows,
            summaryPairs = listOf("Net Profit" to UnitConverter.formatMoney(report.netProfit, profile.currency)),
            footerNote = "Accurate P&L & Cash Flow Report — ${profile.storeName}"
        )
    }

    fun generateSalesListPdf(
        context: Context,
        profile: StoreProfileEntity,
        title: String,
        sales: List<SaleInvoiceEntity>
    ): File {
        val rows = sales.map {
            listOf(
                it.invoiceNumber,
                formatDateShort(it.saleDate),
                it.customerName,
                UnitConverter.formatMoney(it.netTotal, profile.currency),
                UnitConverter.formatMoney(it.grossProfit, profile.currency)
            )
        }
        return renderTablePdf(
            context = context,
            fileName = "${title.replace(" ", "_")}.pdf",
            profile = profile,
            docTitle = title.uppercase(),
            metaLines = listOf("Total Invoices: ${sales.size}", "Generated: ${formatDate(System.currentTimeMillis())}"),
            headers = listOf("Invoice #", "Date", "Customer", "Total", "Profit"),
            colWeights = listOf(0.22f, 0.14f, 0.28f, 0.18f, 0.18f),
            rows = rows,
            summaryPairs = listOf(
                "Total Sales" to UnitConverter.formatMoney(sales.sumOf { it.netTotal }, profile.currency),
                "Total Gross Profit" to UnitConverter.formatMoney(sales.sumOf { it.grossProfit }, profile.currency)
            ),
            footerNote = profile.invoiceFooter
        )
    }

    fun generateExpensesPdf(
        context: Context,
        profile: StoreProfileEntity,
        expenses: List<ExpenseEntity>
    ): File {
        val rows = expenses.map {
            listOf(
                formatDateShort(it.date),
                it.category,
                it.title,
                it.paymentMethod,
                UnitConverter.formatMoney(it.amount, profile.currency)
            )
        }
        return renderTablePdf(
            context = context,
            fileName = "Expenses_Report.pdf",
            profile = profile,
            docTitle = "OPERATING EXPENSES REPORT",
            metaLines = listOf("Total Entries: ${expenses.size}", "Generated: ${formatDate(System.currentTimeMillis())}"),
            headers = listOf("Date", "Category", "Title", "Mode", "Amount"),
            colWeights = listOf(0.14f, 0.22f, 0.30f, 0.14f, 0.20f),
            rows = rows,
            summaryPairs = listOf("Total Expenses" to UnitConverter.formatMoney(expenses.sumOf { it.amount }, profile.currency)),
            footerNote = profile.invoiceFooter
        )
    }

    fun generateInventoryValuationPdf(
        context: Context,
        profile: StoreProfileEntity,
        products: List<ProductEntity>
    ): File {
        val pricedOrStocked = products.filter { it.currentStock > 0.0 || it.retailSellingPrice > 0.0 || it.purchasePrice > 0.0 }
        val target = pricedOrStocked.ifEmpty { products }
        val rows = target.map { p ->
            val cost = if (p.averagePurchaseCost > 0) p.averagePurchaseCost else p.purchasePrice
            val valCost = p.currentStock * cost
            listOf(
                p.name,
                p.categoryName,
                "${UnitConverter.formatQuantity(p.currentStock)} ${p.baseUnit}",
                UnitConverter.formatMoney(cost, profile.currency),
                UnitConverter.formatMoney(valCost, profile.currency)
            )
        }
        val totalCostVal = target.sumOf {
            val c = if (it.averagePurchaseCost > 0) it.averagePurchaseCost else it.purchasePrice
            it.currentStock * c
        }
        val totalSellVal = target.sumOf {
            it.currentStock * UnitConverter.sellingPriceForUnit(it, it.baseUnit)
        }
        return renderTablePdf(
            context = context,
            fileName = "Inventory_Valuation.pdf",
            profile = profile,
            docTitle = "INVENTORY & STOCK VALUATION",
            metaLines = listOf("Items Listed: ${target.size}", "Generated: ${formatDate(System.currentTimeMillis())}"),
            headers = listOf("Product", "Category", "Stock", "Avg Cost", "Stock Value"),
            colWeights = listOf(0.28f, 0.22f, 0.16f, 0.16f, 0.18f),
            rows = rows,
            summaryPairs = listOf(
                "Total Purchase Value" to UnitConverter.formatMoney(totalCostVal, profile.currency),
                "Total Selling Value" to UnitConverter.formatMoney(totalSellVal, profile.currency)
            ),
            footerNote = profile.invoiceFooter
        )
    }

    fun generateBarcodeLabelPdf(
        context: Context,
        profile: StoreProfileEntity,
        product: ProductEntity
    ): File {
        val file = outFile(context, "Label_${product.sku.ifBlank { product.id.toString() }}.pdf")
        val priceText = UnitConverter.formatMoney(UnitConverter.sellingPriceForUnit(product, product.baseUnit), profile.currency) + " / ${product.baseUnit}"
        var doc: PdfDocument? = null
        try {
            doc = PdfDocument()
            val pageInfo = PdfDocument.PageInfo.Builder(300, 180, 1).create()
            val page = doc.startPage(pageInfo)
            val canvas = page.canvas
            canvas.drawColor(Color.WHITE)

            val titlePaint = Paint().apply {
                color = Color.BLACK
                textSize = 11f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val subPaint = Paint().apply {
                color = Color.DKGRAY
                textSize = 9f
                isAntiAlias = true
            }
            val pricePaint = Paint().apply {
                color = Color.BLACK
                textSize = 14f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }

            canvas.drawText(profile.storeName.take(32), 14f, 20f, subPaint)
            canvas.drawText(product.name.take(30), 14f, 38f, titlePaint)
            canvas.drawText(priceText, 14f, 58f, pricePaint)

            val barcodeBmp = BarcodeHelper.createBarcodeBitmap(product.barcode.ifBlank { product.sku }, 272, 84)
            canvas.drawBitmap(barcodeBmp, 14f, 70f, null)
            canvas.drawText("SKU: ${product.sku}", 14f, 168f, subPaint)

            doc.finishPage(page)
            FileOutputStream(file).use { doc.writeTo(it) }
        } catch (_: Throwable) {
            writeFallbackTextPdf(
                file = file,
                profile = profile,
                docTitle = "PRODUCT BARCODE LABEL",
                metaLines = listOf(
                    "Product: ${product.name}",
                    "Price: $priceText",
                    "Barcode: ${product.barcode.ifBlank { product.sku }}",
                    "SKU: ${product.sku}"
                ),
                headers = listOf("Field", "Value"),
                rows = listOf(
                    listOf("Category", product.categoryName),
                    listOf("Unit", product.baseUnit)
                ),
                summaryPairs = listOf("Retail Price" to priceText),
                footerNote = profile.invoiceFooter
            )
        } finally {
            runCatching { doc?.close() }
        }
        return file
    }

    private fun renderTablePdf(
        context: Context,
        fileName: String,
        profile: StoreProfileEntity,
        docTitle: String,
        metaLines: List<String>,
        headers: List<String>,
        colWeights: List<Float>,
        rows: List<List<String>>,
        summaryPairs: List<Pair<String, String>>,
        footerNote: String
    ): File {
        val file = outFile(context, fileName)
        var doc: PdfDocument? = null
        try {
            doc = PdfDocument()
            val usableW = PAGE_WIDTH - MARGIN * 2

            val navyPaint = Paint().apply { color = Color.parseColor("#0A1628") }
            val yellowPaint = Paint().apply { color = Color.parseColor("#FFD600") }
            val headerTextPaint = Paint().apply {
                color = Color.WHITE
                textSize = 16f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val subHeaderPaint = Paint().apply {
                color = Color.parseColor("#E2E8F0")
                textSize = 9.5f
                isAntiAlias = true
            }
            val titlePaint = Paint().apply {
                color = Color.parseColor("#0A1628")
                textSize = 13f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val bodyPaint = Paint().apply {
                color = Color.parseColor("#1E293B")
                textSize = 9.5f
                isAntiAlias = true
            }
            val boldBodyPaint = Paint().apply {
                color = Color.parseColor("#0A1628")
                textSize = 10f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val linePaint = Paint().apply {
                color = Color.parseColor("#CBD5E1")
                strokeWidth = 0.8f
            }
            val tableHeaderBg = Paint().apply { color = Color.parseColor("#152946") }
            val tableHeaderTxt = Paint().apply {
                color = Color.WHITE
                textSize = 9.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }

            var pageNum = 1
            var page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
            var canvas = page.canvas

            fun drawPageHeader(): Float {
                canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 88f, navyPaint)
                canvas.drawRect(0f, 88f, PAGE_WIDTH.toFloat(), 92f, yellowPaint)

                loadLogoBitmap(context, profile.logoPath)?.let { logo ->
                    val scaled = Bitmap.createScaledBitmap(logo, 52, 52, true)
                    canvas.drawBitmap(scaled, MARGIN, 18f, null)
                }
                val textX = MARGIN + 64f
                canvas.drawText(profile.storeName, textX, 34f, headerTextPaint)
                val contactLine = listOfNotNull(
                    profile.ownerName.takeIf { it.isNotBlank() }?.let { "Owner: $it" },
                    profile.phone.takeIf { it.isNotBlank() }?.let { "Ph: $it" },
                    profile.city.takeIf { it.isNotBlank() }
                ).joinToString("  |  ")
                if (contactLine.isNotBlank()) canvas.drawText(contactLine, textX, 52f, subHeaderPaint)
                if (profile.address.isNotBlank()) canvas.drawText(profile.address, textX, 66f, subHeaderPaint)
                if (profile.invoiceHeader.isNotBlank()) canvas.drawText(profile.invoiceHeader, textX, 80f, subHeaderPaint)

                var y = 114f
                canvas.drawText(docTitle, MARGIN, y, titlePaint)
                y += 16f
                metaLines.forEach { m ->
                    canvas.drawText(m, MARGIN, y, bodyPaint)
                    y += 13f
                }
                return y + 8f
            }

            fun drawTableHeader(startY: Float): Float {
                canvas.drawRect(MARGIN, startY, PAGE_WIDTH - MARGIN, startY + 22f, tableHeaderBg)
                var x = MARGIN + 6f
                headers.forEachIndexed { idx, h ->
                    canvas.drawText(h, x, startY + 15f, tableHeaderTxt)
                    x += usableW * colWeights[idx]
                }
                return startY + 24f
            }

            var y = drawPageHeader()
            y = drawTableHeader(y)

            for (row in rows) {
                if (y > PAGE_HEIGHT - 120f) {
                    doc.finishPage(page)
                    pageNum++
                    page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
                    canvas = page.canvas
                    y = drawTableHeader(36f)
                }
                var x = MARGIN + 6f
                row.forEachIndexed { idx, cell ->
                    val maxChars = ((usableW * colWeights[idx]) / 5.2f).toInt().coerceAtLeast(8)
                    val text = if (cell.length > maxChars) cell.take(maxChars - 1) + "…" else cell
                    canvas.drawText(text, x, y + 12f, bodyPaint)
                    x += usableW * colWeights[idx]
                }
                canvas.drawLine(MARGIN, y + 18f, PAGE_WIDTH - MARGIN, y + 18f, linePaint)
                y += 20f
            }

            y += 12f
            if (y > PAGE_HEIGHT - 100f) {
                doc.finishPage(page)
                pageNum++
                page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
                canvas = page.canvas
                y = 48f
            }
            summaryPairs.forEach { (k, v) ->
                canvas.drawText(k, MARGIN + usableW * 0.45f, y, boldBodyPaint)
                canvas.drawText(v, MARGIN + usableW * 0.74f, y, boldBodyPaint)
                y += 16f
            }

            if (footerNote.isNotBlank()) {
                canvas.drawLine(MARGIN, PAGE_HEIGHT - 44f, PAGE_WIDTH - MARGIN, PAGE_HEIGHT - 44f, linePaint)
                canvas.drawText(footerNote.take(90), MARGIN, PAGE_HEIGHT - 28f, bodyPaint)
            }

            doc.finishPage(page)
            FileOutputStream(file).use { doc.writeTo(it) }
        } catch (_: Throwable) {
            writeFallbackTextPdf(
                file = file,
                profile = profile,
                docTitle = docTitle,
                metaLines = metaLines,
                headers = headers,
                rows = rows,
                summaryPairs = summaryPairs,
                footerNote = footerNote
            )
        } finally {
            runCatching { doc?.close() }
        }
        return file
    }

    private fun writeFallbackTextPdf(
        file: File,
        profile: StoreProfileEntity,
        docTitle: String,
        metaLines: List<String>,
        headers: List<String>,
        rows: List<List<String>>,
        summaryPairs: List<Pair<String, String>>,
        footerNote: String
    ) {
        val lines = buildList {
            add(profile.storeName)
            val contactLine = listOfNotNull(
                profile.ownerName.takeIf { it.isNotBlank() }?.let { "Owner: $it" },
                profile.phone.takeIf { it.isNotBlank() }?.let { "Ph: $it" },
                profile.city.takeIf { it.isNotBlank() }
            ).joinToString(" | ")
            if (contactLine.isNotBlank()) add(contactLine)
            if (profile.address.isNotBlank()) add(profile.address)
            add("------------------------------------------------------------")
            add(docTitle)
            metaLines.forEach { add(it) }
            add("------------------------------------------------------------")
            if (headers.isNotEmpty()) {
                add(headers.joinToString(" | "))
                add("------------------------------------------------------------")
            }
            rows.forEach { r -> add(r.joinToString(" | ")) }
            if (summaryPairs.isNotEmpty()) {
                add("------------------------------------------------------------")
                summaryPairs.forEach { (k, v) -> add("$k: $v") }
            }
            if (footerNote.isNotBlank()) {
                add("------------------------------------------------------------")
                add(footerNote)
            }
        }

        val linesPerPage = 48
        val pageChunks = lines.chunked(linesPerPage).ifEmpty { listOf(listOf(docTitle)) }

        fun escapePdfText(s: String): String {
            val ascii = buildString {
                for (ch in s) {
                    if (ch.code in 32..126) append(ch) else append(' ')
                }
            }
            return ascii
                .replace("\\", "\\\\")
                .replace("(", "\\(")
                .replace(")", "\\)")
        }

        // Objects:
        // 1: Catalog
        // 2: Pages
        // 3: Font (Helvetica)
        // 4..(3 + 2*N): for each page i (0..N-1), Page obj = 4 + 2*i, Content obj = 5 + 2*i
        val objects = mutableListOf<String>()
        val pageObjIds = pageChunks.indices.map { 4 + it * 2 }

        objects.add("1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n")
        objects.add("2 0 obj\n<< /Type /Pages /Kids [${pageObjIds.joinToString(" ") { "$it 0 R" }}] /Count ${pageChunks.size} >>\nendobj\n")
        objects.add("3 0 obj\n<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>\nendobj\n")

        pageChunks.forEachIndexed { idx, chunk ->
            val pageId = 4 + idx * 2
            val contentId = 5 + idx * 2
            val streamText = buildString {
                append("BT\n/F1 10 Tf\n36 800 Td\n15 TL\n")
                chunk.forEachIndexed { lineIdx, line ->
                    if (lineIdx == 0) {
                        append("(${escapePdfText(line)}) Tj\n")
                    } else {
                        append("T* (${escapePdfText(line)}) Tj\n")
                    }
                }
                append("ET\n")
            }
            val streamBytes = streamText.toByteArray(Charsets.US_ASCII)
            objects.add(
                "$pageId 0 obj\n<< /Type /Page /Parent 2 0 R /MediaBox [0 0 $PAGE_WIDTH $PAGE_HEIGHT] " +
                    "/Resources << /Font << /F1 3 0 R >> >> /Contents $contentId 0 R >>\nendobj\n"
            )
            objects.add(
                "$contentId 0 obj\n<< /Length ${streamBytes.size} >>\nstream\n$streamText\nendstream\nendobj\n"
            )
        }

        val sb = StringBuilder("%PDF-1.4\n")
        val offsets = mutableListOf(0)
        objects.forEach { obj ->
            offsets.add(sb.length)
            sb.append(obj)
        }
        val xrefStart = sb.length
        sb.append("xref\n0 ${objects.size + 1}\n")
        sb.append("0000000000 65535 f \n")
        for (i in 1..objects.size) {
            sb.append(String.format(Locale.US, "%010d 00000 n \n", offsets[i]))
        }
        sb.append("trailer\n<< /Size ${objects.size + 1} /Root 1 0 R >>\n")
        sb.append("startxref\n$xrefStart\n%%EOF\n")

        FileOutputStream(file).use { it.write(sb.toString().toByteArray(Charsets.US_ASCII)) }
    }

    private fun outFile(context: Context, name: String): File {
        val dir = File(context.filesDir, "pdfs").apply { if (!exists()) mkdirs() }
        return File(dir, name)
    }

    private fun loadLogoBitmap(context: Context, path: String): Bitmap? {
        return try {
            val raw = if (path.isNotBlank() && File(path).exists()) {
                val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
                BitmapFactory.decodeFile(path, opts) ?: BitmapFactory.decodeFile(path)
            } else {
                val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
                BitmapFactory.decodeResource(context.resources, R.drawable.ic_electric_store_icon, opts)
            }
            raw?.let { bmp ->
                if (bmp.width > 160 || bmp.height > 160) {
                    Bitmap.createScaledBitmap(bmp, 128, 128, true).also {
                        if (it != bmp) bmp.recycle()
                    }
                } else bmp
            }
        } catch (_: Throwable) {
            null
        }
    }

    fun tailContextActivity(context: Context?): Activity? {
        var ctx = context
        while (ctx is ContextWrapper) {
            if (ctx is Activity) return ctx
            ctx = ctx.baseContext
        }
        return null
    }

    fun getShareableUri(context: Context, file: File): Uri {
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    fun buildSalesBillText(
        profile: StoreProfileEntity,
        invoice: SaleInvoiceEntity,
        items: List<SaleItemEntity>
    ): String = buildString {
        appendLine("*${profile.storeName}*")
        if (profile.printerShowHeader && profile.invoiceHeader.isNotBlank()) appendLine(profile.invoiceHeader)
        if (profile.printerShowAddress && profile.address.isNotBlank()) appendLine("${profile.address} ${profile.city}".trim())
        if (profile.printerShowOwnerPhone && profile.phone.isNotBlank()) appendLine("Tel: ${profile.phone}")
        appendLine("--------------------------------")
        appendLine("Bill #: ${invoice.invoiceNumber} (${invoice.paymentMode})")
        if (profile.printerShowDateTime) appendLine("Date: ${formatWithPattern(invoice.saleDate, profile.printerDateTimeFormat)}")
        if (profile.printerShowCustomerName) {
            appendLine("Customer: ${invoice.customerName}")
            if (invoice.customerPhone.isNotBlank()) appendLine("Phone: ${invoice.customerPhone}")
        }
        if (profile.printerShowSellerName) {
            appendLine("Seller: ${invoice.createdBy.ifBlank { profile.adminName.ifBlank { "Owner" } }}")
        }
        if (profile.printerShowOwnerPhone && profile.ownerName.isNotBlank()) {
            appendLine("Owner: ${profile.ownerName}")
        }
        if (profile.printerShowWarranty) {
            val war = if (invoice.hasWarranty) {
                val exp = invoice.warrantyExpiryDate?.let { SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(it)) }
                buildString {
                    append("YES")
                    if (invoice.warrantyMonths > 0) append(" (${invoice.warrantyMonths}M)")
                    if (exp != null) append(" till $exp")
                }
            } else "NO"
            appendLine("Warranty: $war")
        }
        appendLine("--------------------------------")
        items.forEach { item ->
            appendLine(
                "*${item.productName}*\n${UnitConverter.formatQuantity(item.quantitySold)} ${item.unitUsed} x ${UnitConverter.formatMoney(item.unitPrice, profile.currency)} = ${UnitConverter.formatMoney(item.lineTotal, profile.currency)}"
            )
        }
        appendLine("--------------------------------")
        appendLine("Subtotal: ${UnitConverter.formatMoney(invoice.subtotal, profile.currency)}")
        if (invoice.discountAmount > 0) appendLine("Discount: -${UnitConverter.formatMoney(invoice.discountAmount, profile.currency)}")
        if (invoice.additionalCharges > 0) appendLine("Charges: ${UnitConverter.formatMoney(invoice.additionalCharges, profile.currency)}")
        appendLine("*GRAND TOTAL: ${UnitConverter.formatMoney(invoice.netTotal, profile.currency)}*")
        appendLine("Paid / Received: ${UnitConverter.formatMoney(invoice.paidAmount, profile.currency)}")
        if (invoice.remainingBalance > 0) appendLine("Balance Due: ${UnitConverter.formatMoney(invoice.remainingBalance, profile.currency)}")
        if (profile.printerShowWarranty && invoice.hasWarranty && invoice.warrantyTerms.isNotBlank()) {
            appendLine("Warranty Note: ${invoice.warrantyTerms}")
        }
        if (profile.printerShowFooter && profile.invoiceFooter.isNotBlank()) {
            appendLine("--------------------------------")
            appendLine(profile.invoiceFooter)
        }
    }

    fun buildShareFileIntent(
        context: Context,
        file: File,
        mimeType: String = "application/pdf",
        targetPackage: String? = null,
        summaryText: String? = null
    ): Intent {
        val uri = getShareableUri(context, file)
        return Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, file.nameWithoutExtension)
            if (!summaryText.isNullOrBlank()) {
                putExtra(Intent.EXTRA_TEXT, summaryText)
            }
            clipData = ClipData.newRawUri(file.name, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (!targetPackage.isNullOrBlank()) setPackage(targetPackage)
        }
    }

    fun shareFile(
        context: Context,
        file: File,
        mimeType: String = "application/pdf",
        targetPackage: String? = null,
        summaryText: String? = null
    ): Result<Unit> = runCatching {
        val launchCtx = tailContextActivity(context) ?: context.applicationContext
        val intent = buildShareFileIntent(context, file, mimeType, targetPackage, summaryText)
        if (targetPackage != null) {
            val directOk = runCatching {
                launchCtx.startActivity(intent)
                true
            }.getOrDefault(false)
            if (directOk) return@runCatching
        }
        val chooserBase = buildShareFileIntent(context, file, mimeType, null, summaryText)
        val chooser = Intent.createChooser(chooserBase, "Share ${file.name}").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        launchCtx.startActivity(chooser)
    }

    fun shareTextMessage(
        context: Context,
        text: String,
        targetPackage: String? = null,
        subject: String = "Store Invoice"
    ): Result<Unit> = runCatching {
        val launchCtx = tailContextActivity(context) ?: context.applicationContext
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, text)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (!targetPackage.isNullOrBlank()) setPackage(targetPackage)
        }
        if (targetPackage != null) {
            val directOk = runCatching {
                launchCtx.startActivity(sendIntent)
                true
            }.getOrDefault(false)
            if (directOk) return@runCatching
        }
        val chooser = Intent.createChooser(
            Intent(sendIntent).apply { setPackage(null) },
            "Share Bill Text"
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        launchCtx.startActivity(chooser)
    }

    fun findInstalledWhatsAppPackage(context: Context): String? {
        val pm = context.packageManager
        return listOf("com.whatsapp", "com.whatsapp.w4b").firstOrNull { pkg ->
            try {
                pm.getPackageInfo(pkg, 0)
                true
            } catch (_: Exception) {
                false
            }
        }
    }

    fun shareToWhatsApp(
        context: Context,
        file: File,
        phone: String? = null,
        summaryText: String? = null,
        mimeType: String = "application/pdf"
    ): Result<Unit> {
        val waPkg = findInstalledWhatsAppPackage(context)
        return shareFile(context, file, mimeType, waPkg, summaryText)
    }

    fun printPdfWithSystemDialog(context: Context, file: File): Result<Unit> = runCatching {
        val activity = tailContextActivity(context)
        if (activity == null) {
            // PrintManager throws IllegalStateException if invoked with non-Activity context on Android.
            // Fall back cleanly to sharing PDF so user can open/print with any print app without crashing.
            return shareFile(context, file)
        }
        val printManager = activity.getSystemService(Context.PRINT_SERVICE) as? PrintManager
            ?: error("System Print service unavailable on this device")
        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes?,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback?,
                extras: Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback?.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder(file.name)
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .build()
                callback?.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor?,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback?.onWriteCancelled()
                    return
                }
                val fd = destination?.fileDescriptor
                if (fd == null) {
                    callback?.onWriteFailed("Print output file descriptor unavailable")
                    return
                }
                try {
                    FileInputStream(file).use { input ->
                        FileOutputStream(fd).use { output ->
                            input.copyTo(output)
                        }
                    }
                    callback?.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback?.onWriteFailed(e.message)
                }
            }
        }
        printManager.print(file.nameWithoutExtension, adapter, PrintAttributes.Builder().build())
    }

    private fun formatDate(ts: Long) = SimpleDateFormat("dd MMM yyyy HH:mm", Locale.getDefault()).format(Date(ts))
    private fun formatDateShort(ts: Long) = SimpleDateFormat("dd/MM/yy", Locale.getDefault()).format(Date(ts))
    private fun formatWithPattern(ts: Long, pattern: String): String {
        return runCatching {
            SimpleDateFormat(pattern.ifBlank { "dd MMM yyyy • hh:mm a" }, Locale.getDefault()).format(Date(ts))
        }.getOrElse {
            formatDate(ts)
        }
    }
}
