package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.*
import com.example.domain.UnitConverter
import kotlinx.coroutines.flow.Flow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class CartLineRequest(
    val product: ProductEntity,
    val unitUsed: String,
    val quantity: Double,
    val unitPrice: Double
)

data class PurchaseLineRequest(
    val product: ProductEntity,
    val unitUsed: String,
    val quantity: Double,
    val unitCost: Double
)

data class StoreResetOptions(
    val resetSalesAndPurchases: Boolean = false,
    val resetExpensesAndSalaries: Boolean = false,
    val resetStockMovementsAndSoldCounters: Boolean = false,
    val resetProductStockToZero: Boolean = false,
    val resetProductPricesToZero: Boolean = false,
    val resetCustomerAndSupplierBalances: Boolean = false,
    val resetCashAccountsToZero: Boolean = false,
    val resetFullSetupWizard: Boolean = false
)

class StoreRepository(private val db: AppDatabase) {

    private val profileDao = db.storeProfileDao()
    private val categoryDao = db.categoryDao()
    private val productDao = db.productDao()
    private val customerDao = db.customerDao()
    private val supplierDao = db.supplierDao()
    private val saleDao = db.saleDao()
    private val purchaseDao = db.purchaseDao()
    private val ledgerDao = db.ledgerDao()
    private val expenseDao = db.expenseDao()
    private val returnDao = db.returnExchangeDao()
    private val stockDao = db.stockMovementDao()
    private val cashBankDao = db.cashBankDao()
    private val backupAuditDao = db.backupAndAuditDao()

    val storeProfile: Flow<StoreProfileEntity?> = profileDao.observeProfile()
    val categories: Flow<List<CategoryEntity>> = categoryDao.observeAll()
    val products: Flow<List<ProductEntity>> = productDao.observeAllActive()
    val customers: Flow<List<CustomerEntity>> = customerDao.observeAll()
    val suppliers: Flow<List<SupplierEntity>> = supplierDao.observeAll()
    val sales: Flow<List<SaleInvoiceEntity>> = saleDao.observeAllInvoices()
    val saleItems: Flow<List<SaleItemEntity>> = saleDao.observeAllSaleItems()
    val purchases: Flow<List<PurchaseInvoiceEntity>> = purchaseDao.observeAllInvoices()
    val ledgerEntries: Flow<List<LedgerEntryEntity>> = ledgerDao.observeAll()
    val expenses: Flow<List<ExpenseEntity>> = expenseDao.observeAll()
    val returns: Flow<List<ReturnExchangeEntity>> = returnDao.observeAll()
    val stockMovements: Flow<List<StockMovementEntity>> = stockDao.observeAll()
    val accounts: Flow<List<CashBankAccountEntity>> = cashBankDao.observeAccounts()
    val cashTransactions: Flow<List<CashBankTransactionEntity>> = cashBankDao.observeTransactions()
    val dailyClosings: Flow<List<DailyClosingEntity>> = cashBankDao.observeClosings()
    val backups: Flow<List<BackupRecordEntity>> = backupAuditDao.observeBackups()
    val auditLogs: Flow<List<AuditLogEntity>> = backupAuditDao.observeAuditLogs()

    suspend fun ensureInitialized() {
        CatalogSeeder.seedIfNeeded(db)
    }

    suspend fun getProfileOnce(): StoreProfileEntity {
        ensureInitialized()
        return profileDao.getProfile() ?: StoreProfileEntity()
    }

    suspend fun completeFirstTimeSetup(
        profile: StoreProfileEntity,
        openingCashBalance: Double
    ) {
        db.withTransaction {
            val updated = profile.copy(
                id = 1,
                isSetupCompleted = true,
                updatedAt = System.currentTimeMillis()
            )
            profileDao.upsertProfile(updated)

            val cashAccount = cashBankDao.getDefaultCashAccount()
                ?: CashBankAccountEntity(
                    accountName = "Cash Drawer",
                    accountType = "CASH",
                    currentBalance = 0.0,
                    isDefault = true
                ).let { acc ->
                    val newId = cashBankDao.insertAccount(acc)
                    acc.copy(id = newId)
                }

            if (openingCashBalance != 0.0) {
                val newBal = UnitConverter.roundMoney(cashAccount.currentBalance + openingCashBalance)
                cashBankDao.updateAccount(cashAccount.copy(currentBalance = newBal))
                cashBankDao.insertTransaction(
                    CashBankTransactionEntity(
                        accountId = cashAccount.id,
                        accountName = cashAccount.accountName,
                        transactionType = "OPENING",
                        category = "Opening Cash Balance",
                        amount = openingCashBalance,
                        balanceAfter = newBal,
                        referenceNumber = "INIT-CASH",
                        notes = "First-time setup opening cash"
                    )
                )
            }

            logAuditInternal(
                action = "SETUP_COMPLETED",
                entityType = "STORE_PROFILE",
                entityId = 1L,
                details = "Store '${updated.storeName}' initialized with opening cash $openingCashBalance",
                performedBy = updated.adminName.ifBlank { updated.ownerName }
            )
        }
    }

    suspend fun updateStoreProfile(profile: StoreProfileEntity, performedBy: String = "Owner") {
        db.withTransaction {
            profileDao.upsertProfile(profile.copy(id = 1, updatedAt = System.currentTimeMillis()))
            logAuditInternal("UPDATE_PROFILE", "STORE_PROFILE", 1L, "Updated store settings for ${profile.storeName}", performedBy)
        }
    }

    suspend fun addCategory(name: String, urduName: String, isWire: Boolean, performedBy: String = "Owner"): Long {
        return db.withTransaction {
            val id = categoryDao.insert(
                CategoryEntity(
                    name = name.trim(),
                    urduName = urduName.trim(),
                    isWireCategory = isWire,
                    isPreloaded = false,
                    sortOrder = 100
                )
            )
            logAuditInternal("CREATE_CATEGORY", "CATEGORY", id, "Added category $name", performedBy)
            id
        }
    }

