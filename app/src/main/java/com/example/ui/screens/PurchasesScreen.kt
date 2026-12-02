package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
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
import com.example.ui.PurchaseCartItem
import com.example.ui.StoreViewModel
import com.example.ui.components.EmptyPlaceholderState
import com.example.ui.components.WireQuantityStepper
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun PurchasesScreen(
    viewModel: StoreViewModel,
    profile: StoreProfileEntity,
    products: List<ProductEntity>,
    suppliers: List<SupplierEntity>,
    purchases: List<PurchaseInvoiceEntity>,
    purchaseCart: List<PurchaseCartItem>
) {
    val context = LocalContext.current
    val currency = profile.currency
    var activeTab by remember { mutableStateOf(0) } // 0=New Purchase, 1=History
    var search by remember { mutableStateOf("") }
    var pickingProduct by remember { mutableStateOf<ProductEntity?>(null) }
    var showCheckout by remember { mutableStateOf(false) }

    val filteredProducts = remember(products, search) {
        val q = search.trim().lowercase()
        products.filter {
            q.isEmpty() || it.name.lowercase().contains(q) || it.sku.lowercase().contains(q)
        }
    }
    val subtotal = remember(purchaseCart) { purchaseCart.sumOf { it.lineTotal } }

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = activeTab) {
            Tab(selected = activeTab == 0, onClick = { activeTab = 0 }, text = { Text("New Purchase (${purchaseCart.size})") })
            Tab(selected = activeTab == 1, onClick = { activeTab = 1 }, text = { Text("Purchase History (${purchases.size})") })
        }

        if (activeTab == 0) {
            Column(modifier = Modifier.fillMaxSize()) {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Search product to purchase...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(12.dp)
                )

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (purchaseCart.isNotEmpty()) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = NavyElevated,
                                border = androidx.compose.foundation.BorderStroke(1.dp, InfoCyan.copy(alpha = 0.6f))
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("Purchase Items (${purchaseCart.size})", style = MaterialTheme.typography.titleMedium, color = InfoCyan, fontWeight = FontWeight.Bold)
                                    purchaseCart.forEachIndexed { idx, line ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(line.product.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                                Text(
                                                    "${UnitConverter.formatQuantity(line.quantity)} ${line.unitUsed} × ${UnitConverter.formatMoney(line.unitCost, currency)} (+${UnitConverter.formatQuantity(line.baseQty)} ${line.product.baseUnit})",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MutedBlueGrey
                                                )
                                            }
                                            Text(UnitConverter.formatMoney(line.lineTotal, currency), color = ElectricYellow, style = MaterialTheme.typography.labelLarge)
                                            IconButton(onClick = { viewModel.removePurchaseItem(idx) }) {
                                                Icon(Icons.Default.DeleteOutline, contentDescription = "Remove", tint = LossCoral)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    items(filteredProducts.take(70), key = { it.id }) { p ->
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
                                        "${p.categoryName} • Last Cost: ${UnitConverter.formatMoney(p.lastPurchasePrice, currency)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Button(onClick = { pickingProduct = p }, modifier = Modifier.testTag("pur_pick_${p.id}")) {
                                    Text("Add")
                                }
                            }
                        }
                    }
                }

                if (purchaseCart.isNotEmpty()) {
                    Surface(color = NavyCard, tonalElevation = 8.dp, modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Subtotal", style = MaterialTheme.typography.labelSmall, color = MutedBlueGrey)
                                Text(UnitConverter.formatMoney(subtotal, currency), style = MaterialTheme.typography.titleLarge, color = InfoCyan, fontWeight = FontWeight.Bold)
                            }
                            Button(
                                onClick = { showCheckout = true },
                                colors = ButtonDefaults.buttonColors(containerColor = ElectricYellow, contentColor = NavyDeep),
                                modifier = Modifier.testTag("pur_checkout_btn")
                            ) {
                                Text("Complete Purchase", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        } else {
            if (purchases.isEmpty()) {
                EmptyPlaceholderState(
                    title = "No Purchase Invoices",
                    subtitle = "Record supplier purchases to add stock and track weighted average purchase costs.",
                    icon = Icons.Default.LocalShipping
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(purchases, key = { it.id }) { inv ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(inv.invoiceNumber, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text(UnitConverter.formatMoney(inv.netTotal, currency), style = MaterialTheme.typography.titleMedium, color = InfoCyan, fontWeight = FontWeight.Bold)
                                }
                                Text(
                                    "${inv.supplierName} • ${SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(inv.purchaseDate))}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    "Paid: ${UnitConverter.formatMoney(inv.paidAmount, currency)} | Balance: ${UnitConverter.formatMoney(inv.remainingBalance, currency)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (inv.remainingBalance > 0) WarningAmber else ProfitEmerald
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(onClick = { viewModel.printPurchaseInvoiceThermal(inv) }, modifier = Modifier.weight(1f)) {
                                        Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Thermal Print")
                                    }
                                    OutlinedButton(onClick = { viewModel.generateAndSharePurchasePdf(inv, uiContext = context) }, modifier = Modifier.weight(1f)) {
                                        Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Purchase PDF")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    pickingProduct?.let { prod ->
        val units = remember(prod) { UnitConverter.availableUnitsFor(prod) }
        var selectedUnit by remember { mutableStateOf(prod.baseUnit) }
        var qty by remember { mutableStateOf(1.0) }
        var rateText by remember { mutableStateOf(if (prod.lastPurchasePrice > 0) prod.lastPurchasePrice.toString() else "") }

        AlertDialog(
            onDismissRequest = { pickingProduct = null },
            title = { Text("Purchase: ${prod.name}") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Select Purchase Unit:", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(units) { u ->
                            FilterChip(
                                selected = selectedUnit == u,
                                onClick = {
                                    selectedUnit = u
                                    val factor = UnitConverter.unitFactorInBase(u, prod).toDouble()
                                    if (prod.lastPurchasePrice > 0) {
                                        rateText = UnitConverter.roundMoney(prod.lastPurchasePrice * factor).toString()
                                    }
                                },
                                label = { Text(u) }
                            )
                        }
                    }
                    WireQuantityStepper(quantity = qty, onQuantityChange = { qty = it })
                    OutlinedTextField(
                        value = rateText,
                        onValueChange = { rateText = it },
                        label = { Text("Purchase Rate ($currency / $selectedUnit)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth().testTag("pur_rate_input")
                    )
                    Text(
                        "Adds ${UnitConverter.formatQuantity(UnitConverter.toBaseUnit(qty, selectedUnit, prod))} ${prod.baseUnit} to stock",
                        style = MaterialTheme.typography.labelSmall,
                        color = ProfitEmerald
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val rate = rateText.toDoubleOrNull() ?: 0.0
                    viewModel.addToPurchaseCart(prod, selectedUnit, qty, rate)
                    pickingProduct = null
                }, modifier = Modifier.testTag("pur_add_confirm_btn")) { Text("Add to Bill") }
            },
            dismissButton = { TextButton(onClick = { pickingProduct = null }) { Text("Cancel") } }
        )
    }

    if (showCheckout) {
        var selectedSup by remember { mutableStateOf<SupplierEntity?>(null) }
        var invoiceNum by remember { mutableStateOf("") }
        var discount by remember { mutableStateOf("0") }
        var extraExp by remember { mutableStateOf("0") }
        var tax by remember { mutableStateOf("0") }
        var paymentMode by remember { mutableStateOf("CASH") }
        val netTotal = (subtotal - (discount.toDoubleOrNull() ?: 0.0) + (extraExp.toDoubleOrNull() ?: 0.0) + (tax.toDoubleOrNull() ?: 0.0)).coerceAtLeast(0.0)
        var paid by remember(netTotal, paymentMode) {
            mutableStateOf(if (paymentMode == "CREDIT") "0" else UnitConverter.roundMoney(netTotal).toString())
        }
        var expandSup by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showCheckout = false },
            title = { Text("Finalize Purchase Bill") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box {
                        OutlinedButton(onClick = { expandSup = true }, modifier = Modifier.fillMaxWidth()) {
                            Text("Supplier: ${selectedSup?.name ?: "Cash Supplier"}")
                        }
                        DropdownMenu(expanded = expandSup, onDismissRequest = { expandSup = false }) {
                            DropdownMenuItem(text = { Text("Cash Supplier") }, onClick = { selectedSup = null; expandSup = false })
                            suppliers.forEach { s ->
                                DropdownMenuItem(text = { Text(s.name) }, onClick = { selectedSup = s; expandSup = false })
                            }
                        }
                    }
                    OutlinedTextField(value = invoiceNum, onValueChange = { invoiceNum = it }, label = { Text("Supplier Invoice # (Optional)") }, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(value = discount, onValueChange = { discount = it }, label = { Text("Discount") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                        OutlinedTextField(value = extraExp, onValueChange = { extraExp = it }, label = { Text("Freight/Exp") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                        OutlinedTextField(value = tax, onValueChange = { tax = it }, label = { Text("Tax") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("CASH", "CREDIT", "PARTIAL", "BANK").forEach { m ->
                            FilterChip(selected = paymentMode == m, onClick = { paymentMode = m }, label = { Text(m) })
                        }
                    }
                    OutlinedTextField(
                        value = paid,
                        onValueChange = { paid = it },
                        label = { Text("Paid Amount ($currency)") },
                        enabled = paymentMode != "CREDIT",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("Total Purchase: ${UnitConverter.formatMoney(netTotal, currency)}", fontWeight = FontWeight.Bold, color = ElectricYellow)
                }
            },
            confirmButton = {
                Button(onClick = {
                    val paidVal = if (paymentMode == "CREDIT") 0.0 else (paid.toDoubleOrNull() ?: netTotal)
                    viewModel.confirmPurchase(
                        supplier = selectedSup,
                        invoiceNumber = invoiceNum,
                        discount = discount.toDoubleOrNull() ?: 0.0,
                        extraExpenses = extraExp.toDoubleOrNull() ?: 0.0,
                        tax = tax.toDoubleOrNull() ?: 0.0,
                        paidAmount = paidVal,
                        paymentMode = paymentMode
                    )
                    showCheckout = false
                }, modifier = Modifier.testTag("pur_confirm_save_btn")) { Text("Save Purchase") }
            },
            dismissButton = { TextButton(onClick = { showCheckout = false }) { Text("Cancel") } }
        )
    }
}
