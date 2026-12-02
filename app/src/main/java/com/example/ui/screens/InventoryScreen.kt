package com.example.ui.screens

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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.*
import com.example.domain.UnitConverter
import com.example.ui.StoreViewModel
import com.example.ui.components.EmptyPlaceholderState
import com.example.ui.components.MetricKpiCard
import com.example.ui.components.formatStockSummary
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun InventoryScreen(
    viewModel: StoreViewModel,
    profile: StoreProfileEntity,
    products: List<ProductEntity>,
    stockMovements: List<StockMovementEntity>
) {
    val context = LocalContext.current
    val currency = profile.currency
    var activeTab by remember { mutableStateOf(0) } // 0=Stock & Valuation, 1=Stock History
    var filter by remember { mutableStateOf("ALL") } // ALL, IN_STOCK, LOW, OUT
    var search by remember { mutableStateOf("") }
    var adjustingProduct by remember { mutableStateOf<ProductEntity?>(null) }

    val totalPurchaseVal = remember(products) {
        products.sumOf {
            val c = if (it.averagePurchaseCost > 0) it.averagePurchaseCost else it.purchasePrice
            it.currentStock.coerceAtLeast(0.0) * c
        }
    }
    val totalSellingVal = remember(products) {
        products.sumOf { it.currentStock.coerceAtLeast(0.0) * UnitConverter.sellingPriceForUnit(it, it.baseUnit) }
    }
    val lowCount = remember(products) { products.count { it.currentStock > 0 && it.currentStock <= it.minStock } }
    val outCount = remember(products) { products.count { it.currentStock <= 0 } }

    val filtered = remember(products, filter, search) {
        val q = search.trim().lowercase()
        products.filter { p ->
            val qOk = q.isEmpty() || p.name.lowercase().contains(q) || p.sku.lowercase().contains(q)
            val fOk = when (filter) {
                "IN_STOCK" -> p.currentStock > 0
                "LOW" -> p.currentStock > 0 && p.currentStock <= p.minStock
                "OUT" -> p.currentStock <= 0
                else -> true
            }
            qOk && fOk
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = activeTab) {
            Tab(selected = activeTab == 0, onClick = { activeTab = 0 }, text = { Text("Smart Inventory") })
            Tab(selected = activeTab == 1, onClick = { activeTab = 1 }, text = { Text("Stock History (${stockMovements.size})") })
        }

        if (activeTab == 0) {
            LazyColumn(
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        MetricKpiCard("Purchase Value", UnitConverter.formatMoney(totalPurchaseVal, currency), Icons.Default.Inventory, InfoCyan, modifier = Modifier.weight(1f))
                        MetricKpiCard("Selling Value", UnitConverter.formatMoney(totalSellingVal, currency), Icons.Default.Sell, ProfitEmerald, modifier = Modifier.weight(1f))
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = search,
                            onValueChange = { search = it },
                            placeholder = { Text("Search inventory...") },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        FilledTonalButton(onClick = { viewModel.shareInventoryPdf(uiContext = context) }) {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("PDF")
                        }
                    }
                }
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(
                            listOf(
                                "ALL" to "All (${products.size})",
                                "IN_STOCK" to "In Stock",
                                "LOW" to "Low ($lowCount)",
                                "OUT" to "Out ($outCount)"
                            )
                        ) { (k, lbl) ->
                            FilterChip(selected = filter == k, onClick = { filter = k }, label = { Text(lbl) })
                        }
                    }
                }

                items(filtered, key = { it.id }) { p ->
                    val unitCost = if (p.averagePurchaseCost > 0) p.averagePurchaseCost else p.purchasePrice
                    val valCost = p.currentStock * unitCost
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(p.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    "Stock: ${formatStockSummary(p)} | Min: ${UnitConverter.formatQuantity(p.minStock)} ${p.baseUnit}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (p.currentStock <= 0) LossCoral else if (p.currentStock <= p.minStock) WarningAmber else ProfitEmerald
                                )
                                Text(
                                    "Avg Cost: ${UnitConverter.formatMoney(unitCost, currency)} | Value: ${UnitConverter.formatMoney(valCost, currency)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MutedBlueGrey
                                )
                            }
                            OutlinedButton(onClick = { adjustingProduct = p }, modifier = Modifier.testTag("inv_adjust_${p.id}")) {
                                Text("Adjust")
                            }
                        }
                    }
                }
            }
        } else {
            if (stockMovements.isEmpty()) {
                EmptyPlaceholderState("No Stock Movements", "Stock additions, sales deductions, physical counts, and damaged logs appear here.")
            } else {
                LazyColumn(contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(stockMovements, key = { it.id }) { m ->
                        val isAdd = m.quantityChangeBase >= 0
                        Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(m.productName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text("${m.movementType} • ${m.referenceNumber}", style = MaterialTheme.typography.bodySmall, color = InfoCyan)
                                    if (m.notes.isNotBlank()) Text(m.notes, style = MaterialTheme.typography.labelSmall, color = MutedBlueGrey)
                                    Text(SimpleDateFormat("dd MMM yy, hh:mm a", Locale.getDefault()).format(Date(m.date)), style = MaterialTheme.typography.labelSmall, color = SubtleBlueGrey)
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        "${if (isAdd) "+" else ""}${UnitConverter.formatQuantity(m.quantityChangeBase)}",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (isAdd) ProfitEmerald else LossCoral,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text("Bal: ${UnitConverter.formatQuantity(m.stockAfterBase)}", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    adjustingProduct?.let { p ->
        val units = remember(p) { UnitConverter.availableUnitsFor(p) }
        var movementType by remember { mutableStateOf("ADJUSTMENT_ADD") }
        var selectedUnit by remember { mutableStateOf(p.baseUnit) }
        var qtyText by remember { mutableStateOf("") }
        var notes by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { adjustingProduct = null },
            title = { Text("Adjust Stock: ${p.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Current: ${formatStockSummary(p)}", color = InfoCyan)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(
                            listOf(
                                "ADJUSTMENT_ADD" to "Stock In (+)",
                                "ADJUSTMENT_SUB" to "Stock Out (-)",
                                "DAMAGED" to "Damaged (-)",
                                "PHYSICAL_COUNT" to "Physical Count (=)"
                            )
                        ) { (type, lbl) ->
                            FilterChip(selected = movementType == type, onClick = { movementType = type }, label = { Text(lbl) })
                        }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(units) { u ->
                            FilterChip(selected = selectedUnit == u, onClick = { selectedUnit = u }, label = { Text(u) })
                        }
                    }
                    OutlinedTextField(
                        value = qtyText,
                        onValueChange = { qtyText = it },
                        label = { Text("Quantity ($selectedUnit)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Reason / Notes") }, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(onClick = {
                    val q = qtyText.toDoubleOrNull() ?: 0.0
                    if (q >= 0.0) {
                        viewModel.adjustStock(p.id, movementType, q, selectedUnit, notes.ifBlank { movementType })
                    }
                    adjustingProduct = null
                }) { Text("Apply") }
            },
            dismissButton = { TextButton(onClick = { adjustingProduct = null }) { Text("Cancel") } }
        )
    }
}