    suspend fun saveProduct(product: ProductEntity, openingStockNote: String = "Initial/Edit Stock", performedBy: String = "Owner"): Long {
        return db.withTransaction {
            val now = System.currentTimeMillis()
            val isNew = product.id == 0L
            val existing = if (!isNew) productDao.getById(product.id) else null
            val avgCost = if (product.averagePurchaseCost > 0.0) {
                product.averagePurchaseCost
            } else {
                product.purchasePrice
            }
            val clean = product.copy(
                averagePurchaseCost = avgCost,
                lastPurchasePrice = if (product.lastPurchasePrice > 0.0) product.lastPurchasePrice else product.purchasePrice,
                updatedAt = now,
                createdAt = if (isNew) now else product.createdAt
            )
            val savedId = if (isNew) {
                productDao.insert(clean)
            } else {
                productDao.update(clean)
                clean.id
            }

            if (isNew && clean.currentStock > 0.0) {
                stockDao.insert(
                    StockMovementEntity(
                        productId = savedId,
                        productName = clean.name,
                        movementType = "OPENING",
                        quantityChangeBase = clean.currentStock,
                        stockAfterBase = clean.currentStock,
                        unitUsed = clean.baseUnit,
                        originalQty = clean.currentStock,
                        referenceNumber = "OPEN-$savedId",
                        notes = openingStockNote
                    )
                )
            } else if (existing != null && existing.currentStock != clean.currentStock) {
                val diff = clean.currentStock - existing.currentStock
                stockDao.insert(
                    StockMovementEntity(
                        productId = savedId,
                        productName = clean.name,
                        movementType = if (diff >= 0) "ADJUSTMENT_ADD" else "ADJUSTMENT_SUB",
                        quantityChangeBase = diff,
                        stockAfterBase = clean.currentStock,
                        unitUsed = clean.baseUnit,
                        originalQty = kotlin.math.abs(diff),
                        referenceNumber = "EDIT-$savedId",
                        notes = "Stock adjusted during product edit"
                    )
                )
            }
            logAuditInternal(
                if (isNew) "CREATE_PRODUCT" else "UPDATE_PRODUCT",
                "PRODUCT",
                savedId,
                "${if (isNew) "Created" else "Updated"} ${clean.name} (Stock: ${clean.currentStock} ${clean.baseUnit})",
                performedBy
            )
            savedId
        }
    }

    suspend fun deleteProduct(product: ProductEntity, performedBy: String = "Owner") {
        db.withTransaction {
            productDao.softDelete(product.id)
            logAuditInternal("DELETE_PRODUCT", "PRODUCT", product.id, "Deleted product ${product.name}", performedBy)
        }
    }

    suspend fun adjustStock(
        productId: Long,
        movementType: String, // ADJUSTMENT_ADD, ADJUSTMENT_SUB, DAMAGED, PHYSICAL_COUNT
        quantityInUnit: Double,
        unitUsed: String,
        notes: String,
        performedBy: String = "Owner"
    ): Result<Unit> = runCatching {
        db.withTransaction {
            val p = productDao.getById(productId) ?: error("Product not found")
            val baseQty = UnitConverter.toBaseUnit(quantityInUnit, unitUsed, p)
            val newStock: Double
            val delta: Double
            when (movementType) {
                "ADJUSTMENT_ADD" -> {
                    delta = baseQty
                    newStock = p.currentStock + baseQty
                }
                "ADJUSTMENT_SUB", "DAMAGED" -> {
                    if (p.currentStock < baseQty) error("Insufficient stock for adjustment")
                    delta = -baseQty
                    newStock = p.currentStock - baseQty
                }
                "PHYSICAL_COUNT" -> {
                    delta = baseQty - p.currentStock
                    newStock = baseQty
                }
                else -> error("Unknown movement type: $movementType")
            }
            productDao.update(p.copy(currentStock = newStock, updatedAt = System.currentTimeMillis()))
            stockDao.insert(
                StockMovementEntity(
                    productId = p.id,
                    productName = p.name,
                    movementType = movementType,
                    quantityChangeBase = delta,
                    stockAfterBase = newStock,
                    unitUsed = unitUsed,
                    originalQty = quantityInUnit,
                    referenceNumber = "ADJ-${System.currentTimeMillis() % 100000}",
                    notes = notes
                )
            )
            logAuditInternal("STOCK_$movementType", "PRODUCT", p.id, "${p.name}: $delta ${p.baseUnit} ($notes)", performedBy)
        }
    }

