package com.example.ui

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.*
import com.example.data.repository.CartLineRequest
import com.example.data.repository.PurchaseLineRequest
import com.example.data.repository.StoreRepository
import com.example.data.repository.StoreResetOptions
import com.example.domain.*
import com.example.hardware.EscPosPrinterManager
import com.example.hardware.PairedPrinterDevice
import com.example.util.BackupManager
import com.example.util.CsvImportExportManager
import com.example.util.PdfGenerator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class PosCartItem(
    val product: ProductEntity,
    val unitUsed: String,
    val quantity: Double,
    val unitPrice: Double
) {
    val lineTotal: Double get() = UnitConverter.roundMoney(quantity * unitPrice)
    val baseQty: Double get() = UnitConverter.toBaseUnit(quantity, unitUsed, product)
}

data class PurchaseCartItem(
    val product: ProductEntity,
    val unitUsed: String,
    val quantity: Double,
    val unitCost: Double
) {
    val lineTotal: Double get() = UnitConverter.roundMoney(quantity * unitCost)
    val baseQty: Double get() = UnitConverter.toBaseUnit(quantity, unitUsed, product)
}

data class DashboardUiState(
    val metrics: DashboardMetrics = DashboardMetrics(),
    val dailySalesChart: List<ChartPoint> = emptyList(),
    val monthlySalesChart: List<ChartPoint> = emptyList(),
    val monthlyProfitChart: List<ChartPoint> = emptyList(),
    val monthlyPurchaseChart: List<ChartPoint> = emptyList(),
    val monthlyExpenseChart: List<ChartPoint> = emptyList(),
    val bestSelling: List<ProductEntity> = emptyList(),
    val slowMoving: List<ProductEntity> = emptyList(),
    val recentSales: List<SaleInvoiceEntity> = emptyList()
)

