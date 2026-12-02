package com.example.util

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.example.data.local.*
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object BackupManager {

    private const val BACKUP_FORMAT_VERSION = 1

    fun defaultBackupFileName(): String {
        val ts = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        return "TasawarElectricStore_Backup_$ts.json"
    }

    suspend fun createBackupPayload(db: AppDatabase): Pair<String, Int> {
        val root = JSONObject()
        root.put("app", "TASAWAR_ELECTRIC_STORE")
        root.put("version", BACKUP_FORMAT_VERSION)
        root.put("createdAt", System.currentTimeMillis())

        var count = 0
        val data = JSONObject()

        db.storeProfileDao().getProfile()?.let { p ->
            data.put("profile", JSONObject().apply {
                put("storeName", p.storeName)
                put("ownerName", p.ownerName)
                put("adminName", p.adminName)
                put("phone", p.phone)
                put("whatsapp", p.whatsapp)
                put("address", p.address)
                put("city", p.city)
                put("logoPath", p.logoPath)
                put("adminPin", p.adminPin)
                put("adminPassword", p.adminPassword)
                put("biometricEnabled", p.biometricEnabled)
                put("pinRequiredOnLaunch", p.pinRequiredOnLaunch)
                put("priceEditPinRequired", p.priceEditPinRequired)
                put("currency", p.currency)
                put("invoiceHeader", p.invoiceHeader)
                put("invoiceFooter", p.invoiceFooter)
                put("invoiceTemplate", p.invoiceTemplate)
                put("language", p.language)
                put("darkTheme", p.darkTheme)
                put("printerAddress", p.printerAddress)
                put("printerName", p.printerName)
                put("printerConnectionType", p.printerConnectionType)
                put("printerIpAddress", p.printerIpAddress)
                put("printerPort", p.printerPort)
                put("printerWidthMm", p.printerWidthMm)
                put("printerCharsPerLine", p.printerCharsPerLine)
                put("printerFontSize", p.printerFontSize)
                put("printerAlignment", p.printerAlignment)
                put("printerCopies", p.printerCopies)
                put("printerAutoConnect", p.printerAutoConnect)
                put("printerAutoPrintOnSale", p.printerAutoPrintOnSale)
                put("printerShowLogo", p.printerShowLogo)
                put("printerShowOwnerPhone", p.printerShowOwnerPhone)
                put("printerShowAddress", p.printerShowAddress)
                put("printerShowHeader", p.printerShowHeader)
                put("printerShowItemSku", p.printerShowItemSku)
                put("printerShowBarcode", p.printerShowBarcode)
                put("printerShowFooter", p.printerShowFooter)
                put("printerAutoCut", p.printerAutoCut)
                put("printerOpenCashDrawer", p.printerOpenCashDrawer)
                put("printerFeedLines", p.printerFeedLines)
                put("printerShowDateTime", p.printerShowDateTime)
                put("printerDateTimeFormat", p.printerDateTimeFormat)
                put("printerShowCustomerName", p.printerShowCustomerName)
                put("printerShowSellerName", p.printerShowSellerName)
                put("printerAskCustomerBeforePrint", p.printerAskCustomerBeforePrint)
                put("printerShowWarranty", p.printerShowWarranty)
                put("defaultWarrantyEnabled", p.defaultWarrantyEnabled)
                put("defaultWarrantyMonths", p.defaultWarrantyMonths)
                put("defaultWarrantyNote", p.defaultWarrantyNote)
                put("screenBrightness", p.screenBrightness.toDouble())
                put("requirePinForReset", p.requirePinForReset)
                put("autoLockMinutes", p.autoLockMinutes)
                put("isSetupCompleted", p.isSetupCompleted)
            })
            count++
        }

        val cats = db.categoryDao().getAll()
        data.put("categories", JSONArray().apply {
            cats.forEach { c ->
                put(JSONObject().apply {
                    put("id", c.id); put("name", c.name); put("urduName", c.urduName)
                    put("isWireCategory", c.isWireCategory); put("iconKey", c.iconKey)
                    put("isPreloaded", c.isPreloaded); put("sortOrder", c.sortOrder)
                })
            }
        })
        count += cats.size

        val prods = db.productDao().getAll()
        data.put("products", JSONArray().apply {
            prods.forEach { p ->
                put(JSONObject().apply {
                    put("id", p.id); put("name", p.name); put("imagePath", p.imagePath)
                    put("categoryId", p.categoryId); put("categoryName", p.categoryName)
                    put("brand", p.brand); put("company", p.company); put("modelNumber", p.modelNumber)
                    put("sku", p.sku); put("barcode", p.barcode)
                    put("purchasePrice", p.purchasePrice); put("lastPurchasePrice", p.lastPurchasePrice)
                    put("averagePurchaseCost", p.averagePurchaseCost); put("wholesalePrice", p.wholesalePrice)
                    put("retailSellingPrice", p.retailSellingPrice); put("minSellingPrice", p.minSellingPrice)
                    put("currentStock", p.currentStock); put("minStock", p.minStock)
                    put("baseUnit", p.baseUnit); put("displayUnit", p.displayUnit)
                    put("isWireProduct", p.isWireProduct); put("rollLengthMeters", p.rollLengthMeters)
                    put("coilLengthMeters", p.coilLengthMeters); put("bundleLengthMeters", p.bundleLengthMeters)
                    put("pricePerMeter", p.pricePerMeter); put("pricePerFoot", p.pricePerFoot)
                    put("pricePerRoll", p.pricePerRoll); put("piecesPerBox", p.piecesPerBox)
                    put("boxesPerCarton", p.boxesPerCarton); put("customUnitName", p.customUnitName)
                    put("customUnitMultiplier", p.customUnitMultiplier); put("supplierName", p.supplierName)
                    put("warrantyMonths", p.warrantyMonths); put("description", p.description)
                    put("totalSoldQty", p.totalSoldQty); put("isActive", p.isActive)
                })
            }
        })
        count += prods.size

        val custs = db.customerDao().getAll()
        data.put("customers", JSONArray().apply {
            custs.forEach { c ->
                put(JSONObject().apply {
                    put("id", c.id); put("name", c.name); put("phone", c.phone)
                    put("whatsapp", c.whatsapp); put("address", c.address); put("city", c.city)
                    put("openingBalance", c.openingBalance); put("currentBalance", c.currentBalance)
                    put("totalPurchases", c.totalPurchases); put("notes", c.notes)
                })
            }
        })
        count += custs.size

        val sups = db.supplierDao().getAll()
        data.put("suppliers", JSONArray().apply {
            sups.forEach { s ->
                put(JSONObject().apply {
                    put("id", s.id); put("name", s.name); put("company", s.company)
                    put("phone", s.phone); put("whatsapp", s.whatsapp); put("address", s.address)
                    put("openingBalance", s.openingBalance); put("currentBalance", s.currentBalance)
                    put("totalSupplied", s.totalSupplied); put("notes", s.notes)
                })
            }
        })
        count += sups.size

        val sales = db.saleDao().getAllInvoices()
        data.put("sales", JSONArray().apply {
            sales.forEach { s ->
                put(JSONObject().apply {
                    put("id", s.id); put("invoiceNumber", s.invoiceNumber); put("customerId", s.customerId ?: -1L)
                    put("customerName", s.customerName); put("customerPhone", s.customerPhone); put("saleDate", s.saleDate); put("subtotal", s.subtotal)
                    put("discountAmount", s.discountAmount); put("additionalCharges", s.additionalCharges)
                    put("netTotal", s.netTotal); put("totalCogs", s.totalCogs); put("grossProfit", s.grossProfit)
                    put("paidAmount", s.paidAmount); put("remainingBalance", s.remainingBalance)
                    put("paymentMode", s.paymentMode); put("status", s.status); put("notes", s.notes)
                    put("createdBy", s.createdBy); put("hasWarranty", s.hasWarranty)
                    put("warrantyMonths", s.warrantyMonths)
                    put("warrantyExpiryDate", s.warrantyExpiryDate ?: -1L)
                    put("warrantyTerms", s.warrantyTerms)
                })
            }
        })
        count += sales.size

        val saleItems = db.saleDao().getAllSaleItems()
        data.put("saleItems", JSONArray().apply {
            saleItems.forEach { si ->
                put(JSONObject().apply {
                    put("id", si.id); put("saleInvoiceId", si.saleInvoiceId); put("productId", si.productId)
                    put("productName", si.productName); put("sku", si.sku); put("unitUsed", si.unitUsed)
                    put("quantitySold", si.quantitySold); put("baseQuantityDeducted", si.baseQuantityDeducted)
                    put("unitPrice", si.unitPrice); put("costPricePerBaseUnit", si.costPricePerBaseUnit)
                    put("lineTotal", si.lineTotal); put("lineCogs", si.lineCogs); put("lineProfit", si.lineProfit)
                })
            }
        })
        count += saleItems.size

        val purchases = db.purchaseDao().getAllInvoices()
        data.put("purchases", JSONArray().apply {
            purchases.forEach { p ->
                put(JSONObject().apply {
                    put("id", p.id); put("invoiceNumber", p.invoiceNumber); put("supplierId", p.supplierId ?: -1L)
                    put("supplierName", p.supplierName); put("purchaseDate", p.purchaseDate); put("subtotal", p.subtotal)
                    put("discountAmount", p.discountAmount); put("additionalExpenses", p.additionalExpenses)
                    put("taxAmount", p.taxAmount); put("netTotal", p.netTotal); put("paidAmount", p.paidAmount)
                    put("remainingBalance", p.remainingBalance); put("paymentMode", p.paymentMode); put("status", p.status)
                })
            }
        })
        count += purchases.size

        val purchaseItems = db.purchaseDao().getAllPurchaseItems()
        data.put("purchaseItems", JSONArray().apply {
            purchaseItems.forEach { pi ->
                put(JSONObject().apply {
                    put("id", pi.id); put("purchaseInvoiceId", pi.purchaseInvoiceId); put("productId", pi.productId)
                    put("productName", pi.productName); put("unitUsed", pi.unitUsed)
                    put("quantityPurchased", pi.quantityPurchased); put("baseQuantityAdded", pi.baseQuantityAdded)
                    put("unitCost", pi.unitCost); put("lineTotal", pi.lineTotal)
                })
            }
        })
        count += purchaseItems.size

        val expenses = db.expenseDao().getAll()
        data.put("expenses", JSONArray().apply {
            expenses.forEach { e ->
                put(JSONObject().apply {
                    put("id", e.id); put("category", e.category); put("title", e.title)
                    put("amount", e.amount); put("paymentMethod", e.paymentMethod); put("date", e.date); put("notes", e.notes)
                })
            }
        })
        count += expenses.size

        val ledger = db.ledgerDao().getAll()
        data.put("ledger", JSONArray().apply {
            ledger.forEach { l ->
                put(JSONObject().apply {
                    put("id", l.id); put("partyType", l.partyType); put("partyId", l.partyId); put("partyName", l.partyName)
                    put("entryType", l.entryType); put("referenceNumber", l.referenceNumber)
                    put("debit", l.debit); put("credit", l.credit); put("balanceAfter", l.balanceAfter)
                    put("paymentMethod", l.paymentMethod); put("date", l.date); put("notes", l.notes)
                })
            }
        })
        count += ledger.size

        val accounts = db.cashBankDao().getAccounts()
        data.put("accounts", JSONArray().apply {
            accounts.forEach { a ->
                put(JSONObject().apply {
                    put("id", a.id); put("accountName", a.accountName); put("accountType", a.accountType)
                    put("accountNumber", a.accountNumber); put("currentBalance", a.currentBalance); put("isDefault", a.isDefault)
                })
            }
        })
        count += accounts.size

        val returns = db.returnExchangeDao().getAll()
        data.put("returns", JSONArray().apply {
            returns.forEach { r ->
                put(JSONObject().apply {
                    put("id", r.id); put("returnNumber", r.returnNumber); put("returnType", r.returnType)
                    put("originalInvoiceId", r.originalInvoiceId ?: -1L)
                    put("originalInvoiceNumber", r.originalInvoiceNumber)
                    put("partyId", r.partyId ?: -1L); put("partyName", r.partyName)
                    put("productId", r.productId); put("productName", r.productName)
                    put("unitUsed", r.unitUsed); put("quantity", r.quantity)
                    put("baseQuantityAdjusted", r.baseQuantityAdjusted); put("unitPrice", r.unitPrice)
                    put("totalRefundAmount", r.totalRefundAmount)
                    put("exchangeProductId", r.exchangeProductId ?: -1L)
                    put("exchangeProductName", r.exchangeProductName)
                    put("exchangeQuantity", r.exchangeQuantity); put("exchangeTotal", r.exchangeTotal)
                    put("reason", r.reason); put("stockCondition", r.stockCondition); put("date", r.date)
                })
            }
        })
        count += returns.size

        val movements = db.stockMovementDao().getAll()
        data.put("stockMovements", JSONArray().apply {
            movements.forEach { m ->
                put(JSONObject().apply {
                    put("id", m.id); put("productId", m.productId); put("productName", m.productName)
                    put("movementType", m.movementType); put("quantityChangeBase", m.quantityChangeBase)
                    put("stockAfterBase", m.stockAfterBase); put("unitUsed", m.unitUsed)
                    put("originalQty", m.originalQty); put("referenceNumber", m.referenceNumber)
                    put("notes", m.notes); put("date", m.date)
                })
            }
        })
        count += movements.size

        val cashTxs = db.cashBankDao().getTransactions()
        data.put("cashTransactions", JSONArray().apply {
            cashTxs.forEach { t ->
                put(JSONObject().apply {
                    put("id", t.id); put("accountId", t.accountId); put("accountName", t.accountName)
                    put("transactionType", t.transactionType); put("category", t.category)
                    put("amount", t.amount); put("balanceAfter", t.balanceAfter)
                    put("referenceNumber", t.referenceNumber); put("notes", t.notes); put("date", t.date)
                })
            }
        })
        count += cashTxs.size

        val closings = db.cashBankDao().getClosings()
        data.put("dailyClosings", JSONArray().apply {
            closings.forEach { c ->
                put(JSONObject().apply {
                    put("id", c.id); put("date", c.date); put("openingCash", c.openingCash)
                    put("totalCashIn", c.totalCashIn); put("totalCashOut", c.totalCashOut)
                    put("expectedCash", c.expectedCash); put("actualCountedCash", c.actualCountedCash)
                    put("difference", c.difference); put("notes", c.notes); put("closedBy", c.closedBy)
                })
            }
        })
        count += closings.size

        val dataStr = data.toString()
        root.put("checksum", sha256(dataStr))
        root.put("data", data)
        return root.toString(2) to count
    }

    suspend fun saveLocalAutoBackup(context: Context, db: AppDatabase): BackupRecordEntity {
        val dir = File(context.filesDir, "backups").apply { if (!exists()) mkdirs() }
        var file = File(dir, defaultBackupFileName())
        var suffix = 1
        while (file.exists()) {
            file = File(dir, "TasawarElectricStore_Backup_${System.currentTimeMillis()}_$suffix.json")
            suffix++
        }
        val (json, count) = createBackupPayload(db)
        file.writeText(json, Charsets.UTF_8)
        val checksum = sha256(JSONObject(json).getJSONObject("data").toString())
        return BackupRecordEntity(
            fileName = file.name,
            filePath = file.absolutePath,
            checksum = checksum,
            sizeBytes = file.length(),
            recordCount = count,
            backupType = "MANUAL"
        )
    }

    suspend fun exportBackupToUri(context: Context, db: AppDatabase, uri: Uri, fileName: String): BackupRecordEntity {
        val (json, count) = createBackupPayload(db)
        context.contentResolver.openOutputStream(uri)?.use { out ->
            out.write(json.toByteArray(Charsets.UTF_8))
            out.flush()
        } ?: error("Cannot write backup to selected destination")
        val checksum = sha256(JSONObject(json).getJSONObject("data").toString())
        return BackupRecordEntity(
            fileName = fileName,
            filePath = uri.toString(),
            checksum = checksum,
            sizeBytes = json.length.toLong(),
            recordCount = count,
            backupType = "EXPORT"
        )
    }

    suspend fun validateAndRestoreFromJson(db: AppDatabase, jsonString: String): Result<Int> = runCatching {
        val root = JSONObject(jsonString)
        if (root.optString("app") != "TASAWAR_ELECTRIC_STORE") {
            error("Invalid backup file: Not a Tasawar Electric Store backup")
        }
        val expectedHash = root.optString("checksum")
        val data = root.getJSONObject("data")
        val actualHash = sha256(data.toString())
        if (expectedHash.isBlank() || expectedHash != actualHash) {
            error("Backup validation failed: Checksum mismatch or corrupted file")
        }

        var restored = 0
        db.withTransaction {
            db.clearAllTables()

            data.optJSONObject("profile")?.let { p ->
                db.storeProfileDao().upsertProfile(
                    StoreProfileEntity(
                        id = 1,
                        storeName = p.optString("storeName", "TASAWAR ELECTRIC STORE"),
                        ownerName = p.optString("ownerName"),
                        adminName = p.optString("adminName"),
                        phone = p.optString("phone"),
                        whatsapp = p.optString("whatsapp"),
                        address = p.optString("address"),
                        city = p.optString("city"),
                        logoPath = p.optString("logoPath"),
                        adminPin = p.optString("adminPin", "1234"),
                        adminPassword = p.optString("adminPassword"),
                        biometricEnabled = p.optBoolean("biometricEnabled", false),
                        pinRequiredOnLaunch = p.optBoolean("pinRequiredOnLaunch", true),
                        priceEditPinRequired = p.optBoolean("priceEditPinRequired", false),
                        currency = p.optString("currency", "PKR"),
                        invoiceHeader = p.optString("invoiceHeader"),
                        invoiceFooter = p.optString("invoiceFooter"),
                        invoiceTemplate = p.optString("invoiceTemplate", "MODERN"),
                        language = p.optString("language", "EN"),
                        darkTheme = p.optBoolean("darkTheme", true),
                        printerAddress = p.optString("printerAddress"),
                        printerName = p.optString("printerName"),
                        printerConnectionType = p.optString("printerConnectionType", "BLUETOOTH"),
                        printerIpAddress = p.optString("printerIpAddress", "192.168.1.100"),
                        printerPort = p.optInt("printerPort", 9100),
                        printerWidthMm = p.optInt("printerWidthMm", 58),
                        printerCharsPerLine = p.optInt("printerCharsPerLine", 32),
                        printerFontSize = p.optInt("printerFontSize", 1),
                        printerAlignment = p.optString("printerAlignment", "CENTER"),
                        printerCopies = p.optInt("printerCopies", 1),
                        printerAutoConnect = p.optBoolean("printerAutoConnect", true),
                        printerAutoPrintOnSale = p.optBoolean("printerAutoPrintOnSale", false),
                        printerShowLogo = p.optBoolean("printerShowLogo", true),
                        printerShowOwnerPhone = p.optBoolean("printerShowOwnerPhone", true),
                        printerShowAddress = p.optBoolean("printerShowAddress", true),
                        printerShowHeader = p.optBoolean("printerShowHeader", true),
                        printerShowItemSku = p.optBoolean("printerShowItemSku", true),
                        printerShowBarcode = p.optBoolean("printerShowBarcode", true),
                        printerShowFooter = p.optBoolean("printerShowFooter", true),
                        printerAutoCut = p.optBoolean("printerAutoCut", true),
                        printerOpenCashDrawer = p.optBoolean("printerOpenCashDrawer", false),
                        printerFeedLines = p.optInt("printerFeedLines", 3),
                        printerShowDateTime = p.optBoolean("printerShowDateTime", true),
                        printerDateTimeFormat = p.optString("printerDateTimeFormat", "dd MMM yyyy • hh:mm a"),
                        printerShowCustomerName = p.optBoolean("printerShowCustomerName", true),
                        printerShowSellerName = p.optBoolean("printerShowSellerName", true),
                        printerAskCustomerBeforePrint = p.optBoolean("printerAskCustomerBeforePrint", true),
                        printerShowWarranty = p.optBoolean("printerShowWarranty", true),
                        defaultWarrantyEnabled = p.optBoolean("defaultWarrantyEnabled", false),
                        defaultWarrantyMonths = p.optInt("defaultWarrantyMonths", 12),
                        defaultWarrantyNote = p.optString("defaultWarrantyNote", "Keep original invoice for electrical warranty claim."),
                        screenBrightness = p.optDouble("screenBrightness", -1.0).toFloat(),
                        requirePinForReset = p.optBoolean("requirePinForReset", true),
                        autoLockMinutes = p.optInt("autoLockMinutes", 0),
                        isSetupCompleted = p.optBoolean("isSetupCompleted", true)
                    )
                )
                restored++
            }

            data.optJSONArray("categories")?.let { arr ->
                val list = (0 until arr.length()).map { idx ->
                    val o = arr.getJSONObject(idx)
                    CategoryEntity(
                        id = o.getLong("id"), name = o.getString("name"), urduName = o.optString("urduName"),
                        isWireCategory = o.optBoolean("isWireCategory"), iconKey = o.optString("iconKey", "bolt"),
                        isPreloaded = o.optBoolean("isPreloaded"), sortOrder = o.optInt("sortOrder")
                    )
                }
                db.categoryDao().insertAll(list)
                restored += list.size
            }

            data.optJSONArray("products")?.let { arr ->
                val list = (0 until arr.length()).map { idx ->
                    val o = arr.getJSONObject(idx)
                    ProductEntity(
                        id = o.getLong("id"), name = o.getString("name"), imagePath = o.optString("imagePath"),
                        categoryId = o.getLong("categoryId"), categoryName = o.optString("categoryName"),
                        brand = o.optString("brand"), company = o.optString("company"), modelNumber = o.optString("modelNumber"),
                        sku = o.optString("sku"), barcode = o.optString("barcode"),
                        purchasePrice = o.optDouble("purchasePrice", 0.0),
                        lastPurchasePrice = o.optDouble("lastPurchasePrice", 0.0),
                        averagePurchaseCost = o.optDouble("averagePurchaseCost", 0.0),
                        wholesalePrice = o.optDouble("wholesalePrice", 0.0),
                        retailSellingPrice = o.optDouble("retailSellingPrice", 0.0),
                        minSellingPrice = o.optDouble("minSellingPrice", 0.0),
                        currentStock = o.optDouble("currentStock", 0.0),
                        minStock = o.optDouble("minStock", 5.0),
                        baseUnit = o.optString("baseUnit", "Piece"),
                        displayUnit = o.optString("displayUnit", "Piece"),
                        isWireProduct = o.optBoolean("isWireProduct", false),
                        rollLengthMeters = o.optDouble("rollLengthMeters", 90.0),
                        coilLengthMeters = o.optDouble("coilLengthMeters", 50.0),
                        bundleLengthMeters = o.optDouble("bundleLengthMeters", 100.0),
                        pricePerMeter = o.optDouble("pricePerMeter", 0.0),
                        pricePerFoot = o.optDouble("pricePerFoot", 0.0),
                        pricePerRoll = o.optDouble("pricePerRoll", 0.0),
                        piecesPerBox = o.optDouble("piecesPerBox", 10.0),
                        boxesPerCarton = o.optDouble("boxesPerCarton", 12.0),
                        customUnitName = o.optString("customUnitName"),
                        customUnitMultiplier = o.optDouble("customUnitMultiplier", 1.0),
                        supplierName = o.optString("supplierName"),
                        warrantyMonths = o.optInt("warrantyMonths", 0),
                        description = o.optString("description"),
                        totalSoldQty = o.optDouble("totalSoldQty", 0.0),
                        isActive = o.optBoolean("isActive", true)
                    )
                }
                db.productDao().insertAll(list)
                restored += list.size
            }

            data.optJSONArray("customers")?.let { arr ->
                val list = (0 until arr.length()).map { idx ->
                    val o = arr.getJSONObject(idx)
                    CustomerEntity(
                        id = o.getLong("id"), name = o.getString("name"), phone = o.optString("phone"),
                        whatsapp = o.optString("whatsapp"), address = o.optString("address"), city = o.optString("city"),
                        openingBalance = o.optDouble("openingBalance", 0.0), currentBalance = o.optDouble("currentBalance", 0.0),
                        totalPurchases = o.optDouble("totalPurchases", 0.0), notes = o.optString("notes")
                    )
                }
                db.customerDao().insertAll(list)
                restored += list.size
            }

            data.optJSONArray("suppliers")?.let { arr ->
                val list = (0 until arr.length()).map { idx ->
                    val o = arr.getJSONObject(idx)
                    SupplierEntity(
                        id = o.getLong("id"), name = o.getString("name"), company = o.optString("company"),
                        phone = o.optString("phone"), whatsapp = o.optString("whatsapp"), address = o.optString("address"),
                        openingBalance = o.optDouble("openingBalance", 0.0), currentBalance = o.optDouble("currentBalance", 0.0),
                        totalSupplied = o.optDouble("totalSupplied", 0.0), notes = o.optString("notes")
                    )
                }
                db.supplierDao().insertAll(list)
                restored += list.size
            }

            data.optJSONArray("sales")?.let { arr ->
                for (idx in 0 until arr.length()) {
                    val o = arr.getJSONObject(idx)
                    val cid = o.optLong("customerId", -1L).let { if (it <= 0L) null else it }
                    db.saleDao().insertInvoice(
                        SaleInvoiceEntity(
                            id = o.getLong("id"), invoiceNumber = o.getString("invoiceNumber"), customerId = cid,
                            customerName = o.optString("customerName"), customerPhone = o.optString("customerPhone"),
                            saleDate = o.getLong("saleDate"),
                            subtotal = o.getDouble("subtotal"), discountAmount = o.optDouble("discountAmount", 0.0),
                            additionalCharges = o.optDouble("additionalCharges", 0.0), netTotal = o.getDouble("netTotal"),
                            totalCogs = o.optDouble("totalCogs", 0.0), grossProfit = o.optDouble("grossProfit", 0.0),
                            paidAmount = o.optDouble("paidAmount", 0.0), remainingBalance = o.optDouble("remainingBalance", 0.0),
                            paymentMode = o.optString("paymentMode", "CASH"), status = o.optString("status", "COMPLETED"),
                            notes = o.optString("notes"),
                            createdBy = o.optString("createdBy", "Owner"),
                            hasWarranty = o.optBoolean("hasWarranty", false),
                            warrantyMonths = o.optInt("warrantyMonths", 0),
                            warrantyExpiryDate = o.optLong("warrantyExpiryDate", -1L).let { if (it <= 0L) null else it },
                            warrantyTerms = o.optString("warrantyTerms")
                        )
                    )
                    restored++
                }
            }

            data.optJSONArray("saleItems")?.let { arr ->
                val list = (0 until arr.length()).map { idx ->
                    val o = arr.getJSONObject(idx)
                    SaleItemEntity(
                        id = o.getLong("id"), saleInvoiceId = o.getLong("saleInvoiceId"), productId = o.getLong("productId"),
                        productName = o.getString("productName"), sku = o.optString("sku"), unitUsed = o.getString("unitUsed"),
                        quantitySold = o.getDouble("quantitySold"), baseQuantityDeducted = o.getDouble("baseQuantityDeducted"),
                        unitPrice = o.getDouble("unitPrice"), costPricePerBaseUnit = o.optDouble("costPricePerBaseUnit", 0.0),
                        lineTotal = o.getDouble("lineTotal"), lineCogs = o.optDouble("lineCogs", 0.0),
                        lineProfit = o.optDouble("lineProfit", 0.0)
                    )
                }
                db.saleDao().insertItems(list)
                restored += list.size
            }

            data.optJSONArray("purchases")?.let { arr ->
                for (idx in 0 until arr.length()) {
                    val o = arr.getJSONObject(idx)
                    val sid = o.optLong("supplierId", -1L).let { if (it <= 0L) null else it }
                    db.purchaseDao().insertInvoice(
                        PurchaseInvoiceEntity(
                            id = o.getLong("id"), invoiceNumber = o.getString("invoiceNumber"), supplierId = sid,
                            supplierName = o.optString("supplierName"), purchaseDate = o.getLong("purchaseDate"),
                            subtotal = o.getDouble("subtotal"), discountAmount = o.optDouble("discountAmount", 0.0),
                            additionalExpenses = o.optDouble("additionalExpenses", 0.0), taxAmount = o.optDouble("taxAmount", 0.0),
                            netTotal = o.getDouble("netTotal"), paidAmount = o.optDouble("paidAmount", 0.0),
                            remainingBalance = o.optDouble("remainingBalance", 0.0), paymentMode = o.optString("paymentMode", "CASH"),
                            status = o.optString("status", "COMPLETED")
                        )
                    )
                    restored++
                }
            }

            data.optJSONArray("purchaseItems")?.let { arr ->
                val list = (0 until arr.length()).map { idx ->
                    val o = arr.getJSONObject(idx)
                    PurchaseItemEntity(
                        id = o.getLong("id"), purchaseInvoiceId = o.getLong("purchaseInvoiceId"), productId = o.getLong("productId"),
                        productName = o.getString("productName"), unitUsed = o.getString("unitUsed"),
                        quantityPurchased = o.getDouble("quantityPurchased"), baseQuantityAdded = o.getDouble("baseQuantityAdded"),
                        unitCost = o.getDouble("unitCost"), lineTotal = o.getDouble("lineTotal")
                    )
                }
                db.purchaseDao().insertItems(list)
                restored += list.size
            }

            data.optJSONArray("expenses")?.let { arr ->
                val list = (0 until arr.length()).map { idx ->
                    val o = arr.getJSONObject(idx)
                    ExpenseEntity(
                        id = o.getLong("id"), category = o.getString("category"), title = o.getString("title"),
                        amount = o.getDouble("amount"), paymentMethod = o.optString("paymentMethod", "CASH"),
                        date = o.getLong("date"), notes = o.optString("notes")
                    )
                }
                db.expenseDao().insertAll(list)
                restored += list.size
            }

            data.optJSONArray("ledger")?.let { arr ->
                val list = (0 until arr.length()).map { idx ->
                    val o = arr.getJSONObject(idx)
                    LedgerEntryEntity(
                        id = o.getLong("id"), partyType = o.getString("partyType"), partyId = o.getLong("partyId"),
                        partyName = o.getString("partyName"), entryType = o.getString("entryType"),
                        referenceNumber = o.optString("referenceNumber"), debit = o.optDouble("debit", 0.0),
                        credit = o.optDouble("credit", 0.0), balanceAfter = o.optDouble("balanceAfter", 0.0),
                        paymentMethod = o.optString("paymentMethod", "CASH"), date = o.getLong("date"),
                        notes = o.optString("notes")
                    )
                }
                db.ledgerDao().insertAll(list)
                restored += list.size
            }

            data.optJSONArray("accounts")?.let { arr ->
                val list = (0 until arr.length()).map { idx ->
                    val o = arr.getJSONObject(idx)
                    CashBankAccountEntity(
                        id = o.getLong("id"), accountName = o.getString("accountName"),
                        accountType = o.getString("accountType"), accountNumber = o.optString("accountNumber"),
                        currentBalance = o.optDouble("currentBalance", 0.0), isDefault = o.optBoolean("isDefault", false)
                    )
                }
                db.cashBankDao().insertAccounts(list)
                restored += list.size
            }

            data.optJSONArray("returns")?.let { arr ->
                val list = (0 until arr.length()).map { idx ->
                    val o = arr.getJSONObject(idx)
                    ReturnExchangeEntity(
                        id = o.getLong("id"),
                        returnNumber = o.getString("returnNumber"),
                        returnType = o.getString("returnType"),
                        originalInvoiceId = o.optLong("originalInvoiceId", -1L).let { if (it <= 0L) null else it },
                        originalInvoiceNumber = o.optString("originalInvoiceNumber"),
                        partyId = o.optLong("partyId", -1L).let { if (it <= 0L) null else it },
                        partyName = o.optString("partyName"),
                        productId = o.getLong("productId"),
                        productName = o.getString("productName"),
                        unitUsed = o.getString("unitUsed"),
                        quantity = o.getDouble("quantity"),
                        baseQuantityAdjusted = o.getDouble("baseQuantityAdjusted"),
                        unitPrice = o.getDouble("unitPrice"),
                        totalRefundAmount = o.getDouble("totalRefundAmount"),
                        exchangeProductId = o.optLong("exchangeProductId", -1L).let { if (it <= 0L) null else it },
                        exchangeProductName = o.optString("exchangeProductName"),
                        exchangeQuantity = o.optDouble("exchangeQuantity", 0.0),
                        exchangeTotal = o.optDouble("exchangeTotal", 0.0),
                        reason = o.optString("reason"),
                        stockCondition = o.optString("stockCondition", "GOOD"),
                        date = o.getLong("date")
                    )
                }
                db.returnExchangeDao().insertAll(list)
                restored += list.size
            }

            data.optJSONArray("stockMovements")?.let { arr ->
                val list = (0 until arr.length()).map { idx ->
                    val o = arr.getJSONObject(idx)
                    StockMovementEntity(
                        id = o.getLong("id"),
                        productId = o.getLong("productId"),
                        productName = o.getString("productName"),
                        movementType = o.getString("movementType"),
                        quantityChangeBase = o.getDouble("quantityChangeBase"),
                        stockAfterBase = o.getDouble("stockAfterBase"),
                        unitUsed = o.getString("unitUsed"),
                        originalQty = o.getDouble("originalQty"),
                        referenceNumber = o.optString("referenceNumber"),
                        notes = o.optString("notes"),
                        date = o.getLong("date")
                    )
                }
                db.stockMovementDao().insertAll(list)
                restored += list.size
            }

            data.optJSONArray("cashTransactions")?.let { arr ->
                val list = (0 until arr.length()).map { idx ->
                    val o = arr.getJSONObject(idx)
                    CashBankTransactionEntity(
                        id = o.getLong("id"),
                        accountId = o.getLong("accountId"),
                        accountName = o.getString("accountName"),
                        transactionType = o.getString("transactionType"),
                        category = o.getString("category"),
                        amount = o.getDouble("amount"),
                        balanceAfter = o.getDouble("balanceAfter"),
                        referenceNumber = o.optString("referenceNumber"),
                        notes = o.optString("notes"),
                        date = o.getLong("date")
                    )
                }
                db.cashBankDao().insertTransactions(list)
                restored += list.size
            }

            data.optJSONArray("dailyClosings")?.let { arr ->
                val list = (0 until arr.length()).map { idx ->
                    val o = arr.getJSONObject(idx)
                    DailyClosingEntity(
                        id = o.getLong("id"),
                        date = o.getLong("date"),
                        openingCash = o.getDouble("openingCash"),
                        totalCashIn = o.getDouble("totalCashIn"),
                        totalCashOut = o.getDouble("totalCashOut"),
                        expectedCash = o.getDouble("expectedCash"),
                        actualCountedCash = o.getDouble("actualCountedCash"),
                        difference = o.getDouble("difference"),
                        notes = o.optString("notes"),
                        closedBy = o.optString("closedBy", "Owner")
                    )
                }
                db.cashBankDao().insertClosings(list)
                restored += list.size
            }
        }
        restored
    }

    private fun sha256(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}
