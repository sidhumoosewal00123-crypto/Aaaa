package com.example

import com.example.data.local.*
import com.example.domain.AccountingCalculator
import com.example.domain.UnitConverter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StoreDomainUnitTest {

    private fun sampleWireProduct(
        rollLengthMeters: Double = 90.0,
        pricePerMeter: Double = 100.0,
        pricePerFoot: Double = 35.0,
        pricePerRoll: Double = 8500.0
    ) = ProductEntity(
        id = 1L,
        name = "7/29 Copper Wire",
        categoryId = 1L,
        categoryName = "Wires and Cables",
        baseUnit = "Meter",
        displayUnit = "Meter",
        isWireProduct = true,
        rollLengthMeters = rollLengthMeters,
        coilLengthMeters = 50.0,
        pricePerMeter = pricePerMeter,
        pricePerFoot = pricePerFoot,
        pricePerRoll = pricePerRoll,
        retailSellingPrice = pricePerMeter,
        currentStock = 100.0
    )

    @Test
    fun `foot to meter and meter to foot conversions are exact`() {
        val wire = sampleWireProduct()
        val tenFeetInMeters = UnitConverter.toBaseUnit(10.0, "Foot", wire)
        assertEquals(3.048, tenFeetInMeters, 0.0001)

        val remainingMeters = wire.currentStock - tenFeetInMeters
        assertEquals(96.952, remainingMeters, 0.0001)

        val oneMeterInFeet = UnitConverter.fromBaseUnit(1.0, "Foot", wire)
        assertEquals(3.28084, oneMeterInFeet, 0.0001)
    }

    @Test
    fun `roll coil yard and inch conversions work accurately`() {
        val wire = sampleWireProduct(rollLengthMeters = 90.0)
        assertEquals(90.0, UnitConverter.toBaseUnit(1.0, "Roll", wire), 0.0001)
        assertEquals(50.0, UnitConverter.toBaseUnit(1.0, "Coil", wire), 0.0001)
        assertEquals(0.9144, UnitConverter.toBaseUnit(1.0, "Yard", wire), 0.0001)
        assertEquals(0.3048, UnitConverter.toBaseUnit(12.0, "Inch", wire), 0.0001)
    }

    @Test
    fun `box carton and dozen conversions work accurately`() {
        val bulb = ProductEntity(
            id = 2L,
            name = "LED Bulbs",
            categoryId = 2L,
            categoryName = "Lighting",
            baseUnit = "Piece",
            piecesPerBox = 10.0,
            boxesPerCarton = 12.0
        )
        assertEquals(10.0, UnitConverter.toBaseUnit(1.0, "Box", bulb), 0.0001)
        assertEquals(120.0, UnitConverter.toBaseUnit(1.0, "Carton", bulb), 0.0001)
        assertEquals(12.0, UnitConverter.toBaseUnit(1.0, "Dozen", bulb), 0.0001)
    }

    @Test
    fun `separate wire prices per meter foot and roll are respected`() {
        val wire = sampleWireProduct(pricePerMeter = 100.0, pricePerFoot = 35.0, pricePerRoll = 8500.0)
        assertEquals(100.0, UnitConverter.sellingPriceForUnit(wire, "Meter"), 0.01)
        assertEquals(35.0, UnitConverter.sellingPriceForUnit(wire, "Foot"), 0.01)
        assertEquals(8500.0, UnitConverter.sellingPriceForUnit(wire, "Roll"), 0.01)
    }

    @Test
    fun `accounting separates P and L from inventory purchases and cash flow without double counting`() {
        val now = System.currentTimeMillis()
        val products = listOf(
            ProductEntity(
                id = 1L, name = "MCB", categoryId = 4L, categoryName = "Circuit Breakers",
                purchasePrice = 500.0, averagePurchaseCost = 500.0, retailSellingPrice = 800.0, currentStock = 10.0
            )
        )
        val purchases = listOf(
            PurchaseInvoiceEntity(
                id = 1L, invoiceNumber = "PUR-1", purchaseDate = now,
                subtotal = 5000.0, netTotal = 5000.0, paidAmount = 5000.0, remainingBalance = 0.0
            )
        )
        // Credit sale of 2 MCBs for 1600 total (COGS = 1000, Gross Profit = 600), 0 paid upfront
        val sales = listOf(
            SaleInvoiceEntity(
                id = 1L, invoiceNumber = "INV-1", customerId = 1L, customerName = "Ali",
                saleDate = now, subtotal = 1600.0, netTotal = 1600.0, totalCogs = 1000.0,
                grossProfit = 600.0, paidAmount = 0.0, remainingBalance = 1600.0, paymentMode = "CREDIT"
            )
        )
        // Customer pays 1000 later (collection must NOT double count revenue!)
        val ledger = listOf(
            LedgerEntryEntity(
                id = 1L, partyType = "CUSTOMER", partyId = 1L, partyName = "Ali",
                entryType = "PAYMENT_RECEIVED", debit = 0.0, credit = 1000.0, balanceAfter = 600.0, date = now
            )
        )
        val expenses = listOf(
            ExpenseEntity(id = 1L, category = "Electricity Bill", title = "Shop Bill", amount = 200.0, date = now)
        )

        val report = AccountingCalculator.computePeriodReport(
            startMillis = now - 60_000L,
            endMillis = now + 60_000L,
            products = products,
            customers = listOf(CustomerEntity(id = 1L, name = "Ali", currentBalance = 600.0)),
            suppliers = emptyList(),
            sales = sales,
            purchases = purchases,
            expenses = expenses,
            returns = emptyList(),
            ledgerEntries = ledger
        )

        // Net Sales is 1600 (not 2600!)
        assertEquals(1600.0, report.netSales, 0.01)
        // COGS is 1000
        assertEquals(1000.0, report.costOfGoodsSold, 0.01)
        // Gross Profit = 1600 - 1000 = 600
        assertEquals(600.0, report.grossProfit, 0.01)
        // Net Profit = 600 - 200 = 400 (inventory purchase 5000 is NOT deducted as operating expense!)
        assertEquals(400.0, report.netProfit, 0.01)
        // Cash Flow = +1000 (collection) - 5000 (purchase paid) - 200 (expense) = -4200
        assertEquals(-4200.0, report.netCashFlow, 0.01)
        assertTrue(report.closingStockPurchaseValue == 5000.0)
    }
}
