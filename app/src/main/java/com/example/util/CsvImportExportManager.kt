package com.example.util

import android.content.Context
import android.net.Uri
import com.example.data.local.*
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStream

object CsvImportExportManager {

    fun exportProductsCsv(products: List<ProductEntity>, outputStream: OutputStream) {
        // UTF-8 BOM for clean Excel compatibility with English & Urdu
        outputStream.write(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()))
        val sb = StringBuilder()
        sb.appendLine("Name,Category,Brand,Company,Model,SKU,Barcode,BaseUnit,PurchasePrice,WholesalePrice,RetailSellingPrice,MinSellingPrice,CurrentStock,MinStock,PricePerMeter,PricePerFoot,PricePerRoll,RollLengthMeters,WarrantyMonths")
        products.forEach { p ->
            sb.appendLine(
                listOf(
                    csvEsc(p.name), csvEsc(p.categoryName), csvEsc(p.brand), csvEsc(p.company),
                    csvEsc(p.modelNumber), csvEsc(p.sku), csvEsc(p.barcode), csvEsc(p.baseUnit),
                    p.purchasePrice, p.wholesalePrice, p.retailSellingPrice, p.minSellingPrice,
                    p.currentStock, p.minStock, p.pricePerMeter, p.pricePerFoot, p.pricePerRoll,
                    p.rollLengthMeters, p.warrantyMonths
                ).joinToString(",")
            )
        }
        outputStream.write(sb.toString().toByteArray(Charsets.UTF_8))
        outputStream.flush()
    }

    fun exportSalesCsv(sales: List<SaleInvoiceEntity>, outputStream: OutputStream) {
        outputStream.write(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()))
        val sb = StringBuilder()
        sb.appendLine("InvoiceNumber,DateMillis,CustomerName,Subtotal,Discount,Charges,NetTotal,COGS,GrossProfit,PaidAmount,RemainingBalance,PaymentMode,Status")
        sales.forEach { s ->
            sb.appendLine(
                listOf(
                    csvEsc(s.invoiceNumber), s.saleDate, csvEsc(s.customerName), s.subtotal,
                    s.discountAmount, s.additionalCharges, s.netTotal, s.totalCogs,
                    s.grossProfit, s.paidAmount, s.remainingBalance, csvEsc(s.paymentMode), csvEsc(s.status)
                ).joinToString(",")
            )
        }
        outputStream.write(sb.toString().toByteArray(Charsets.UTF_8))
        outputStream.flush()
    }

    fun exportExpensesCsv(expenses: List<ExpenseEntity>, outputStream: OutputStream) {
        outputStream.write(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()))
        val sb = StringBuilder()
        sb.appendLine("DateMillis,Category,Title,Amount,PaymentMethod,Notes")
        expenses.forEach { e ->
            sb.appendLine(listOf(e.date, csvEsc(e.category), csvEsc(e.title), e.amount, csvEsc(e.paymentMethod), csvEsc(e.notes)).joinToString(","))
        }
        outputStream.write(sb.toString().toByteArray(Charsets.UTF_8))
        outputStream.flush()
    }

    fun parseProductsCsv(context: Context, uri: Uri, categories: List<CategoryEntity>): List<ProductEntity> {
        val catByName = categories.associateBy { it.name.lowercase() }
        val defaultCat = categories.firstOrNull() ?: CategoryEntity(id = 1, name = "Electrical Accessories")
        val list = mutableListOf<ProductEntity>()

        context.contentResolver.openInputStream(uri)?.use { stream ->
            BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { reader ->
                val header = reader.readLine() ?: return emptyList()
                val cols = parseCsvLine(header).map { it.trim().lowercase() }
                reader.forEachLine { line ->
                    if (line.isBlank()) return@forEachLine
                    val vals = parseCsvLine(line)
                    fun get(name: String, fallbackIdx: Int): String {
                        val idx = cols.indexOf(name).takeIf { it >= 0 } ?: fallbackIdx
                        return vals.getOrNull(idx)?.trim() ?: ""
                    }
                    val prodName = get("name", 0)
                    if (prodName.isBlank()) return@forEachLine
                    val catName = get("category", 1).ifBlank { defaultCat.name }
                    val matchedCat = catByName[catName.lowercase()] ?: defaultCat
                    val baseUnit = get("baseunit", 7).ifBlank { if (matchedCat.isWireCategory) "Meter" else "Piece" }
                    val isWire = matchedCat.isWireCategory || baseUnit == "Meter"
                    list.add(
                        ProductEntity(
                            name = prodName,
                            categoryId = matchedCat.id,
                            categoryName = matchedCat.name,
                            brand = get("brand", 2),
                            company = get("company", 3),
                            modelNumber = get("model", 4),
                            sku = get("sku", 5).ifBlank { "IMP-${System.currentTimeMillis() % 100000}" },
                            barcode = get("barcode", 6).ifBlank { BarcodeHelper.generateEan13() },
                            baseUnit = baseUnit,
                            displayUnit = baseUnit,
                            isWireProduct = isWire,
                            purchasePrice = get("purchaseprice", 8).toDoubleOrNull() ?: 0.0,
                            lastPurchasePrice = get("purchaseprice", 8).toDoubleOrNull() ?: 0.0,
                            averagePurchaseCost = get("purchaseprice", 8).toDoubleOrNull() ?: 0.0,
                            wholesalePrice = get("wholesaleprice", 9).toDoubleOrNull() ?: 0.0,
                            retailSellingPrice = get("retailsellingprice", 10).toDoubleOrNull() ?: 0.0,
                            minSellingPrice = get("minsellingprice", 11).toDoubleOrNull() ?: 0.0,
                            currentStock = get("currentstock", 12).toDoubleOrNull() ?: 0.0,
                            minStock = get("minstock", 13).toDoubleOrNull() ?: 5.0,
                            pricePerMeter = get("pricepermeter", 14).toDoubleOrNull() ?: 0.0,
                            pricePerFoot = get("priceperfoot", 15).toDoubleOrNull() ?: 0.0,
                            pricePerRoll = get("priceperroll", 16).toDoubleOrNull() ?: 0.0,
                            rollLengthMeters = get("rolllengthmeters", 17).toDoubleOrNull() ?: 90.0,
                            warrantyMonths = get("warrantymonths", 18).toIntOrNull() ?: 0
                        )
                    )
                }
            }
        }
        return list
    }

    private fun csvEsc(s: String): String {
        val clean = s.replace("\"", "\"\"")
        return "\"$clean\""
    }

    private fun parseCsvLine(line: String): List<String> {
        val result = mutableListOf<String>()
        val cur = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val c = line[i]
            when {
                c == '"' -> {
                    if (inQuotes && i + 1 < line.length && line[i + 1] == '"') {
                        cur.append('"')
                        i++
                    } else {
                        inQuotes = !inQuotes
                    }
                }
                c == ',' && !inQuotes -> {
                    result.add(cur.toString())
                    cur.clear()
                }
                else -> cur.append(c)
            }
            i++
        }
        result.add(cur.toString())
        return result
    }
}