    suspend fun completeSale(
        lines: List<CartLineRequest>,
        customer: CustomerEntity?,
        discountAmount: Double,
        additionalCharges: Double,
        paidAmount: Double,
        paymentMode: String, // CASH, CREDIT, PARTIAL, BANK, WALLET
        accountId: Long? = null,
        notes: String = "",
        createdBy: String = "Owner",
        customerNameOverride: String = "",
        customerPhoneOverride: String = "",
        customSaleDate: Long? = null,
        hasWarranty: Boolean = false,
        warrantyMonths: Int = 0,
        warrantyExpiryDate: Long? = null,
        warrantyTerms: String = ""
    ): Result<SaleInvoiceEntity> = runCatching {
        if (lines.isEmpty()) error("Cart is empty")

        db.withTransaction {
            val now = customSaleDate ?: System.currentTimeMillis()
            val invNum = generateDocNumber("INV")
            var subtotal = 0.0
            var totalCogs = 0.0

            val preparedItems = mutableListOf<SaleItemEntity>()

            for (line in lines) {
                if (line.quantity <= 0.0) error("Invalid quantity for ${line.product.name}")
                val freshProduct = productDao.getById(line.product.id)
                    ?: error("Product ${line.product.name} not found")
                val baseToDeduct = UnitConverter.toBaseUnit(line.quantity, line.unitUsed, freshProduct)
                if (freshProduct.currentStock + 1e-6 < baseToDeduct) {
                    val availInUnit = UnitConverter.fromBaseUnit(freshProduct.currentStock, line.unitUsed, freshProduct)
                    error(
                        "Insufficient stock for ${freshProduct.name}. Available: " +
                            "${UnitConverter.formatQuantity(availInUnit)} ${line.unitUsed}"
                    )
                }

                val lineTotal = UnitConverter.roundMoney(line.quantity * line.unitPrice)
                val costPerBase = if (freshProduct.averagePurchaseCost > 0.0) {
                    freshProduct.averagePurchaseCost
                } else {
                    freshProduct.purchasePrice
                }
                val lineCogs = UnitConverter.roundMoney(baseToDeduct * costPerBase)
                val lineProfit = UnitConverter.roundMoney(lineTotal - lineCogs)

                subtotal += lineTotal
                totalCogs += lineCogs

                val newStock = (freshProduct.currentStock - baseToDeduct).coerceAtLeast(0.0)
                productDao.update(
                    freshProduct.copy(
                        currentStock = newStock,
                        totalSoldQty = freshProduct.totalSoldQty + baseToDeduct,
                        lastSoldAt = now,
                        updatedAt = now
                    )
                )

                preparedItems.add(
                    SaleItemEntity(
                        saleInvoiceId = 0L,
                        productId = freshProduct.id,
                        productName = freshProduct.name,
                        sku = freshProduct.sku,
                        unitUsed = line.unitUsed,
                        quantitySold = line.quantity,
                        baseQuantityDeducted = baseToDeduct,
                        unitPrice = line.unitPrice,
                        costPricePerBaseUnit = costPerBase,
                        lineTotal = lineTotal,
                        lineCogs = lineCogs,
                        lineProfit = lineProfit,
                        warrantyMonths = freshProduct.warrantyMonths
                    )
                )
            }

            val netTotal = UnitConverter.roundMoney((subtotal - discountAmount + additionalCharges).coerceAtLeast(0.0))
            val actualPaid = UnitConverter.roundMoney(
                when (paymentMode) {
                    "CREDIT" -> 0.0
                    "CASH", "BANK", "WALLET" -> if (paidAmount <= 0.0) netTotal else paidAmount.coerceAtMost(netTotal)
                    else -> paidAmount.coerceIn(0.0, netTotal)
                }
            )
            val remaining = UnitConverter.roundMoney((netTotal - actualPaid).coerceAtLeast(0.0))
            if (remaining > 0.0 && customer == null) {
                error("Please select a Customer for Credit or Partial payment sale")
            }

            val grossProfit = UnitConverter.roundMoney(netTotal - totalCogs)
            val resolvedCustomerName = customer?.name
                ?: customerNameOverride.trim().ifBlank { "Walk-in Customer" }
            val resolvedCustomerPhone = customerPhoneOverride.trim().ifBlank { customer?.phone.orEmpty() }
            val invoice = SaleInvoiceEntity(
                invoiceNumber = invNum,
                customerId = customer?.id,
                customerName = resolvedCustomerName,
                customerPhone = resolvedCustomerPhone,
                saleDate = now,
                subtotal = UnitConverter.roundMoney(subtotal),
                discountAmount = UnitConverter.roundMoney(discountAmount),
                additionalCharges = UnitConverter.roundMoney(additionalCharges),
                netTotal = netTotal,
                totalCogs = UnitConverter.roundMoney(totalCogs),
                grossProfit = grossProfit,
                paidAmount = actualPaid,
                remainingBalance = remaining,
                paymentMode = paymentMode,
                status = "COMPLETED",
                notes = notes,
                createdBy = createdBy,
                hasWarranty = hasWarranty,
                warrantyMonths = if (hasWarranty) warrantyMonths.coerceAtLeast(0) else 0,
                warrantyExpiryDate = if (hasWarranty) warrantyExpiryDate else null,
                warrantyTerms = if (hasWarranty) warrantyTerms.trim() else ""
            )
            val invoiceId = saleDao.insertInvoice(invoice)
            saleDao.insertItems(preparedItems.map { it.copy(saleInvoiceId = invoiceId) })

            // Record stock movements
            preparedItems.forEach { item ->
                val updatedProd = productDao.getById(item.productId)
                stockDao.insert(
                    StockMovementEntity(
                        productId = item.productId,
                        productName = item.productName,
                        movementType = "SALE_OUT",
                        quantityChangeBase = -item.baseQuantityDeducted,
                        stockAfterBase = updatedProd?.currentStock ?: 0.0,
                        unitUsed = item.unitUsed,
                        originalQty = item.quantitySold,
                        referenceNumber = invNum,
                        notes = "Sold to ${invoice.customerName}",
                        date = now
                    )
                )
            }

            // Update customer ledger if customer attached
            if (customer != null) {
                val freshCust = customerDao.getById(customer.id) ?: customer
                val balAfterSale = UnitConverter.roundMoney(freshCust.currentBalance + netTotal)
                ledgerDao.insert(
                    LedgerEntryEntity(
                        partyType = "CUSTOMER",
                        partyId = freshCust.id,
                        partyName = freshCust.name,
                        entryType = "SALE_INVOICE",
                        referenceId = invoiceId,
                        referenceNumber = invNum,
                        debit = netTotal,
                        credit = 0.0,
                        balanceAfter = balAfterSale,
                        paymentMethod = paymentMode,
                        date = now,
                        notes = "Sale Invoice $invNum"
                    )
                )
                var finalCustBal = balAfterSale
                if (actualPaid > 0.0) {
                    finalCustBal = UnitConverter.roundMoney(balAfterSale - actualPaid)
                    ledgerDao.insert(
                        LedgerEntryEntity(
                            partyType = "CUSTOMER",
                            partyId = freshCust.id,
                            partyName = freshCust.name,
                            entryType = "SALE_PAYMENT",
                            referenceId = invoiceId,
                            referenceNumber = invNum,
                            debit = 0.0,
                            credit = actualPaid,
                            balanceAfter = finalCustBal,
                            paymentMethod = paymentMode,
                            date = now,
                            notes = "Paid on Invoice $invNum"
                        )
                    )
                }
                customerDao.update(
                    freshCust.copy(
                        currentBalance = finalCustBal,
                        totalPurchases = UnitConverter.roundMoney(freshCust.totalPurchases + netTotal)
                    )
                )
            }

            // Record Cash/Bank inflow for paidAmount
            if (actualPaid > 0.0) {
                val targetAccount = resolveAccount(accountId, paymentMode)
                if (targetAccount != null) {
                    val newBal = UnitConverter.roundMoney(targetAccount.currentBalance + actualPaid)
                    cashBankDao.updateAccount(targetAccount.copy(currentBalance = newBal))
                    cashBankDao.insertTransaction(
                        CashBankTransactionEntity(
                            accountId = targetAccount.id,
                            accountName = targetAccount.accountName,
                            transactionType = "CASH_IN",
                            category = "Sales Receipt",
                            amount = actualPaid,
                            balanceAfter = newBal,
                            referenceNumber = invNum,
                            notes = "Sale to ${invoice.customerName}",
                            date = now
                        )
                    )
                }
            }

            logAuditInternal("COMPLETE_SALE", "SALE_INVOICE", invoiceId, "$invNum: $netTotal (Paid: $actualPaid)", createdBy)
            invoice.copy(id = invoiceId)
        }
    }

