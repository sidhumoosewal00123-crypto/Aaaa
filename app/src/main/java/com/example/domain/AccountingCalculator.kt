package com.example.domain

import com.example.data.local.*
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class DashboardMetrics(
    val todaySales: Double = 0.0,
    val todayPurchases: Double = 0.0,
    val todayProfit: Double = 0.0,
    val monthlySales: Double = 0.0,
    val monthlyPurchases: Double = 0.0,
    val monthlyIncome: Double = 0.0, // Cash received from sales + customer collections
    val monthlyExpenses: Double = 0.0,
    val monthlyGrossProfit: Double = 0.0,
    val monthlyNetProfit: Double = 0.0,
    val totalProducts: Int = 0,
    val totalStockQty: Double = 0.0,
    val totalStockPurchaseValue: Double = 0.0,
    val totalStockSellingValue: Double = 0.0,
    val totalCustomers: Int = 0,
    val totalSuppliers: Int = 0,
    val customerOutstanding: Double = 0.0,
    val supplierOutstanding: Double = 0.0,
    val cashInHand: Double = 0.0,
    val lowStockCount: Int = 0,
    val outOfStockCount: Int = 0
)

data class PeriodFinancialReport(
    val startMillis: Long,
    val endMillis: Long,
    val grossSales: Double,
    val salesReturns: Double,
    val netSales: Double,
    val costOfGoodsSold: Double,
    val grossProfit: Double,
    val operatingExpenses: Double,
    val netProfit: Double,
    val totalPurchases: Double,
    val cashReceivedFromSales: Double,
    val customerCollections: Double,
    val cashPaidForPurchases: Double,
    val supplierPayments: Double,
    val cashExpenses: Double,
    val cashRefunds: Double,
    val netCashFlow: Double,
    val closingStockPurchaseValue: Double,
    val closingStockSellingValue: Double,
    val customerOutstanding: Double,
    val supplierOutstanding: Double
)

data class ChartPoint(
    val label: String,
    val value: Double
)

object AccountingCalculator {

