package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "store_profile")
data class StoreProfileEntity(
    @PrimaryKey val id: Int = 1,
    val storeName: String = "TASAWAR ELECTRIC STORE",
    val ownerName: String = "",
    val adminName: String = "",
    val phone: String = "",
    val whatsapp: String = "",
    val address: String = "",
    val city: String = "",
    val logoPath: String = "",
    val adminPin: String = "1234",
    val adminPassword: String = "",
    val biometricEnabled: Boolean = false,
    val pinRequiredOnLaunch: Boolean = true,
    val priceEditPinRequired: Boolean = false,
    val currency: String = "PKR",
    val invoiceHeader: String = "Quality Electrical Goods & Cables",
    val invoiceFooter: String = "Thank you for your business! Goods once sold can be exchanged within 7 days.",
    val invoiceTemplate: String = "MODERN", // CLASSIC, MODERN, COMPACT
    val language: String = "EN", // EN, UR
    val darkTheme: Boolean = true,
    val printerAddress: String = "",
    val printerName: String = "",
    val printerConnectionType: String = "BLUETOOTH", // BLUETOOTH, WIFI_LAN, SYSTEM_PDF
    val printerIpAddress: String = "192.168.1.100",
    val printerPort: Int = 9100,
    val printerWidthMm: Int = 58, // 58 or 80
    val printerCharsPerLine: Int = 32, // 32 for 58mm, 48 for 80mm
    val printerFontSize: Int = 1, // 0=Small, 1=Normal, 2=Large
    val printerAlignment: String = "CENTER",
    val printerCopies: Int = 1,
    val printerAutoConnect: Boolean = true,
    val printerAutoPrintOnSale: Boolean = false,
    val printerShowLogo: Boolean = true,
    val printerShowOwnerPhone: Boolean = true,
    val printerShowAddress: Boolean = true,
    val printerShowHeader: Boolean = true,
    val printerShowItemSku: Boolean = true,
    val printerShowBarcode: Boolean = true,
    val printerShowFooter: Boolean = true,
    val printerAutoCut: Boolean = true,
    val printerOpenCashDrawer: Boolean = false,
    val printerFeedLines: Int = 3,
    val printerShowDateTime: Boolean = true,
    val printerDateTimeFormat: String = "dd MMM yyyy • hh:mm a",
    val printerShowCustomerName: Boolean = true,
    val printerShowSellerName: Boolean = true,
    val printerAskCustomerBeforePrint: Boolean = true,
    val printerShowWarranty: Boolean = true,
    val defaultWarrantyEnabled: Boolean = false,
    val defaultWarrantyMonths: Int = 12,
    val defaultWarrantyNote: String = "Keep original invoice for electrical warranty claim.",
    val screenBrightness: Float = -1.0f, // -1f = System Default, 0.25f..1.0f = Manual
    val requirePinForReset: Boolean = true,
    val autoLockMinutes: Int = 0, // 0 = Off, 2, 5, 15
    val isSetupCompleted: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val urduName: String = "",
    val isWireCategory: Boolean = false,
    val iconKey: String = "bolt",
    val isPreloaded: Boolean = false,
    val sortOrder: Int = 0
)

@Entity(
    tableName = "products",
    indices = [
        Index(value = ["categoryId"]),
        Index(value = ["barcode"]),
        Index(value = ["sku"])
    ]
)
data class ProductEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val imagePath: String = "",
    val categoryId: Long,
    val categoryName: String,
    val brand: String = "",
    val company: String = "",
    val modelNumber: String = "",
    val sku: String = "",
    val barcode: String = "",
    val purchasePrice: Double = 0.0,
    val lastPurchasePrice: Double = 0.0,
    val averagePurchaseCost: Double = 0.0,
    val wholesalePrice: Double = 0.0,
    val retailSellingPrice: Double = 0.0,
    val minSellingPrice: Double = 0.0,
    val currentStock: Double = 0.0, // Always stored in baseUnit
    val minStock: Double = 5.0,
    val baseUnit: String = "Piece", // Meter, Piece, Kg, Litre
    val displayUnit: String = "Piece", // Owner's preferred unit for display
    val isWireProduct: Boolean = false,
    val rollLengthMeters: Double = 90.0,
    val coilLengthMeters: Double = 50.0,
    val bundleLengthMeters: Double = 100.0,
    val pricePerMeter: Double = 0.0,
    val pricePerFoot: Double = 0.0,
    val pricePerRoll: Double = 0.0,
    val piecesPerBox: Double = 10.0,
    val boxesPerCarton: Double = 12.0,
    val customUnitName: String = "",
    val customUnitMultiplier: Double = 1.0,
    val supplierId: Long? = null,
    val supplierName: String = "",
    val warrantyMonths: Int = 0,
    val description: String = "",
    val totalSoldQty: Double = 0.0,
    val lastSoldAt: Long = 0L,
    val isActive: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "custom_unit_conversions")