class StoreViewModel(
    application: Application,
    private val db: AppDatabase,
    private val repository: StoreRepository,
    val printerManager: EscPosPrinterManager
) : AndroidViewModel(application) {

    private val _isInitialized = MutableStateFlow(false)
    val isInitialized: StateFlow<Boolean> = _isInitialized.asStateFlow()

    private val _isUnlocked = MutableStateFlow(false)
    val isUnlocked: StateFlow<Boolean> = _isUnlocked.asStateFlow()

    private val _snackbarMessage = MutableSharedFlow<String>(extraBufferCapacity = 10)
    val snackbarMessage: SharedFlow<String> = _snackbarMessage.asSharedFlow()

    val profile: StateFlow<StoreProfileEntity> = repository.storeProfile
        .filterNotNull()
        .stateIn(viewModelScope, SharingStarted.Eagerly, StoreProfileEntity())

    val categories: StateFlow<List<CategoryEntity>> = repository.categories
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val products: StateFlow<List<ProductEntity>> = repository.products
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val customers: StateFlow<List<CustomerEntity>> = repository.customers
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val suppliers: StateFlow<List<SupplierEntity>> = repository.suppliers
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val sales: StateFlow<List<SaleInvoiceEntity>> = repository.sales
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val purchases: StateFlow<List<PurchaseInvoiceEntity>> = repository.purchases
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val ledgerEntries: StateFlow<List<LedgerEntryEntity>> = repository.ledgerEntries
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val expenses: StateFlow<List<ExpenseEntity>> = repository.expenses
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val returns: StateFlow<List<ReturnExchangeEntity>> = repository.returns
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val stockMovements: StateFlow<List<StockMovementEntity>> = repository.stockMovements
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val accounts: StateFlow<List<CashBankAccountEntity>> = repository.accounts
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val cashTransactions: StateFlow<List<CashBankTransactionEntity>> = repository.cashTransactions
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val dailyClosings: StateFlow<List<DailyClosingEntity>> = repository.dailyClosings
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val backups: StateFlow<List<BackupRecordEntity>> = repository.backups
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val auditLogs: StateFlow<List<AuditLogEntity>> = repository.auditLogs
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    // Dashboard combined reactive state
    val dashboardState: StateFlow<DashboardUiState> = combine(
        products,
        customers,
        suppliers,
        sales,
        purchases,
        expenses,
        returns,
        ledgerEntries,
        accounts
    ) { arr ->
        @Suppress("UNCHECKED_CAST")
        val prodList = arr[0] as List<ProductEntity>
        @Suppress("UNCHECKED_CAST")
        val custList = arr[1] as List<CustomerEntity>
        @Suppress("UNCHECKED_CAST")
        val supList = arr[2] as List<SupplierEntity>
        @Suppress("UNCHECKED_CAST")
        val saleList = arr[3] as List<SaleInvoiceEntity>
        @Suppress("UNCHECKED_CAST")
        val purList = arr[4] as List<PurchaseInvoiceEntity>
        @Suppress("UNCHECKED_CAST")
        val expList = arr[5] as List<ExpenseEntity>
        @Suppress("UNCHECKED_CAST")
        val retList = arr[6] as List<ReturnExchangeEntity>
        @Suppress("UNCHECKED_CAST")
        val ledList = arr[7] as List<LedgerEntryEntity>
        @Suppress("UNCHECKED_CAST")
        val accList = arr[8] as List<CashBankAccountEntity>

        val metrics = AccountingCalculator.computeDashboard(
            prodList, custList, supList, saleList, purList, expList, retList, ledList, accList
        )
        val dailyChart = AccountingCalculator.buildLast7DaysSalesSeries(saleList)
        val (mSales, mProfit, mExpenses) = AccountingCalculator.buildMonthlySeries(saleList, purList, expList)
        val mPurchases = AccountingCalculator.buildMonthlyPurchaseSeries(purList)

        val stockedOrSold = prodList.filter { it.totalSoldQty > 0 || it.currentStock > 0 }
        val best = stockedOrSold.filter { it.totalSoldQty > 0 }.sortedByDescending { it.totalSoldQty }.take(5)
        val slow = stockedOrSold.filter { it.currentStock > 0 }.sortedBy { it.totalSoldQty }.take(5)

        DashboardUiState(
            metrics = metrics,
            dailySalesChart = dailyChart,
            monthlySalesChart = mSales,
            monthlyProfitChart = mProfit,
            monthlyPurchaseChart = mPurchases,
            monthlyExpenseChart = mExpenses,
            bestSelling = best,
            slowMoving = slow,
            recentSales = saleList.take(8)
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, DashboardUiState())

    // POS Cart
    private val _posCart = MutableStateFlow<List<PosCartItem>>(emptyList())
    val posCart: StateFlow<List<PosCartItem>> = _posCart.asStateFlow()

    private val _lastCompletedSale = MutableStateFlow<Pair<SaleInvoiceEntity, List<SaleItemEntity>>?>(null)
    val lastCompletedSale: StateFlow<Pair<SaleInvoiceEntity, List<SaleItemEntity>>?> = _lastCompletedSale.asStateFlow()

    // Purchase Cart
    private val _purchaseCart = MutableStateFlow<List<PurchaseCartItem>>(emptyList())
    val purchaseCart: StateFlow<List<PurchaseCartItem>> = _purchaseCart.asStateFlow()

    // Printer Devices
    private val _pairedPrinters = MutableStateFlow<List<PairedPrinterDevice>>(emptyList())
    val pairedPrinters: StateFlow<List<PairedPrinterDevice>> = _pairedPrinters.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureInitialized()
            val p = repository.getProfileOnce()
            if (p.isSetupCompleted && !p.pinRequiredOnLaunch) {
                _isUnlocked.value = true
            }
            _isInitialized.value = true
        }
    }

    fun notify(message: String) {
        viewModelScope.launch { _snackbarMessage.emit(message) }
    }

    fun unlockWithPin(pin: String): Boolean {
        val current = profile.value
        return if (pin == current.adminPin || (current.adminPassword.isNotBlank() && pin == current.adminPassword)) {
            _isUnlocked.value = true
            viewModelScope.launch { repository.logAudit("UNLOCK", "SECURITY", null, "Session unlocked") }
            true
        } else false
    }

    fun unlockViaBiometric() {
        _isUnlocked.value = true
        viewModelScope.launch { repository.logAudit("BIOMETRIC_UNLOCK", "SECURITY", null, "Unlocked with biometrics") }
    }

    fun lockSession() {
        _isUnlocked.value = false
        viewModelScope.launch { repository.logAudit("LOCK_SESSION", "SECURITY", null, "Owner locked session") }
    }

    fun completeFirstTimeSetup(updatedProfile: StoreProfileEntity, openingCash: Double) {
        viewModelScope.launch {
            repository.completeFirstTimeSetup(updatedProfile, openingCash)
            _isUnlocked.value = true
            notify("Store setup completed! Welcome to ${updatedProfile.storeName}")
        }
    }

    fun updateProfile(updated: StoreProfileEntity) {
        viewModelScope.launch {
            repository.updateStoreProfile(updated)
            notify("Store profile & settings saved")
        }
    }

    // Categories & Products
    fun addCategory(name: String, urduName: String, isWire: Boolean) {
        if (name.isBlank()) return
        viewModelScope.launch {
            repository.addCategory(name, urduName, isWire)
            notify("Category '$name' added")
        }
    }

    fun saveProduct(product: ProductEntity) {
        viewModelScope.launch {
            repository.saveProduct(product)
            notify("Saved '${product.name}'")
        }
    }

    fun deleteProduct(product: ProductEntity) {
        viewModelScope.launch {
            repository.deleteProduct(product)
            notify("Deleted '${product.name}'")
        }
    }

    fun adjustStock(productId: Long, movementType: String, qty: Double, unit: String, notes: String) {
        viewModelScope.launch {
            repository.adjustStock(productId, movementType, qty, unit, notes)
                .onSuccess { notify("Stock updated successfully") }
                .onFailure { notify(it.message ?: "Failed to adjust stock") }
        }
    }

    // POS Cart Operations
    fun addToPosCart(product: ProductEntity, preferredUnit: String? = null, qty: Double = 1.0) {
        val unit = preferredUnit ?: product.displayUnit.ifBlank { product.baseUnit }
        val price = UnitConverter.sellingPriceForUnit(product, unit)
        val current = _posCart.value.toMutableList()
        val idx = current.indexOfFirst { it.product.id == product.id && it.unitUsed == unit }
        if (idx >= 0) {
            val old = current[idx]
            current[idx] = old.copy(quantity = old.quantity + qty)
        } else {
            current.add(PosCartItem(product, unit, qty, price))
        }
        _posCart.value = current
    }

    fun updatePosItem(index: Int, quantity: Double? = null, unit: String? = null, unitPrice: Double? = null) {
        val list = _posCart.value.toMutableList()
        if (index !in list.indices) return
        val item = list[index]
        val nextUnit = unit ?: item.unitUsed
        val nextPrice = unitPrice ?: if (unit != null && unit != item.unitUsed) {
            UnitConverter.sellingPriceForUnit(item.product, nextUnit)
        } else item.unitPrice
        val nextQty = (quantity ?: item.quantity).coerceAtLeast(0.0)
        if (nextQty == 0.0) {
            list.removeAt(index)
        } else {
            list[index] = item.copy(unitUsed = nextUnit, quantity = nextQty, unitPrice = nextPrice)
        }
        _posCart.value = list
    }

    fun removePosItem(index: Int) {
        val list = _posCart.value.toMutableList()
        if (index in list.indices) {
            list.removeAt(index)
            _posCart.value = list
        }
    }

    fun clearPosCart() {
        _posCart.value = emptyList()
    }

    fun clearLastCompletedSale() {
        _lastCompletedSale.value = null
    }

    fun openSaleReceiptPreview(invoice: SaleInvoiceEntity) {
        viewModelScope.launch {
            val items = repository.getSaleItemsForInvoice(invoice.id)
            _lastCompletedSale.value = invoice to items
        }
    }

    fun updateSaleInvoiceDetails(updated: SaleInvoiceEntity) {
        viewModelScope.launch {
            runCatching {
                val saved = repository.updateSaleInvoiceReceiptDetails(updated)
                val items = repository.getSaleItemsForInvoice(saved.id)
                _lastCompletedSale.value = saved to items
            }.onSuccess {
                notify("Bill details updated!")
            }.onFailure {
                notify("Could not update bill: ${it.message}")
            }
        }
    }

    fun confirmSale(
        customer: CustomerEntity?,
        discount: Double,
        extraCharges: Double,
        paidAmount: Double,
        paymentMode: String,
        accountId: Long? = null,
        notes: String = "",
        customerNameOverride: String = "",
        customerPhoneOverride: String = "",
        customSaleDate: Long? = null,
        hasWarranty: Boolean = false,
        warrantyMonths: Int = 0,
        warrantyExpiryDate: Long? = null,
        warrantyTerms: String = ""
    ) {
        viewModelScope.launch {
            val lines = _posCart.value.map {
                CartLineRequest(it.product, it.unitUsed, it.quantity, it.unitPrice)
            }
            repository.completeSale(
                lines = lines,
                customer = customer,
                discountAmount = discount,
                additionalCharges = extraCharges,
                paidAmount = paidAmount,
                paymentMode = paymentMode,
                accountId = accountId,
                notes = notes,
                createdBy = profile.value.adminName.ifBlank { profile.value.ownerName.ifBlank { "Owner" } },
                customerNameOverride = customerNameOverride,
                customerPhoneOverride = customerPhoneOverride,
                customSaleDate = customSaleDate,
                hasWarranty = hasWarranty,
                warrantyMonths = warrantyMonths,
                warrantyExpiryDate = warrantyExpiryDate,
                warrantyTerms = warrantyTerms
            ).onSuccess { inv ->
                val items = repository.getSaleItemsForInvoice(inv.id)
                _lastCompletedSale.value = inv to items
                _posCart.value = emptyList()
                notify("Sale ${inv.invoiceNumber} saved!")
                if (profile.value.printerAutoPrintOnSale && profile.value.printerConnectionType != "SYSTEM_PDF") {
                    printerManager.printSalesInvoice(profile.value, inv, items)
                        .onFailure { notify("Saved! Auto-print skipped: ${it.message}") }
                }
            }.onFailure {
                notify(it.message ?: "Sale failed")
            }
        }
    }

    // Purchase Cart Operations
    fun addToPurchaseCart(product: ProductEntity, unit: String, qty: Double, unitCost: Double) {
        val list = _purchaseCart.value.toMutableList()
        list.add(PurchaseCartItem(product, unit, qty, unitCost))
        _purchaseCart.value = list
    }

    fun removePurchaseItem(index: Int) {
        val list = _purchaseCart.value.toMutableList()
        if (index in list.indices) {
            list.removeAt(index)
            _purchaseCart.value = list
        }
    }

    fun confirmPurchase(
        supplier: SupplierEntity?,
        invoiceNumber: String,
        discount: Double,
        extraExpenses: Double,
        tax: Double,
        paidAmount: Double,
        paymentMode: String,
        accountId: Long? = null,
        notes: String = ""
    ) {
        viewModelScope.launch {
            val lines = _purchaseCart.value.map {
                PurchaseLineRequest(it.product, it.unitUsed, it.quantity, it.unitCost)
            }
            repository.completePurchase(
                lines = lines,
                supplier = supplier,
                customInvoiceNumber = invoiceNumber,
                discountAmount = discount,
                additionalExpenses = extraExpenses,
                taxAmount = tax,
                paidAmount = paidAmount,
                paymentMode = paymentMode,
                accountId = accountId,
                notes = notes
            ).onSuccess { inv ->
                _purchaseCart.value = emptyList()
                notify("Purchase ${inv.invoiceNumber} recorded & stock updated")
            }.onFailure {
                notify(it.message ?: "Purchase failed")
            }
        }
    }

    // Customers & Suppliers
    fun saveCustomer(customer: CustomerEntity) {
        viewModelScope.launch {
            repository.saveCustomer(customer)
            notify("Customer '${customer.name}' saved")
        }
    }

    fun collectCustomerPayment(customerId: Long, amount: Double, method: String, notes: String) {
        viewModelScope.launch {
            repository.collectCustomerPayment(customerId, amount, method, notes = notes)
                .onSuccess { notify("Payment collected successfully") }
                .onFailure { notify(it.message ?: "Collection failed") }
        }
    }

    fun saveSupplier(supplier: SupplierEntity) {
        viewModelScope.launch {
            repository.saveSupplier(supplier)
            notify("Supplier '${supplier.name}' saved")
        }
    }

    fun paySupplier(supplierId: Long, amount: Double, method: String, notes: String) {
        viewModelScope.launch {
            repository.paySupplier(supplierId, amount, method, notes = notes)
                .onSuccess { notify("Supplier payment recorded") }
                .onFailure { notify(it.message ?: "Payment failed") }
        }
    }

    // Expenses & Cash/Bank
    fun recordExpense(category: String, title: String, amount: Double, method: String, notes: String) {
        viewModelScope.launch {
            repository.recordExpense(category, title, amount, method, notes = notes)
                .onSuccess { notify("Expense saved") }
                .onFailure { notify(it.message ?: "Failed to save expense") }
        }
    }

    fun deleteExpense(expense: ExpenseEntity) {
        viewModelScope.launch {
            repository.deleteExpense(expense)
            notify("Expense removed")
        }
    }

    fun addAccount(name: String, type: String, accNum: String, openingBalance: Double) {
        viewModelScope.launch {
            repository.addBankOrWalletAccount(name, type, accNum, openingBalance)
            notify("Account '$name' added")
        }
    }

    fun transferFunds(fromId: Long, toId: Long, amount: Double, notes: String) {
        viewModelScope.launch {
            repository.transferBetweenAccounts(fromId, toId, amount, notes)
                .onSuccess { notify("Transfer completed") }
                .onFailure { notify(it.message ?: "Transfer failed") }
        }
    }

    fun recordDailyClosing(countedCash: Double, notes: String) {
        viewModelScope.launch {
            repository.recordDailyCashClosing(countedCash, notes)
                .onSuccess { notify("Daily closing recorded (Diff: ${it.difference})") }
                .onFailure { notify(it.message ?: "Closing failed") }
        }
    }

    // Returns & Exchanges
    fun processCustomerReturn(
        invoice: SaleInvoiceEntity?,
        product: ProductEntity,
        unit: String,
        qty: Double,
        unitPrice: Double,
        isDamaged: Boolean,
        refundCash: Boolean,
        reason: String
    ) {
        viewModelScope.launch {
            repository.processCustomerReturn(invoice, product, unit, qty, unitPrice, isDamaged, refundCash, reason)
                .onSuccess { notify("Customer return processed") }
                .onFailure { notify(it.message ?: "Return failed") }
        }
    }

    fun processSupplierReturn(
        supplier: SupplierEntity?,
        product: ProductEntity,
        unit: String,
        qty: Double,
        unitCost: Double,
        refundCash: Boolean,
        reason: String
    ) {
        viewModelScope.launch {
            repository.processSupplierReturn(supplier, product, unit, qty, unitCost, refundCash, reason)
                .onSuccess { notify("Supplier return processed") }
                .onFailure { notify(it.message ?: "Return failed") }
        }
    }

    fun processExchange(
        returnedProduct: ProductEntity,
        returnedUnit: String,
        returnedQty: Double,
        returnedPrice: Double,
        newProduct: ProductEntity,
        newUnit: String,
        newQty: Double,
        newPrice: Double,
        reason: String
    ) {
        viewModelScope.launch {
            repository.processProductExchange(
                returnedProduct, returnedUnit, returnedQty, returnedPrice,
                newProduct, newUnit, newQty, newPrice, reason
            ).onSuccess { diff ->
                notify("Exchange complete! Net adjustment: ${UnitConverter.formatMoney(diff, profile.value.currency)}")
            }.onFailure {
                notify(it.message ?: "Exchange failed")
            }
        }
    }

    // Printer Actions
    fun refreshPairedPrinters() {
        _pairedPrinters.value = printerManager.getPairedDevices()
    }

    fun startPrinterDiscovery() {
        printerManager.startNearbyDiscovery()
            .onFailure { notify(it.message ?: "Scan failed") }
    }

    fun stopPrinterDiscovery() {
        printerManager.stopNearbyDiscovery()
    }

    fun connectPrinter(device: PairedPrinterDevice) {
        viewModelScope.launch {
            printerManager.connect(device.address)
                .onSuccess {
                    repository.updateStoreProfile(
                        profile.value.copy(
                            printerConnectionType = "BLUETOOTH",
                            printerAddress = device.address,
                            printerName = device.name
                        )
                    )
                    notify("Connected to ${device.name}")
                }
                .onFailure { notify(it.message ?: "Connection failed") }
        }
    }

    fun connectWifiPrinter(ip: String, port: Int) {
        viewModelScope.launch {
            printerManager.connectWifi(ip, port)
                .onSuccess {
                    repository.updateStoreProfile(
                        profile.value.copy(
                            printerConnectionType = "WIFI_LAN",
                            printerIpAddress = ip.trim(),
                            printerPort = port,
                            printerName = "LAN $ip:$port"
                        )
                    )
                    notify("Connected to LAN printer $ip:$port")
                }
                .onFailure { notify(it.message ?: "LAN connection failed") }
        }
    }

    fun disconnectPrinter() {
        printerManager.disconnect()
        notify("Printer disconnected")
    }

    fun printTestPage(activityContext: Context? = null) {
        viewModelScope.launch {
            if (profile.value.printerConnectionType == "SYSTEM_PDF" && activityContext != null) {
                val sample = sales.value.firstOrNull()
                if (sample != null) {
                    generateAndShareSalePdf(sample, printSystem = true, uiContext = activityContext)
                } else {
                    notify("System PDF Print ready! Complete a sale or print any report to use Android Print.")
                }
                return@launch
            }
            printerManager.printTestPage(profile.value)
                .onSuccess { notify("Test page printed successfully!") }
                .onFailure { notify(it.message ?: "Print failed") }
        }
    }

    fun printSaleInvoiceThermal(invoice: SaleInvoiceEntity, uiContext: Context? = null) {
        viewModelScope.launch {
            val p = profile.value
            val noThermalConfigured = p.printerConnectionType == "SYSTEM_PDF" ||
                (p.printerConnectionType == "BLUETOOTH" && p.printerAddress.isBlank() && printerManager.connectedDevice.value == null) ||
                (p.printerConnectionType == "WIFI_LAN" && p.printerIpAddress.isBlank() && printerManager.connectedDevice.value == null)

            if (noThermalConfigured && uiContext != null) {
                generateAndShareSalePdf(invoice, printSystem = true, uiContext = uiContext)
                return@launch
            }
            val items = repository.getSaleItemsForInvoice(invoice.id)
            printerManager.printSalesInvoice(p, invoice, items)
                .onSuccess { notify("Invoice printed!") }
                .onFailure {
                    if (uiContext != null) {
                        notify("Thermal unavailable (${it.message}) — opening System Print")
                        generateAndShareSalePdf(invoice, printSystem = true, uiContext = uiContext)
                    } else {
                        notify(it.message ?: "Print failed")
                    }
                }
        }
    }

    fun printPurchaseInvoiceThermal(invoice: PurchaseInvoiceEntity) {
        viewModelScope.launch {
            val items = repository.getPurchaseItemsForInvoice(invoice.id)
            printerManager.printPurchaseInvoice(profile.value, invoice, items)
                .onSuccess { notify("Purchase bill printed!") }
                .onFailure { notify(it.message ?: "Print failed") }
        }
    }

    fun printCustomerLedgerThermal(customer: CustomerEntity) {
        viewModelScope.launch {
            val entries = ledgerEntries.value.filter { it.partyType == "CUSTOMER" && it.partyId == customer.id }
            printerManager.printCustomerLedger(profile.value, customer, entries)
                .onSuccess { notify("Customer ledger printed!") }
                .onFailure { notify(it.message ?: "Print failed") }
        }
    }

    fun printReportThermal(title: String, report: PeriodFinancialReport) {
        viewModelScope.launch {
            printerManager.printFinancialReport(profile.value, title, report)
                .onSuccess { notify("Report printed!") }
                .onFailure { notify(it.message ?: "Print failed") }
        }
    }

    // PDF Generation, WhatsApp & Bill Sharing (crash-proof Activity-aware dispatch)
    fun generateAndShareSalePdf(
        invoice: SaleInvoiceEntity,
        viaWhatsApp: Boolean = false,
        printSystem: Boolean = false,
        uiContext: Context? = null
    ) {
        viewModelScope.launch {
            val launchCtx = uiContext ?: getApplication<Application>()
            val appCtx = getApplication<Application>()
            runCatching {
                val items = repository.getSaleItemsForInvoice(invoice.id)
                val file = withContext(Dispatchers.IO) {
                    PdfGenerator.generateSalesInvoicePdf(appCtx, profile.value, invoice, items)
                }
                val billSummary = PdfGenerator.buildSalesBillText(profile.value, invoice, items)
                when {
                    printSystem -> PdfGenerator.printPdfWithSystemDialog(launchCtx, file).getOrThrow()
                    viaWhatsApp -> PdfGenerator.shareToWhatsApp(launchCtx, file, summaryText = billSummary).getOrThrow()
                    else -> PdfGenerator.shareFile(launchCtx, file, summaryText = billSummary).getOrThrow()
                }
            }.onFailure { err ->
                notify("Share/Print failed: ${err.message ?: "No compatible app found"}")
            }
        }
    }

    fun shareSaleAsTextBill(invoice: SaleInvoiceEntity, viaWhatsApp: Boolean = true, uiContext: Context? = null) {
        viewModelScope.launch {
            val launchCtx = uiContext ?: getApplication<Application>()
            runCatching {
                val items = repository.getSaleItemsForInvoice(invoice.id)
                val text = PdfGenerator.buildSalesBillText(profile.value, invoice, items)
                val pkg = if (viaWhatsApp) PdfGenerator.findInstalledWhatsAppPackage(launchCtx) else null
                PdfGenerator.shareTextMessage(launchCtx, text, targetPackage = pkg, subject = "Invoice ${invoice.invoiceNumber}").getOrThrow()
            }.onFailure { err ->
                notify("Unable to share bill text: ${err.message}")
            }
        }
    }

    fun generateAndShareSaleReceiptImage(
        invoice: SaleInvoiceEntity,
        viaWhatsApp: Boolean = true,
        uiContext: Context? = null
    ) {
        viewModelScope.launch {
            val launchCtx = uiContext ?: getApplication<Application>()
            val appCtx = getApplication<Application>()
            runCatching {
                val items = repository.getSaleItemsForInvoice(invoice.id)
                val file = withContext(Dispatchers.IO) {
                    PdfGenerator.generateSalesReceiptImage(appCtx, profile.value, invoice, items)
                }
                val billSummary = PdfGenerator.buildSalesBillText(profile.value, invoice, items)
                if (viaWhatsApp) {
                    PdfGenerator.shareToWhatsApp(launchCtx, file, summaryText = billSummary, mimeType = "image/png").getOrThrow()
                } else {
                    PdfGenerator.shareFile(launchCtx, file, mimeType = "image/png", summaryText = billSummary).getOrThrow()
                }
            }.onFailure { err ->
                notify("Receipt image share failed: ${err.message}")
            }
        }
    }

    fun exportSalePdfToUri(invoice: SaleInvoiceEntity, destUri: Uri) {
        viewModelScope.launch {
            val appCtx = getApplication<Application>()
            runCatching {
                val items = repository.getSaleItemsForInvoice(invoice.id)
                val file = withContext(Dispatchers.IO) {
                    PdfGenerator.generateSalesInvoicePdf(appCtx, profile.value, invoice, items)
                }
                withContext(Dispatchers.IO) {
                    appCtx.contentResolver.openOutputStream(destUri)?.use { out ->
                        file.inputStream().use { input -> input.copyTo(out) }
                        out.flush()
                    } ?: error("Cannot write PDF to selected location")
                }
            }.onSuccess {
                notify("PDF saved successfully!")
            }.onFailure { err ->
                notify("Save PDF failed: ${err.message}")
            }
        }
    }

    fun generateAndSharePurchasePdf(invoice: PurchaseInvoiceEntity, uiContext: Context? = null) {
        viewModelScope.launch {
            val launchCtx = uiContext ?: getApplication<Application>()
            val appCtx = getApplication<Application>()
            runCatching {
                val items = repository.getPurchaseItemsForInvoice(invoice.id)
                val file = withContext(Dispatchers.IO) {
                    PdfGenerator.generatePurchaseInvoicePdf(appCtx, profile.value, invoice, items)
                }
                PdfGenerator.shareFile(launchCtx, file).getOrThrow()
            }.onFailure { notify("PDF share failed: ${it.message}") }
        }
    }

    fun generateAndShareCustomerPdf(customer: CustomerEntity, viaWhatsApp: Boolean = false, uiContext: Context? = null) {
        viewModelScope.launch {
            val launchCtx = uiContext ?: getApplication<Application>()
            val appCtx = getApplication<Application>()
            runCatching {
                val entries = ledgerEntries.value.filter { it.partyType == "CUSTOMER" && it.partyId == customer.id }
                val file = withContext(Dispatchers.IO) {
                    PdfGenerator.generateCustomerStatementPdf(appCtx, profile.value, customer, entries)
                }
                if (viaWhatsApp) PdfGenerator.shareToWhatsApp(launchCtx, file, phone = customer.whatsapp.ifBlank { customer.phone }).getOrThrow()
                else PdfGenerator.shareFile(launchCtx, file).getOrThrow()
            }.onFailure { notify("Statement share failed: ${it.message}") }
        }
    }

    fun generateAndShareSupplierPdf(supplier: SupplierEntity, uiContext: Context? = null) {
        viewModelScope.launch {
            val launchCtx = uiContext ?: getApplication<Application>()
            val appCtx = getApplication<Application>()
            runCatching {
                val entries = ledgerEntries.value.filter { it.partyType == "SUPPLIER" && it.partyId == supplier.id }
                val file = withContext(Dispatchers.IO) {
                    PdfGenerator.generateSupplierStatementPdf(appCtx, profile.value, supplier, entries)
                }
                PdfGenerator.shareFile(launchCtx, file).getOrThrow()
            }.onFailure { notify("Statement share failed: ${it.message}") }
        }
    }

    fun shareFinancialReportPdf(title: String, report: PeriodFinancialReport, printSystem: Boolean = false, uiContext: Context? = null) {
        viewModelScope.launch {
            val launchCtx = uiContext ?: getApplication<Application>()
            val appCtx = getApplication<Application>()
            runCatching {
                val file = withContext(Dispatchers.IO) {
                    PdfGenerator.generateFinancialReportPdf(appCtx, profile.value, title, report)
                }
                if (printSystem) PdfGenerator.printPdfWithSystemDialog(launchCtx, file).getOrThrow()
                else PdfGenerator.shareFile(launchCtx, file).getOrThrow()
            }.onFailure { notify("Report PDF failed: ${it.message}") }
        }
    }

    fun shareSalesReportPdf(title: String, list: List<SaleInvoiceEntity>, uiContext: Context? = null) {
        viewModelScope.launch {
            val launchCtx = uiContext ?: getApplication<Application>()
            val appCtx = getApplication<Application>()
            runCatching {
                val file = withContext(Dispatchers.IO) {
                    PdfGenerator.generateSalesListPdf(appCtx, profile.value, title, list)
                }
                PdfGenerator.shareFile(launchCtx, file).getOrThrow()
            }.onFailure { notify("Sales report failed: ${it.message}") }
        }
    }

    fun shareExpensesPdf(uiContext: Context? = null) {
        viewModelScope.launch {
            val launchCtx = uiContext ?: getApplication<Application>()
            val appCtx = getApplication<Application>()
            runCatching {
                val file = withContext(Dispatchers.IO) {
                    PdfGenerator.generateExpensesPdf(appCtx, profile.value, expenses.value)
                }
                PdfGenerator.shareFile(launchCtx, file).getOrThrow()
            }.onFailure { notify("Expense PDF failed: ${it.message}") }
        }
    }

    fun shareInventoryPdf(uiContext: Context? = null) {
        viewModelScope.launch {
            val launchCtx = uiContext ?: getApplication<Application>()
            val appCtx = getApplication<Application>()
            runCatching {
                val file = withContext(Dispatchers.IO) {
                    PdfGenerator.generateInventoryValuationPdf(appCtx, profile.value, products.value)
                }
                PdfGenerator.shareFile(launchCtx, file).getOrThrow()
            }.onFailure { notify("Inventory PDF failed: ${it.message}") }
        }
    }

    fun printProductBarcodeLabel(product: ProductEntity, uiContext: Context? = null) {
        viewModelScope.launch {
            val launchCtx = uiContext ?: getApplication<Application>()
            val appCtx = getApplication<Application>()
            runCatching {
                val file = withContext(Dispatchers.IO) {
                    PdfGenerator.generateBarcodeLabelPdf(appCtx, profile.value, product)
                }
                PdfGenerator.printPdfWithSystemDialog(launchCtx, file).getOrThrow()
            }.onFailure { notify("Label print failed: ${it.message}") }
        }
    }

    // CSV Export / Import
    fun exportProductsCsv(uri: Uri) {
        viewModelScope.launch {
            val ctx = getApplication<Application>()
            withContext(Dispatchers.IO) {
                ctx.contentResolver.openOutputStream(uri)?.use {
                    CsvImportExportManager.exportProductsCsv(products.value, it)
                }
            }
            notify("Products exported to CSV/Excel!")
        }
    }

    fun exportSalesCsv(uri: Uri) {
        viewModelScope.launch {
            val ctx = getApplication<Application>()
            withContext(Dispatchers.IO) {
                ctx.contentResolver.openOutputStream(uri)?.use {
                    CsvImportExportManager.exportSalesCsv(sales.value, it)
                }
            }
            notify("Sales exported to CSV/Excel!")
        }
    }

    fun importProductsCsv(uri: Uri) {
        viewModelScope.launch {
            val ctx = getApplication<Application>()
            val imported = withContext(Dispatchers.IO) {
                CsvImportExportManager.parseProductsCsv(ctx, uri, categories.value)
            }
            imported.forEach { repository.saveProduct(it, "Imported via CSV") }
            notify("Imported ${imported.size} products from CSV!")
        }
    }

    // Backup & Restore
    fun createLocalBackup() {
        viewModelScope.launch {
            val ctx = getApplication<Application>()
            val record = withContext(Dispatchers.IO) {
                BackupManager.saveLocalAutoBackup(ctx, db)
            }
            repository.recordBackupMetadata(record)
            notify("Backup created: ${record.fileName}")
        }
    }

    fun exportBackupToUri(uri: Uri, name: String) {
        viewModelScope.launch {
            val ctx = getApplication<Application>()
            val record = withContext(Dispatchers.IO) {
                BackupManager.exportBackupToUri(ctx, db, uri, name)
            }
            repository.recordBackupMetadata(record)
            notify("Database backup exported!")
        }
    }

    fun restoreBackupFromUri(uri: Uri) {
        viewModelScope.launch {
            val ctx = getApplication<Application>()
            val json = withContext(Dispatchers.IO) {
                ctx.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: ""
            }
            BackupManager.validateAndRestoreFromJson(db, json)
                .onSuccess { count -> notify("Restored $count records successfully!") }
                .onFailure { notify(it.message ?: "Restore failed") }
        }
    }

    fun restoreFromLocalRecord(record: BackupRecordEntity) {
        viewModelScope.launch {
            val file = File(record.filePath)
            if (!file.exists()) {
                notify("Local backup file not found")
                return@launch
            }
            val json = withContext(Dispatchers.IO) { file.readText() }
            BackupManager.validateAndRestoreFromJson(db, json)
                .onSuccess { count -> notify("Restored $count records from ${record.fileName}") }
                .onFailure { notify(it.message ?: "Restore failed") }
        }
    }

    fun resetStoreData(
        options: StoreResetOptions,
        createBackupFirst: Boolean = true,
        customOpeningCashAfterReset: Double? = null
    ) {
        viewModelScope.launch {
            val ctx = getApplication<Application>()
            runCatching {
                if (createBackupFirst) {
                    val record = withContext(Dispatchers.IO) { BackupManager.saveLocalAutoBackup(ctx, db) }
                    repository.recordBackupMetadata(record.copy(backupType = "AUTO"))
                }
                val performer = profile.value.adminName.ifBlank { profile.value.ownerName.ifBlank { "Owner" } }
                repository.performGranularReset(options, performedBy = performer)
                if (customOpeningCashAfterReset != null && customOpeningCashAfterReset != 0.0) {
                    val cashAcc = db.cashBankDao().getDefaultCashAccount()
                    if (cashAcc != null) {
                        val bal = UnitConverter.roundMoney(customOpeningCashAfterReset)
                        db.cashBankDao().updateAccount(cashAcc.copy(currentBalance = bal))
                        db.cashBankDao().insertTransaction(
                            CashBankTransactionEntity(
                                accountId = cashAcc.id,
                                accountName = cashAcc.accountName,
                                transactionType = "OPENING",
                                category = "Post-Reset Opening Cash",
                                amount = bal,
                                balanceAfter = bal,
                                referenceNumber = "RESET-OPEN",
                                notes = "Fresh period opening cash"
                            )
                        )
                    }
                }
                _posCart.value = emptyList()
                _purchaseCart.value = emptyList()
                _lastCompletedSale.value = null
            }.onSuccess {
                notify("Store reset complete! Selected figures are now 0.00")
            }.onFailure { err ->
                notify("Reset failed: ${err.message}")
            }
        }
    }

    fun computeCustomReport(startMillis: Long, endMillis: Long): PeriodFinancialReport {
        return AccountingCalculator.computePeriodReport(
            startMillis = startMillis,
            endMillis = endMillis,
            products = products.value,
            customers = customers.value,
            suppliers = suppliers.value,
            sales = sales.value,
            purchases = purchases.value,
            expenses = expenses.value,
            returns = returns.value,
            ledgerEntries = ledgerEntries.value
        )
    }

    class Factory(private val app: Application) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : androidx.lifecycle.ViewModel> create(modelClass: Class<T>): T {
            val db = AppDatabase.getInstance(app)
            val repo = StoreRepository(db)
            val printer = EscPosPrinterManager(app)
            return StoreViewModel(app, db, repo, printer) as T
        }
    }
}
