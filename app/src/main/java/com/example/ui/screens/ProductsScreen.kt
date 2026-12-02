package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.local.*
import com.example.domain.UnitConverter
import com.example.hardware.BarcodeScannerDialog
import com.example.ui.StoreViewModel
import com.example.ui.components.VisualBarcodeCard
import com.example.ui.components.formatStockSummary
import com.example.ui.theme.*
import com.example.util.BarcodeHelper
import com.example.util.ImageStorageHelper
import java.io.File

@Composable
fun ProductsScreen(
    viewModel: StoreViewModel,
    profile: StoreProfileEntity,
    categories: List<CategoryEntity>,
    products: List<ProductEntity>,
    suppliers: List<SupplierEntity>
) {
    val context = LocalContext.current
    val currency = profile.currency
    var search by remember { mutableStateOf("") }
    var selectedCatId by remember { mutableStateOf<Long?>(null) }
    var filterMode by remember { mutableStateOf("ALL") } // ALL, PRICED, WIRES, LOW, OUT
    var editingProduct by remember { mutableStateOf<ProductEntity?>(null) }
    var showAddCategory by remember { mutableStateOf(false) }
    var showScanner by remember { mutableStateOf(false) }
    var deleteConfirmProduct by remember { mutableStateOf<ProductEntity?>(null) }
    var labelPreviewProduct by remember { mutableStateOf<ProductEntity?>(null) }

    val csvExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri -> uri?.let { viewModel.exportProductsCsv(it) } }

    val csvImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let { viewModel.importProductsCsv(it) } }

    val filtered = remember(products, search, selectedCatId, filterMode) {
        products.filter { p ->
            val catOk = selectedCatId == null || p.categoryId == selectedCatId
            val q = search.trim().lowercase()
            val qOk = q.isEmpty() || p.name.lowercase().contains(q) || p.sku.lowercase().contains(q) ||
                p.barcode.lowercase().contains(q) || p.brand.lowercase().contains(q)
            val modeOk = when (filterMode) {
                "PRICED" -> p.retailSellingPrice > 0 || p.pricePerMeter > 0 || p.currentStock > 0
                "WIRES" -> p.isWireProduct
                "LOW" -> p.currentStock > 0 && p.currentStock <= p.minStock
                "OUT" -> p.currentStock <= 0
                else -> true
            }
            catOk && qOk && modeOk
        }
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    val defaultCat = categories.firstOrNull()
                    editingProduct = ProductEntity(
                        name = "",
                        categoryId = defaultCat?.id ?: 1L,
                        categoryName = defaultCat?.name ?: "Wires and Cables",
                        isWireProduct = defaultCat?.isWireCategory ?: false,
                        baseUnit = if (defaultCat?.isWireCategory == true) "Meter" else "Piece",
                        displayUnit = if (defaultCat?.isWireCategory == true) "Meter" else "Piece",
                        sku = "TES-${System.currentTimeMillis() % 100000}",
                        barcode = BarcodeHelper.generateEan13()
                    )
                },
                containerColor = ElectricYellow,
                contentColor = NavyDeep,
                modifier = Modifier.testTag("add_product_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add Product")
            }
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Search ${products.size} electrical items...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("products_search_input")
                )
                IconButton(onClick = { showScanner = true }) {
                    Icon(Icons.Default.QrCodeScanner, contentDescription = "Scan Barcode", tint = ElectricYellow)
                }
                IconButton(onClick = { showAddCategory = true }) {
                    Icon(Icons.Default.CreateNewFolder, contentDescription = "Add Category", tint = InfoCyan)
                }
            }

            // Actions & Filter Row
            LazyRow(
                contentPadding = PaddingValues(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(listOf("ALL" to "All (${products.size})", "PRICED" to "Active/Priced", "WIRES" to "Wires & Cables", "LOW" to "Low Stock", "OUT" to "Out of Stock")) { (k, lbl) ->
                    FilterChip(
                        selected = filterMode == k,
                        onClick = { filterMode = k },
                        label = { Text(lbl) }
                    )
                }
                item {
                    AssistChip(
                        onClick = { csvExportLauncher.launch("Tasawar_Products_${System.currentTimeMillis() % 10000}.csv") },
                        label = { Text("Export CSV") },
                        leadingIcon = { Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp)) }
                    )
                }
                item {
                    AssistChip(
                        onClick = { csvImportLauncher.launch(arrayOf("text/*", "application/csv")) },
                        label = { Text("Import CSV") },
                        leadingIcon = { Icon(Icons.Default.Upload, contentDescription = null, modifier = Modifier.size(16.dp)) }
                    )
                }
            }

            // Categories Row
            LazyRow(
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                item {
                    FilterChip(
                        selected = selectedCatId == null,
                        onClick = { selectedCatId = null },
                        label = { Text("All Categories") }
                    )
                }
                items(categories, key = { it.id }) { c ->
                    FilterChip(
                        selected = selectedCatId == c.id,
                        onClick = { selectedCatId = if (selectedCatId == c.id) null else c.id },
                        label = { Text(if (profile.language == "UR" && c.urduName.isNotBlank()) c.urduName else c.name) }
                    )
                }
            }

            LazyColumn(
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filtered, key = { it.id }) { p ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                if (p.imagePath.isNotBlank() && File(p.imagePath).exists()) {
                                    AsyncImage(
                                        model = File(p.imagePath),
                                        contentDescription = p.name,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.size(52.dp).clip(RoundedCornerShape(10.dp))
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(p.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text(
                                        listOfNotNull(p.categoryName, p.brand.takeIf { it.isNotBlank() }, p.modelNumber.takeIf { it.isNotBlank() }).joinToString(" • "),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text("SKU: ${p.sku} | Barcode: ${p.barcode}", style = MaterialTheme.typography.labelSmall, color = MutedBlueGrey)
                                }
                            }

                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Column {
                                    Text("Buy: ${UnitConverter.formatMoney(p.purchasePrice, currency)}", style = MaterialTheme.typography.bodySmall)
                                    Text(
                                        "Sell: ${UnitConverter.formatMoney(UnitConverter.sellingPriceForUnit(p, p.baseUnit), currency)} / ${p.baseUnit}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = ElectricYellow
                                    )
                                    if (p.isWireProduct) {
                                        Text(
                                            "Ft: ${UnitConverter.formatMoney(UnitConverter.sellingPriceForUnit(p, "Foot"), currency)} | Roll(${p.rollLengthMeters.toInt()}m): ${UnitConverter.formatMoney(UnitConverter.sellingPriceForUnit(p, "Roll"), currency)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = InfoCyan
                                        )
                                    }
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        formatStockSummary(p),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (p.currentStock <= 0) LossCoral else if (p.currentStock <= p.minStock) WarningAmber else ProfitEmerald
                                    )
                                    if (p.retailSellingPrice == 0.0 && p.pricePerMeter == 0.0) {
                                        Text("Tap Edit to set real price", style = MaterialTheme.typography.labelSmall, color = WarningAmber)
                                    }
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { editingProduct = p },
                                    modifier = Modifier.weight(1f).testTag("edit_product_${p.id}")
                                ) {
                                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Edit / Price")
                                }
                                OutlinedButton(
                                    onClick = { labelPreviewProduct = p },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.QrCode2, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Label")
                                }
                                IconButton(onClick = { deleteConfirmProduct = p }) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = "Delete Product", tint = LossCoral)
                                }
                            }
                        }
                    }
                }
                item { Spacer(Modifier.height(72.dp)) }
            }
        }
    }

    editingProduct?.let { prod ->
        ProductEditorDialog(
            initial = prod,
            categories = categories,
            suppliers = suppliers,
            currency = currency,
            onSave = { saved ->
                viewModel.saveProduct(saved)
                editingProduct = null
            },
            onDismiss = { editingProduct = null }
        )
    }

    if (showAddCategory) {
        var catName by remember { mutableStateOf("") }
        var catUrdu by remember { mutableStateOf("") }
        var isWire by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { showAddCategory = false },
            title = { Text("Add Electrical Category") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = catName, onValueChange = { catName = it }, label = { Text("Category Name") })
                    OutlinedTextField(value = catUrdu, onValueChange = { catUrdu = it }, label = { Text("Urdu Name (Optional)") })
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = isWire, onCheckedChange = { isWire = it })
                        Text("Wire & Cable Category (Meter/Foot/Roll)")
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.addCategory(catName, catUrdu, isWire)
                    showAddCategory = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAddCategory = false }) { Text("Cancel") } }
        )
    }

    deleteConfirmProduct?.let { prod ->
        AlertDialog(
            onDismissRequest = { deleteConfirmProduct = null },
            title = { Text("Confirm Deletion") },
            text = { Text("Delete '${prod.name}' from active catalog? Historical invoices remain preserved.") },
            confirmButton = {
                Button(
                    onClick = { viewModel.deleteProduct(prod); deleteConfirmProduct = null },
                    colors = ButtonDefaults.buttonColors(containerColor = LossCoral)
                ) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { deleteConfirmProduct = null }) { Text("Cancel") } }
        )
    }

    labelPreviewProduct?.let { prod ->
        AlertDialog(
            onDismissRequest = { labelPreviewProduct = null },
            title = { Text("Product Barcode Label") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(prod.name, fontWeight = FontWeight.Bold)
                    Text("Price: ${UnitConverter.formatMoney(UnitConverter.sellingPriceForUnit(prod, prod.baseUnit), currency)} / ${prod.baseUnit}")
                    VisualBarcodeCard(code = prod.barcode.ifBlank { prod.sku })
                }
            },
            confirmButton = {
                Button(onClick = { viewModel.printProductBarcodeLabel(prod, uiContext = context) }) {
                    Text("Print Label PDF")
                }
            },
            dismissButton = { TextButton(onClick = { labelPreviewProduct = null }) { Text("Close") } }
        )
    }

    if (showScanner) {
        BarcodeScannerDialog(
            onBarcodeDetected = { code ->
                showScanner = false
                search = code
            },
            onDismiss = { showScanner = false }
        )
    }
}