data class CustomUnitConversionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val productId: Long? = null, // null = global rule
    val unitName: String,
    val baseUnit: String,
    val multiplierToBase: Double
)

@Entity(tableName = "customers")
data class CustomerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val phone: String = "",
    val whatsapp: String = "",
    val address: String = "",
    val city: String = "",
    val openingBalance: Double = 0.0,
    val currentBalance: Double = 0.0, // Positive = customer owes store
    val totalPurchases: Double = 0.0,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "suppliers")
data class SupplierEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val company: String = "",
    val phone: String = "",
    val whatsapp: String = "",
    val address: String = "",
    val openingBalance: Double = 0.0,
    val currentBalance: Double = 0.0, // Positive = store owes supplier
    val totalSupplied: Double = 0.0,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "sale_invoices", indices = [Index(value = ["invoiceNumber"], unique = true)])
data class SaleInvoiceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val invoiceNumber: String,
    val customerId: Long? = null,
    val customerName: String = "Walk-in Customer",
    val customerPhone: String = "",
    val saleDate: Long = System.currentTimeMillis(),
    val subtotal: Double,
    val discountAmount: Double = 0.0,
    val additionalCharges: Double = 0.0,
    val netTotal: Double,
    val totalCogs: Double,
    val grossProfit: Double,
    val paidAmount: Double,
    val remainingBalance: Double,
    val paymentMode: String = "CASH", // CASH, CREDIT, PARTIAL, BANK, WALLET
    val status: String = "COMPLETED", // COMPLETED, RETURNED, PARTIAL_RETURN
    val notes: String = "",
    val createdBy: String = "Owner",
    val hasWarranty: Boolean = false,
    val warrantyMonths: Int = 0,
    val warrantyExpiryDate: Long? = null,
    val warrantyTerms: String = ""
)

@Entity(tableName = "sale_items", indices = [Index(value = ["saleInvoiceId"]), Index(value = ["productId"])])
data class SaleItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val saleInvoiceId: Long,
    val productId: Long,
    val productName: String,
    val sku: String = "",
    val unitUsed: String,
    val quantitySold: Double,
    val baseQuantityDeducted: Double,
    val unitPrice: Double, // Historical price frozen at time of sale
    val costPricePerBaseUnit: Double, // Historical avg cost frozen at time of sale
    val lineTotal: Double,
    val lineCogs: Double,
    val lineProfit: Double,
    val warrantyMonths: Int = 0
)

@Entity(tableName = "purchase_invoices", indices = [Index(value = ["invoiceNumber"], unique = true)])
data class PurchaseInvoiceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val invoiceNumber: String,
    val supplierId: Long? = null,
    val supplierName: String = "Cash Supplier",
    val purchaseDate: Long = System.currentTimeMillis(),
    val subtotal: Double,
    val discountAmount: Double = 0.0,
    val additionalExpenses: Double = 0.0,
    val taxAmount: Double = 0.0,
    val netTotal: Double,
    val paidAmount: Double,
    val remainingBalance: Double,
    val paymentMode: String = "CASH", // CASH, CREDIT, PARTIAL, BANK
    val status: String = "COMPLETED",
    val notes: String = ""
)

@Entity(tableName = "purchase_items", indices = [Index(value = ["purchaseInvoiceId"]), Index(value = ["productId"])])
data class PurchaseItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val purchaseInvoiceId: Long,
    val productId: Long,
    val productName: String,
    val unitUsed: String,
    val quantityPurchased: Double,
    val baseQuantityAdded: Double,
    val unitCost: Double,
    val lineTotal: Double
)

