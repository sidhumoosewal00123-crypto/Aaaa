package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.*
import com.example.hardware.PairedPrinterDevice
import com.example.ui.StoreViewModel
import com.example.ui.components.KaryanaPaperReceiptCard
import com.example.ui.components.StoreLogoAvatar
import com.example.ui.components.VisualBarcodeCard
import com.example.ui.components.addMonthsToTimestamp
import com.example.ui.theme.*
import com.example.util.BackupManager
import com.example.util.ImageStorageHelper
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun PrinterScreen(
    viewModel: StoreViewModel,
    profile: StoreProfileEntity,
    sales: List<SaleInvoiceEntity>
) {
    val context = LocalContext.current
    val pairedPrinters by viewModel.pairedPrinters.collectAsStateWithLifecycle()
    val discoveredPrinters by viewModel.printerManager.discoveredDevices.collectAsStateWithLifecycle()
    val isScanning by viewModel.printerManager.isScanning.collectAsStateWithLifecycle()
    val connectedDevice by viewModel.printerManager.connectedDevice.collectAsStateWithLifecycle()
    val statusMessage by viewModel.printerManager.statusMessage.collectAsStateWithLifecycle()
    var hasBtPerm by remember { mutableStateOf(viewModel.printerManager.hasBluetoothPermission()) }

    var wifiIp by remember(profile.printerIpAddress) { mutableStateOf(profile.printerIpAddress.ifBlank { "192.168.1.100" }) }
    var wifiPort by remember(profile.printerPort) { mutableStateOf(profile.printerPort.toString()) }
    var expandShopSetup by remember { mutableStateOf(false) }

    var editStoreName by remember(profile.storeName) { mutableStateOf(profile.storeName) }
    var editOwnerName by remember(profile.ownerName) { mutableStateOf(profile.ownerName) }
    var editAdminName by remember(profile.adminName) { mutableStateOf(profile.adminName) }
    var editPhone by remember(profile.phone) { mutableStateOf(profile.phone) }
    var editAddress by remember(profile.address) { mutableStateOf(profile.address) }
    var editCity by remember(profile.city) { mutableStateOf(profile.city) }
    var editHeader by remember(profile.invoiceHeader) { mutableStateOf(profile.invoiceHeader) }
    var editFooter by remember(profile.invoiceFooter) { mutableStateOf(profile.invoiceFooter) }
    var editWarrantyNote by remember(profile.defaultWarrantyNote) { mutableStateOf(profile.defaultWarrantyNote) }

    val samplePreviewInvoice = remember(profile, sales.firstOrNull()) {
        sales.firstOrNull() ?: SaleInvoiceEntity(
            id = 0L,
            invoiceNumber = "INV-2026-0001",
            customerName = "Bilal Ahmed",
            customerPhone = "0300-1234567",
            saleDate = System.currentTimeMillis(),
            subtotal = 1250.0,
            netTotal = 1250.0,
            totalCogs = 900.0,
            grossProfit = 350.0,
            paidAmount = 1250.0,
            remainingBalance = 0.0,
            paymentMode = "CASH",
            createdBy = profile.adminName.ifBlank { profile.ownerName.ifBlank { "Admin" } },
            hasWarranty = profile.defaultWarrantyEnabled,
            warrantyMonths = if (profile.defaultWarrantyEnabled) profile.defaultWarrantyMonths else 0,
            warrantyExpiryDate = if (profile.defaultWarrantyEnabled) addMonthsToTimestamp(System.currentTimeMillis(), profile.defaultWarrantyMonths) else null,
            warrantyTerms = profile.defaultWarrantyNote
        )
    }
    val samplePreviewItems = remember {
        listOf(
            SaleItemEntity(
                saleInvoiceId = 0L,
                productId = 1L,
                productName = "Copper Wire 3/29",
                sku = "TES-1001",
                unitUsed = "Ft",
                quantitySold = 10.0,
                baseQuantityDeducted = 3.048,
                unitPrice = 55.0,
                costPricePerBaseUnit = 40.0,
                lineTotal = 550.0,
                lineCogs = 400.0,
                lineProfit = 150.0
            ),
            SaleItemEntity(
                saleInvoiceId = 0L,
                productId = 2L,
                productName = "LED Bulb 12W",
                sku = "TES-1022",
                unitUsed = "Pcs",
                quantitySold = 2.0,
                baseQuantityDeducted = 2.0,
                unitPrice = 350.0,
                costPricePerBaseUnit = 250.0,
                lineTotal = 700.0,
                lineCogs = 500.0,
                lineProfit = 200.0
            )
        )
    }

    val btPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val granted = results.values.all { it }
        hasBtPerm = granted
        if (granted) {
            viewModel.refreshPairedPrinters()
        } else {
            viewModel.notify("Bluetooth permission is needed to list & connect thermal printers")
        }
    }

    LaunchedEffect(hasBtPerm) {
        if (hasBtPerm) viewModel.refreshPairedPrinters()
    }

    DisposableEffect(Unit) {
        onDispose { viewModel.stopPrinterDiscovery() }
    }

    LazyColumn(
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Printer Connection Status & Mode Switcher (Karyana Store Pro Style)
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(
                    1.dp,
                    if (connectedDevice != null) ProfitEmerald.copy(alpha = 0.65f) else ElectricYellow.copy(alpha = 0.45f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (connectedDevice != null) ProfitEmerald.copy(alpha = 0.16f)
                                    else ElectricYellow.copy(alpha = 0.14f)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = when (profile.printerConnectionType) {
                                    "WIFI_LAN" -> Icons.Default.Wifi
                                    "SYSTEM_PDF" -> Icons.Default.Print
                                    else -> Icons.Default.Bluetooth
                                },
                                contentDescription = null,
                                tint = if (connectedDevice != null) ProfitEmerald else ElectricYellow
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Thermal & Bill Printer Setup",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = when {
                                    profile.printerConnectionType == "SYSTEM_PDF" -> "System PDF Print Ready (USB / Wi-Fi / Mopria)"
                                    connectedDevice != null -> statusMessage
                                    profile.printerName.isNotBlank() -> "Saved: ${profile.printerName} • $statusMessage"
                                    else -> statusMessage
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (connectedDevice != null || profile.printerConnectionType == "SYSTEM_PDF") ProfitEmerald else WarningAmber
                            )
                        }
                    }

                    Text("Connection Type:", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        listOf(
                            "BLUETOOTH" to "Bluetooth",
                            "WIFI_LAN" to "Wi-Fi / LAN",
                            "SYSTEM_PDF" to "System Print"
                        ).forEach { (type, lbl) ->
                            FilterChip(
                                selected = profile.printerConnectionType == type,
                                onClick = {
                                    viewModel.updateProfile(profile.copy(printerConnectionType = type))
                                },
                                label = { Text(lbl, maxLines = 1) },
                                modifier = Modifier.weight(1f).testTag("printer_mode_$type")
                            )
                        }
                    }

                    // Mode-specific connection bar
                    when (profile.printerConnectionType) {
                        "WIFI_LAN" -> {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(
                                    value = wifiIp,
                                    onValueChange = { wifiIp = it },
                                    label = { Text("Printer IP") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1.7f)
                                )
                                OutlinedTextField(
                                    value = wifiPort,
                                    onValueChange = { wifiPort = it },
                                    label = { Text("Port") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(0.9f)
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { viewModel.connectWifiPrinter(wifiIp, wifiPort.toIntOrNull() ?: 9100) },
                                    colors = ButtonDefaults.buttonColors(containerColor = ElectricYellow, contentColor = NavyDeep),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Connect LAN Printer", fontWeight = FontWeight.Bold)
                                }
                                if (connectedDevice != null) {
                                    OutlinedButton(onClick = { viewModel.disconnectPrinter() }) { Text("Disconnect") }
                                }
                            }
                        }
                        "SYSTEM_PDF" -> {
                            Text(
                                "Prints crisp A4 / thermal PDF bills via Android Print Service (Wi-Fi Direct, USB OTG, Canon/HP/Epson plugins, or Save as PDF).",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        else -> {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = {
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                            btPermLauncher.launch(arrayOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN))
                                        } else {
                                            btPermLauncher.launch(arrayOf(Manifest.permission.BLUETOOTH, Manifest.permission.BLUETOOTH_ADMIN))
                                        }
                                        viewModel.refreshPairedPrinters()
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = ElectricYellow, contentColor = NavyDeep),
                                    modifier = Modifier.weight(1f).testTag("scan_paired_btn")
                                ) {
                                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Paired", fontWeight = FontWeight.Bold, maxLines = 1)
                                }
                                FilledTonalButton(
                                    onClick = {
                                        if (!viewModel.printerManager.hasScanPermission()) {
                                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                                btPermLauncher.launch(arrayOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN))
                                            } else {
                                                btPermLauncher.launch(arrayOf(Manifest.permission.BLUETOOTH, Manifest.permission.BLUETOOTH_ADMIN))
                                            }
                                        } else if (isScanning) {
                                            viewModel.stopPrinterDiscovery()
                                        } else {
                                            viewModel.startPrinterDiscovery()
                                        }
                                    },
                                    modifier = Modifier.weight(1f).testTag("scan_nearby_btn")
                                ) {
                                    if (isScanning) {
                                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                                        Spacer(Modifier.width(6.dp))
                                        Text("Stop", maxLines = 1)
                                    } else {
                                        Icon(Icons.Default.BluetoothSearching, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Scan New", maxLines = 1)
                                    }
                                }
                                OutlinedButton(
                                    onClick = {
                                        runCatching {
                                            context.startActivity(
                                                Intent(Settings.ACTION_BLUETOOTH_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                            )
                                        }.onFailure { viewModel.notify("Open Android Settings > Bluetooth to pair") }
                                    }
                                ) {
                                    Icon(Icons.Default.SettingsBluetooth, contentDescription = "Android Bluetooth Settings", modifier = Modifier.size(18.dp))
                                }
                            }
                            if (connectedDevice != null) {
                                OutlinedButton(
                                    onClick = { viewModel.disconnectPrinter() },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Disconnect ${connectedDevice?.name ?: "Printer"}", color = LossCoral)
                                }
                            }
                        }
                    }

                    // Test Print / Last Bill / System Print row
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(
                            onClick = { viewModel.printTestPage(context) },
                            modifier = Modifier.weight(1f).testTag("printer_test_btn")
                        ) {
                            Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Test Print", maxLines = 1)
                        }
                        if (sales.isNotEmpty()) {
                            FilledTonalButton(
                                onClick = { viewModel.printSaleInvoiceThermal(sales.first(), context) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Print Last Inv", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { viewModel.generateAndShareSalePdf(sales.first(), printSystem = true, uiContext = context) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("System PDF", maxLines = 1)
                            }
                        }
                    }
                }
            }
        }

        // 2. Paired & Discovered Bluetooth Devices (when in Bluetooth mode)
        if (profile.printerConnectionType == "BLUETOOTH") {
            item {
                Text(
                    "Paired Printers (${pairedPrinters.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            if (pairedPrinters.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                "No paired Bluetooth thermal printers found yet.",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                "1. Turn ON your 58mm/80mm thermal printer.\n2. Tap the Bluetooth Settings button above (PIN is usually 0000 or 1234) or tap 'Scan New'.\n3. Tap 'Paired' and then 'Connect'.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(pairedPrinters, key = { "bonded_${it.address}" }) { dev: PairedPrinterDevice ->
                    val isConn = connectedDevice?.address == dev.address
                    val isSaved = profile.printerAddress == dev.address
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = if (isConn) BorderStroke(1.dp, ProfitEmerald) else null,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(dev.name, fontWeight = FontWeight.Bold)
                                Text(
                                    "${dev.address}${if (isSaved) " • Default" else ""}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isConn) ProfitEmerald else MutedBlueGrey
                                )
                            }
                            Button(
                                onClick = { viewModel.connectPrinter(dev) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isConn) ProfitEmerald else ElectricYellow,
                                    contentColor = NavyDeep
                                )
                            ) {
                                Text(if (isConn) "Connected" else "Connect", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            if (discoveredPrinters.isNotEmpty()) {
                item {
                    Text(
                        "Nearby Discovered Devices (${discoveredPrinters.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                items(discoveredPrinters, key = { "disc_${it.address}" }) { dev ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(dev.name, fontWeight = FontWeight.Bold)
                                Text(dev.address, style = MaterialTheme.typography.labelSmall, color = InfoCyan)
                            }
                            OutlinedButton(onClick = { viewModel.connectPrinter(dev) }) {
                                Text("Pair & Connect")
                            }
                        }
                    }
                }
            }
        }

        // 3. Shop Name, Admin/Seller, Owner & Contact Setup Right in Printer Settings
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, ElectricYellow.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Shop, Owner & Admin Number Setup",
                                style = MaterialTheme.typography.titleMedium,
                                color = ElectricYellow,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "${editStoreName.ifBlank { profile.storeName }} • Admin: ${editAdminName.ifBlank { "Owner" }} • ${editPhone.ifBlank { "Set Phone" }}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        FilledTonalButton(onClick = { expandShopSetup = !expandShopSetup }) {
                            Icon(if (expandShopSetup) Icons.Default.ExpandLess else Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (expandShopSetup) "Hide" else "Edit")
                        }
                    }

                    AnimatedVisibility(visible = expandShopSetup) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = editStoreName,
                                onValueChange = { editStoreName = it },
                                label = { Text("Shop / Store Name") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("printer_shop_name_input")
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = editOwnerName,
                                    onValueChange = { editOwnerName = it },
                                    label = { Text("Owner Name") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = editAdminName,
                                    onValueChange = { editAdminName = it },
                                    label = { Text("Seller / Admin Name") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = editPhone,
                                    onValueChange = { editPhone = it },
                                    label = { Text("Admin / Shop Number") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f).testTag("printer_admin_phone_input")
                                )
                                OutlinedTextField(
                                    value = editCity,
                                    onValueChange = { editCity = it },
                                    label = { Text("City") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            OutlinedTextField(
                                value = editAddress,
                                onValueChange = { editAddress = it },
                                label = { Text("Shop Address") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = editHeader,
                                onValueChange = { editHeader = it },
                                label = { Text("Bill Header / Slogan") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = editFooter,
                                onValueChange = { editFooter = it },
                                label = { Text("Bill Footer Message") },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(
                                onClick = {
                                    viewModel.updateProfile(
                                        profile.copy(
                                            storeName = editStoreName.trim().ifBlank { profile.storeName },
                                            ownerName = editOwnerName.trim(),
                                            adminName = editAdminName.trim(),
                                            phone = editPhone.trim(),
                                            address = editAddress.trim(),
                                            city = editCity.trim(),
                                            invoiceHeader = editHeader.trim(),
                                            invoiceFooter = editFooter.trim()
                                        )
                                    )
                                    expandShopSetup = false
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = ElectricYellow, contentColor = NavyDeep),
                                modifier = Modifier.fillMaxWidth().testTag("printer_save_shop_info_btn")
                            ) {
                                Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Save Shop & Admin Bill Info", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        // 4. Complete Karyana Store Pro Thermal Layout, Date/Time, Customer & Warranty Settings
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Karyana-Style Thermal Receipt & Warranty Settings",
                        style = MaterialTheme.typography.titleMedium,
                        color = ElectricYellow,
                        fontWeight = FontWeight.Bold
                    )

                    Text("Paper Roll Width:", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(58 to 32, 80 to 48).forEach { (w, cols) ->
                            FilterChip(
                                selected = profile.printerWidthMm == w,
                                onClick = {
                                    viewModel.updateProfile(
                                        profile.copy(printerWidthMm = w, printerCharsPerLine = cols)
                                    )
                                },
                                label = { Text("${w}mm ($cols cols)") }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Characters Per Line: ${profile.printerCharsPerLine}", style = MaterialTheme.typography.labelLarge)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilledTonalIconButton(
                                onClick = {
                                    val next = (profile.printerCharsPerLine - 2).coerceIn(24, 64)
                                    viewModel.updateProfile(profile.copy(printerCharsPerLine = next))
                                },
                                modifier = Modifier.size(36.dp)
                            ) { Icon(Icons.Default.Remove, contentDescription = "Decrease Columns") }
                            FilledTonalIconButton(
                                onClick = {
                                    val next = (profile.printerCharsPerLine + 2).coerceIn(24, 64)
                                    viewModel.updateProfile(profile.copy(printerCharsPerLine = next))
                                },
                                modifier = Modifier.size(36.dp)
                            ) { Icon(Icons.Default.Add, contentDescription = "Increase Columns") }
                        }
                    }

                    Text("Receipt Font Scale:", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(0 to "Small", 1 to "Normal", 2 to "Large").forEach { (sz, lbl) ->
                            FilterChip(
                                selected = profile.printerFontSize == sz,
                                onClick = { viewModel.updateProfile(profile.copy(printerFontSize = sz)) },
                                label = { Text(lbl) }
                            )
                        }
                    }

                    Text("Header Alignment:", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("LEFT", "CENTER", "RIGHT").forEach { al ->
                            FilterChip(
                                selected = profile.printerAlignment == al,
                                onClick = { viewModel.updateProfile(profile.copy(printerAlignment = al)) },
                                label = { Text(al) }
                            )
                        }
                    }

                    Text("Print Copies: ${profile.printerCopies}", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(1, 2, 3, 4).forEach { c ->
                            FilterChip(
                                selected = profile.printerCopies == c,
                                onClick = { viewModel.updateProfile(profile.copy(printerCopies = c)) },
                                label = { Text("$c") }
                            )
                        }
                    }

                    HorizontalDivider(Modifier.padding(vertical = 4.dp))
                    Text("Date, Time, Customer & Seller Controls", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)

                    PrinterToggleRow("Show Date & Time on Bill", profile.printerShowDateTime) {
                        viewModel.updateProfile(profile.copy(printerShowDateTime = it))
                    }
                    if (profile.printerShowDateTime) {
                        Text("Date & Time Format:", style = MaterialTheme.typography.labelMedium)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(
                                listOf(
                                    "dd MMM yyyy • hh:mm a" to "22 Nov 2026 • 02:41 PM",
                                    "dd-MM-yy HH:mm" to "22-11-26 14:41",
                                    "dd/MM/yyyy" to "22/11/2026"
                                )
                            ) { (fmt, sample) ->
                                FilterChip(
                                    selected = profile.printerDateTimeFormat == fmt,
                                    onClick = { viewModel.updateProfile(profile.copy(printerDateTimeFormat = fmt)) },
                                    label = { Text(sample, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                    }

                    PrinterToggleRow("Show Customer Name & Phone", profile.printerShowCustomerName) {
                        viewModel.updateProfile(profile.copy(printerShowCustomerName = it))
                    }
                    PrinterToggleRow("Allow Customer & Warranty Setup on Checkout/Print", profile.printerAskCustomerBeforePrint) {
                        viewModel.updateProfile(profile.copy(printerAskCustomerBeforePrint = it))
                    }
                    PrinterToggleRow("Show Seller / Admin Name", profile.printerShowSellerName) {
                        viewModel.updateProfile(profile.copy(printerShowSellerName = it))
                    }
                    PrinterToggleRow("Show Owner Name & Admin Phone", profile.printerShowOwnerPhone) {
                        viewModel.updateProfile(profile.copy(printerShowOwnerPhone = it))
                    }
                    PrinterToggleRow("Show Shop Address & City", profile.printerShowAddress) {
                        viewModel.updateProfile(profile.copy(printerShowAddress = it))
                    }
                    PrinterToggleRow("Show Custom Invoice Header", profile.printerShowHeader) {
                        viewModel.updateProfile(profile.copy(printerShowHeader = it))
                    }

                    HorizontalDivider(Modifier.padding(vertical = 4.dp))
                    Text("Warranty / Guarantee Bill Setup", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = ProfitEmerald)
                    Text(
                        "Shopkeeper selects NO or YES & expiry date per buyer on every bill, or sets a default below:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    PrinterToggleRow("Show Warranty Line on Receipt & PDF", profile.printerShowWarranty) {
                        viewModel.updateProfile(profile.copy(printerShowWarranty = it))
                    }
                    Text("Default Warranty Mode for New Bills:", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        FilterChip(
                            selected = !profile.defaultWarrantyEnabled,
                            onClick = { viewModel.updateProfile(profile.copy(defaultWarrantyEnabled = false)) },
                            label = { Text("Default: NO") },
                            modifier = Modifier.weight(1f)
                        )
                        FilterChip(
                            selected = profile.defaultWarrantyEnabled,
                            onClick = { viewModel.updateProfile(profile.copy(defaultWarrantyEnabled = true)) },
                            label = { Text("Default: YES") },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Text("Default Warranty Duration:", style = MaterialTheme.typography.labelMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf(3 to "3 Months", 6 to "6 Months", 12 to "1 Year", 24 to "2 Years")) { (months, lbl) ->
                            FilterChip(
                                selected = profile.defaultWarrantyMonths == months,
                                onClick = { viewModel.updateProfile(profile.copy(defaultWarrantyMonths = months)) },
                                label = { Text(lbl) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = editWarrantyNote,
                        onValueChange = { editWarrantyNote = it },
                        label = { Text("Default Warranty Terms Note") },
                        trailingIcon = {
                            IconButton(
                                onClick = {
                                    viewModel.updateProfile(profile.copy(defaultWarrantyNote = editWarrantyNote.trim()))
                                }
                            ) {
                                Icon(Icons.Default.Check, contentDescription = "Save Warranty Terms", tint = ProfitEmerald)
                            }
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    HorizontalDivider(Modifier.padding(vertical = 4.dp))
                    Text("Hardware, Barcode & Paper Feed", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)

                    PrinterToggleRow("Auto-Connect Saved Printer", profile.printerAutoConnect) {
                        viewModel.updateProfile(profile.copy(printerAutoConnect = it))
                    }
                    PrinterToggleRow("Auto-Print Receipt After Sale", profile.printerAutoPrintOnSale) {
                        viewModel.updateProfile(profile.copy(printerAutoPrintOnSale = it))
                    }
                    PrinterToggleRow("Print Store Logo on Top", profile.printerShowLogo) {
                        viewModel.updateProfile(profile.copy(printerShowLogo = it))
                    }
                    PrinterToggleRow("Show Product SKU on Bill", profile.printerShowItemSku) {
                        viewModel.updateProfile(profile.copy(printerShowItemSku = it))
                    }
                    PrinterToggleRow("Print Barcode on Receipt", profile.printerShowBarcode) {
                        viewModel.updateProfile(profile.copy(printerShowBarcode = it))
                    }
                    PrinterToggleRow("Show Footer Policy Message", profile.printerShowFooter) {
                        viewModel.updateProfile(profile.copy(printerShowFooter = it))
                    }
                    PrinterToggleRow("Auto Paper Cut After Print (GS V)", profile.printerAutoCut) {
                        viewModel.updateProfile(profile.copy(printerAutoCut = it))
                    }
                    PrinterToggleRow("Open Cash Drawer Kick (ESC p)", profile.printerOpenCashDrawer) {
                        viewModel.updateProfile(profile.copy(printerOpenCashDrawer = it))
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Feed Lines Before Cut: ${profile.printerFeedLines}", style = MaterialTheme.typography.bodyMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(1, 2, 3, 5).forEach { lines ->
                                FilterChip(
                                    selected = profile.printerFeedLines == lines,
                                    onClick = { viewModel.updateProfile(profile.copy(printerFeedLines = lines)) },
                                    label = { Text("$lines") }
                                )
                            }
                        }
                    }
                }
            }
        }

        // 5. Live Karyana-Style Beauty Thermal Receipt Paper Preview
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Live Beauty Receipt Preview", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("Matches exact printed & PDF output", style = MaterialTheme.typography.labelSmall, color = MutedBlueGrey)
                        }
                        AssistChip(onClick = {}, label = { Text("${profile.printerWidthMm}mm • ${profile.printerCopies}x") })
                    }

                    KaryanaPaperReceiptCard(
                        profile = profile,
                        invoice = samplePreviewInvoice,
                        items = samplePreviewItems
                    )
                }
            }
        }

        item { Spacer(Modifier.height(20.dp)) }
    }
}

@Composable
private fun PrinterToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
fun SettingsScreen(
    viewModel: StoreViewModel,
    profile: StoreProfileEntity,
    backups: List<BackupRecordEntity>,
    auditLogs: List<AuditLogEntity>
) {
    val context = LocalContext.current
    var activeTab by remember { mutableStateOf(0) } // 0=Store & Theme, 1=Security, 2=Backup & Restore, 3=Audit & About

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        uri?.let { viewModel.exportBackupToUri(it, BackupManager.defaultBackupFileName()) }
    }

    val restoreBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { viewModel.restoreBackupFromUri(it) }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        ScrollableTabRow(selectedTabIndex = activeTab, edgePadding = 8.dp) {
            Tab(selected = activeTab == 0, onClick = { activeTab = 0 }, text = { Text("Store Profile") })
            Tab(selected = activeTab == 1, onClick = { activeTab = 1 }, text = { Text("Security") })
            Tab(selected = activeTab == 2, onClick = { activeTab = 2 }, text = { Text("Backup") })
            Tab(selected = activeTab == 3, onClick = { activeTab = 3 }, text = { Text("Logs & About") })
        }

        when (activeTab) {
            0 -> {
                var storeName by remember(profile) { mutableStateOf(profile.storeName) }
                var ownerName by remember(profile) { mutableStateOf(profile.ownerName) }
                var adminName by remember(profile) { mutableStateOf(profile.adminName) }
                var phone by remember(profile) { mutableStateOf(profile.phone) }
                var whatsapp by remember(profile) { mutableStateOf(profile.whatsapp) }
                var address by remember(profile) { mutableStateOf(profile.address) }
                var city by remember(profile) { mutableStateOf(profile.city) }
                var currency by remember(profile) { mutableStateOf(profile.currency) }
                var header by remember(profile) { mutableStateOf(profile.invoiceHeader) }
                var footer by remember(profile) { mutableStateOf(profile.invoiceFooter) }
                var logoPath by remember(profile) { mutableStateOf(profile.logoPath) }

                val logoPicker = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.PickVisualMedia()
                ) { uri ->
                    uri?.let { ImageStorageHelper.copyUriToInternalStorage(context, it, "store_logo")?.let { path -> logoPath = path } }
                }

                LazyColumn(contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, ElectricYellow.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                StoreLogoAvatar(logoPath = logoPath, size = 68.dp)
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(storeName.ifBlank { profile.storeName }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text("Store Brand Identity & Invoice Logo", style = MaterialTheme.typography.bodySmall, color = MutedBlueGrey)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(onClick = { logoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                                            Text("Upload Logo")
                                        }
                                        if (logoPath.isNotBlank()) {
                                            TextButton(onClick = { logoPath = "" }) {
                                                Text("Reset Emblem", color = ElectricYellow)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    item { OutlinedTextField(value = storeName, onValueChange = { storeName = it }, label = { Text("Store Name") }, modifier = Modifier.fillMaxWidth().testTag("settings_store_name")) }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = ownerName, onValueChange = { ownerName = it }, label = { Text("Owner Name") }, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = adminName, onValueChange = { adminName = it }, label = { Text("Admin Name") }, modifier = Modifier.weight(1f))
                        }
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone") }, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = whatsapp, onValueChange = { whatsapp = it }, label = { Text("WhatsApp") }, modifier = Modifier.weight(1f))
                        }
                    }
                    item { OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Shop Address") }, modifier = Modifier.fillMaxWidth()) }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = city, onValueChange = { city = it }, label = { Text("City") }, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = currency, onValueChange = { currency = it }, label = { Text("Currency") }, modifier = Modifier.weight(1f))
                        }
                    }
                    item { OutlinedTextField(value = header, onValueChange = { header = it }, label = { Text("Invoice Header") }, modifier = Modifier.fillMaxWidth()) }
                    item { OutlinedTextField(value = footer, onValueChange = { footer = it }, label = { Text("Invoice Footer") }, modifier = Modifier.fillMaxWidth()) }
                    item {
                        Text("Invoice Template Style:", style = MaterialTheme.typography.labelLarge)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("CLASSIC", "MODERN", "COMPACT").forEach { tpl ->
                                FilterChip(selected = profile.invoiceTemplate == tpl, onClick = { viewModel.updateProfile(profile.copy(invoiceTemplate = tpl)) }, label = { Text(tpl) })
                            }
                        }
                    }
                    item {
                        Text("App Language / زبان:", style = MaterialTheme.typography.labelLarge)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(selected = profile.language == "EN", onClick = { viewModel.updateProfile(profile.copy(language = "EN")) }, label = { Text("English") })
                            FilterChip(selected = profile.language == "UR", onClick = { viewModel.updateProfile(profile.copy(language = "UR")) }, label = { Text("اردو (Urdu)") })
                        }
                    }
                    item {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Dark Navy + Electric Yellow Theme")
                            Switch(checked = profile.darkTheme, onCheckedChange = { viewModel.updateProfile(profile.copy(darkTheme = it)) })
                        }
                    }
                    item {
                        Button(
                            onClick = {
                                viewModel.updateProfile(
                                    profile.copy(
                                        storeName = storeName.trim().ifBlank { profile.storeName },
                                        ownerName = ownerName.trim(),
                                        adminName = adminName.trim(),
                                        phone = phone.trim(),
                                        whatsapp = whatsapp.trim(),
                                        address = address.trim(),
                                        city = city.trim(),
                                        currency = currency.trim().ifBlank { "PKR" },
                                        invoiceHeader = header.trim(),
                                        invoiceFooter = footer.trim(),
                                        logoPath = logoPath
                                    )
                                )
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricYellow, contentColor = NavyDeep),
                            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("settings_save_btn")
                        ) { Text("Save Store Profile", fontWeight = FontWeight.Bold) }
                    }
                }
            }

            1 -> {
                var newPin by remember { mutableStateOf(profile.adminPin) }
                var newPass by remember { mutableStateOf(profile.adminPassword) }
                LazyColumn(contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    item {
                        OutlinedTextField(
                            value = newPin,
                            onValueChange = { if (it.length <= 6) newPin = it },
                            label = { Text("Owner / Admin PIN (4-6 digits)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    item {
                        OutlinedTextField(
                            value = newPass,
                            onValueChange = { newPass = it },
                            label = { Text("Admin Password (Optional)") },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    item {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Biometric Fingerprint / Face Unlock")
                            Switch(checked = profile.biometricEnabled, onCheckedChange = { viewModel.updateProfile(profile.copy(biometricEnabled = it)) })
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Require PIN on App Launch")
                            Switch(checked = profile.pinRequiredOnLaunch, onCheckedChange = { viewModel.updateProfile(profile.copy(pinRequiredOnLaunch = it)) })
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Require PIN to Edit POS Sale Rate")
                            Switch(checked = profile.priceEditPinRequired, onCheckedChange = { viewModel.updateProfile(profile.copy(priceEditPinRequired = it)) })
                        }
                    }
                    item {
                        Button(onClick = {
                            if (newPin.length >= 4) viewModel.updateProfile(profile.copy(adminPin = newPin, adminPassword = newPass))
                        }, modifier = Modifier.fillMaxWidth()) { Text("Update Security Credentials") }
                    }
                    item {
                        OutlinedButton(onClick = { viewModel.lockSession() }, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Default.Lock, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Secure Lock / Logout Now")
                        }
                    }
                }
            }

            2 -> {
                LazyColumn(contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    item {
                        Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Database Backup & Restore", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text("Backups use unique timestamped names and SHA-256 integrity validation. Existing backup files are never overwritten.", style = MaterialTheme.typography.bodySmall, color = MutedBlueGrey)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = { viewModel.createLocalBackup() }, modifier = Modifier.weight(1f).testTag("create_local_backup_btn")) {
                                        Text("Local Backup")
                                    }
                                    FilledTonalButton(onClick = { exportBackupLauncher.launch(BackupManager.defaultBackupFileName()) }, modifier = Modifier.weight(1f)) {
                                        Text("Export File")
                                    }
                                }
                                OutlinedButton(onClick = { restoreBackupLauncher.launch(arrayOf("application/json", "*/*")) }, modifier = Modifier.fillMaxWidth()) {
                                    Icon(Icons.Default.Restore, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Restore From Backup File")
                                }
                            }
                        }
                    }
                    item { Text("Backup History (${backups.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
                    items(backups, key = { it.id }) { b ->
                        Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth()) {
                            Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(b.fileName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text("${b.backupType} • ${b.recordCount} records • ${b.sizeBytes / 1024} KB", style = MaterialTheme.typography.bodySmall, color = InfoCyan)
                                    Text("SHA256: ${b.checksum.take(16)}...", style = MaterialTheme.typography.labelSmall, color = MutedBlueGrey)
                                }
                                if (b.backupType == "MANUAL") {
                                    OutlinedButton(onClick = { viewModel.restoreFromLocalRecord(b) }) { Text("Restore") }
                                }
                            }
                        }
                    }
                }
            }

            3 -> {
                LazyColumn(contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    item {
                        Surface(shape = RoundedCornerShape(16.dp), color = NavyCard, modifier = Modifier.fillMaxWidth()) {
                            Row(modifier = Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                StoreLogoAvatar(logoPath = profile.logoPath, size = 56.dp)
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("TASAWAR ELECTRIC STORE", style = MaterialTheme.typography.titleLarge, color = ElectricYellow, fontWeight = FontWeight.Bold)
                                    Text("Developed by Tasawar Developer", style = MaterialTheme.typography.titleSmall, color = CrispWhite)
                                    Text("100% Free Forever • Offline SQLite Room Database • Zero Subscriptions • Zero Ads", style = MaterialTheme.typography.bodySmall, color = ProfitEmerald)
                                }
                            }
                        }
                    }
                    item { Text("Admin Activity & Audit Logs (${auditLogs.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
                    items(auditLogs, key = { it.id }) { log ->
                        Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(10.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(log.action, style = MaterialTheme.typography.labelMedium, color = ElectricYellow)
                                    Text(SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()).format(Date(log.timestamp)), style = MaterialTheme.typography.labelSmall, color = MutedBlueGrey)
                                }
                                Text(log.details, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        }
    }
}
