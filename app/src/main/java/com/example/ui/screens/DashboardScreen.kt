package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.StoreProfileEntity
import com.example.domain.UnitConverter
import com.example.localization.LocalAppStrings
import com.example.ui.DashboardUiState
import com.example.ui.components.*
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DashboardScreen(
    profile: StoreProfileEntity,
    state: DashboardUiState,
    onNavigateTo: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val currency = profile.currency
    val m = state.metrics

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Hero Store Banner
        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, ElectricYellow.copy(alpha = 0.35f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(178.dp)
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Image(
                        painter = painterResource(id = R.drawable.img_store_banner),
                        contentDescription = "Store Banner",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    listOf(NavyDeep.copy(alpha = 0.95f), NavyDeep.copy(alpha = 0.62f))
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            StoreLogoAvatar(logoPath = profile.logoPath, size = 56.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = profile.storeName,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = CrispWhite,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = listOfNotNull(
                                        profile.ownerName.takeIf { it.isNotBlank() }?.let { "Owner: $it" },
                                        profile.city.takeIf { it.isNotBlank() }
                                    ).joinToString(" • ").ifBlank { strings.freeBadge },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ElectricYellow,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(50.dp),
                                color = ElectricYellow.copy(alpha = 0.16f),
                                border = androidx.compose.foundation.BorderStroke(1.dp, ElectricYellow.copy(alpha = 0.5f))
                            ) {
                                Text(
                                    text = "100% FREE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ElectricYellow,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { onNavigateTo("pos") },
                                colors = ButtonDefaults.buttonColors(containerColor = ElectricYellow, contentColor = NavyDeep),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier.weight(1f).testTag("dash_new_sale_btn")
                            ) {
                                Icon(Icons.Default.PointOfSale, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(5.dp))
                                Text(strings.navNewSale, fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                            FilledTonalButton(
                                onClick = { onNavigateTo("purchases") },
                                colors = ButtonDefaults.filledTonalButtonColors(containerColor = NavyElevated, contentColor = CrispWhite),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                modifier = Modifier.weight(1f).testTag("dash_new_purchase_btn")
                            ) {
                                Icon(Icons.Default.AddShoppingCart, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(5.dp))
                                Text(strings.navPurchases, maxLines = 1)
                            }
                            FilledTonalIconButton(
                                onClick = { onNavigateTo("printer") },
                                colors = IconButtonDefaults.filledTonalIconButtonColors(containerColor = NavyElevated, contentColor = ElectricYellow),
                                modifier = Modifier.size(44.dp).testTag("dash_printer_btn")
                            ) {
                                Icon(Icons.Default.Print, contentDescription = "Printer Settings")
                            }
                        }
                    }
                }
            }
        }

        // Today Snapshot
        item {
            Text("Today & Cash Overview", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricKpiCard(
                    title = strings.todaysSales,
                    value = UnitConverter.formatMoney(m.todaySales, currency),
                    icon = Icons.Default.Payments,
                    accentColor = ElectricYellow,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigateTo("pos") }
                )
                MetricKpiCard(
                    title = strings.todaysProfit,
                    value = UnitConverter.formatMoney(m.todayProfit, currency),
                    icon = Icons.AutoMirrored.Filled.TrendingUp,
                    accentColor = if (m.todayProfit >= 0) ProfitEmerald else LossCoral,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigateTo("reports") }
                )
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricKpiCard(
                    title = strings.todaysPurchases,
                    value = UnitConverter.formatMoney(m.todayPurchases, currency),
                    icon = Icons.Default.ShoppingBag,
                    accentColor = InfoCyan,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigateTo("purchases") }
                )
                MetricKpiCard(
                    title = strings.cashInHand,
                    value = UnitConverter.formatMoney(m.cashInHand, currency),
                    icon = Icons.Default.AccountBalanceWallet,
                    accentColor = ProfitEmerald,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigateTo("accounts") }
                )
            }
        }

        // Monthly P&L Summary
        item {
            Text("Monthly Performance & P&L", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricKpiCard(
                    title = strings.monthlySales,
                    value = UnitConverter.formatMoney(m.monthlySales, currency),
                    icon = Icons.Default.ReceiptLong,
                    accentColor = ElectricYellow,
                    modifier = Modifier.weight(1f)
                )
                MetricKpiCard(
                    title = strings.monthlyPurchases,
                    value = UnitConverter.formatMoney(m.monthlyPurchases, currency),
                    icon = Icons.Default.LocalShipping,
                    accentColor = InfoCyan,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricKpiCard(
                    title = strings.monthlyIncome,
                    value = UnitConverter.formatMoney(m.monthlyIncome, currency),
                    icon = Icons.Default.Savings,
                    accentColor = ProfitEmerald,
                    modifier = Modifier.weight(1f)
                )
                MetricKpiCard(
                    title = strings.monthlyExpenses,
                    value = UnitConverter.formatMoney(m.monthlyExpenses, currency),
                    icon = Icons.Default.MoneyOff,
                    accentColor = LossCoral,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigateTo("expenses") }
                )
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricKpiCard(
                    title = strings.monthlyGrossProfit,
                    value = UnitConverter.formatMoney(m.monthlyGrossProfit, currency),
                    icon = Icons.Default.ShowChart,
                    accentColor = ProfitEmerald,
                    modifier = Modifier.weight(1f)
                )
                MetricKpiCard(
                    title = strings.monthlyNetProfit,
                    value = UnitConverter.formatMoney(m.monthlyNetProfit, currency),
                    icon = Icons.Default.AccountBalance,
                    accentColor = if (m.monthlyNetProfit >= 0) ProfitEmerald else LossCoral,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigateTo("reports") }
                )
            }
        }

        // Inventory & Party Balances
        item {
            Text("Inventory, Stock Value & Ledgers", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricKpiCard(
                    title = strings.totalProducts,
                    value = "${m.totalProducts}",
                    subtitle = "${strings.totalStockQty}: ${UnitConverter.formatQuantity(m.totalStockQty)}",
                    icon = Icons.Default.Inventory2,
                    accentColor = ElectricYellow,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigateTo("products") }
                )
                MetricKpiCard(
                    title = strings.lowStock,
                    value = "${m.lowStockCount}",
                    subtitle = "${strings.outOfStock}: ${m.outOfStockCount}",
                    icon = Icons.Default.WarningAmber,
                    accentColor = WarningAmber,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigateTo("inventory") }
                )
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricKpiCard(
                    title = strings.stockPurchaseValue,
                    value = UnitConverter.formatMoney(m.totalStockPurchaseValue, currency),
                    icon = Icons.Default.PriceCheck,
                    accentColor = InfoCyan,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigateTo("inventory") }
                )
                MetricKpiCard(
                    title = strings.stockSellingValue,
                    value = UnitConverter.formatMoney(m.totalStockSellingValue, currency),
                    icon = Icons.Default.Sell,
                    accentColor = ProfitEmerald,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigateTo("inventory") }
                )
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricKpiCard(
                    title = strings.customerOutstanding,
                    value = UnitConverter.formatMoney(m.customerOutstanding, currency),
                    subtitle = "${strings.totalCustomers}: ${m.totalCustomers}",
                    icon = Icons.Default.People,
                    accentColor = WarningAmber,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigateTo("customers") }
                )
                MetricKpiCard(
                    title = strings.supplierOutstanding,
                    value = UnitConverter.formatMoney(m.supplierOutstanding, currency),
                    subtitle = "${strings.totalSuppliers}: ${m.totalSuppliers}",
                    icon = Icons.Default.Storefront,
                    accentColor = LossCoral,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigateTo("suppliers") }
                )
            }
        }

        // Charts
        item {
            Text("Analytics & Charts", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        item {
            SimpleBarChartCard("Daily Sales Chart (Last 7 Days)", state.dailySalesChart, ElectricYellow, currency)
        }
        item {
            SimpleBarChartCard("Monthly Sales Chart (6 Months)", state.monthlySalesChart, InfoCyan, currency)
        }
        item {
            SimpleLineChartCard("Monthly Profit Chart (6 Months)", state.monthlyProfitChart, ProfitEmerald, currency)
        }
        item {
            SimpleBarChartCard("Monthly Purchase Chart", state.monthlyPurchaseChart, WarningAmber, currency)
        }
        item {
            SimpleBarChartCard("Monthly Expense Chart", state.monthlyExpenseChart, LossCoral, currency)
        }

        // Best-Selling & Slow-Moving
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(strings.bestSelling, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    if (state.bestSelling.isEmpty()) {
                        Text("Complete sales to view best-selling electrical goods.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        state.bestSelling.forEach { p ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(p.name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                Text(
                                    "${UnitConverter.formatQuantity(p.totalSoldQty)} ${p.baseUnit}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ProfitEmerald
                                )
                            }
                        }
                    }
                    HorizontalDivider(Modifier.padding(vertical = 6.dp))
                    Text(strings.slowMoving, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    if (state.slowMoving.isEmpty()) {
                        Text("Add stock to track slow-moving items.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        state.slowMoving.forEach { p ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(p.name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                Text(
                                    "Stock: ${UnitConverter.formatQuantity(p.currentStock)} ${p.baseUnit}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = WarningAmber
                                )
                            }
                        }
                    }
                }
            }
        }

        // Recent Transactions
        item {
            Text(strings.recentTransactions, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        if (state.recentSales.isEmpty()) {
            item {
                EmptyPlaceholderState(
                    title = "No Sales Yet",
                    subtitle = "Tap New Sale to create your first electrical store invoice.",
                    icon = Icons.Default.Receipt
                )
            }
        } else {
            items(state.recentSales, key = { it.id }) { sale ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(sale.invoiceNumber, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                "${sale.customerName} • ${SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(Date(sale.saleDate))}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                UnitConverter.formatMoney(sale.netTotal, currency),
                                style = MaterialTheme.typography.labelLarge,
                                color = ElectricYellow
                            )
                            Text(
                                sale.paymentMode,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (sale.remainingBalance > 0) WarningAmber else ProfitEmerald
                            )
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}