    fun startOfToday(now: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = now
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun startOfMonth(now: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = now
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun startOfYear(now: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = now
            set(Calendar.MONTH, Calendar.JANUARY)
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun computeDashboard(
        products: List<ProductEntity>,
        customers: List<CustomerEntity>,
        suppliers: List<SupplierEntity>,
        sales: List<SaleInvoiceEntity>,
        purchases: List<PurchaseInvoiceEntity>,
        expenses: List<ExpenseEntity>,
        returns: List<ReturnExchangeEntity>,
        ledgerEntries: List<LedgerEntryEntity>,
        accounts: List<CashBankAccountEntity>,
        now: Long = System.currentTimeMillis()
    ): DashboardMetrics {
        val todayStart = startOfToday(now)
        val monthStart = startOfMonth(now)

        val todayReport = computePeriodReport(
            startMillis = todayStart,
            endMillis = now + 86_400_000L,
            products = products,
            customers = customers,
            suppliers = suppliers,
            sales = sales,
            purchases = purchases,
            expenses = expenses,
            returns = returns,
            ledgerEntries = ledgerEntries
        )

        val monthReport = computePeriodReport(
            startMillis = monthStart,
            endMillis = now + 86_400_000L,
            products = products,
            customers = customers,
            suppliers = suppliers,
            sales = sales,
            purchases = purchases,
            expenses = expenses,
            returns = returns,
            ledgerEntries = ledgerEntries
        )

        val activeProducts = products.filter { it.isActive }
        val stockQty = activeProducts.sumOf { it.currentStock.coerceAtLeast(0.0) }
        val stockPurchaseVal = activeProducts.sumOf {
            val unitCost = if (it.averagePurchaseCost > 0.0) it.averagePurchaseCost else it.purchasePrice
            it.currentStock.coerceAtLeast(0.0) * unitCost
        }
        val stockSellingVal = activeProducts.sumOf {
            val sell = UnitConverter.sellingPriceForUnit(it, it.baseUnit)
            it.currentStock.coerceAtLeast(0.0) * sell
        }
        val outOfStock = activeProducts.count { it.currentStock <= 0.0 }
        val lowStock = activeProducts.count { it.currentStock > 0.0 && it.currentStock <= it.minStock }

        val cashInHand = accounts
            .filter { it.accountType == "CASH" }
            .sumOf { it.currentBalance }

        return DashboardMetrics(
            todaySales = todayReport.netSales,
            todayPurchases = todayReport.totalPurchases,
            todayProfit = todayReport.netProfit,
            monthlySales = monthReport.netSales,
            monthlyPurchases = monthReport.totalPurchases,
            monthlyIncome = monthReport.cashReceivedFromSales + monthReport.customerCollections,
            monthlyExpenses = monthReport.operatingExpenses,
            monthlyGrossProfit = monthReport.grossProfit,
            monthlyNetProfit = monthReport.netProfit,
            totalProducts = activeProducts.size,
            totalStockQty = stockQty,
            totalStockPurchaseValue = UnitConverter.roundMoney(stockPurchaseVal),
            totalStockSellingValue = UnitConverter.roundMoney(stockSellingVal),
            totalCustomers = customers.size,
            totalSuppliers = suppliers.size,
            customerOutstanding = customers.sumOf { it.currentBalance.coerceAtLeast(0.0) },
            supplierOutstanding = suppliers.sumOf { it.currentBalance.coerceAtLeast(0.0) },
            cashInHand = UnitConverter.roundMoney(cashInHand),
            lowStockCount = lowStock,
            outOfStockCount = outOfStock
        )
    }

    /**
     * Accurate accounting engine:
     * - Gross Profit = Net Sales - Cost of Goods Sold
     * - Net Profit = Gross Profit - Operating Expenses
     * - Purchasing inventory is NEVER counted as an operating expense.
     * - Cash Flow is tracked separately from P&L without double counting credit sales or collections.
     */
    fun computePeriodReport(
        startMillis: Long,
        endMillis: Long,
        products: List<ProductEntity>,
        customers: List<CustomerEntity>,
        suppliers: List<SupplierEntity>,
        sales: List<SaleInvoiceEntity>,
        purchases: List<PurchaseInvoiceEntity>,
        expenses: List<ExpenseEntity>,
        returns: List<ReturnExchangeEntity>,
        ledgerEntries: List<LedgerEntryEntity>
    ): PeriodFinancialReport {
        val periodSales = sales.filter { it.saleDate in startMillis..endMillis }
        val periodPurchases = purchases.filter { it.purchaseDate in startMillis..endMillis }
        val periodExpenses = expenses.filter { it.date in startMillis..endMillis }
        val periodReturns = returns.filter { it.date in startMillis..endMillis }
        val periodLedger = ledgerEntries.filter { it.date in startMillis..endMillis }

        val grossSales = periodSales.sumOf { it.netTotal }
        val customerReturns = periodReturns.filter { it.returnType == "CUSTOMER_RETURN" }
        val salesReturnsTotal = customerReturns.sumOf { it.totalRefundAmount }
        val netSales = (grossSales - salesReturnsTotal).coerceAtLeast(0.0)

        // Reverse COGS for returned undamaged goods proportionally using current product average cost
        val productMap = products.associateBy { it.id }
        val returnedCogs = customerReturns.sumOf { ret ->
            val p = productMap[ret.productId]
            val cost = if (p != null && p.averagePurchaseCost > 0) p.averagePurchaseCost else p?.purchasePrice ?: 0.0
            ret.baseQuantityAdjusted * cost
        }
        val totalCogs = (periodSales.sumOf { it.totalCogs } - returnedCogs).coerceAtLeast(0.0)
        val grossProfit = netSales - totalCogs

        val operatingExpenses = periodExpenses.sumOf { it.amount }
        val netProfit = grossProfit - operatingExpenses

        val totalPurchases = periodPurchases.sumOf { it.netTotal }

        // Separate Cash Flow calculation
        val cashReceivedFromSales = periodSales.sumOf { it.paidAmount }
        val customerCollections = periodLedger
            .filter { it.partyType == "CUSTOMER" && it.entryType == "PAYMENT_RECEIVED" }
            .sumOf { it.credit }
        val cashPaidForPurchases = periodPurchases.sumOf { it.paidAmount }
        val supplierPayments = periodLedger
            .filter { it.partyType == "SUPPLIER" && it.entryType == "PAYMENT_PAID" }
            .sumOf { it.debit }
        val cashExpenses = periodExpenses.sumOf { it.amount }
        val cashRefunds = customerReturns.sumOf { it.totalRefundAmount }

        val netCashFlow = (cashReceivedFromSales + customerCollections) -
            (cashPaidForPurchases + supplierPayments + cashExpenses + cashRefunds)

        val activeProducts = products.filter { it.isActive }
        val closingPurchaseVal = activeProducts.sumOf {
            val c = if (it.averagePurchaseCost > 0) it.averagePurchaseCost else it.purchasePrice
            it.currentStock.coerceAtLeast(0.0) * c
        }
        val closingSellingVal = activeProducts.sumOf {
            it.currentStock.coerceAtLeast(0.0) * UnitConverter.sellingPriceForUnit(it, it.baseUnit)
        }

        return PeriodFinancialReport(
            startMillis = startMillis,
            endMillis = endMillis,
            grossSales = UnitConverter.roundMoney(grossSales),
            salesReturns = UnitConverter.roundMoney(salesReturnsTotal),
            netSales = UnitConverter.roundMoney(netSales),
            costOfGoodsSold = UnitConverter.roundMoney(totalCogs),
            grossProfit = UnitConverter.roundMoney(grossProfit),
            operatingExpenses = UnitConverter.roundMoney(operatingExpenses),
            netProfit = UnitConverter.roundMoney(netProfit),
            totalPurchases = UnitConverter.roundMoney(totalPurchases),
            cashReceivedFromSales = UnitConverter.roundMoney(cashReceivedFromSales),
            customerCollections = UnitConverter.roundMoney(customerCollections),
            cashPaidForPurchases = UnitConverter.roundMoney(cashPaidForPurchases),
            supplierPayments = UnitConverter.roundMoney(supplierPayments),
            cashExpenses = UnitConverter.roundMoney(cashExpenses),
            cashRefunds = UnitConverter.roundMoney(cashRefunds),
            netCashFlow = UnitConverter.roundMoney(netCashFlow),
            closingStockPurchaseValue = UnitConverter.roundMoney(closingPurchaseVal),
            closingStockSellingValue = UnitConverter.roundMoney(closingSellingVal),
            customerOutstanding = customers.sumOf { it.currentBalance.coerceAtLeast(0.0) },
            supplierOutstanding = suppliers.sumOf { it.currentBalance.coerceAtLeast(0.0) }
        )
    }

    fun buildLast7DaysSalesSeries(sales: List<SaleInvoiceEntity>, now: Long = System.currentTimeMillis()): List<ChartPoint> {
        val sdf = SimpleDateFormat("EEE", Locale.getDefault())
        val cal = Calendar.getInstance()
        return (6 downTo 0).map { daysAgo ->
            cal.timeInMillis = startOfToday(now) - daysAgo * 86_400_000L
            val dayStart = cal.timeInMillis
            val dayEnd = dayStart + 86_399_999L
            val label = sdf.format(Date(dayStart))
            val sum = sales.filter { it.saleDate in dayStart..dayEnd }.sumOf { it.netTotal }
            ChartPoint(label, UnitConverter.roundMoney(sum))
        }
    }

    fun buildMonthlySeries(
        sales: List<SaleInvoiceEntity>,
        purchases: List<PurchaseInvoiceEntity>,
        expenses: List<ExpenseEntity>,
        now: Long = System.currentTimeMillis()
    ): Triple<List<ChartPoint>, List<ChartPoint>, List<ChartPoint>> {
        val sdf = SimpleDateFormat("MMM", Locale.getDefault())
        val salesPoints = mutableListOf<ChartPoint>()
        val profitPoints = mutableListOf<ChartPoint>()
        val expensePoints = mutableListOf<ChartPoint>()
        val purchasePoints = mutableListOf<ChartPoint>()

        val cal = Calendar.getInstance()
        for (monthsAgo in 5 downTo 0) {
            cal.timeInMillis = now
            cal.add(Calendar.MONTH, -monthsAgo)
            cal.set(Calendar.DAY_OF_MONTH, 1)
            cal.set(Calendar.HOUR_OF_DAY, 0)
            cal.set(Calendar.MINUTE, 0)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
            val mStart = cal.timeInMillis
            cal.add(Calendar.MONTH, 1)
            val mEnd = cal.timeInMillis - 1
            val label = sdf.format(Date(mStart))

            val mSales = sales.filter { it.saleDate in mStart..mEnd }
            val mExp = expenses.filter { it.date in mStart..mEnd }.sumOf { it.amount }
            val mNetSales = mSales.sumOf { it.netTotal }
            val mGrossProfit = mSales.sumOf { it.grossProfit }
            val mNetProfit = mGrossProfit - mExp

            salesPoints.add(ChartPoint(label, UnitConverter.roundMoney(mNetSales)))
            profitPoints.add(ChartPoint(label, UnitConverter.roundMoney(mNetProfit)))
            expensePoints.add(ChartPoint(label, UnitConverter.roundMoney(mExp)))
            purchasePoints.add(ChartPoint(label, UnitConverter.roundMoney(purchases.filter { it.purchaseDate in mStart..mEnd }.sumOf { it.netTotal })))
        }
        return Triple(salesPoints, profitPoints, expensePoints)
    }

    fun buildMonthlyPurchaseSeries(
        purchases: List<PurchaseInvoiceEntity>,
        now: Long = System.currentTimeMillis()
    ): List<ChartPoint> {
        val sdf = SimpleDateFormat("MMM", Locale.getDefault())
        val cal = Calendar.getInstance()
        return (5 downTo 0).map { monthsAgo ->
            cal.timeInMillis = now
            cal.add(Calendar.MONTH, -monthsAgo)
            cal.set(Calendar.DAY_OF_MONTH, 1)
            cal.set(Calendar.HOUR_OF_DAY, 0)
            cal.set(Calendar.MINUTE, 0)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
            val mStart = cal.timeInMillis
            cal.add(Calendar.MONTH, 1)
            val mEnd = cal.timeInMillis - 1
            val label = sdf.format(Date(mStart))
            val sum = purchases.filter { it.purchaseDate in mStart..mEnd }.sumOf { it.netTotal }
            ChartPoint(label, UnitConverter.roundMoney(sum))
        }
    }
}
