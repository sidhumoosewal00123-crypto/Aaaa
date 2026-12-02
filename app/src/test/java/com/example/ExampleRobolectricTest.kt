package com.example

import android.content.Context
import android.content.Intent
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.*
import com.example.data.repository.CartLineRequest
import com.example.data.repository.PurchaseLineRequest
import com.example.data.repository.StoreRepository
import com.example.domain.AccountingCalculator
import com.example.domain.UnitConverter
import com.example.hardware.EscPosPrinterManager
import com.example.util.BackupManager
import com.example.util.PdfGenerator
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var repo: StoreRepository

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = AppDatabase.createInMemoryForTest(context)
        repo = StoreRepository(db)
        runBlocking { repo.ensureInitialized() }
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `app identity and all 12 electrical categories preload with zero invented prices`() = runBlocking {
        val appName = context.getString(R.string.app_name)
        assertEquals("Tasawar Electric Store", appName)

        val cats = repo.categories.first()
        assertEquals(12, cats.size)

        val products = repo.products.first()
        assertTrue("Expected 150+ electrical products preloaded", products.size >= 150)
        assertTrue("No market prices should be invented", products.all { it.purchasePrice == 0.0 && it.retailSellingPrice == 0.0 })
    }

    @Test
    fun `main activity launches and loads typography logo and banner resources without crash`() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        assertNotNull(activity)
        assertFalse(activity.isFinishing)
        assertNotNull(androidx.core.content.ContextCompat.getDrawable(activity, R.drawable.ic_electric_store_icon))
        assertNotNull(androidx.core.content.ContextCompat.getDrawable(activity, R.drawable.img_store_banner))
        controller.pause().stop().destroy()
    }

    @Test
    fun `room migration 1 to 3 upgrades v1 store_profile cleanly with Karyana printer and warranty defaults`(): Unit = runBlocking {
        val dbName = "migration_1_to_3_${System.currentTimeMillis()}.db"
        context.deleteDatabase(dbName)

        // 1. Create all 19 tables via Room, then close
        val seedDb = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .allowMainThreadQueries()
            .build()
        seedDb.openHelper.writableDatabase
        seedDb.close()

        // 2. Replace `store_profile` with the exact v1 table layout (without v2/v3 columns) and `sale_invoices` with v1/v2 layout, then set user_version = 1
        val rawDb = SQLiteDatabase.openDatabase(context.getDatabasePath(dbName).absolutePath, null, SQLiteDatabase.OPEN_READWRITE)
        rawDb.execSQL("DROP TABLE `store_profile`")
        rawDb.execSQL(
            """
            CREATE TABLE `store_profile` (
                `id` INTEGER NOT NULL,
                `storeName` TEXT NOT NULL,
                `ownerName` TEXT NOT NULL,
                `adminName` TEXT NOT NULL,
                `phone` TEXT NOT NULL,
                `whatsapp` TEXT NOT NULL,
                `address` TEXT NOT NULL,
                `city` TEXT NOT NULL,
                `logoPath` TEXT NOT NULL,
                `adminPin` TEXT NOT NULL,
                `adminPassword` TEXT NOT NULL,
                `biometricEnabled` INTEGER NOT NULL,
                `pinRequiredOnLaunch` INTEGER NOT NULL,
                `priceEditPinRequired` INTEGER NOT NULL,
                `currency` TEXT NOT NULL,
                `language` TEXT NOT NULL,
                `darkTheme` INTEGER NOT NULL,
                `invoiceHeader` TEXT NOT NULL,
                `invoiceFooter` TEXT NOT NULL,
                `invoiceTemplate` TEXT NOT NULL,
                `printerName` TEXT NOT NULL,
                `printerAddress` TEXT NOT NULL,
                `printerWidthMm` INTEGER NOT NULL,
                `printerFontSize` INTEGER NOT NULL,
                `printerAlignment` TEXT NOT NULL,
                `printerCopies` INTEGER NOT NULL,
                `isSetupCompleted` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent()
        )
        rawDb.execSQL(
            """
            INSERT INTO store_profile VALUES (
                1, 'OLD TASAWAR ELECTRIC', 'Tasawar', 'Admin', '03001234567', '03001234567',
                'Main Bazar', 'Lahore', '', '1234', '', 0, 1, 0, 'PKR', 'EN', 1,
                'Quality Electricals', 'Thank you', 'STANDARD', '', '', 58, 1, 'LEFT', 1, 1, 0
            )
            """.trimIndent()
        )
        rawDb.execSQL("DROP TABLE `sale_invoices`")
        rawDb.execSQL(
            """
            CREATE TABLE `sale_invoices` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `invoiceNumber` TEXT NOT NULL,
                `customerId` INTEGER,
                `customerName` TEXT NOT NULL,
                `saleDate` INTEGER NOT NULL,
                `subtotal` REAL NOT NULL,
                `discountAmount` REAL NOT NULL,
                `additionalCharges` REAL NOT NULL,
                `netTotal` REAL NOT NULL,
                `totalCogs` REAL NOT NULL,
                `grossProfit` REAL NOT NULL,
                `paidAmount` REAL NOT NULL,
                `remainingBalance` REAL NOT NULL,
                `paymentMode` TEXT NOT NULL,
                `status` TEXT NOT NULL,
                `notes` TEXT NOT NULL,
                `createdBy` TEXT NOT NULL
            )
            """.trimIndent()
        )
        rawDb.execSQL("CREATE UNIQUE INDEX `index_sale_invoices_invoiceNumber` ON `sale_invoices` (`invoiceNumber`)")
        rawDb.version = 1
        rawDb.close()

        // 3. Re-open with Room v3 + MIGRATION_1_2 + MIGRATION_2_3 and validate schema + migrated values
        val migratedDb = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .addMigrations(AppDatabase.MIGRATION_1_2, AppDatabase.MIGRATION_2_3)
            .allowMainThreadQueries()
            .build()

        val migratedProfile = migratedDb.storeProfileDao().getProfile()
        assertNotNull(migratedProfile)
        assertEquals("OLD TASAWAR ELECTRIC", migratedProfile!!.storeName)
        assertEquals("BLUETOOTH", migratedProfile.printerConnectionType)
        assertEquals("192.168.1.100", migratedProfile.printerIpAddress)
        assertEquals(9100, migratedProfile.printerPort)
        assertEquals(32, migratedProfile.printerCharsPerLine)
        assertTrue(migratedProfile.printerAutoConnect)
        assertTrue(migratedProfile.printerShowLogo)
        assertTrue(migratedProfile.printerAutoCut)
        assertEquals(3, migratedProfile.printerFeedLines)
        assertTrue(migratedProfile.printerShowDateTime)
        assertTrue(migratedProfile.printerShowCustomerName)
        assertTrue(migratedProfile.printerShowSellerName)
        assertTrue(migratedProfile.printerAskCustomerBeforePrint)
        assertTrue(migratedProfile.printerShowWarranty)
        assertFalse(migratedProfile.defaultWarrantyEnabled)
        assertEquals(12, migratedProfile.defaultWarrantyMonths)

        migratedDb.close()
        context.deleteDatabase(dbName)
        Unit
    }

    @Test
    fun `room migration 2 to 3 upgrades v2 store_profile and sale_invoices cleanly`(): Unit = runBlocking {
        val dbName = "migration_2_to_3_${System.currentTimeMillis()}.db"
        context.deleteDatabase(dbName)

        // 1. Seed full v3 database, then downgrade `store_profile` and `sale_invoices` back to v2 columns
        val seedDb = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .allowMainThreadQueries()
            .build()
        seedDb.openHelper.writableDatabase
        seedDb.close()

        val rawDb = SQLiteDatabase.openDatabase(context.getDatabasePath(dbName).absolutePath, null, SQLiteDatabase.OPEN_READWRITE)
        rawDb.execSQL("DROP TABLE `store_profile`")
        rawDb.execSQL(
            """
            CREATE TABLE `store_profile` (
                `id` INTEGER NOT NULL,
                `storeName` TEXT NOT NULL,
                `ownerName` TEXT NOT NULL,
                `adminName` TEXT NOT NULL,
                `phone` TEXT NOT NULL,
                `whatsapp` TEXT NOT NULL,
                `address` TEXT NOT NULL,
                `city` TEXT NOT NULL,
                `logoPath` TEXT NOT NULL,
                `adminPin` TEXT NOT NULL,
                `adminPassword` TEXT NOT NULL,
                `biometricEnabled` INTEGER NOT NULL,
                `pinRequiredOnLaunch` INTEGER NOT NULL,
                `priceEditPinRequired` INTEGER NOT NULL,
                `currency` TEXT NOT NULL,
                `invoiceHeader` TEXT NOT NULL,
                `invoiceFooter` TEXT NOT NULL,
                `invoiceTemplate` TEXT NOT NULL,
                `language` TEXT NOT NULL,
                `darkTheme` INTEGER NOT NULL,
                `printerAddress` TEXT NOT NULL,
                `printerName` TEXT NOT NULL,
                `printerConnectionType` TEXT NOT NULL,
                `printerIpAddress` TEXT NOT NULL,
                `printerPort` INTEGER NOT NULL,
                `printerWidthMm` INTEGER NOT NULL,
                `printerCharsPerLine` INTEGER NOT NULL,
                `printerFontSize` INTEGER NOT NULL,
                `printerAlignment` TEXT NOT NULL,
                `printerCopies` INTEGER NOT NULL,
                `printerAutoConnect` INTEGER NOT NULL,
                `printerAutoPrintOnSale` INTEGER NOT NULL,
                `printerShowLogo` INTEGER NOT NULL,
                `printerShowOwnerPhone` INTEGER NOT NULL,
                `printerShowAddress` INTEGER NOT NULL,
                `printerShowHeader` INTEGER NOT NULL,
                `printerShowItemSku` INTEGER NOT NULL,
                `printerShowBarcode` INTEGER NOT NULL,
                `printerShowFooter` INTEGER NOT NULL,
                `printerAutoCut` INTEGER NOT NULL,
                `printerOpenCashDrawer` INTEGER NOT NULL,
                `printerFeedLines` INTEGER NOT NULL,
                `isSetupCompleted` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent()
        )
        rawDb.execSQL(
            """
            INSERT INTO store_profile VALUES (
                1, 'TASAWAR V2 STORE', 'Tasawar', 'Admin', '03001112223', '03001112223',
                'Hall Road', 'Lahore', '', '1234', '', 0, 1, 0, 'PKR',
                'Quality Electricals', 'Thank you', 'MODERN', 'EN', 1,
                '', 'XPrinter', 'BLUETOOTH', '192.168.1.100', 9100, 80, 48, 1, 'CENTER', 1,
                1, 0, 1, 1, 1, 1, 1, 1, 1, 1, 0, 3, 1, 1000
            )
            """.trimIndent()
        )
        rawDb.execSQL("DROP TABLE `sale_invoices`")
        rawDb.execSQL(
            """
            CREATE TABLE `sale_invoices` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `invoiceNumber` TEXT NOT NULL,
                `customerId` INTEGER,
                `customerName` TEXT NOT NULL,
                `saleDate` INTEGER NOT NULL,
                `subtotal` REAL NOT NULL,
                `discountAmount` REAL NOT NULL,
                `additionalCharges` REAL NOT NULL,
                `netTotal` REAL NOT NULL,
                `totalCogs` REAL NOT NULL,
                `grossProfit` REAL NOT NULL,
                `paidAmount` REAL NOT NULL,
                `remainingBalance` REAL NOT NULL,
                `paymentMode` TEXT NOT NULL,
                `status` TEXT NOT NULL,
                `notes` TEXT NOT NULL,
                `createdBy` TEXT NOT NULL
            )
            """.trimIndent()
        )
        rawDb.execSQL("CREATE UNIQUE INDEX `index_sale_invoices_invoiceNumber` ON `sale_invoices` (`invoiceNumber`)")
        rawDb.execSQL(
            """
            INSERT INTO sale_invoices (id, invoiceNumber, customerId, customerName, saleDate, subtotal, discountAmount, additionalCharges, netTotal, totalCogs, grossProfit, paidAmount, remainingBalance, paymentMode, status, notes, createdBy)
            VALUES (1, 'INV-V2-001', NULL, 'Usman Trader', 1700000000000, 1500.0, 0.0, 0.0, 1500.0, 1000.0, 500.0, 1500.0, 0.0, 'CASH', 'COMPLETED', '', 'Tasawar')
            """.trimIndent()
        )
        rawDb.version = 2
        rawDb.close()

        // 2. Re-open with Room v3 + MIGRATION_2_3
        val migratedDb = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .addMigrations(AppDatabase.MIGRATION_1_2, AppDatabase.MIGRATION_2_3)
            .allowMainThreadQueries()
            .build()

        val profile = migratedDb.storeProfileDao().getProfile()!!
        assertEquals("TASAWAR V2 STORE", profile.storeName)
        assertEquals(80, profile.printerWidthMm)
        assertTrue(profile.printerShowDateTime)
        assertEquals("dd MMM yyyy • hh:mm a", profile.printerDateTimeFormat)
        assertTrue(profile.printerShowWarranty)
        assertFalse(profile.defaultWarrantyEnabled)
        assertEquals(12, profile.defaultWarrantyMonths)

        val inv = migratedDb.saleDao().getInvoiceById(1L)!!
        assertEquals("INV-V2-001", inv.invoiceNumber)
        assertEquals("Usman Trader", inv.customerName)
        assertEquals("", inv.customerPhone)
        assertFalse(inv.hasWarranty)
        assertEquals(0, inv.warrantyMonths)
        assertNull(inv.warrantyExpiryDate)
        assertEquals("", inv.warrantyTerms)

        migratedDb.close()
        context.deleteDatabase(dbName)
        Unit
    }

    @Test
    fun `custom walk-in customer phone bill date warranty NO YES edit PDF and backup roundtrip work accurately`(): Unit = runBlocking {
        // Configure printer + warranty settings
        val profile = repo.getProfileOnce().copy(
            storeName = "TASAWAR ELECTRIC STORE",
            ownerName = "Muhammad Tasawar",
            adminName = "Bilal Seller",
            phone = "0300-7788990",
            address = "Hall Road",
            city = "Lahore",
            printerShowDateTime = true,
            printerDateTimeFormat = "dd MMM yyyy • hh:mm a",
            printerShowCustomerName = true,
            printerShowSellerName = true,
            printerShowWarranty = true,
            defaultWarrantyEnabled = true,
            defaultWarrantyMonths = 12,
            defaultWarrantyNote = "Official electrical replacement warranty"
        )
        repo.updateStoreProfile(profile)

        val led = repo.products.first().first { it.name == "LED Bulbs" }
        repo.saveProduct(led.copy(purchasePrice = 180.0, averagePurchaseCost = 180.0, retailSellingPrice = 250.0, currentStock = 20.0))
        val freshLed = db.productDao().getById(led.id)!!

        val customDate = 1763800000000L
        val expiryDate = 1795336000000L

        // Complete sale with custom walk-in buyer, custom phone, custom date/time, and YES warranty
        val saleRes = repo.completeSale(
            lines = listOf(CartLineRequest(freshLed, freshLed.baseUnit, 2.0, 250.0)),
            customer = null,
            discountAmount = 0.0,
            additionalCharges = 0.0,
            paidAmount = 500.0,
            paymentMode = "CASH",
            createdBy = "Bilal Seller",
            customerNameOverride = "Haji Akram",
            customerPhoneOverride = "0321-5554433",
            customSaleDate = customDate,
            hasWarranty = true,
            warrantyMonths = 12,
            warrantyExpiryDate = expiryDate,
            warrantyTerms = "Official electrical replacement warranty"
        )
        assertTrue(saleRes.isSuccess)
        val created = saleRes.getOrThrow()
        assertEquals("Haji Akram", created.customerName)
        assertEquals("0321-5554433", created.customerPhone)
        assertEquals("Bilal Seller", created.createdBy)
        assertEquals(customDate, created.saleDate)
        assertTrue(created.hasWarranty)
        assertEquals(12, created.warrantyMonths)
        assertEquals(expiryDate, created.warrantyExpiryDate)
        assertEquals("Official electrical replacement warranty", created.warrantyTerms)

        val items = repo.getSaleItemsForInvoice(created.id)
        val freshProfile = repo.getProfileOnce()

        // Verify Bill Text & PDF include Customer, Phone, Seller, and Warranty YES details
        val billTextYes = PdfGenerator.buildSalesBillText(freshProfile, created, items)
        assertTrue(billTextYes.contains("Haji Akram"))
        assertTrue(billTextYes.contains("0321-5554433"))
        assertTrue(billTextYes.contains("Bilal Seller"))
        assertTrue(billTextYes.contains("Warranty: YES (12M)"))
        assertTrue(billTextYes.contains("Official electrical replacement warranty"))

        val pdfFile = PdfGenerator.generateSalesInvoicePdf(context, freshProfile, created, items)
        assertTrue(pdfFile.exists() && pdfFile.length() > 500L)

        // Update invoice receipt details inline (switch Warranty YES -> NO & adjust customer)
        val updated = repo.updateSaleInvoiceReceiptDetails(
            created.copy(
                customerName = "Haji Akram Electricals",
                customerPhone = "0322-9998877",
                hasWarranty = false
            )
        )
        assertEquals("Haji Akram Electricals", updated.customerName)
        assertEquals("0322-9998877", updated.customerPhone)
        assertFalse(updated.hasWarranty)
        assertEquals(0, updated.warrantyMonths)
        assertNull(updated.warrantyExpiryDate)
        assertEquals("", updated.warrantyTerms)

        val billTextNo = PdfGenerator.buildSalesBillText(freshProfile, updated, items)
        assertTrue(billTextNo.contains("Warranty: NO"))
        assertTrue(billTextNo.contains("Haji Akram Electricals"))

        // Switch back to YES for backup round-trip validation
        repo.updateSaleInvoiceReceiptDetails(
            updated.copy(
                hasWarranty = true,
                warrantyMonths = 6,
                warrantyExpiryDate = expiryDate,
                warrantyTerms = "6M Coil Warranty"
            )
        )
        val (json, _) = BackupManager.createBackupPayload(db)
        val restoreRes = BackupManager.validateAndRestoreFromJson(db, json)
        assertTrue(restoreRes.isSuccess)
        val restoredProfile = repo.getProfileOnce()
        assertTrue(restoredProfile.defaultWarrantyEnabled)
        assertEquals(12, restoredProfile.defaultWarrantyMonths)
        assertEquals("Official electrical replacement warranty", restoredProfile.defaultWarrantyNote)

        val restoredInvoice = repo.sales.first().first { it.invoiceNumber == created.invoiceNumber }
        assertEquals("Haji Akram Electricals", restoredInvoice.customerName)
        assertEquals("0322-9998877", restoredInvoice.customerPhone)
        assertTrue(restoredInvoice.hasWarranty)
        assertEquals(6, restoredInvoice.warrantyMonths)
        assertEquals(expiryDate, restoredInvoice.warrantyExpiryDate)
        assertEquals("6M Coil Warranty", restoredInvoice.warrantyTerms)
        Unit
    }

    @Test
    fun `share intent has NEW_TASK permission flags and printer live preview respects width and toggles`() {
        val profile = StoreProfileEntity(
            storeName = "TASAWAR ELECTRIC STORE",
            ownerName = "Tasawar",
            phone = "0300-1234567",
            address = "Hall Road",
            city = "Lahore",
            currency = "PKR",
            printerWidthMm = 80,
            printerCharsPerLine = 48,
            printerShowItemSku = true,
            printerShowFooter = true,
            invoiceFooter = "7 Days Exchange Policy"
        )
        val invoice = SaleInvoiceEntity(
            invoiceNumber = "INV-TEST-99",
            customerName = "Bilal Contractor",
            subtotal = 1250.0,
            netTotal = 1250.0,
            totalCogs = 365.76,
            grossProfit = 884.24,
            paidAmount = 1000.0,
            remainingBalance = 250.0,
            paymentMode = "PARTIAL"
        )
        val items = listOf(
            SaleItemEntity(
                saleInvoiceId = 1L,
                productId = 1L,
                productName = "Copper Wire 3/29",
                sku = "TES-1001",
                unitUsed = "Foot",
                quantitySold = 10.0,
                baseQuantityDeducted = 3.048,
                unitPrice = 55.0,
                costPricePerBaseUnit = 120.0,
                lineTotal = 550.0,
                lineCogs = 365.76,
                lineProfit = 184.24
            )
        )

        val billText = PdfGenerator.buildSalesBillText(profile, invoice, items)
        assertTrue(billText.contains("TASAWAR ELECTRIC STORE"))
        assertTrue(billText.contains("INV-TEST-99"))
        assertTrue(billText.contains("Copper Wire 3/29"))
        assertTrue(billText.contains("7 Days Exchange Policy"))

        val pdfFile = PdfGenerator.generateSalesInvoicePdf(context, profile, invoice, items)
        val shareIntent = PdfGenerator.buildShareFileIntent(context, pdfFile, summaryText = billText)
        assertEquals(Intent.ACTION_SEND, shareIntent.action)
        assertTrue((shareIntent.flags and Intent.FLAG_ACTIVITY_NEW_TASK) != 0)
        assertTrue((shareIntent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION) != 0)
        assertNotNull(shareIntent.clipData)
        assertNotNull(shareIntent.getStringExtra(Intent.EXTRA_TEXT))

        val preview = EscPosPrinterManager(context).buildLiveReceiptPreview(profile, invoice)
        assertTrue(preview.any { it.contains("TASAWAR ELECTRIC STORE") })
        assertTrue(preview.any { it.contains("[TES-1001]") })
        assertTrue(preview.any { it.length == 48 && it.all { ch -> ch == '-' } })
    }

    @Test
    fun `complete store workflow purchase wire sale in feet credit ledger return pdf and backup restore`() = runBlocking {
        // 1. First-Time Setup & Profile Editing
        val initProfile = repo.getProfileOnce()
        repo.completeFirstTimeSetup(
            initProfile.copy(
                storeName = "TASAWAR ELECTRIC STORE",
                ownerName = "Tasawar",
                adminName = "Tasawar Admin",
                phone = "03001234567",
                currency = "PKR",
                adminPin = "2468"
            ),
            openingCashBalance = 50000.0
        )
        assertTrue(repo.getProfileOnce().isSetupCompleted)

        // 2. Edit a wire product & add supplier + customer
        val wire = repo.products.first().first { it.name == "Copper Wire" }
        val supId = repo.saveSupplier(SupplierEntity(name = "Pakistan Cables", company = "PCL"))
        val custId = repo.saveCustomer(CustomerEntity(name = "Ahmed Electrician", phone = "03111111111"))
        val supplier = db.supplierDao().getById(supId)!!
        val customer = db.customerDao().getById(custId)!!

        // Update wire prices (owner-defined)
        repo.saveProduct(
            wire.copy(
                purchasePrice = 100.0,
                averagePurchaseCost = 100.0,
                retailSellingPrice = 150.0,
                pricePerMeter = 150.0,
                pricePerFoot = 50.0,
                rollLengthMeters = 90.0,
                currentStock = 100.0
            )
        )
        val updatedWire = db.productDao().getById(wire.id)!!

        // 3. Purchase 1 Roll (90m) at 8100 PKR (90 PKR/m)
        val purRes = repo.completePurchase(
            lines = listOf(PurchaseLineRequest(updatedWire, "Roll", 1.0, 8100.0)),
            supplier = supplier,
            customInvoiceNumber = "PUR-TEST-1",
            discountAmount = 0.0,
            additionalExpenses = 0.0,
            taxAmount = 0.0,
            paidAmount = 4100.0,
            paymentMode = "PARTIAL"
        )
        assertTrue(purRes.isSuccess)
        val wireAfterPurchase = db.productDao().getById(wire.id)!!
        assertEquals(190.0, wireAfterPurchase.currentStock, 0.001)
        assertEquals(4000.0, db.supplierDao().getById(supId)!!.currentBalance, 0.01)

        // Pay remaining supplier balance
        repo.paySupplier(supId, 4000.0, "CASH", notes = "Settled")
        assertEquals(0.0, db.supplierDao().getById(supId)!!.currentBalance, 0.01)

        // 4. Sell 10 Feet of wire at 50 PKR/ft on Partial Payment (200 paid, 300 credit)
        val saleRes = repo.completeSale(
            lines = listOf(CartLineRequest(wireAfterPurchase, "Foot", 10.0, 50.0)),
            customer = customer,
            discountAmount = 0.0,
            additionalCharges = 0.0,
            paidAmount = 200.0,
            paymentMode = "PARTIAL"
        )
        assertTrue(saleRes.isSuccess)
        val invoice = saleRes.getOrThrow()
        assertEquals(500.0, invoice.netTotal, 0.01)
        assertEquals(300.0, invoice.remainingBalance, 0.01)

        val wireAfterSale = db.productDao().getById(wire.id)!!
        // 190 - 3.048 = 186.952 m
        assertEquals(186.952, wireAfterSale.currentStock, 0.001)

        // Verify historical invoice price remains unchanged after editing product price
        repo.saveProduct(wireAfterSale.copy(pricePerFoot = 75.0, retailSellingPrice = 220.0))
        val frozenItems = repo.getSaleItemsForInvoice(invoice.id)
        assertEquals(50.0, frozenItems.first().unitPrice, 0.01)

        // 5. Collect Customer Credit Payment
        repo.collectCustomerPayment(custId, 300.0, "CASH", notes = "Full settlement")
        assertEquals(0.0, db.customerDao().getById(custId)!!.currentBalance, 0.01)

        // 6. Record Expense & Verify Accounting
        repo.recordExpense("Electricity Bill", "March Bill", 100.0, "CASH")
        val metrics = AccountingCalculator.computeDashboard(
            products = repo.products.first(),
            customers = repo.customers.first(),
            suppliers = repo.suppliers.first(),
            sales = repo.sales.first(),
            purchases = repo.purchases.first(),
            expenses = repo.expenses.first(),
            returns = repo.returns.first(),
            ledgerEntries = repo.ledgerEntries.first(),
            accounts = repo.accounts.first()
        )
        assertEquals(500.0, metrics.todaySales, 0.01)
        assertEquals(100.0, metrics.monthlyExpenses, 0.01)

        // 7. Generate PDF Invoice & Barcode Label PDF & verify valid non-empty PDFs
        val pdfFile = PdfGenerator.generateSalesInvoicePdf(context, repo.getProfileOnce(), invoice, frozenItems)
        assertTrue(pdfFile.exists() && pdfFile.length() > 500L)
        val pdfHeader = pdfFile.readText().take(8)
        assertTrue("Expected valid PDF header, got $pdfHeader", pdfHeader.startsWith("%PDF-"))

        val labelPdf = PdfGenerator.generateBarcodeLabelPdf(context, repo.getProfileOnce(), wireAfterSale)
        assertTrue(labelPdf.exists() && labelPdf.length() > 300L)

        // 8. Customer Return (2 Feet good condition, cash refund 100 PKR)
        val stockBeforeReturn = db.productDao().getById(wire.id)!!.currentStock
        val retRes = repo.processCustomerReturn(
            invoice = invoice,
            product = wireAfterSale,
            unitUsed = "Foot",
            quantity = 2.0,
            unitPrice = 50.0,
            isDamaged = false,
            refundToCash = true,
            reason = "Extra cut length returned"
        )
        assertTrue(retRes.isSuccess)
        val stockAfterReturn = db.productDao().getById(wire.id)!!.currentStock
        assertEquals(stockBeforeReturn + UnitConverter.toBaseUnit(2.0, "Foot", wireAfterSale), stockAfterReturn, 0.001)

        // 9. Product Exchange (return 1 LED Bulb, issue 1 MCB with price difference)
        val bulb = repo.products.first().first { it.name == "LED Bulbs" }
        val mcb = repo.products.first().first { it.name == "MCB" }
        repo.saveProduct(bulb.copy(purchasePrice = 150.0, averagePurchaseCost = 150.0, retailSellingPrice = 200.0, currentStock = 10.0))
        repo.saveProduct(mcb.copy(purchasePrice = 350.0, averagePurchaseCost = 350.0, retailSellingPrice = 500.0, currentStock = 10.0))
        val freshBulb = db.productDao().getById(bulb.id)!!
        val freshMcb = db.productDao().getById(mcb.id)!!

        val exRes = repo.processProductExchange(
            returnedProduct = freshBulb,
            returnedUnit = freshBulb.baseUnit,
            returnedQty = 1.0,
            returnedUnitPrice = 200.0,
            newProduct = freshMcb,
            newUnit = freshMcb.baseUnit,
            newQty = 1.0,
            newUnitPrice = 500.0,
            reason = "Upgraded to MCB"
        )
        assertTrue(exRes.isSuccess)
        assertEquals(300.0, exRes.getOrThrow(), 0.01)
        assertEquals(11.0, db.productDao().getById(bulb.id)!!.currentStock, 0.001)
        assertEquals(9.0, db.productDao().getById(mcb.id)!!.currentStock, 0.001)

        // 10. Daily Cash Closing
        val cashAccBeforeClose = repo.accounts.first().first { it.accountType == "CASH" }
        val closingRes = repo.recordDailyCashClosing(
            actualCountedCash = cashAccBeforeClose.currentBalance - 50.0,
            notes = "Short 50 PKR rounding"
        )
        assertTrue(closingRes.isSuccess)
        assertEquals(-50.0, closingRes.getOrThrow().difference, 0.01)
        assertEquals(cashAccBeforeClose.currentBalance - 50.0, repo.accounts.first().first { it.accountType == "CASH" }.currentBalance, 0.01)

        // 11. Backup & Restore with SHA-256 checksum validation
        val (backupJson, count) = BackupManager.createBackupPayload(db)
        assertTrue(count > 100)
        val restoreRes = BackupManager.validateAndRestoreFromJson(db, backupJson)
        assertTrue(restoreRes.isSuccess)
        assertEquals("TASAWAR ELECTRIC STORE", repo.getProfileOnce().storeName)
        assertEquals(1, repo.sales.first().size)
        assertEquals(2, repo.returns.first().size)
        assertEquals(1, repo.dailyClosings.first().size)
    }
}
