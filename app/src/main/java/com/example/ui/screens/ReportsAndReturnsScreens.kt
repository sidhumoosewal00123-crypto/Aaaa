package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.*
import com.example.domain.AccountingCalculator
import com.example.domain.UnitConverter
import com.example.ui.StoreViewModel
import com.example.ui.components.EmptyPlaceholderState
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ReportsAndReturnsScreen(
    viewModel: StoreViewModel,
    profile: StoreProfileEntity,
    products: List<ProductEntity>,
    sales: List<SaleInvoiceEntity>,
    suppliers: List<SupplierEntity>,
    returns: List<ReturnExchangeEntity>
) {
    val context = LocalContext.current
    val currency = profile.currency
    var activeTab by remember { mutableStateOf(0) } // 0=P&L & Cash Flow, 1=Returns & Exchanges, 2=Profit Calculator & Insights

    var periodType by remember { mutableStateOf("MONTHLY") } // DAILY, MONTHLY, YEARLY, CUSTOM
    var customDaysBack by remember { mutableStateOf("7") }

    val now = System.currentTimeMillis()
    val (startMillis, endMillis, reportTitle) = remember(periodType, customDaysBack) {
        when (periodType) {
            "DAILY" -> Triple(AccountingCalculator.startOfToday(now), now + 86_400_000L, "Daily Financial Report")
            "YEARLY" -> Triple(AccountingCalculator.startOfYear(now), now + 86_400_000L, "Yearly Financial Report")
            "CUSTOM" -> {
                val days = (customDaysBack.toLongOrNull() ?: 7L).coerceIn(1L, 3650L)
                Triple(AccountingCalculator.startOfToday(now - days * 86_400_000L), now + 86_400_000L, "Last $days Days Report")
            }
            else -> Triple(AccountingCalculator.startOfMonth(now), now + 86_400_000L, "Monthly Financial Report")
        }
    }

    val report = remember(startMillis, endMillis, products, sales, returns) {
        viewModel.computeCustomReport(startMillis, endMillis)
    }

    val salesCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri -> uri?.let { viewModel.exportSalesCsv(it) } }

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = activeTab) {
            Tab(selected = activeTab == 0, onClick = { activeTab = 0 }, text = { Text("Reports & P&L") })
            Tab(selected = activeTab == 1, onClick = { activeTab = 1 }, text = { Text("Returns (${returns.size})") })
            Tab(selected = activeTab == 2, onClick = { activeTab = 2 }, text = { Text("Calculator") })
        }

        when (activeTab) {
            0 -> {
                LazyColumn(contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(listOf("DAILY" to "Daily", "MONTHLY" to "Monthly", "YEARLY" to "Yearly", "CUSTOM" to "Custom Days")) { (k, lbl) ->
                                FilterChip(selected = periodType == k, onClick = { periodType = k }, label = { Text(lbl) })
                            }
                        }
                    }
                    if (periodType == "CUSTOM") {
                        item {
                            OutlinedTextField(
                                value = customDaysBack,
                                onValueChange = { customDaysBack = it },
                                label = { Text("Days to Include (e.g. 7, 30, 90)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    // Profit & Loss Statement (Strictly Accrual / COGS based)
                    item {
                        Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("PROFIT & LOSS STATEMENT ($reportTitle)", style = MaterialTheme.typography.titleMedium, color = ElectricYellow, fontWeight = FontWeight.Bold)
                                ReportLine("Gross Sales", report.grossSales, currency)
                                ReportLine("Less: Sales Returns", -report.salesReturns, currency)
                                ReportLine("Net Sales", report.netSales, currency, bold = true)
                                ReportLine("Less: Cost of Goods Sold (COGS)", -report.costOfGoodsSold, currency)
                                HorizontalDivider()
                                ReportLine("Gross Profit (Net Sales - COGS)", report.grossProfit, currency, bold = true, highlight = ProfitEmerald)
                                ReportLine("Less: Operating Expenses", -report.operatingExpenses, currency)
                                HorizontalDivider()
                                ReportLine("NET PROFIT / LOSS", report.netProfit, currency, bold = true, highlight = if (report.netProfit >= 0) ProfitEmerald else LossCoral)
                            }
                        }
                    }

                    // Separate Cash Flow Statement
                    item {
                        Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("CASH FLOW STATEMENT (Separate from P&L)", style = MaterialTheme.typography.titleMedium, color = InfoCyan, fontWeight = FontWeight.Bold)
                                ReportLine("Cash Received from Sales", report.cashReceivedFromSales, currency)
                                ReportLine("Customer Credit Collections", report.customerCollections, currency)
                                ReportLine("Inventory Purchases (Total Billed)", report.totalPurchases, currency)
                                ReportLine("Cash Paid for Purchases", -report.cashPaidForPurchases, currency)
                                ReportLine("Supplier Debt Payments", -report.supplierPayments, currency)
                                ReportLine("Operating Expenses Paid", -report.cashExpenses, currency)
                                ReportLine("Cash Refunds", -report.cashRefunds, currency)
                                HorizontalDivider()
                                ReportLine("NET CASH FLOW", report.netCashFlow, currency, bold = true, highlight = if (report.netCashFlow >= 0) ProfitEmerald else WarningAmber)
                            }
                        }
                    }

                    // Balance Sheet Snapshot
                    item {
                        Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("CLOSING STOCK & OUTSTANDING", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                ReportLine("Closing Stock (Purchase Value)", report.closingStockPurchaseValue, currency)
                                ReportLine("Closing Stock (Selling Value)", report.closingStockSellingValue, currency)
                                ReportLine("Customer Outstanding Receivable", report.customerOutstanding, currency, highlight = WarningAmber)
                                ReportLine("Supplier Outstanding Payable", report.supplierOutstanding, currency, highlight = LossCoral)
                            }
                        }
                    }

                    // Export & Print Actions
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(onClick = { viewModel.shareFinancialReportPdf(reportTitle, report, uiContext = context) }, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("P&L PDF", maxLines = 1)
                            }
                            OutlinedButton(onClick = { viewModel.shareFinancialReportPdf(reportTitle, report, printSystem = true, uiContext = context) }, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Default.LocalPrintshop, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Sys Print", maxLines = 1)
                            }
                            OutlinedButton(onClick = { viewModel.printReportThermal(reportTitle, report) }, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Thermal", maxLines = 1)
                            }
                        }
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(onClick = { viewModel.shareSalesReportPdf(reportTitle, sales.filter { it.saleDate in startMillis..endMillis }, uiContext = context) }, modifier = Modifier.weight(1f)) {
                                Text("Sales PDF")
                            }
                            OutlinedButton(onClick = { salesCsvLauncher.launch("Tasawar_Sales_${System.currentTimeMillis() % 10000}.csv") }, modifier = Modifier.weight(1f)) {
                                Text("Export Sales CSV")
                            }
                        }
                    }
                }
            }

            1 -> {
                ReturnsExchangesTab(viewModel, profile, products, sales, suppliers, returns)
            }

            2 -> {
                ProfitCalculatorAndInsightsTab(profile, products, sales)
            }
        }
    }
}