    suspend fun completePurchase(
        lines: List<PurchaseLineRequest>,
        supplier: SupplierEntity?,
        customInvoiceNumber: String,
        discountAmount: Double,
        additionalExpenses: Double,
        taxAmount: Double,
        paidAmount: Double,
        paymentMode: String,
        accountId: Long? = null,
        notes: String = "",
        performedBy: String = "Owner"
    ): Result<PurchaseInvoiceEntity> = runCatching {
        if (lines.isEmpty()) error("Purchase list is empty")

        db.withTransaction {
            val now = System.currentTimeMillis()
            val invNum = customInvoiceNumber.ifBlank { generateDocNumber("PUR") }
            var subtotal = 0.0
            val preparedItems = mutableListOf<PurchaseItemEntity>()

            for (line in lines) {
                if (line.quantity <= 0.0) error("Invalid quantity for ${line.product.name}")
                val freshProd = productDao.getById(line.product.id) ?: error("Product not found")
                val baseAdded = UnitConverter.toBaseUnit(line.quantity, line.unitUsed, freshProd)
                val lineTotal = UnitConverter.roundMoney(line.quantity * line.unitCost)
                subtotal += lineTotal

                val costPerBase = UnitConverter.purchaseCostPerBaseUnit(line.unitCost, line.unitUsed, freshProd)
                val existingStock = freshProd.currentStock.coerceAtLeast(0.0)
                val existingAvg = if (freshProd.averagePurchaseCost > 0.0) freshProd.averagePurchaseCost else costPerBase
                val newTotalStock = existingStock + baseAdded
                val newAvgCost = if (newTotalStock > 0.0) {
                    ((existingStock * existingAvg) + (baseAdded * costPerBase)) / newTotalStock
                } else costPerBase

                productDao.update(
                    freshProd.copy(
                        currentStock = newTotalStock,
                        purchasePrice = costPerBase,
                        lastPurchasePrice = costPerBase,
                        averagePurchaseCost = newAvgCost,
                        supplierId = supplier?.id ?: freshProd.supplierId,
                        supplierName = supplier?.name ?: freshProd.supplierName,
                        updatedAt = now
                    )
                )

                preparedItems.add(
                    PurchaseItemEntity(
                        purchaseInvoiceId = 0L,
                        productId = freshProd.id,
                        productName = freshProd.name,
                        unitUsed = line.unitUsed,
                        quantityPurchased = line.quantity,
                        baseQuantityAdded = baseAdded,
                        unitCost = line.unitCost,
                        lineTotal = lineTotal
                    )
                )
            }

            val netTotal = UnitConverter.roundMoney((subtotal - discountAmount + additionalExpenses + taxAmount).coerceAtLeast(0.0))
            val actualPaid = UnitConverter.roundMoney(
                when (paymentMode) {
                    "CREDIT" -> 0.0
                    "CASH", "BANK" -> if (paidAmount <= 0.0) netTotal else paidAmount.coerceAtMost(netTotal)
                    else -> paidAmount.coerceIn(0.0, netTotal)
                }
            )
            val remaining = UnitConverter.roundMoney((netTotal - actualPaid).coerceAtLeast(0.0))

            val invoice = PurchaseInvoiceEntity(
                invoiceNumber = invNum,
                supplierId = supplier?.id,
                supplierName = supplier?.name ?: "Cash Supplier",
                purchaseDate = now,
                subtotal = UnitConverter.roundMoney(subtotal),
                discountAmount = UnitConverter.roundMoney(discountAmount),
                additionalExpenses = UnitConverter.roundMoney(additionalExpenses),
                taxAmount = UnitConverter.roundMoney(taxAmount),
                netTotal = netTotal,
                paidAmount = actualPaid,
                remainingBalance = remaining,
                paymentMode = paymentMode,
                status = "COMPLETED",
                notes = notes
            )
            val invoiceId = purchaseDao.insertInvoice(invoice)
            purchaseDao.insertItems(preparedItems.map { it.copy(purchaseInvoiceId = invoiceId) })

            preparedItems.forEach { item ->
                val updatedProd = productDao.getById(item.productId)
                stockDao.insert(
                    StockMovementEntity(
                        productId = item.productId,
                        productName = item.productName,
                        movementType = "PURCHASE_IN",
                        quantityChangeBase = item.baseQuantityAdded,
                        stockAfterBase = updatedProd?.currentStock ?: 0.0,
                        unitUsed = item.unitUsed,
                        originalQty = item.quantityPurchased,
                        referenceNumber = invNum,
                        notes = "Purchased from ${invoice.supplierName}",
                        date = now
                    )
                )
            }

            if (supplier != null) {
                val freshSup = supplierDao.getById(supplier.id) ?: supplier
                val balAfterBill = UnitConverter.roundMoney(freshSup.currentBalance + netTotal)
                ledgerDao.insert(
                    LedgerEntryEntity(
                        partyType = "SUPPLIER",
                        partyId = freshSup.id,
                        partyName = freshSup.name,
                        entryType = "PURCHASE_INVOICE",
                        referenceId = invoiceId,
                        referenceNumber = invNum,
                        debit = 0.0,
                        credit = netTotal,
                        balanceAfter = balAfterBill,
                        paymentMethod = paymentMode,
                        date = now,
                        notes = "Purchase Bill $invNum"
                    )
                )
                var finalBal = balAfterBill
                if (actualPaid > 0.0) {
                    finalBal = UnitConverter.roundMoney(balAfterBill - actualPaid)
                    ledgerDao.insert(
                        LedgerEntryEntity(
                            partyType = "SUPPLIER",
                            partyId = freshSup.id,
                            partyName = freshSup.name,
                            entryType = "PURCHASE_PAYMENT",
                            referenceId = invoiceId,
                            referenceNumber = invNum,
                            debit = actualPaid,
                            credit = 0.0,
                            balanceAfter = finalBal,
                            paymentMethod = paymentMode,
                            date = now,
                            notes = "Paid on Bill $invNum"
                        )
                    )
                }
                supplierDao.update(
                    freshSup.copy(
                        currentBalance = finalBal,
                        totalSupplied = UnitConverter.roundMoney(freshSup.totalSupplied + netTotal)
                    )
                )
            }

            if (actualPaid > 0.0) {
                val targetAccount = resolveAccount(accountId, paymentMode)
                if (targetAccount != null) {
                    val newBal = UnitConverter.roundMoney(targetAccount.currentBalance - actualPaid)
                    cashBankDao.updateAccount(targetAccount.copy(currentBalance = newBal))
                    cashBankDao.insertTransaction(
                        CashBankTransactionEntity(
                            accountId = targetAccount.id,
                            accountName = targetAccount.accountName,
                            transactionType = "CASH_OUT",
                            category = "Inventory Purchase Payment",
                            amount = actualPaid,
                            balanceAfter = newBal,
                            referenceNumber = invNum,
                            notes = "Paid to ${invoice.supplierName}",
                            date = now
                        )
                    )
                }
            }

            logAuditInternal("COMPLETE_PURCHASE", "PURCHASE_INVOICE", invoiceId, "$invNum: $netTotal", performedBy)
            invoice.copy(id = invoiceId)
        }
    }

    suspend fun saveCustomer(customer: CustomerEntity, performedBy: String = "Owner"): Long {
        return db.withTransaction {
            val isNew = customer.id == 0L
            val saved = if (isNew) {
                customer.copy(currentBalance = customer.openingBalance)
            } else customer
            val id = if (isNew) customerDao.insert(saved) else {
                customerDao.update(saved)
                saved.id
            }
            if (isNew && saved.openingBalance != 0.0) {
                ledgerDao.insert(
                    LedgerEntryEntity(
                        partyType = "CUSTOMER",
                        partyId = id,
                        partyName = saved.name,
                        entryType = "OPENING",
                        referenceNumber = "OPEN-CUST-$id",
                        debit = saved.openingBalance,
                        credit = 0.0,
                        balanceAfter = saved.openingBalance,
                        notes = "Opening Balance"
                    )
                )
            }
            logAuditInternal(if (isNew) "ADD_CUSTOMER" else "EDIT_CUSTOMER", "CUSTOMER", id, saved.name, performedBy)
            id
        }
    }

    suspend fun collectCustomerPayment(
        customerId: Long,
        amount: Double,
        paymentMethod: String,
        accountId: Long? = null,
        notes: String = "",
        performedBy: String = "Owner"
    ): Result<Unit> = runCatching {
        if (amount <= 0.0) error("Payment amount must be positive")
        db.withTransaction {
            val now = System.currentTimeMillis()
            val c = customerDao.getById(customerId) ?: error("Customer not found")
            val newBal = UnitConverter.roundMoney(c.currentBalance - amount)
            customerDao.update(c.copy(currentBalance = newBal))
            val ref = generateDocNumber("REC")
            ledgerDao.insert(
                LedgerEntryEntity(
                    partyType = "CUSTOMER",
                    partyId = c.id,
                    partyName = c.name,
                    entryType = "PAYMENT_RECEIVED",
                    referenceNumber = ref,
                    debit = 0.0,
                    credit = amount,
                    balanceAfter = newBal,
                    paymentMethod = paymentMethod,
                    date = now,
                    notes = notes.ifBlank { "Payment collected" }
                )
            )
            val targetAccount = resolveAccount(accountId, paymentMethod)
            if (targetAccount != null) {
                val accBal = UnitConverter.roundMoney(targetAccount.currentBalance + amount)
                cashBankDao.updateAccount(targetAccount.copy(currentBalance = accBal))
                cashBankDao.insertTransaction(
                    CashBankTransactionEntity(
                        accountId = targetAccount.id,
                        accountName = targetAccount.accountName,
                        transactionType = "CASH_IN",
                        category = "Customer Collection",
                        amount = amount,
                        balanceAfter = accBal,
                        referenceNumber = ref,
                        notes = "Received from ${c.name}",
                        date = now
                    )
                )
            }
            logAuditInternal("CUSTOMER_PAYMENT", "CUSTOMER", c.id, "Collected $amount from ${c.name}", performedBy)
        }
    }

