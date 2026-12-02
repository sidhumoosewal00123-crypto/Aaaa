package com.example.data.local

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface StoreProfileDao {
    @Query("SELECT * FROM store_profile WHERE id = 1")
    fun observeProfile(): Flow<StoreProfileEntity?>

    @Query("SELECT * FROM store_profile WHERE id = 1")
    suspend fun getProfile(): StoreProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: StoreProfileEntity)
}

@Dao
interface CategoryDao {
    @Query("SELECT * FROM categories ORDER BY sortOrder ASC, name ASC")
    fun observeAll(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories ORDER BY sortOrder ASC, name ASC")
    suspend fun getAll(): List<CategoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(category: CategoryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(categories: List<CategoryEntity>): List<Long>

    @Delete
    suspend fun delete(category: CategoryEntity)
}

@Dao
interface ProductDao {
    @Query("SELECT * FROM products WHERE isActive = 1 ORDER BY name ASC")
    fun observeAllActive(): Flow<List<ProductEntity>>

    @Query("SELECT * FROM products ORDER BY id ASC")
    suspend fun getAll(): List<ProductEntity>

    @Query("SELECT * FROM products WHERE id = :id")
    suspend fun getById(id: Long): ProductEntity?

    @Query("SELECT * FROM products WHERE barcode = :barcode AND isActive = 1 LIMIT 1")
    suspend fun getByBarcode(barcode: String): ProductEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(product: ProductEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(products: List<ProductEntity>)

    @Update
    suspend fun update(product: ProductEntity)

    @Query("UPDATE products SET isActive = 0, updatedAt = :timestamp WHERE id = :id")
    suspend fun softDelete(id: Long, timestamp: Long = System.currentTimeMillis())

    @Query("SELECT COUNT(*) FROM products")
    suspend fun countAll(): Int

    @Query("UPDATE products SET totalSoldQty = 0.0, lastSoldAt = 0")
    suspend fun resetSoldCounters()

    @Query("UPDATE products SET currentStock = 0.0, updatedAt = :timestamp")
    suspend fun resetAllStockToZero(timestamp: Long = System.currentTimeMillis())

    @Query("UPDATE products SET purchasePrice = 0.0, lastPurchasePrice = 0.0, averagePurchaseCost = 0.0, wholesalePrice = 0.0, retailSellingPrice = 0.0, minSellingPrice = 0.0, pricePerMeter = 0.0, pricePerFoot = 0.0, pricePerRoll = 0.0, updatedAt = :timestamp")
    suspend fun resetAllPricesToZero(timestamp: Long = System.currentTimeMillis())
}

@Dao
interface CustomerDao {
    @Query("SELECT * FROM customers ORDER BY name ASC")
    fun observeAll(): Flow<List<CustomerEntity>>

    @Query("SELECT * FROM customers ORDER BY name ASC")
    suspend fun getAll(): List<CustomerEntity>

    @Query("SELECT * FROM customers WHERE id = :id")
    suspend fun getById(id: Long): CustomerEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(customer: CustomerEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(customers: List<CustomerEntity>)

    @Update
    suspend fun update(customer: CustomerEntity)

    @Delete
    suspend fun delete(customer: CustomerEntity)

    @Query("UPDATE customers SET openingBalance = 0.0, currentBalance = 0.0, totalPurchases = 0.0")
    suspend fun resetAllBalancesToZero()
}

@Dao
interface SupplierDao {
    @Query("SELECT * FROM suppliers ORDER BY name ASC")
    fun observeAll(): Flow<List<SupplierEntity>>

    @Query("SELECT * FROM suppliers ORDER BY name ASC")
    suspend fun getAll(): List<SupplierEntity>

    @Query("SELECT * FROM suppliers WHERE id = :id")
    suspend fun getById(id: Long): SupplierEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(supplier: SupplierEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(suppliers: List<SupplierEntity>)

    @Update
    suspend fun update(supplier: SupplierEntity)

    @Delete
    suspend fun delete(supplier: SupplierEntity)

    @Query("UPDATE suppliers SET openingBalance = 0.0, currentBalance = 0.0, totalSupplied = 0.0")
    suspend fun resetAllBalancesToZero()
}

@Dao
interface SaleDao {
    @Query("SELECT * FROM sale_invoices ORDER BY saleDate DESC, id DESC")
    fun observeAllInvoices(): Flow<List<SaleInvoiceEntity>>

    @Query("SELECT * FROM sale_invoices ORDER BY saleDate DESC, id DESC")
    suspend fun getAllInvoices(): List<SaleInvoiceEntity>

    @Query("SELECT * FROM sale_invoices WHERE id = :id")
    suspend fun getInvoiceById(id: Long): SaleInvoiceEntity?

    @Query("SELECT * FROM sale_items WHERE saleInvoiceId = :invoiceId")
    suspend fun getItemsForInvoice(invoiceId: Long): List<SaleItemEntity>

    @Query("SELECT * FROM sale_items ORDER BY id DESC")
    fun observeAllSaleItems(): Flow<List<SaleItemEntity>>

    @Query("SELECT * FROM sale_items ORDER BY id DESC")
    suspend fun getAllSaleItems(): List<SaleItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertInvoice(invoice: SaleInvoiceEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItems(items: List<SaleItemEntity>)

    @Update
    suspend fun updateInvoice(invoice: SaleInvoiceEntity)

    @Query("DELETE FROM sale_items")
    suspend fun clearAllItems()

    @Query("DELETE FROM sale_invoices")
    suspend fun clearAllInvoices()
}

@Dao
interface PurchaseDao {
    @Query("SELECT * FROM purchase_invoices ORDER BY purchaseDate DESC, id DESC")
    fun observeAllInvoices(): Flow<List<PurchaseInvoiceEntity>>

    @Query("SELECT * FROM purchase_invoices ORDER BY purchaseDate DESC, id DESC")
    suspend fun getAllInvoices(): List<PurchaseInvoiceEntity>

    @Query("SELECT * FROM purchase_invoices WHERE id = :id")
    suspend fun getInvoiceById(id: Long): PurchaseInvoiceEntity?

    @Query("SELECT * FROM purchase_items WHERE purchaseInvoiceId = :invoiceId")
    suspend fun getItemsForInvoice(invoiceId: Long): List<PurchaseItemEntity>

    @Query("SELECT * FROM purchase_items ORDER BY id DESC")
    suspend fun getAllPurchaseItems(): List<PurchaseItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertInvoice(invoice: PurchaseInvoiceEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItems(items: List<PurchaseItemEntity>)

    @Update
    suspend fun updateInvoice(invoice: PurchaseInvoiceEntity)

    @Query("DELETE FROM purchase_items")
    suspend fun clearAllItems()

    @Query("DELETE FROM purchase_invoices")
    suspend fun clearAllInvoices()
}

@Dao
interface LedgerDao {
    @Query("SELECT * FROM ledger_entries ORDER BY date DESC, id DESC")
    fun observeAll(): Flow<List<LedgerEntryEntity>>

    @Query("SELECT * FROM ledger_entries WHERE partyType = :partyType AND partyId = :partyId ORDER BY date DESC, id DESC")
    fun observeForParty(partyType: String, partyId: Long): Flow<List<LedgerEntryEntity>>

    @Query("SELECT * FROM ledger_entries ORDER BY date DESC, id DESC")
    suspend fun getAll(): List<LedgerEntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: LedgerEntryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entries: List<LedgerEntryEntity>)

    @Query("DELETE FROM ledger_entries")
    suspend fun clearAll()
}

@Dao
interface ExpenseDao {
    @Query("SELECT * FROM expenses ORDER BY date DESC, id DESC")
    fun observeAll(): Flow<List<ExpenseEntity>>

    @Query("SELECT * FROM expenses ORDER BY date DESC, id DESC")
    suspend fun getAll(): List<ExpenseEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(expense: ExpenseEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(expenses: List<ExpenseEntity>)

    @Delete
    suspend fun delete(expense: ExpenseEntity)

    @Query("DELETE FROM expenses")
    suspend fun clearAll()
}

@Dao
interface ReturnExchangeDao {
    @Query("SELECT * FROM returns_exchanges ORDER BY date DESC, id DESC")
    fun observeAll(): Flow<List<ReturnExchangeEntity>>

    @Query("SELECT * FROM returns_exchanges ORDER BY date DESC, id DESC")
    suspend fun getAll(): List<ReturnExchangeEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: ReturnExchangeEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<ReturnExchangeEntity>)

    @Query("DELETE FROM returns_exchanges")
    suspend fun clearAll()
}

@Dao
interface StockMovementDao {
    @Query("SELECT * FROM stock_movements ORDER BY date DESC, id DESC")
    fun observeAll(): Flow<List<StockMovementEntity>>

    @Query("SELECT * FROM stock_movements ORDER BY date DESC, id DESC")
    suspend fun getAll(): List<StockMovementEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(movement: StockMovementEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(movements: List<StockMovementEntity>)

    @Query("DELETE FROM stock_movements")
    suspend fun clearAll()
}

@Dao
interface CashBankDao {
    @Query("SELECT * FROM cash_bank_accounts ORDER BY id ASC")
    fun observeAccounts(): Flow<List<CashBankAccountEntity>>

    @Query("SELECT * FROM cash_bank_accounts ORDER BY id ASC")
    suspend fun getAccounts(): List<CashBankAccountEntity>

    @Query("SELECT * FROM cash_bank_accounts WHERE id = :id")
    suspend fun getAccountById(id: Long): CashBankAccountEntity?

    @Query("SELECT * FROM cash_bank_accounts WHERE accountType = 'CASH' ORDER BY id ASC LIMIT 1")
    suspend fun getDefaultCashAccount(): CashBankAccountEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAccount(account: CashBankAccountEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAccounts(accounts: List<CashBankAccountEntity>)

    @Update
    suspend fun updateAccount(account: CashBankAccountEntity)

    @Query("UPDATE cash_bank_accounts SET currentBalance = 0.0")
    suspend fun resetAllBalancesToZero()

    @Query("SELECT * FROM cash_bank_transactions ORDER BY date DESC, id DESC")
    fun observeTransactions(): Flow<List<CashBankTransactionEntity>>

    @Query("SELECT * FROM cash_bank_transactions ORDER BY date DESC, id DESC")
    suspend fun getTransactions(): List<CashBankTransactionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransaction(tx: CashBankTransactionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransactions(txs: List<CashBankTransactionEntity>)

    @Query("DELETE FROM cash_bank_transactions")
    suspend fun clearAllTransactions()

    @Query("SELECT * FROM daily_closings ORDER BY date DESC, id DESC")
    fun observeClosings(): Flow<List<DailyClosingEntity>>

    @Query("SELECT * FROM daily_closings ORDER BY date DESC, id DESC")
    suspend fun getClosings(): List<DailyClosingEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertClosing(closing: DailyClosingEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertClosings(closings: List<DailyClosingEntity>)

    @Query("DELETE FROM daily_closings")
    suspend fun clearAllClosings()
}

@Dao
interface BackupAndAuditDao {
    @Query("SELECT * FROM backup_records ORDER BY createdAt DESC")
    fun observeBackups(): Flow<List<BackupRecordEntity>>

    @Query("SELECT * FROM backup_records ORDER BY createdAt DESC")
    suspend fun getBackups(): List<BackupRecordEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBackup(record: BackupRecordEntity): Long

    @Query("SELECT * FROM audit_logs ORDER BY timestamp DESC, id DESC LIMIT 500")
    fun observeAuditLogs(): Flow<List<AuditLogEntity>>

    @Query("SELECT * FROM audit_logs ORDER BY timestamp DESC, id DESC")
    suspend fun getAllAuditLogs(): List<AuditLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAuditLog(log: AuditLogEntity): Long
}