@Composable
private fun ProductEditorDialog(
    initial: ProductEntity,
    categories: List<CategoryEntity>,
    suppliers: List<SupplierEntity>,
    currency: String,
    onSave: (ProductEntity) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var name by remember { mutableStateOf(initial.name) }
    var imagePath by remember { mutableStateOf(initial.imagePath) }
    var selectedCat by remember {
        mutableStateOf(categories.firstOrNull { it.id == initial.categoryId } ?: categories.firstOrNull())
    }
    var brand by remember { mutableStateOf(initial.brand) }
    var company by remember { mutableStateOf(initial.company) }
    var modelNumber by remember { mutableStateOf(initial.modelNumber) }
    var sku by remember { mutableStateOf(initial.sku) }
    var barcode by remember { mutableStateOf(initial.barcode) }
    var purchasePrice by remember { mutableStateOf(if (initial.purchasePrice == 0.0) "" else initial.purchasePrice.toString()) }
    var wholesalePrice by remember { mutableStateOf(if (initial.wholesalePrice == 0.0) "" else initial.wholesalePrice.toString()) }
    var retailPrice by remember { mutableStateOf(if (initial.retailSellingPrice == 0.0) "" else initial.retailSellingPrice.toString()) }
    var minSellingPrice by remember { mutableStateOf(if (initial.minSellingPrice == 0.0) "" else initial.minSellingPrice.toString()) }
    var currentStock by remember { mutableStateOf(if (initial.currentStock == 0.0) "" else initial.currentStock.toString()) }
    var minStock by remember { mutableStateOf(initial.minStock.toString()) }
    var baseUnit by remember { mutableStateOf(initial.baseUnit) }
    var displayUnit by remember { mutableStateOf(initial.displayUnit) }
    var isWire by remember { mutableStateOf(initial.isWireProduct) }
    var rollLen by remember { mutableStateOf(initial.rollLengthMeters.toString()) }
    var coilLen by remember { mutableStateOf(initial.coilLengthMeters.toString()) }
    var priceMeter by remember { mutableStateOf(if (initial.pricePerMeter == 0.0) "" else initial.pricePerMeter.toString()) }
    var priceFoot by remember { mutableStateOf(if (initial.pricePerFoot == 0.0) "" else initial.pricePerFoot.toString()) }
    var priceRoll by remember { mutableStateOf(if (initial.pricePerRoll == 0.0) "" else initial.pricePerRoll.toString()) }
    var pcsPerBox by remember { mutableStateOf(initial.piecesPerBox.toString()) }
    var boxesPerCarton by remember { mutableStateOf(initial.boxesPerCarton.toString()) }
    var customUnitName by remember { mutableStateOf(initial.customUnitName) }
    var customUnitMult by remember { mutableStateOf(initial.customUnitMultiplier.toString()) }
    var selectedSupplier by remember { mutableStateOf(suppliers.firstOrNull { it.id == initial.supplierId }) }
    var warrantyMonths by remember { mutableStateOf(initial.warrantyMonths.toString()) }
    var description by remember { mutableStateOf(initial.description) }
    var expandCat by remember { mutableStateOf(false) }
    var expandSup by remember { mutableStateOf(false) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            ImageStorageHelper.copyUriToInternalStorage(context, uri, "prod")?.let { imagePath = it }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial.id == 0L) "Add Electrical Product" else "Edit Product") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = {
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }) {
                        Icon(Icons.Default.PhotoLibrary, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(if (imagePath.isBlank()) "Add Photo" else "Change Photo")
                    }
                    if (imagePath.isNotBlank() && File(imagePath).exists()) {
                        AsyncImage(
                            model = File(imagePath),
                            contentDescription = "Product photo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(44.dp).clip(RoundedCornerShape(8.dp))
                        )
                    }
                }

                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Product Name *") }, modifier = Modifier.fillMaxWidth().testTag("prod_name_input"))

                Box {
                    OutlinedButton(onClick = { expandCat = true }, modifier = Modifier.fillMaxWidth()) {
                        Text("Category: ${selectedCat?.name ?: initial.categoryName}")
                    }
                    DropdownMenu(expanded = expandCat, onDismissRequest = { expandCat = false }) {
                        categories.forEach { c ->
                            DropdownMenuItem(
                                text = { Text(c.name) },
                                onClick = {
                                    selectedCat = c
                                    isWire = c.isWireCategory
                                    if (c.isWireCategory && baseUnit == "Piece") {
                                        baseUnit = "Meter"; displayUnit = "Meter"
                                    }
                                    expandCat = false
                                }
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = brand, onValueChange = { brand = it }, label = { Text("Brand") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = company, onValueChange = { company = it }, label = { Text("Company") }, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = modelNumber, onValueChange = { modelNumber = it }, label = { Text("Model #") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = sku, onValueChange = { sku = it }, label = { Text("SKU") }, modifier = Modifier.weight(1f))
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = barcode, onValueChange = { barcode = it }, label = { Text("Barcode") }, modifier = Modifier.weight(1f))
                    IconButton(onClick = { barcode = BarcodeHelper.generateEan13() }) {
                        Icon(Icons.Default.AutoFixHigh, contentDescription = "Generate Barcode", tint = ElectricYellow)
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = purchasePrice,
                        onValueChange = { purchasePrice = it },
                        label = { Text("Purchase ($currency)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f).testTag("prod_purchase_price_input")
                    )
                    OutlinedTextField(
                        value = retailPrice,
                        onValueChange = { retailPrice = it },
                        label = { Text("Retail Sell ($currency)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f).testTag("prod_retail_price_input")
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = wholesalePrice,
                        onValueChange = { wholesalePrice = it },
                        label = { Text("Wholesale ($currency)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = minSellingPrice,
                        onValueChange = { minSellingPrice = it },
                        label = { Text("Min Sell ($currency)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = currentStock,
                        onValueChange = { currentStock = it },
                        label = { Text("Stock ($baseUnit)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f).testTag("prod_stock_input")
                    )
                    OutlinedTextField(
                        value = minStock,
                        onValueChange = { minStock = it },
                        label = { Text("Min Alert") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = isWire, onCheckedChange = {
                        isWire = it
                        if (it) { baseUnit = "Meter"; displayUnit = "Meter" }
                    })
                    Text("Electrical Wire / Cable (Meter, Foot, Roll, Coil)")
                }

                Text("Base Unit:", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf("Meter", "Piece", "Box", "Set", "Kilogram", "Litre")) { u ->
                        FilterChip(
                            selected = baseUnit == u,
                            onClick = { baseUnit = u; displayUnit = u },
                            label = { Text(u) }
                        )
                    }
                }

                if (isWire) {
                    Text("Wire & Cable Settings:", style = MaterialTheme.typography.labelLarge, color = ElectricYellow)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = rollLen, onValueChange = { rollLen = it }, label = { Text("1 Roll (m)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                        OutlinedTextField(value = coilLen, onValueChange = { coilLen = it }, label = { Text("1 Coil (m)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = priceMeter, onValueChange = { priceMeter = it }, label = { Text("Price / Meter") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                        OutlinedTextField(value = priceFoot, onValueChange = { priceFoot = it }, label = { Text("Price / Foot") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(value = priceRoll, onValueChange = { priceRoll = it }, label = { Text("Price / Roll") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
                    Text("Preferred Stock Display Unit:", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Meter", "Foot", "Roll").forEach { u ->
                            FilterChip(selected = displayUnit == u, onClick = { displayUnit = u }, label = { Text(u) })
                        }
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = pcsPerBox, onValueChange = { pcsPerBox = it }, label = { Text("Pcs / Box") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                        OutlinedTextField(value = boxesPerCarton, onValueChange = { boxesPerCarton = it }, label = { Text("Boxes / Carton") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = customUnitName, onValueChange = { customUnitName = it }, label = { Text("Custom Unit") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = customUnitMult, onValueChange = { customUnitMult = it }, label = { Text("= Base Qty") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                }

                Box {
                    OutlinedButton(onClick = { expandSup = true }, modifier = Modifier.fillMaxWidth()) {
                        Text("Supplier: ${selectedSupplier?.name ?: initial.supplierName.ifBlank { "None" }}")
                    }
                    DropdownMenu(expanded = expandSup, onDismissRequest = { expandSup = false }) {
                        suppliers.forEach { s ->
                            DropdownMenuItem(text = { Text(s.name) }, onClick = { selectedSupplier = s; expandSup = false })
                        }
                    }
                }

                OutlinedTextField(
                    value = warrantyMonths,
                    onValueChange = { warrantyMonths = it },
                    label = { Text("Warranty Period (Months)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Description / Notes") }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val pPrice = purchasePrice.toDoubleOrNull() ?: 0.0
                    val rPrice = retailPrice.toDoubleOrNull() ?: 0.0
                    val pMeter = priceMeter.toDoubleOrNull() ?: (if (isWire) rPrice else 0.0)
                    onSave(
                        initial.copy(
                            name = name.trim().ifBlank { initial.name },
                            imagePath = imagePath,
                            categoryId = selectedCat?.id ?: initial.categoryId,
                            categoryName = selectedCat?.name ?: initial.categoryName,
                            brand = brand.trim(),
                            company = company.trim(),
                            modelNumber = modelNumber.trim(),
                            sku = sku.trim(),
                            barcode = barcode.trim(),
                            purchasePrice = pPrice,
                            wholesalePrice = wholesalePrice.toDoubleOrNull() ?: 0.0,
                            retailSellingPrice = if (rPrice > 0.0) rPrice else pMeter,
                            minSellingPrice = minSellingPrice.toDoubleOrNull() ?: 0.0,
                            currentStock = currentStock.toDoubleOrNull() ?: 0.0,
                            minStock = minStock.toDoubleOrNull() ?: 5.0,
                            baseUnit = baseUnit,
                            displayUnit = displayUnit,
                            isWireProduct = isWire,
                            rollLengthMeters = rollLen.toDoubleOrNull() ?: 90.0,
                            coilLengthMeters = coilLen.toDoubleOrNull() ?: 50.0,
                            pricePerMeter = pMeter,
                            pricePerFoot = priceFoot.toDoubleOrNull() ?: 0.0,
                            pricePerRoll = priceRoll.toDoubleOrNull() ?: 0.0,
                            piecesPerBox = pcsPerBox.toDoubleOrNull() ?: 10.0,
                            boxesPerCarton = boxesPerCarton.toDoubleOrNull() ?: 12.0,
                            customUnitName = customUnitName.trim(),
                            customUnitMultiplier = customUnitMult.toDoubleOrNull() ?: 1.0,
                            supplierId = selectedSupplier?.id ?: initial.supplierId,
                            supplierName = selectedSupplier?.name ?: initial.supplierName,
                            warrantyMonths = warrantyMonths.toIntOrNull() ?: 0,
                            description = description.trim()
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = ElectricYellow, contentColor = NavyDeep),
                modifier = Modifier.testTag("save_product_btn")
            ) { Text("Save Product", fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
