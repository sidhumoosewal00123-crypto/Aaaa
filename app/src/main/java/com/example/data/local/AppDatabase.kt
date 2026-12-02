package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        StoreProfileEntity::class,
        CategoryEntity::class,
        ProductEntity::class,
        CustomUnitConversionEntity::class,
        CustomerEntity::class,
        SupplierEntity::class,
        SaleInvoiceEntity::class,
        SaleItemEntity::class,
        PurchaseInvoiceEntity::class,
        PurchaseItemEntity::class,
        LedgerEntryEntity::class,
        ExpenseEntity::class,
        ReturnExchangeEntity::class,
        StockMovementEntity::class,
        CashBankAccountEntity::class,
        CashBankTransactionEntity::class,
        DailyClosingEntity::class,
        BackupRecordEntity::class,
        AuditLogEntity::class
    ],
    version = 4,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun storeProfileDao(): StoreProfileDao
    abstract fun categoryDao(): CategoryDao
    abstract fun productDao(): ProductDao
    abstract fun customerDao(): CustomerDao
    abstract fun supplierDao(): SupplierDao
    abstract fun saleDao(): SaleDao
    abstract fun purchaseDao(): PurchaseDao
    abstract fun ledgerDao(): LedgerDao
    abstract fun expenseDao(): ExpenseDao
    abstract fun returnExchangeDao(): ReturnExchangeDao
    abstract fun stockMovementDao(): StockMovementDao
    abstract fun cashBankDao(): CashBankDao
    abstract fun backupAndAuditDao(): BackupAndAuditDao

    companion object {
        const val DB_NAME = "tasawar_electric_store.db"

        @Volatile
        private var INSTANCE: AppDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE store_profile ADD COLUMN printerConnectionType TEXT NOT NULL DEFAULT 'BLUETOOTH'")
                db.execSQL("ALTER TABLE store_profile ADD COLUMN printerIpAddress TEXT NOT NULL DEFAULT '192.168.1.100'")
                db.execSQL("ALTER TABLE store_profile ADD COLUMN printerPort INTEGER NOT NULL DEFAULT 9100")
                db.execSQL("ALTER TABLE store_profile ADD COLUMN printerCharsPerLine INTEGER NOT NULL DEFAULT 32")
                db.execSQL("ALTER TABLE store_profile ADD COLUMN printerAutoConnect INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE store_profile ADD COLUMN printerAutoPrintOnSale INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE store_profile ADD COLUMN printerShowLogo INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE store_profile ADD COLUMN printerShowOwnerPhone INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE store_profile ADD COLUMN printerShowAddress INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE store_profile ADD COLUMN printerShowHeader INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE store_profile ADD COLUMN printerShowItemSku INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE store_profile ADD COLUMN printerShowBarcode INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE store_profile ADD COLUMN printerShowFooter INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE store_profile ADD COLUMN printerAutoCut INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE store_profile ADD COLUMN printerOpenCashDrawer INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE store_profile ADD COLUMN printerFeedLines INTEGER NOT NULL DEFAULT 3")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE store_profile ADD COLUMN printerShowDateTime INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE store_profile ADD COLUMN printerDateTimeFormat TEXT NOT NULL DEFAULT 'dd MMM yyyy • hh:mm a'")
                db.execSQL("ALTER TABLE store_profile ADD COLUMN printerShowCustomerName INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE store_profile ADD COLUMN printerShowSellerName INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE store_profile ADD COLUMN printerAskCustomerBeforePrint INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE store_profile ADD COLUMN printerShowWarranty INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE store_profile ADD COLUMN defaultWarrantyEnabled INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE store_profile ADD COLUMN defaultWarrantyMonths INTEGER NOT NULL DEFAULT 12")
                db.execSQL("ALTER TABLE store_profile ADD COLUMN defaultWarrantyNote TEXT NOT NULL DEFAULT 'Keep original invoice for electrical warranty claim.'")

                db.execSQL("ALTER TABLE sale_invoices ADD COLUMN customerPhone TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE sale_invoices ADD COLUMN hasWarranty INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE sale_invoices ADD COLUMN warrantyMonths INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE sale_invoices ADD COLUMN warrantyExpiryDate INTEGER")
                db.execSQL("ALTER TABLE sale_invoices ADD COLUMN warrantyTerms TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE store_profile ADD COLUMN screenBrightness REAL NOT NULL DEFAULT -1.0")
                db.execSQL("ALTER TABLE store_profile ADD COLUMN requirePinForReset INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE store_profile ADD COLUMN autoLockMinutes INTEGER NOT NULL DEFAULT 0")
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    DB_NAME
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                    .build()
                INSTANCE = instance
                instance
            }
        }

        fun createInMemoryForTest(context: Context): AppDatabase {
            return Room.inMemoryDatabaseBuilder(
                context.applicationContext,
                AppDatabase::class.java
            ).allowMainThreadQueries().build()
        }
    }
}