@Entity(tableName = "ledger_entries", indices = [Index(value = ["partyType", "partyId"])])
data class LedgerEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val partyType: String, // CUSTOMER, SUPPLIER
    val partyId: Long,
    val partyName: String,
    val entryType: String, // SALE_INVOICE, PAYMENT_RECEIVED, PURCHASE_INVOICE, PAYMENT_PAID, RETURN_CREDIT, OPENING
    val referenceId: Long? = null,
    val referenceNumber: String = "",
    val debit: Double = 0.0,
    val credit: Double = 0.0,
    val balanceAfter: Double = 0.0,
    val paymentMethod: String = "CASH",
    val date: Long = System.currentTimeMillis(),
    val notes: String = ""
)

@Entity(tableName = "expenses")
data class ExpenseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val category: String,
    val title: String,
    val amount: Double,
    val paymentMethod: String = "CASH",
    val date: Long = System.currentTimeMillis(),
    val notes: String = ""
)

@Entity(tableName = "returns_exchanges")
data class ReturnExchangeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val returnNumber: String,
    val returnType: String, // CUSTOMER_RETURN, SUPPLIER_RETURN, EXCHANGE
    val originalInvoiceId: Long? = null,
    val originalInvoiceNumber: String = "",
    val partyId: Long? = null,
    val partyName: String = "",
    val productId: Long,
    val productName: String,
    val unitUsed: String,
    val quantity: Double,
    val baseQuantityAdjusted: Double,
    val unitPrice: Double,
    val totalRefundAmount: Double,
    val exchangeProductId: Long? = null,
    val exchangeProductName: String = "",
    val exchangeQuantity: Double = 0.0,
    val exchangeTotal: Double = 0.0,
    val reason: String = "",
    val stockCondition: String = "GOOD", // GOOD or DAMAGED
    val date: Long = System.currentTimeMillis()
)

@Entity(tableName = "stock_movements", indices = [Index(value = ["productId"])])
data class StockMovementEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val productId: Long,
    val productName: String,
    val movementType: String, // OPENING, PURCHASE_IN, SALE_OUT, ADJUSTMENT_ADD, ADJUSTMENT_SUB, DAMAGED, RETURN_IN, RETURN_OUT, PHYSICAL_COUNT
    val quantityChangeBase: Double,
    val stockAfterBase: Double,
    val unitUsed: String,
    val originalQty: Double,
    val referenceNumber: String = "",
    val notes: String = "",
    val date: Long = System.currentTimeMillis()
)

@Entity(tableName = "cash_bank_accounts")
data class CashBankAccountEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val accountName: String,
    val accountType: String, // CASH, BANK, WALLET
    val accountNumber: String = "",
    val currentBalance: Double = 0.0,
    val isDefault: Boolean = false
)

@Entity(tableName = "cash_bank_transactions", indices = [Index(value = ["accountId"])])
data class CashBankTransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val accountId: Long,
    val accountName: String,
    val transactionType: String, // OPENING, CASH_IN, CASH_OUT, TRANSFER_IN, TRANSFER_OUT
    val category: String,
    val amount: Double,
    val balanceAfter: Double,
    val referenceNumber: String = "",
    val notes: String = "",
    val date: Long = System.currentTimeMillis()
)

@Entity(tableName = "daily_closings")
data class DailyClosingEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: Long = System.currentTimeMillis(),
    val openingCash: Double,
    val totalCashIn: Double,
    val totalCashOut: Double,
    val expectedCash: Double,
    val actualCountedCash: Double,
    val difference: Double,
    val notes: String = "",
    val closedBy: String = "Owner"
)

@Entity(tableName = "backup_records")
data class BackupRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fileName: String,
    val filePath: String,
    val checksum: String,
    val sizeBytes: Long,
    val recordCount: Int,
    val backupType: String = "MANUAL", // AUTO, MANUAL
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "audit_logs")
data class AuditLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val action: String,
    val entityType: String,
    val entityId: Long? = null,
    val details: String,
    val performedBy: String = "Owner",
    val timestamp: Long = System.currentTimeMillis()
)
