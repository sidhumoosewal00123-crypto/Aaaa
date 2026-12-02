package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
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
import com.example.hardware.BarcodeScannerDialog
import com.example.localization.LocalAppStrings
import com.example.ui.PosCartItem
import com.example.ui.StoreViewModel
import com.example.ui.components.*
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun PosSaleScreen(
    viewModel: StoreViewModel,
    profile: StoreProfileEntity,
    categories: List<CategoryEntity>,
    products: List<ProductEntity>,
    customers: List<CustomerEntity>,
    sales: List<SaleInvoiceEntity>,
    cart: List<PosCartItem>,
    lastCompletedSale: Pair<SaleInvoiceEntity, List<SaleItemEntity>>?
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val currency = profile.currency
    var activeTab by remember { mutableStateOf(0) } // 0=POS, 1=Sales History
    var searchQuery by remember { mutableStateOf("") }
    var selectedCatId by remember { mutableStateOf<Long?>(null) }
    var showScanner by remember { mutableStateOf(false) }
    var showCheckoutDialog by remember { mutableStateOf(false) }
    var editingCartIndex by remember { mutableStateOf<Int?>(null) }
    var pinGateIndex by remember { mutableStateOf<Int?>(null) }

    val filteredProducts = remember(products, searchQuery, selectedCatId) {
        products.filter { p ->
            val matchCat = selectedCatId == null || p.categoryId == selectedCatId
            val q = searchQuery.trim().lowercase()
            val matchText = q.isEmpty() || p.name.lowercase().contains(q) ||
                p.sku.lowercase().contains(q) || p.barcode.lowercase().contains(q) ||
                p.brand.lowercase().contains(q)
            matchCat && matchText
        }.sortedByDescending { it.currentStock > 0.0 }
    }

    val cartSubtotal = remember(cart) { cart.sumOf { it.lineTotal } }

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = activeTab) {
            Tab(
                selected = activeTab == 0,
                onClick = { activeTab = 0 },
                text = { Text("New Sale / POS (${cart.size})") },
                modifier = Modifier.testTag("tab_pos")
            )
            Tab(
                selected = activeTab == 1,
                onClick = { activeTab = 1 },
                text = { Text("Sales History (${sales.size})") },
                modifier = Modifier.testTag("tab_sales_history")
            )
        }

        if (activeTab == 0) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Search & Scanner row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text(strings.searchProducts) },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("pos_search_input")
                    )
                    FilledTonalIconButton(
                        onClick = { showScanner = true },
                        modifier = Modifier.size(52.dp).testTag("pos_scan_button")
                    ) {
                        Icon(Icons.Default.QrCodeScanner, contentDescription = strings.scanBarcode, tint = ElectricYellow)
                    }
                }

                // Category Chips
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    item {
                        FilterChip(
                            selected = selectedCatId == null,
                            onClick = { selectedCatId = null },
                            label = { Text("All") }
                        )
                    }
                    items(categories, key = { it.id }) { cat ->
                        FilterChip(
                            selected = selectedCatId == cat.id,
                            onClick = { selectedCatId = if (selectedCatId == cat.id) null else cat.id },
                            label = { Text(cat.name) }
                        )
                    }
                }

                // Cart + Catalog split list
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (cart.isNotEmpty()) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = NavyElevated,
                                border = androidx.compose.foundation.BorderStroke(1.dp, ElectricYellow.copy(alpha = 0.6f))
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            "Active Cart (${cart.size} items)",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = ElectricYellow,
                                            fontWeight = FontWeight.Bold
                                        )
                                        TextButton(onClick = { viewModel.clearPosCart() }) {
                                            Text("Clear", color = LossCoral)
                                        }
                                    }

                                    cart.forEachIndexed { idx, item ->
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = MaterialTheme.colorScheme.surface
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(10.dp),
                                                verticalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(item.product.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                                        Text(
                                                            "${UnitConverter.formatQuantity(item.quantity)} ${item.unitUsed} × ${UnitConverter.formatMoney(item.unitPrice, currency)}",
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                        if (item.unitUsed != item.product.baseUnit) {
                                                            Text(
                                                                "Deducts: ${UnitConverter.formatQuantity(item.baseQty)} ${item.product.baseUnit}",
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = InfoCyan
                                                            )
                                                        }
                                                    }
                                                    Text(
                                                        UnitConverter.formatMoney(item.lineTotal, currency),
                                                        style = MaterialTheme.typography.labelLarge,
                                                        color = ElectricYellow
                                                    )
                                                    IconButton(onClick = { viewModel.removePosItem(idx) }) {
                                                        Icon(Icons.Default.DeleteOutline, contentDescription = "Remove", tint = LossCoral)
                                                    }
                                                }
                                                Row(
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    OutlinedButton(
                                                        onClick = { editingCartIndex = idx },
                                                        modifier = Modifier.weight(1f).testTag("pos_edit_qty_$idx")
                                                    ) {
                                                        Text("Qty / Unit (+1,+2,+5,+10)", style = MaterialTheme.typography.labelSmall)
                                                    }
                                                    OutlinedButton(
                                                        onClick = {
                                                            if (profile.priceEditPinRequired) pinGateIndex = idx
                                                            else editingCartIndex = idx
                                                        },
                                                        modifier = Modifier.testTag("pos_edit_price_$idx")
                                                    ) {
                                                        Text("Rate", style = MaterialTheme.typography.labelSmall)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Text(
                            "Catalog (${filteredProducts.size})",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    items(filteredProducts.take(80), key = { it.id }) { p ->
                        val defaultPrice = UnitConverter.sellingPriceForUnit(p, p.displayUnit.ifBlank { p.baseUnit })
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
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(p.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(
                                        "${p.categoryName} • ${p.sku}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(
                                            text = "Stock: ${formatStockSummary(p)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (p.currentStock <= 0) LossCoral else if (p.currentStock <= p.minStock) WarningAmber else ProfitEmerald
                                        )
                                        Text(
                                            text = UnitConverter.formatMoney(defaultPrice, currency) + "/${p.displayUnit.ifBlank { p.baseUnit }}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ElectricYellow
                                        )
                                    }
                                }
                                Button(
                                    onClick = { viewModel.addToPosCart(p) },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier.testTag("pos_add_${p.id}")
                                ) {
                                    Icon(Icons.Default.AddShoppingCart, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(strings.addToCart)
                                }
                            }
                        }
                    }
                }

                // Bottom Checkout Bar
                if (cart.isNotEmpty()) {
                    Surface(
                        color = NavyCard,
                        tonalElevation = 8.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(strings.subtotal, style = MaterialTheme.typography.labelSmall, color = MutedBlueGrey)
                                Text(
                                    UnitConverter.formatMoney(cartSubtotal, currency),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = ElectricYellow,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Button(
                                onClick = { showCheckoutDialog = true },
                                colors = ButtonDefaults.buttonColors(containerColor = ElectricYellow, contentColor = NavyDeep),
                                modifier = Modifier.height(48.dp).testTag("pos_checkout_btn")
                            ) {
                                Text("Checkout (${cart.size})", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        } else {
            // Sales History Tab
            if (sales.isEmpty()) {
                EmptyPlaceholderState(
                    title = "No Sales Invoices",
                    subtitle = "Completed sales invoices will appear here for reprinting and PDF sharing.",
                    icon = Icons.Default.ReceiptLong
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(sales, key = { it.id }) { inv ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(inv.invoiceNumber, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text(
                                        UnitConverter.formatMoney(inv.netTotal, currency),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = ElectricYellow,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Text(
                                    "${inv.customerName} • ${SimpleDateFormat("dd MMM yyyy hh:mm a", Locale.getDefault()).format(Date(inv.saleDate))}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        "Profit: ${UnitConverter.formatMoney(inv.grossProfit, currency)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = ProfitEmerald
                                    )
                                    Text(
                                        text = if (inv.hasWarranty) {
                                            val exp = inv.warrantyExpiryDate?.let { formatShortWarrantyDate(it) } ?: "${inv.warrantyMonths}M"
                                            "Warranty: YES ($exp)"
                                        } else "Warranty: NO",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (inv.hasWarranty) InfoCyan else MutedBlueGrey,
                                        fontWeight = if (inv.hasWarranty) FontWeight.Bold else FontWeight.Normal
                                    )
                                }
                                Text(
                                    "Paid: ${UnitConverter.formatMoney(inv.paidAmount, currency)} | Due: ${UnitConverter.formatMoney(inv.remainingBalance, currency)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (inv.remainingBalance > 0) WarningAmber else MutedBlueGrey
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Button(
                                        onClick = { viewModel.openSaleReceiptPreview(inv) },
                                        colors = ButtonDefaults.buttonColors(containerColor = ElectricYellow, contentColor = NavyDeep),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                        modifier = Modifier.weight(1.1f)
                                    ) {
                                        Icon(Icons.Default.ReceiptLong, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Beauty Bill", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, maxLines = 1)
                                    }
                                    OutlinedButton(
                                        onClick = { viewModel.printSaleInvoiceThermal(inv, uiContext = context) },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                        modifier = Modifier.weight(0.9f)
                                    ) {
                                        Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(3.dp))
                                        Text("Print", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                                    }
                                    OutlinedButton(
                                        onClick = { viewModel.generateAndShareSalePdf(inv, viaWhatsApp = true, uiContext = context) },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                        modifier = Modifier.weight(0.9f)
                                    ) {
                                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(3.dp))
                                        Text("WA PDF", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showScanner) {
        BarcodeScannerDialog(
            onBarcodeDetected = { code ->
                showScanner = false
                val hit = products.firstOrNull {
                    it.barcode.equals(code, ignoreCase = true) || it.sku.equals(code, ignoreCase = true)
                }
                if (hit != null) {
                    viewModel.addToPosCart(hit)
                    viewModel.notify("Added ${hit.name} to cart")
                } else {
                    searchQuery = code
                    viewModel.notify("No exact barcode match for '$code'")
                }
            },
            onDismiss = { showScanner = false }
        )
    }

    pinGateIndex?.let { idx ->
        PinVerificationDialog(
            title = "Authorize Price Edit",
            expectedPin = profile.adminPin,
            onVerified = {
                pinGateIndex = null
                editingCartIndex = idx
            },
            onDismiss = { pinGateIndex = null }
        )
    }

    editingCartIndex?.let { idx ->
        val item = cart.getOrNull(idx)
        if (item != null) {
            CartItemEditDialog(
                item = item,
                currency = currency,
                onSave = { qty, unit, price ->
                    viewModel.updatePosItem(idx, quantity = qty, unit = unit, unitPrice = price)
                    editingCartIndex = null
                },
                onDismiss = { editingCartIndex = null }
            )
        }
    }

    if (showCheckoutDialog) {
        PosCheckoutDialog(
            profile = profile,
            cart = cart,
            subtotal = cartSubtotal,
            currency = currency,
            customers = customers,
            onConfirm = { cust, custName, custPhone, billDate, disc, charges, paid, mode, notes, hasWar, warMonths, warExpiry, warTerms ->
                showCheckoutDialog = false
                viewModel.confirmSale(
                    customer = cust,
                    discount = disc,
                    extraCharges = charges,
                    paidAmount = paid,
                    paymentMode = mode,
                    notes = notes,
                    customerNameOverride = custName,
                    customerPhoneOverride = custPhone,
                    customSaleDate = billDate,
                    hasWarranty = hasWar,
                    warrantyMonths = warMonths,
                    warrantyExpiryDate = warExpiry,
                    warrantyTerms = warTerms
                )
            },
            onDismiss = { showCheckoutDialog = false }
        )
    }

    lastCompletedSale?.let { (inv, items) ->
        BeautyReceiptModalDialog(
            profile = profile,
            invoice = inv,
            items = items,
            onUpdateInvoiceDetails = { updated -> viewModel.updateSaleInvoiceDetails(updated) },
            onPrintBill = { target -> viewModel.printSaleInvoiceThermal(target, uiContext = context) },
            onSystemPrint = { target -> viewModel.generateAndShareSalePdf(target, printSystem = true, uiContext = context) },
            onSavePdfUri = { target, uri -> viewModel.exportSalePdfToUri(target, uri) },
            onShareWhatsAppImage = { target -> viewModel.generateAndShareSaleReceiptImage(target, viaWhatsApp = true, uiContext = context) },
            onShareWhatsAppPdf = { target -> viewModel.generateAndShareSalePdf(target, viaWhatsApp = true, uiContext = context) },
            onShareWhatsAppText = { target -> viewModel.shareSaleAsTextBill(target, viaWhatsApp = true, uiContext = context) },
            onShareGenericPdf = { target -> viewModel.generateAndShareSalePdf(target, uiContext = context) },
            onNewBill = { viewModel.clearLastCompletedSale() },
            onDismiss = { viewModel.clearLastCompletedSale() }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CartItemEditDialog(
    item: PosCartItem,
    currency: String,
    onSave: (Double, String, Double) -> Unit,
    onDismiss: () -> Unit
) {
    val units = remember(item.product) { UnitConverter.availableUnitsFor(item.product) }
    var selectedUnit by remember { mutableStateOf(item.unitUsed) }
    var qty by remember { mutableStateOf(item.quantity) }
    var priceText by remember { mutableStateOf(item.unitPrice.toString()) }

    val baseDeducted = UnitConverter.toBaseUnit(qty, selectedUnit, item.product)
    val availInSelected = UnitConverter.fromBaseUnit(item.product.currentStock, selectedUnit, item.product)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(item.product.name) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    "Available: ${UnitConverter.formatQuantity(availInSelected)} $selectedUnit (${UnitConverter.formatQuantity(item.product.currentStock)} ${item.product.baseUnit})",
                    style = MaterialTheme.typography.bodySmall,
                    color = InfoCyan
                )
                Text("Select Selling Unit:", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(units) { u ->
                        FilterChip(
                            selected = selectedUnit == u,
                            onClick = {
                                selectedUnit = u
                                priceText = UnitConverter.sellingPriceForUnit(item.product, u).toString()
                            },
                            label = { Text(u) }
                        )
                    }
                }

                WireQuantityStepper(
                    quantity = qty,
                    onQuantityChange = { qty = it }
                )

                Text(
                    "Converts to: ${UnitConverter.formatQuantity(baseDeducted)} ${item.product.baseUnit}",
                    style = MaterialTheme.typography.labelMedium,
                    color = ElectricYellow
                )

                OutlinedTextField(
                    value = priceText,
                    onValueChange = { priceText = it },
                    label = { Text("Unit Price ($currency / $selectedUnit)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("edit_cart_price_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val p = priceText.toDoubleOrNull() ?: item.unitPrice
                    onSave(qty, selectedUnit, p)
                },
                modifier = Modifier.testTag("save_cart_item_edit")
            ) {
                Text("Update Line")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun PosCheckoutDialog(
    profile: StoreProfileEntity,
    cart: List<PosCartItem>,
    subtotal: Double,
    currency: String,
    customers: List<CustomerEntity>,
    onConfirm: (
        CustomerEntity?,
        String,
        String,
        Long,
        Double,
        Double,
        Double,
        String,
        String,
        Boolean,
        Int,
        Long?,
        String
    ) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedCustomer by remember { mutableStateOf<CustomerEntity?>(null) }
    var customerName by remember { mutableStateOf("Walk-in Customer") }
    var customerPhone by remember { mutableStateOf("") }
    var billDateMillis by remember { mutableStateOf(System.currentTimeMillis()) }

    val suggestedWarrantyMonths = remember(cart, profile.defaultWarrantyMonths) {
        cart.maxOfOrNull { it.product.warrantyMonths }?.takeIf { it > 0 }
            ?: profile.defaultWarrantyMonths.coerceAtLeast(12)
    }
    var hasWarranty by remember { mutableStateOf(profile.defaultWarrantyEnabled) }
    var warrantyMonths by remember { mutableStateOf(suggestedWarrantyMonths) }
    var warrantyExpiryMillis by remember {
        mutableStateOf(
            if (profile.defaultWarrantyEnabled) addMonthsToTimestamp(billDateMillis, suggestedWarrantyMonths)
            else null
        )
    }
    var warrantyTerms by remember { mutableStateOf(profile.defaultWarrantyNote) }

    var discountText by remember { mutableStateOf("0") }
    var chargesText by remember { mutableStateOf("0") }
    var paymentMode by remember { mutableStateOf("CASH") }
    val disc = discountText.toDoubleOrNull() ?: 0.0
    val charges = chargesText.toDoubleOrNull() ?: 0.0
    val netTotal = (subtotal - disc + charges).coerceAtLeast(0.0)
    var paidText by remember(netTotal, paymentMode) {
        mutableStateOf(
            when (paymentMode) {
                "CREDIT" -> "0"
                "PARTIAL" -> ""
                else -> UnitConverter.roundMoney(netTotal).toString()
            }
        )
    }
    var notes by remember { mutableStateOf("") }
    var expandCust by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Complete Sale & Bill Setup") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box {
                    OutlinedButton(
                        onClick = { expandCust = true },
                        modifier = Modifier.fillMaxWidth().testTag("checkout_customer_selector")
                    ) {
                        Icon(Icons.Default.AccountBox, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(selectedCustomer?.name ?: "Pick Saved Customer / Type Below")
                    }
                    DropdownMenu(expanded = expandCust, onDismissRequest = { expandCust = false }) {
                        DropdownMenuItem(
                            text = { Text("Walk-in / Custom Buyer Name") },
                            onClick = {
                                selectedCustomer = null
                                customerName = "Walk-in Customer"
                                customerPhone = ""
                                expandCust = false
                            }
                        )
                        customers.forEach { c ->
                            DropdownMenuItem(
                                text = { Text("${c.name} (Bal: ${UnitConverter.formatMoney(c.currentBalance, currency)})") },
                                onClick = {
                                    selectedCustomer = c
                                    customerName = c.name
                                    customerPhone = c.phone
                                    expandCust = false
                                }
                            )
                        }
                    }
                }

                // Inline Customer Name, Phone, Date/Time & Warranty (YES/NO + Expiry Date)
                BillCustomerDateWarrantyEditor(
                    customerName = customerName,
                    onCustomerNameChange = { customerName = it },
                    customerPhone = customerPhone,
                    onCustomerPhoneChange = { customerPhone = it },
                    sellerName = null,
                    onSellerNameChange = null,
                    billDateMillis = billDateMillis,
                    onBillDateMillisChange = { billDateMillis = it },
                    dateTimeFormat = profile.printerDateTimeFormat,
                    hasWarranty = hasWarranty,
                    onHasWarrantyChange = { hasWarranty = it },
                    warrantyMonths = warrantyMonths,
                    onWarrantyMonthsChange = { warrantyMonths = it },
                    warrantyExpiryMillis = warrantyExpiryMillis,
                    onWarrantyExpiryMillisChange = { warrantyExpiryMillis = it },
                    warrantyTerms = warrantyTerms,
                    onWarrantyTermsChange = { warrantyTerms = it }
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = discountText,
                        onValueChange = { discountText = it },
                        label = { Text("Discount") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = chargesText,
                        onValueChange = { chargesText = it },
                        label = { Text("Charges") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                }

                Text("Payment Mode:", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf("CASH", "CREDIT", "PARTIAL", "BANK", "WALLET")) { m ->
                        FilterChip(
                            selected = paymentMode == m,
                            onClick = { paymentMode = m },
                            label = { Text(m) }
                        )
                    }
                }

                OutlinedTextField(
                    value = paidText,
                    onValueChange = { paidText = it },
                    label = { Text("Paid Amount ($currency)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    enabled = paymentMode != "CREDIT",
                    modifier = Modifier.fillMaxWidth().testTag("checkout_paid_input")
                )

                val paidVal = if (paymentMode == "CREDIT") 0.0 else (paidText.toDoubleOrNull() ?: netTotal)
                val balance = (netTotal - paidVal).coerceAtLeast(0.0)

                Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Net Total: ${UnitConverter.formatMoney(netTotal, currency)}", fontWeight = FontWeight.Bold, color = ElectricYellow)
                        Text("Paid: ${UnitConverter.formatMoney(paidVal, currency)}", color = ProfitEmerald)
                        Text("Remaining Balance: ${UnitConverter.formatMoney(balance, currency)}", color = if (balance > 0) WarningAmber else MutedBlueGrey)
                    }
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Invoice Notes (Optional)") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val paidVal = if (paymentMode == "CREDIT") 0.0 else (paidText.toDoubleOrNull() ?: netTotal)
                    onConfirm(
                        selectedCustomer,
                        customerName.trim().ifBlank { "Walk-in Customer" },
                        customerPhone.trim(),
                        billDateMillis,
                        disc,
                        charges,
                        paidVal,
                        paymentMode,
                        notes,
                        hasWarranty,
                        if (hasWarranty) warrantyMonths else 0,
                        if (hasWarranty) warrantyExpiryMillis else null,
                        if (hasWarranty) warrantyTerms else ""
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = ElectricYellow, contentColor = NavyDeep),
                modifier = Modifier.testTag("confirm_checkout_btn")
            ) {
                Text("Confirm & Open Bill", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