@Composable
private fun ReportLine(label: String, amount: Double, currency: String, bold: Boolean = false, highlight: androidx.compose.ui.graphics.Color? = null) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal, modifier = Modifier.weight(1f))
        Text(
            UnitConverter.formatMoney(amount, currency),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium,
            color = highlight ?: MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun ReturnsExchangesTab(
    viewModel: StoreViewModel,
    profile: StoreProfileEntity,
    products: List<ProductEntity>,
    sales: List<SaleInvoiceEntity>,
    suppliers: List<SupplierEntity>,
    returns: List<ReturnExchangeEntity>
) {
    val currency = profile.currency
    var showCustomerReturn by remember { mutableStateOf(false) }
    var showSupplierReturn by remember { mutableStateOf(false) }
    var showExchange by remember { mutableStateOf(false) }

    LazyColumn(contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(onClick = { showCustomerReturn = true }, modifier = Modifier.weight(1f)) { Text("Cust Return", maxLines = 1) }
                OutlinedButton(onClick = { showSupplierReturn = true }, modifier = Modifier.weight(1f)) { Text("Supp Return", maxLines = 1) }
                FilledTonalButton(onClick = { showExchange = true }, modifier = Modifier.weight(1f)) { Text("Exchange", maxLines = 1) }
            }
        }
        if (returns.isEmpty()) {
            item { EmptyPlaceholderState("No Returns or Exchanges", "Customer returns, supplier returns, and product exchanges appear here with full reversal logs.") }
        } else {
            items(returns, key = { it.id }) { r ->
                Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${r.returnNumber} (${r.returnType})", fontWeight = FontWeight.Bold, color = ElectricYellow)
                            Text(UnitConverter.formatMoney(r.totalRefundAmount, currency), fontWeight = FontWeight.Bold)
                        }
                        Text("${r.productName}: ${UnitConverter.formatQuantity(r.quantity)} ${r.unitUsed}", style = MaterialTheme.typography.bodySmall)
                        if (r.exchangeProductName.isNotBlank()) {
                            Text("Exchanged for: ${r.exchangeProductName} (${UnitConverter.formatQuantity(r.exchangeQuantity)})", color = InfoCyan, style = MaterialTheme.typography.bodySmall)
                        }
                        Text("${r.partyName} • ${r.reason} • ${SimpleDateFormat("dd/MM/yy", Locale.getDefault()).format(Date(r.date))}", style = MaterialTheme.typography.labelSmall, color = MutedBlueGrey)
                    }
                }
            }
        }
    }

    if (showCustomerReturn && products.isNotEmpty()) {
        var selectedProd by remember { mutableStateOf(products.first()) }
        var selectedInv by remember { mutableStateOf<SaleInvoiceEntity?>(sales.firstOrNull()) }
        var unit by remember { mutableStateOf(selectedProd.baseUnit) }
        var qty by remember { mutableStateOf("1") }
        var price by remember { mutableStateOf(UnitConverter.sellingPriceForUnit(selectedProd, unit).toString()) }
        var isDamaged by remember { mutableStateOf(false) }
        var refundCash by remember { mutableStateOf(true) }
        var reason by remember { mutableStateOf("") }
        var expProd by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showCustomerReturn = false },
            title = { Text("Customer Return") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box {
                        OutlinedButton(onClick = { expProd = true }, modifier = Modifier.fillMaxWidth()) { Text("Product: ${selectedProd.name}") }
                        DropdownMenu(expanded = expProd, onDismissRequest = { expProd = false }) {
                            products.take(40).forEach { p ->
                                DropdownMenuItem(text = { Text(p.name) }, onClick = {
                                    selectedProd = p; unit = p.baseUnit
                                    price = UnitConverter.sellingPriceForUnit(p, p.baseUnit).toString()
                                    expProd = false
                                })
                            }
                        }
                    }
                    OutlinedTextField(value = qty, onValueChange = { qty = it }, label = { Text("Return Qty ($unit)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                    OutlinedTextField(value = price, onValueChange = { price = it }, label = { Text("Refund Unit Price ($currency)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                    Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(checked = isDamaged, onCheckedChange = { isDamaged = it }); Text("Item is Damaged (Do not add back to sellable stock)") }
                    Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(checked = refundCash, onCheckedChange = { refundCash = it }); Text("Refund in Cash") }
                    OutlinedTextField(value = reason, onValueChange = { reason = it }, label = { Text("Reason") })
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.processCustomerReturn(selectedInv, selectedProd, unit, qty.toDoubleOrNull() ?: 1.0, price.toDoubleOrNull() ?: 0.0, isDamaged, refundCash, reason.ifBlank { "Customer Return" })
                    showCustomerReturn = false
                }) { Text("Process Return") }
            },
            dismissButton = { TextButton(onClick = { showCustomerReturn = false }) { Text("Cancel") } }
        )
    }

    if (showSupplierReturn && products.isNotEmpty()) {
        var selectedProd by remember { mutableStateOf(products.firstOrNull { it.currentStock > 0 } ?: products.first()) }
        var selectedSup by remember { mutableStateOf(suppliers.firstOrNull()) }
        var qty by remember { mutableStateOf("1") }
        var cost by remember { mutableStateOf(selectedProd.purchasePrice.toString()) }
        var refundCash by remember { mutableStateOf(false) }
        var reason by remember { mutableStateOf("") }
        var expProd by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showSupplierReturn = false },
            title = { Text("Supplier Return") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box {
                        OutlinedButton(onClick = { expProd = true }, modifier = Modifier.fillMaxWidth()) { Text("Product: ${selectedProd.name}") }
                        DropdownMenu(expanded = expProd, onDismissRequest = { expProd = false }) {
                            products.filter { it.currentStock > 0 }.take(40).forEach { p ->
                                DropdownMenuItem(text = { Text("${p.name} (${p.currentStock} ${p.baseUnit})") }, onClick = {
                                    selectedProd = p; cost = p.purchasePrice.toString(); expProd = false
                                })
                            }
                        }
                    }
                    OutlinedTextField(value = qty, onValueChange = { qty = it }, label = { Text("Return Qty (${selectedProd.baseUnit})") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                    OutlinedTextField(value = cost, onValueChange = { cost = it }, label = { Text("Unit Cost ($currency)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                    Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(checked = refundCash, onCheckedChange = { refundCash = it }); Text("Supplier Refunded Cash") }
                    OutlinedTextField(value = reason, onValueChange = { reason = it }, label = { Text("Reason") })
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.processSupplierReturn(selectedSup, selectedProd, selectedProd.baseUnit, qty.toDoubleOrNull() ?: 1.0, cost.toDoubleOrNull() ?: 0.0, refundCash, reason.ifBlank { "Supplier Return" })
                    showSupplierReturn = false
                }) { Text("Process Return") }
            },
            dismissButton = { TextButton(onClick = { showSupplierReturn = false }) { Text("Cancel") } }
        )
    }

    if (showExchange && products.isNotEmpty()) {
        var retProd by remember { mutableStateOf(products.first()) }
        var newProd by remember { mutableStateOf(products.firstOrNull { it.currentStock > 0 } ?: products.first()) }
        var retQty by remember { mutableStateOf("1") }
        var newQty by remember { mutableStateOf("1") }
        var reason by remember { mutableStateOf("") }
        var expRet by remember { mutableStateOf(false) }
        var expNew by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showExchange = false },
            title = { Text("Product Exchange") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box {
                        OutlinedButton(onClick = { expRet = true }, modifier = Modifier.fillMaxWidth()) { Text("Returned: ${retProd.name}") }
                        DropdownMenu(expanded = expRet, onDismissRequest = { expRet = false }) {
                            products.take(30).forEach { p -> DropdownMenuItem(text = { Text(p.name) }, onClick = { retProd = p; expRet = false }) }
                        }
                    }
                    OutlinedTextField(value = retQty, onValueChange = { retQty = it }, label = { Text("Returned Qty (${retProd.baseUnit})") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                    Box {
                        OutlinedButton(onClick = { expNew = true }, modifier = Modifier.fillMaxWidth()) { Text("Replacement: ${newProd.name}") }
                        DropdownMenu(expanded = expNew, onDismissRequest = { expNew = false }) {
                            products.filter { it.currentStock > 0 }.take(30).forEach { p -> DropdownMenuItem(text = { Text(p.name) }, onClick = { newProd = p; expNew = false }) }
                        }
                    }
                    OutlinedTextField(value = newQty, onValueChange = { newQty = it }, label = { Text("Replacement Qty (${newProd.baseUnit})") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                    OutlinedTextField(value = reason, onValueChange = { reason = it }, label = { Text("Exchange Reason") })
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.processExchange(
                        retProd, retProd.baseUnit, retQty.toDoubleOrNull() ?: 1.0, UnitConverter.sellingPriceForUnit(retProd, retProd.baseUnit),
                        newProd, newProd.baseUnit, newQty.toDoubleOrNull() ?: 1.0, UnitConverter.sellingPriceForUnit(newProd, newProd.baseUnit),
                        reason.ifBlank { "Product Exchange" }
                    )
                    showExchange = false
                }) { Text("Complete Exchange") }
            },
            dismissButton = { TextButton(onClick = { showExchange = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun ProfitCalculatorAndInsightsTab(
    profile: StoreProfileEntity,
    products: List<ProductEntity>,
    sales: List<SaleInvoiceEntity>
) {
    val currency = profile.currency
    var costInput by remember { mutableStateOf("") }
    var sellInput by remember { mutableStateOf("") }
    var metersInput by remember { mutableStateOf("100") }

    val cost = costInput.toDoubleOrNull() ?: 0.0
    val sell = sellInput.toDoubleOrNull() ?: 0.0
    val profit = sell - cost
    val marginPct = if (sell > 0) (profit / sell) * 100.0 else 0.0
    val markupPct = if (cost > 0) (profit / cost) * 100.0 else 0.0
    val meters = metersInput.toDoubleOrNull() ?: 0.0
    val feet = meters * UnitConverter.METER_TO_FEET

    val avgMargin = remember(sales) {
        val totSales = sales.sumOf { it.netTotal }
        val totProfit = sales.sumOf { it.grossProfit }
        if (totSales > 0) (totProfit / totSales) * 100.0 else 0.0
    }

    LazyColumn(contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Electrical Profit & Wire Converter Calculator", style = MaterialTheme.typography.titleMedium, color = ElectricYellow, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = costInput, onValueChange = { costInput = it }, label = { Text("Purchase Cost ($currency)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                        OutlinedTextField(value = sellInput, onValueChange = { sellInput = it }, label = { Text("Selling Price ($currency)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                    }
                    Text("Profit/Unit: ${UnitConverter.formatMoney(profit, currency)} | Margin: ${"%.2f".format(marginPct)}% | Markup: ${"%.2f".format(markupPct)}%", color = if (profit >= 0) ProfitEmerald else LossCoral, fontWeight = FontWeight.Bold)
                    HorizontalDivider()
                    OutlinedTextField(value = metersInput, onValueChange = { metersInput = it }, label = { Text("Wire Meters -> Feet Converter") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
                    Text("$meters Meters = ${UnitConverter.formatQuantity(feet)} Feet | ${UnitConverter.formatQuantity(feet / 3.0)} Yards", color = InfoCyan, fontWeight = FontWeight.Bold)
                }
            }
        }
        item {
            Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Offline Business Insights", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("• Average Store Gross Margin: ${"%.1f".format(avgMargin)}%")
                    Text("• Active Priced Items: ${products.count { it.retailSellingPrice > 0 || it.pricePerMeter > 0 }} / ${products.size}")
                    Text("• Wire & Cable SKUs: ${products.count { it.isWireProduct }}")
                    Text("• Low/Out of Stock Items Needing Reorder: ${products.count { it.currentStock <= it.minStock }}")
                }
            }
        }
    }
}