    suspend fun saveSupplier(supplier: SupplierEntity, performedBy: String = "Owner"): Long {
        return db.withTransaction {
            val isNew = supplier.id == 0L
            val saved = if (isNew) supplier.copy(currentBalance = supplier.openingBalance) else supplier
            val id = if (isNew) supplierDao.insert(saved) else {
                supplierDao.update(saved)
                saved.id
            }
            if (isNew && saved.openingBalance != 0.0) {
                ledgerDao.insert(
                    LedgerEntryEntity(
                        partyType = "SUPPLIER",
                        partyId = id,
                        partyName = saved.name,
                        entryType = "OPENING",
                        referenceNumber = "OPEN-SUP-$id",
                        debit = 0.0,
                        credit = saved.openingBalance,
                        balanceAfter = saved.openingBalance,
                        notes = "Opening Payable"
                    )
                )
            }
            logAuditInternal(if (isNew) "ADD_SUPPLIER" else "EDIT_SUPPLIER", "SUPPLIER", id, saved.name, performedBy)
            id
        }
    }

    suspend fun paySupplier(
        supplierId: Long,
        amount: Double,
        paymentMethod: String,
        accountId: Long? = null,
        notes: String = "",
        performedBy: String = "Owner"
    ): Result<Unit> = runCatching {
        if (amount <= 0.0) error("Payment amount must be positive")
        db.withTransaction {
            val now = System.currentTimeMillis()
            val s = supplierDao.getById(supplierId) ?: error("Supplier not found")
            val newBal = UnitConverter.roundMoney(s.currentBalance - amount)
            supplierDao.update(s.copy(currentBalance = newBal))
            val ref = generateDocNumber("PAY")
            ledgerDao.insert(
                LedgerEntryEntity(
                    partyType = "SUPPLIER",
                    partyId = s.id,
                    partyName = s.name,
                    entryType = "PAYMENT_PAID",
                    referenceNumber = ref,
                    debit = amount,
                    credit = 0.0,
                    balanceAfter = newBal,
                    paymentMethod = paymentMethod,
                    date = now,
                    notes = notes.ifBlank { "Payment to supplier" }
                )
            )
            val targetAccount = resolveAccount(accountId, paymentMethod)
            if (targetAccount != null) {
                val accBal = UnitConverter.roundMoney(targetAccount.currentBalance - amount)
                cashBankDao.updateAccount(targetAccount.copy(currentBalance = accBal))
                cashBankDao.insertTransaction(
                    CashBankTransactionEntity(
                        accountId = targetAccount.id,
                        accountName = targetAccount.accountName,
                        transactionType = "CASH_OUT",
                        category = "Supplier Payment",
                        amount = amount,
                        balanceAfter = accBal,
                        referenceNumber = ref,
                        notes = "Paid to ${s.name}",
                        date = now
                    )
                )
            }
            logAuditInternal("SUPPLIER_PAYMENT", "SUPPLIER", s.id, "Paid $amount to ${s.name}", performedBy)
        }
    }

    suspend fun recordExpense(
        category: String,
        title: String,
        amount: Double,
        paymentMethod: String,
        accountId: Long? = null,
        notes: String = "",
        performedBy: String = "Owner"
    ): Result<Unit> = runCatching {
        if (amount <= 0.0) error("Expense amount must be positive")
        db.withTransaction {
            val now = System.currentTimeMillis()
            val id = expenseDao.insert(
                ExpenseEntity(
                    category = category,
                    title = title,
                    amount = UnitConverter.roundMoney(amount),
                    paymentMethod = paymentMethod,
                    date = now,
                    notes = notes
                )
            )
            val targetAccount = resolveAccount(accountId, paymentMethod)
            if (targetAccount != null) {
                val accBal = UnitConverter.roundMoney(targetAccount.currentBalance - amount)
                cashBankDao.updateAccount(targetAccount.copy(currentBalance = accBal))
                cashBankDao.insertTransaction(
                    CashBankTransactionEntity(
                        accountId = targetAccount.id,
                        accountName = targetAccount.accountName,
                        transactionType = "CASH_OUT",
                        category = "Expense: $category",
                        amount = amount,
                        balanceAfter = accBal,
                        referenceNumber = "EXP-$id",
                        notes = title,
                        date = now
                    )
                )
            }
            logAuditInternal("ADD_EXPENSE", "EXPENSE", id, "$category - $title: $amount", performedBy)
        }
    }

    suspend fun deleteExpense(expense: ExpenseEntity, performedBy: String = "Owner") {
        db.withTransaction {
            expenseDao.delete(expense)
            logAuditInternal("DELETE_EXPENSE", "EXPENSE", expense.id, "Deleted expense ${expense.title}", performedBy)
        }
    }

    suspend fun processCustomerReturn(
        invoice: SaleInvoiceEntity?,
        product: ProductEntity,
        unitUsed: String,
        quantity: Double,
        unitPrice: Double,
        isDamaged: Boolean,
        refundToCash: Boolean,
        reason: String,
        performedBy: String = "Owner"
    ): Result<Unit> = runCatching {
        if (quantity <= 0.0) error("Return quantity must be positive")
        db.withTransaction {
            val now = System.currentTimeMillis()
            val freshProd = productDao.getById(product.id) ?: error("Product not found")
            val baseQty = UnitConverter.toBaseUnit(quantity, unitUsed, freshProd)
            val refundAmount = UnitConverter.roundMoney(quantity * unitPrice)
            val retNum = generateDocNumber("RET")

            val newStock = if (isDamaged) freshProd.currentStock else freshProd.currentStock + baseQty
            if (!isDamaged) {
                productDao.update(freshProd.copy(currentStock = newStock, updatedAt = now))
            }

            stockDao.insert(
                StockMovementEntity(
                    productId = freshProd.id,
                    productName = freshProd.name,
                    movementType = if (isDamaged) "DAMAGED" else "RETURN_IN",
                    quantityChangeBase = if (isDamaged) 0.0 else baseQty,
                    stockAfterBase = newStock,
                    unitUsed = unitUsed,
                    originalQty = quantity,
                    referenceNumber = retNum,
                    notes = "Customer return: $reason",
                    date = now
                )
            )

            returnDao.insert(
                ReturnExchangeEntity(
                    returnNumber = retNum,
                    returnType = "CUSTOMER_RETURN",
                    originalInvoiceId = invoice?.id,
                    originalInvoiceNumber = invoice?.invoiceNumber ?: "",
                    partyId = invoice?.customerId,
                    partyName = invoice?.customerName ?: "Walk-in Customer",
                    productId = freshProd.id,
                    productName = freshProd.name,
                    unitUsed = unitUsed,
                    quantity = quantity,
                    baseQuantityAdjusted = baseQty,
                    unitPrice = unitPrice,
                    totalRefundAmount = refundAmount,
                    reason = reason,
                    stockCondition = if (isDamaged) "DAMAGED" else "GOOD",
                    date = now
                )
            )

            if (invoice != null) {
                saleDao.updateInvoice(invoice.copy(status = "PARTIAL_RETURN"))
                if (!refundToCash && invoice.customerId != null) {
                    val c = customerDao.getById(invoice.customerId)
                    if (c != null) {
                        val bal = UnitConverter.roundMoney(c.currentBalance - refundAmount)
                        customerDao.update(c.copy(currentBalance = bal))
                        ledgerDao.insert(
                            LedgerEntryEntity(
                                partyType = "CUSTOMER",
                                partyId = c.id,
                                partyName = c.name,
                                entryType = "RETURN_CREDIT",
                                referenceNumber = retNum,
                                debit = 0.0,
                                credit = refundAmount,
                                balanceAfter = bal,
                                date = now,
                                notes = "Return credit for ${freshProd.name}"
                            )
                        )
                    }
                }
            }

            if (refundToCash) {
                val cashAcc = cashBankDao.getDefaultCashAccount()
                if (cashAcc != null) {
                    val newBal = UnitConverter.roundMoney(cashAcc.currentBalance - refundAmount)
                    cashBankDao.updateAccount(cashAcc.copy(currentBalance = newBal))
                    cashBankDao.insertTransaction(
                        CashBankTransactionEntity(
                            accountId = cashAcc.id,
                            accountName = cashAcc.accountName,
                            transactionType = "CASH_OUT",
                            category = "Customer Return Refund",
                            amount = refundAmount,
                            balanceAfter = newBal,
                            referenceNumber = retNum,
                            notes = "Refund for ${freshProd.name}",
                            date = now
                        )
                    )
                }
            }
            logAuditInternal("CUSTOMER_RETURN", "RETURN", freshProd.id, "$retNum: ${freshProd.name} ($quantity $unitUsed)", performedBy)
        }
    }

    suspend fun processSupplierReturn(
        supplier: SupplierEntity?,
        product: ProductEntity,
        unitUsed: String,
        quantity: Double,
        unitCost: Double,
        refundToCash: Boolean,
        reason: String,
        performedBy: String = "Owner"
    ): Result<Unit> = runCatching {
        if (quantity <= 0.0) error("Return quantity must be positive")
        db.withTransaction {
            val now = System.currentTimeMillis()
            val freshProd = productDao.getById(product.id) ?: error("Product not found")
            val baseQty = UnitConverter.toBaseUnit(quantity, unitUsed, freshProd)
            if (freshProd.currentStock + 1e-6 < baseQty) error("Insufficient stock to return to supplier")

            val newStock = (freshProd.currentStock - baseQty).coerceAtLeast(0.0)
            val totalReturnVal = UnitConverter.roundMoney(quantity * unitCost)
            val retNum = generateDocNumber("SRET")

            productDao.update(freshProd.copy(currentStock = newStock, updatedAt = now))
            stockDao.insert(
                StockMovementEntity(
                    productId = freshProd.id,
                    productName = freshProd.name,
                    movementType = "RETURN_OUT",
                    quantityChangeBase = -baseQty,
                    stockAfterBase = newStock,
                    unitUsed = unitUsed,
                    originalQty = quantity,
                    referenceNumber = retNum,
                    notes = "Supplier return: $reason",
                    date = now
                )
            )
            returnDao.insert(
                ReturnExchangeEntity(
                    returnNumber = retNum,
                    returnType = "SUPPLIER_RETURN",
                    partyId = supplier?.id,
                    partyName = supplier?.name ?: "Cash Supplier",
                    productId = freshProd.id,
                    productName = freshProd.name,
                    unitUsed = unitUsed,
                    quantity = quantity,
                    baseQuantityAdjusted = baseQty,
                    unitPrice = unitCost,
                    totalRefundAmount = totalReturnVal,
                    reason = reason,
                    date = now
                )
            )
            if (!refundToCash && supplier != null) {
                val freshSup = supplierDao.getById(supplier.id)
                if (freshSup != null) {
                    val newBal = UnitConverter.roundMoney(freshSup.currentBalance - totalReturnVal)
                    supplierDao.update(freshSup.copy(currentBalance = newBal))
                    ledgerDao.insert(
                        LedgerEntryEntity(
                            partyType = "SUPPLIER",
                            partyId = freshSup.id,
                            partyName = freshSup.name,
                            entryType = "RETURN_DEBIT",
                            referenceNumber = retNum,
                            debit = totalReturnVal,
                            credit = 0.0,
                            balanceAfter = newBal,
                            date = now,
                            notes = "Returned ${freshProd.name}"
                        )
                    )
                }
            } else if (refundToCash) {
                val cashAcc = cashBankDao.getDefaultCashAccount()
                if (cashAcc != null) {
                    val newBal = UnitConverter.roundMoney(cashAcc.currentBalance + totalReturnVal)
                    cashBankDao.updateAccount(cashAcc.copy(currentBalance = newBal))
                    cashBankDao.insertTransaction(
                        CashBankTransactionEntity(
                            accountId = cashAcc.id,
                            accountName = cashAcc.accountName,
                            transactionType = "CASH_IN",
                            category = "Supplier Return Refund",
                            amount = totalReturnVal,
                            balanceAfter = newBal,
                            referenceNumber = retNum,
                            notes = "Refund from ${supplier?.name ?: "Supplier"}",
                            date = now
                        )
                    )
                }
            }
            logAuditInternal("SUPPLIER_RETURN", "RETURN", freshProd.id, "$retNum: ${freshProd.name}", performedBy)
        }
    }

    suspend fun processProductExchange(
        returnedProduct: ProductEntity,
        returnedUnit: String,
        returnedQty: Double,
        returnedUnitPrice: Double,
        newProduct: ProductEntity,
        newUnit: String,
        newQty: Double,
        newUnitPrice: Double,
        reason: String,
        performedBy: String = "Owner"
    ): Result<Double> = runCatching {
        if (returnedQty <= 0.0 || newQty <= 0.0) error("Quantities must be positive")
        db.withTransaction {
            val now = System.currentTimeMillis()
            val freshRet = productDao.getById(returnedProduct.id) ?: error("Returned product not found")
            val freshNew = productDao.getById(newProduct.id) ?: error("Replacement product not found")
            val retBase = UnitConverter.toBaseUnit(returnedQty, returnedUnit, freshRet)
            val newBase = UnitConverter.toBaseUnit(newQty, newUnit, freshNew)
            if (freshNew.currentStock + 1e-6 < newBase) error("Insufficient stock for replacement ${freshNew.name}")

            val retStockAfter = freshRet.currentStock + retBase
            productDao.update(freshRet.copy(currentStock = retStockAfter, updatedAt = now))

            // Reload freshNew in case same product
            val reloadedNew = productDao.getById(newProduct.id)!!
            val newStockAfter = (reloadedNew.currentStock - newBase).coerceAtLeast(0.0)
            productDao.update(reloadedNew.copy(currentStock = newStockAfter, updatedAt = now))

            val exNum = generateDocNumber("EXC")
            val retValue = UnitConverter.roundMoney(returnedQty * returnedUnitPrice)
            val newValue = UnitConverter.roundMoney(newQty * newUnitPrice)
            val netDifference = UnitConverter.roundMoney(newValue - retValue) // >0 customer pays, <0 customer refunded

            stockDao.insert(
                StockMovementEntity(
                    productId = freshRet.id,
                    productName = freshRet.name,
                    movementType = "RETURN_IN",
                    quantityChangeBase = retBase,
                    stockAfterBase = retStockAfter,
                    unitUsed = returnedUnit,
                    originalQty = returnedQty,
                    referenceNumber = exNum,
                    notes = "Exchange returned: $reason",
                    date = now
                )
            )
            stockDao.insert(
                StockMovementEntity(
                    productId = reloadedNew.id,
                    productName = reloadedNew.name,
                    movementType = "SALE_OUT",
                    quantityChangeBase = -newBase,
                    stockAfterBase = newStockAfter,
                    unitUsed = newUnit,
                    originalQty = newQty,
                    referenceNumber = exNum,
                    notes = "Exchange issued: $reason",
                    date = now
                )
            )
            returnDao.insert(
                ReturnExchangeEntity(
                    returnNumber = exNum,
                    returnType = "EXCHANGE",
                    partyName = "Walk-in / Customer",
                    productId = freshRet.id,
                    productName = freshRet.name,
                    unitUsed = returnedUnit,
                    quantity = returnedQty,
                    baseQuantityAdjusted = retBase,
                    unitPrice = returnedUnitPrice,
                    totalRefundAmount = retValue,
                    exchangeProductId = reloadedNew.id,
                    exchangeProductName = reloadedNew.name,
                    exchangeQuantity = newQty,
                    exchangeTotal = newValue,
                    reason = reason,
                    date = now
                )
            )

            if (netDifference != 0.0) {
                val cashAcc = cashBankDao.getDefaultCashAccount()
                if (cashAcc != null) {
                    val accBal = UnitConverter.roundMoney(cashAcc.currentBalance + netDifference)
                    cashBankDao.updateAccount(cashAcc.copy(currentBalance = accBal))
                    cashBankDao.insertTransaction(
                        CashBankTransactionEntity(
                            accountId = cashAcc.id,
                            accountName = cashAcc.accountName,
                            transactionType = if (netDifference > 0) "CASH_IN" else "CASH_OUT",
                            category = "Product Exchange Settlement",
                            amount = kotlin.math.abs(netDifference),
                            balanceAfter = accBal,
                            referenceNumber = exNum,
                            notes = "Exchange ${freshRet.name} -> ${reloadedNew.name}",
                            date = now
                        )
                    )
                }
            }
            logAuditInternal("PRODUCT_EXCHANGE", "RETURN", freshRet.id, "$exNum: ${freshRet.name} -> ${reloadedNew.name}", performedBy)
            netDifference
        }
    }

    suspend fun addBankOrWalletAccount(name: String, type: String, accountNumber: String, initialBalance: Double, performedBy: String = "Owner") {
        db.withTransaction {
            val id = cashBankDao.insertAccount(
                CashBankAccountEntity(
                    accountName = name.trim(),
                    accountType = type,
                    accountNumber = accountNumber.trim(),
                    currentBalance = UnitConverter.roundMoney(initialBalance),
                    isDefault = false
                )
            )
            if (initialBalance != 0.0) {
                cashBankDao.insertTransaction(
                    CashBankTransactionEntity(
                        accountId = id,
                        accountName = name.trim(),
                        transactionType = "OPENING",
                        category = "Account Opening Balance",
                        amount = initialBalance,
                        balanceAfter = UnitConverter.roundMoney(initialBalance),
                        referenceNumber = "ACC-$id",
                        notes = "New $type account"
                    )
                )
            }
            logAuditInternal("ADD_ACCOUNT", "CASH_BANK", id, "$name ($type)", performedBy)
        }
    }

    suspend fun transferBetweenAccounts(
        fromAccountId: Long,
        toAccountId: Long,
        amount: Double,
        notes: String,
        performedBy: String = "Owner"
    ): Result<Unit> = runCatching {
        if (fromAccountId == toAccountId) error("Source and destination accounts must differ")
        if (amount <= 0.0) error("Amount must be positive")
        db.withTransaction {
            val now = System.currentTimeMillis()
            val from = cashBankDao.getAccountById(fromAccountId) ?: error("Source account not found")
            val to = cashBankDao.getAccountById(toAccountId) ?: error("Destination account not found")
            val ref = generateDocNumber("TRF")

            val fromAfter = UnitConverter.roundMoney(from.currentBalance - amount)
            val toAfter = UnitConverter.roundMoney(to.currentBalance + amount)
            cashBankDao.updateAccount(from.copy(currentBalance = fromAfter))
            cashBankDao.updateAccount(to.copy(currentBalance = toAfter))

            cashBankDao.insertTransaction(
                CashBankTransactionEntity(
                    accountId = from.id,
                    accountName = from.accountName,
                    transactionType = "TRANSFER_OUT",
                    category = "Transfer to ${to.accountName}",
                    amount = amount,
                    balanceAfter = fromAfter,
                    referenceNumber = ref,
                    notes = notes,
                    date = now
                )
            )
            cashBankDao.insertTransaction(
                CashBankTransactionEntity(
                    accountId = to.id,
                    accountName = to.accountName,
                    transactionType = "TRANSFER_IN",
                    category = "Transfer from ${from.accountName}",
                    amount = amount,
                    balanceAfter = toAfter,
                    referenceNumber = ref,
                    notes = notes,
                    date = now
                )
            )
            logAuditInternal("ACCOUNT_TRANSFER", "CASH_BANK", from.id, "$amount from ${from.accountName} to ${to.accountName}", performedBy)
        }
    }

    suspend fun recordDailyCashClosing(
        actualCountedCash: Double,
        notes: String,
        closedBy: String = "Owner"
    ): Result<DailyClosingEntity> = runCatching {
        db.withTransaction {
            val now = System.currentTimeMillis()
            val cashAcc = cashBankDao.getDefaultCashAccount() ?: error("Cash account missing")
            val expected = cashAcc.currentBalance
            val diff = UnitConverter.roundMoney(actualCountedCash - expected)

            val todayStart = com.example.domain.AccountingCalculator.startOfToday(now)
            val txsToday = cashBankDao.getTransactions().filter { it.accountId == cashAcc.id && it.date >= todayStart }
            val cashIn = txsToday.filter { it.transactionType in listOf("CASH_IN", "TRANSFER_IN", "OPENING") }.sumOf { it.amount }
            val cashOut = txsToday.filter { it.transactionType in listOf("CASH_OUT", "TRANSFER_OUT") }.sumOf { it.amount }
            val opening = UnitConverter.roundMoney(expected - cashIn + cashOut)

            val closing = DailyClosingEntity(
                date = now,
                openingCash = opening,
                totalCashIn = UnitConverter.roundMoney(cashIn),
                totalCashOut = UnitConverter.roundMoney(cashOut),
                expectedCash = expected,
                actualCountedCash = UnitConverter.roundMoney(actualCountedCash),
                difference = diff,
                notes = notes,
                closedBy = closedBy
            )
            val id = cashBankDao.insertClosing(closing)
            if (diff != 0.0) {
                cashBankDao.updateAccount(cashAcc.copy(currentBalance = UnitConverter.roundMoney(actualCountedCash)))
                cashBankDao.insertTransaction(
                    CashBankTransactionEntity(
                        accountId = cashAcc.id,
                        accountName = cashAcc.accountName,
                        transactionType = if (diff > 0) "CASH_IN" else "CASH_OUT",
                        category = "Daily Closing Adjustment",
                        amount = kotlin.math.abs(diff),
                        balanceAfter = UnitConverter.roundMoney(actualCountedCash),
                        referenceNumber = "CLS-$id",
                        notes = "Difference adjusted on daily closing: $notes",
                        date = now
                    )
                )
            }
            logAuditInternal("DAILY_CLOSING", "CASH_BANK", cashAcc.id, "Expected: $expected, Counted: $actualCountedCash, Diff: $diff", closedBy)
            closing.copy(id = id)
        }
    }

    suspend fun getSaleItemsForInvoice(invoiceId: Long): List<SaleItemEntity> =
        saleDao.getItemsForInvoice(invoiceId)

    suspend fun updateSaleInvoiceReceiptDetails(updated: SaleInvoiceEntity): SaleInvoiceEntity {
        return db.withTransaction {
            val clean = updated.copy(
                customerName = updated.customerName.trim().ifBlank { "Walk-in Customer" },
                customerPhone = updated.customerPhone.trim(),
                createdBy = updated.createdBy.trim().ifBlank { "Owner" },
                warrantyMonths = if (updated.hasWarranty) updated.warrantyMonths.coerceAtLeast(0) else 0,
                warrantyExpiryDate = if (updated.hasWarranty) updated.warrantyExpiryDate else null,
                warrantyTerms = if (updated.hasWarranty) updated.warrantyTerms.trim() else ""
            )
            saleDao.updateInvoice(clean)
            logAuditInternal(
                "UPDATE_BILL_RECEIPT",
                "SALE_INVOICE",
                clean.id,
                "${clean.invoiceNumber} updated: Cust=${clean.customerName}, Warranty=${if (clean.hasWarranty) "YES" else "NO"}",
                clean.createdBy
            )
            clean
        }
    }

    suspend fun getPurchaseItemsForInvoice(invoiceId: Long): List<PurchaseItemEntity> =
        purchaseDao.getItemsForInvoice(invoiceId)

    suspend fun recordBackupMetadata(record: BackupRecordEntity) {
        backupAuditDao.insertBackup(record)
        logAuditInternal("CREATE_BACKUP", "BACKUP", null, "Created ${record.backupType} backup: ${record.fileName}", "Owner")
    }

    suspend fun logAudit(action: String, entityType: String, entityId: Long?, details: String, performedBy: String = "Owner") {
        db.withTransaction {
            logAuditInternal(action, entityType, entityId, details, performedBy)
        }
    }

    suspend fun performGranularReset(options: StoreResetOptions, performedBy: String = "Owner") {
        db.withTransaction {
            val actions = mutableListOf<String>()
            if (options.resetSalesAndPurchases) {
                saleDao.clearAllItems()
                saleDao.clearAllInvoices()
                purchaseDao.clearAllItems()
                purchaseDao.clearAllInvoices()
                returnDao.clearAll()
                productDao.resetSoldCounters()
                actions.add("Sales/Purchases/Returns=0")
            }
            if (options.resetExpensesAndSalaries) {
                expenseDao.clearAll()
                actions.add("Expenses/Salaries=0")
            }
            if (options.resetStockMovementsAndSoldCounters) {
                stockDao.clearAll()
                productDao.resetSoldCounters()
                actions.add("Movements/SoldQty=0")
            }
            if (options.resetProductStockToZero) {
                productDao.resetAllStockToZero()
                actions.add("ProductStock=0")
            }
            if (options.resetProductPricesToZero) {
                productDao.resetAllPricesToZero()
                actions.add("ProductPrices=0")
            }
            if (options.resetCustomerAndSupplierBalances) {
                ledgerDao.clearAll()
                customerDao.resetAllBalancesToZero()
                supplierDao.resetAllBalancesToZero()
                actions.add("PartyBalances=0")
            }
            if (options.resetCashAccountsToZero) {
                cashBankDao.clearAllTransactions()
                cashBankDao.clearAllClosings()
                cashBankDao.resetAllBalancesToZero()
                actions.add("Cash/Bank=0")
            }
            if (options.resetFullSetupWizard) {
                val cur = profileDao.getProfile() ?: StoreProfileEntity()
                profileDao.upsertProfile(
                    StoreProfileEntity(
                        id = 1,
                        adminPin = cur.adminPin,
                        language = cur.language,
                        darkTheme = cur.darkTheme,
                        isSetupCompleted = false
                    )
                )
                actions.add("SetupReset=true")
            }
            logAuditInternal(
                action = "RESET_STORE_DATA",
                entityType = "SYSTEM",
                entityId = null,
                details = if (actions.isEmpty()) "No reset option selected" else actions.joinToString(", "),
                performedBy = performedBy
            )
        }
    }

    private suspend fun logAuditInternal(action: String, entityType: String, entityId: Long?, details: String, performedBy: String) {
        backupAuditDao.insertAuditLog(
            AuditLogEntity(
                action = action,
                entityType = entityType,
                entityId = entityId,
                details = details,
                performedBy = performedBy
            )
        )
    }

    private suspend fun resolveAccount(accountId: Long?, paymentMode: String): CashBankAccountEntity? {
        if (accountId != null) return cashBankDao.getAccountById(accountId)
        val all = cashBankDao.getAccounts()
        return when (paymentMode) {
            "BANK" -> all.firstOrNull { it.accountType == "BANK" } ?: all.firstOrNull()
            "WALLET" -> all.firstOrNull { it.accountType == "WALLET" } ?: all.firstOrNull()
            else -> all.firstOrNull { it.accountType == "CASH" } ?: all.firstOrNull()
        }
    }

    private fun generateDocNumber(prefix: String): String {
        val stamp = SimpleDateFormat("yyMMdd-HHmmss", Locale.US).format(Date())
        val rand = (10..99).random()
        return "$prefix-$stamp-$rand"
    }
}
