package com.example.hardware

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.os.Build
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.local.*
import com.example.domain.PeriodFinancialReport
import com.example.domain.UnitConverter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

data class PairedPrinterDevice(
    val name: String,
    val address: String,
    val isBonded: Boolean = true
)

class EscPosPrinterManager(private val context: Context) {

    private val sppUuid: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
    private var btSocket: BluetoothSocket? = null
    private var tcpSocket: Socket? = null
    private var outputStream: OutputStream? = null
    private var discoveryReceiver: BroadcastReceiver? = null

    private val _connectedDevice = MutableStateFlow<PairedPrinterDevice?>(null)
    val connectedDevice: StateFlow<PairedPrinterDevice?> = _connectedDevice.asStateFlow()

    private val _discoveredDevices = MutableStateFlow<List<PairedPrinterDevice>>(emptyList())
    val discoveredDevices: StateFlow<List<PairedPrinterDevice>> = _discoveredDevices.asStateFlow()

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val _statusMessage = MutableStateFlow("Ready • Not connected")
    val statusMessage: StateFlow<String> = _statusMessage.asStateFlow()

    fun hasBluetoothPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH) ==
                PackageManager.PERMISSION_GRANTED
        }
    }

    fun hasScanPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_SCAN) ==
                PackageManager.PERMISSION_GRANTED &&
                hasBluetoothPermission()
        } else {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_ADMIN) ==
                PackageManager.PERMISSION_GRANTED &&
                hasBluetoothPermission()
        }
    }

    fun isBluetoothEnabled(): Boolean {
        return try {
            val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
            manager?.adapter?.isEnabled == true
        } catch (_: Throwable) {
            false
        }
    }

    @SuppressLint("MissingPermission")
    fun getPairedDevices(): List<PairedPrinterDevice> {
        if (!hasBluetoothPermission()) return emptyList()
        return try {
            val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
            val adapter: BluetoothAdapter = manager?.adapter ?: return emptyList()
            if (!adapter.isEnabled) return emptyList()
            adapter.bondedDevices
                ?.map {
                    PairedPrinterDevice(
                        name = it.name ?: "Thermal Printer",
                        address = it.address,
                        isBonded = true
                    )
                }
                ?.sortedBy { it.name.lowercase() }
                ?: emptyList()
        } catch (_: Throwable) {
            emptyList()
        }
    }

    @SuppressLint("MissingPermission")
    fun startNearbyDiscovery(): Result<Unit> = runCatching {
        if (!hasScanPermission()) error("Bluetooth Scan/Connect permission required")
        val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        val adapter = manager?.adapter ?: error("Bluetooth adapter not available")
        if (!adapter.isEnabled) error("Please turn ON Bluetooth in Android settings")

        stopNearbyDiscovery()
        _discoveredDevices.value = emptyList()

        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                when (intent?.action) {
                    BluetoothDevice.ACTION_FOUND -> {
                        val dev = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
                        } else {
                            @Suppress("DEPRECATION")
                            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
                        }
                        if (dev != null) {
                            val name = runCatching { dev.name }.getOrNull().orEmpty().ifBlank { "Bluetooth Device" }
                            val bonded = runCatching { dev.bondState == BluetoothDevice.BOND_BONDED }.getOrDefault(false)
                            val entry = PairedPrinterDevice(name = name, address = dev.address, isBonded = bonded)
                            val current = _discoveredDevices.value.toMutableList()
                            if (current.none { it.address == entry.address }) {
                                current.add(entry)
                                _discoveredDevices.value = current
                            }
                        }
                    }
                    BluetoothAdapter.ACTION_DISCOVERY_FINISHED -> {
                        _isScanning.value = false
                    }
                }
            }
        }
        discoveryReceiver = receiver
        val filter = IntentFilter().apply {
            addAction(BluetoothDevice.ACTION_FOUND)
            addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED)
        }
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        if (adapter.isDiscovering) adapter.cancelDiscovery()
        adapter.startDiscovery()
        _isScanning.value = true
        _statusMessage.value = "Scanning nearby Bluetooth printers..."
    }

    @SuppressLint("MissingPermission")
    fun stopNearbyDiscovery() {
        runCatching {
            val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
            val adapter = manager?.adapter
            if (hasScanPermission() && adapter?.isDiscovering == true) {
                adapter.cancelDiscovery()
            }
        }
        discoveryReceiver?.let {
            runCatching { context.unregisterReceiver(it) }
        }
        discoveryReceiver = null
        _isScanning.value = false
    }

    @SuppressLint("MissingPermission")
    suspend fun connect(address: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            if (address.isBlank()) error("No printer Bluetooth address configured")
            if (!hasBluetoothPermission()) error("Bluetooth permission not granted")
            disconnect()
            val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
            val adapter = manager?.adapter ?: error("Bluetooth not supported on this device")
            if (!adapter.isEnabled) error("Please enable Bluetooth first")
            runCatching { if (adapter.isDiscovering) adapter.cancelDiscovery() }

            val device: BluetoothDevice = adapter.getRemoteDevice(address)
            if (runCatching { device.bondState == BluetoothDevice.BOND_NONE }.getOrDefault(false)) {
                runCatching { device.createBond() }
            }

            val connectedSocket = openRobustRfcommSocket(device)
            btSocket = connectedSocket
            outputStream = connectedSocket.outputStream
            val info = PairedPrinterDevice(
                name = runCatching { device.name }.getOrNull().orEmpty().ifBlank { "Thermal Printer" },
                address = device.address,
                isBonded = true
            )
            _connectedDevice.value = info
            _statusMessage.value = "Connected to ${info.name}"
        }.onFailure {
            _connectedDevice.value = null
            _statusMessage.value = "BT Failed: ${it.message ?: "Check printer power"}"
        }
    }

    @SuppressLint("MissingPermission")
    private fun openRobustRfcommSocket(device: BluetoothDevice): BluetoothSocket {
        var lastError: Throwable? = null
        // Method 1: Standard SPP UUID
        try {
            val s1 = device.createRfcommSocketToServiceRecord(sppUuid)
            s1.connect()
            return s1
        } catch (e: Throwable) {
            lastError = e
        }
        // Method 2: Insecure SPP UUID (for generic 58mm/80mm thermal printers)
        try {
            val s2 = device.createInsecureRfcommSocketToServiceRecord(sppUuid)
            s2.connect()
            return s2
        } catch (e: Throwable) {
            lastError = e
        }
        // Method 3: Channel 1 RFCOMM reflection fallback (Zjiang/Goojprt/XPrinter)
        try {
            val method = device.javaClass.getMethod("createRfcommSocket", Int::class.javaPrimitiveType)
            val s3 = method.invoke(device, 1) as BluetoothSocket
            s3.connect()
            return s3
        } catch (e: Throwable) {
            lastError = e
        }
        throw IllegalStateException(
            "Unable to open Bluetooth SPP socket (${lastError?.message ?: "timeout"}). Ensure printer is ON and paired."
        )
    }

    suspend fun connectWifi(ip: String, port: Int = 9100): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanIp = ip.trim()
            if (cleanIp.isBlank()) error("Enter Wi-Fi / LAN printer IP address")
            val validPort = port.coerceIn(1, 65535)
            disconnect()
            val s = Socket()
            s.connect(InetSocketAddress(cleanIp, validPort), 3500)
            tcpSocket = s
            outputStream = s.getOutputStream()
            val info = PairedPrinterDevice(name = "Wi-Fi Printer ($cleanIp:$validPort)", address = "$cleanIp:$validPort", isBonded = true)
            _connectedDevice.value = info
            _statusMessage.value = "Connected via LAN $cleanIp:$validPort"
        }.onFailure {
            _connectedDevice.value = null
            _statusMessage.value = "LAN Failed: ${it.message}"
        }
    }

    fun disconnect() {
        runCatching { outputStream?.close() }
        runCatching { btSocket?.close() }
        runCatching { tcpSocket?.close() }
        outputStream = null
        btSocket = null
        tcpSocket = null
        _connectedDevice.value = null
        _statusMessage.value = "Disconnected"
    }

    private suspend fun ensureConnectionForPrint(profile: StoreProfileEntity): Boolean {
        if (outputStream != null) return true
        return when (profile.printerConnectionType) {
            "WIFI_LAN" -> {
                if (profile.printerIpAddress.isNotBlank()) {
                    connectWifi(profile.printerIpAddress, profile.printerPort).isSuccess
                } else false
            }
            "BLUETOOTH" -> {
                if (profile.printerAutoConnect && profile.printerAddress.isNotBlank() && hasBluetoothPermission()) {
                    connect(profile.printerAddress).isSuccess
                } else false
            }
            else -> false
        }
    }

    private fun resolveCols(profile: StoreProfileEntity): Int {
        val base = if (profile.printerCharsPerLine in 24..64) {
            profile.printerCharsPerLine
        } else if (profile.printerWidthMm >= 80) 48 else 32
        return base
    }

    suspend fun printTestPage(profile: StoreProfileEntity): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            if (!ensureConnectionForPrint(profile)) {
                error("Printer not connected. Connect Bluetooth or Wi-Fi printer first, or use System Print PDF.")
            }
            val cols = resolveCols(profile)
            val out = ByteArrayOutputStream()
            out.write(cmdInit())
            appendStoreHeader(out, profile, cols)
            out.write(cmdAlign(1))
            out.write(cmdFontSize(profile.printerFontSize))
            out.write(cmdBold(true))
            out.write("*** PRINTER TEST OK ***\n".toByteArray())
            out.write(cmdBold(false))
            out.write("Connection: ${profile.printerConnectionType}\n".toByteArray())
            out.write("Paper: ${profile.printerWidthMm}mm ($cols cols)\n".toByteArray())
            out.write("Font: ${when (profile.printerFontSize) { 0 -> "Small"; 2 -> "Large"; else -> "Normal" }}\n".toByteArray())
            out.write("Date: ${formatDate(System.currentTimeMillis())}\n".toByteArray())
            out.write(divider(cols).toByteArray())
            if (profile.printerShowBarcode) {
                out.write(cmdAlign(1))
                out.write(cmdBarcode128("TES1001"))
                out.write("\n".toByteArray())
            }
            out.write("Developed by Tasawar Developer\n".toByteArray())
            out.write("\n".repeat(profile.printerFeedLines.coerceIn(1, 8)).toByteArray())
            if (profile.printerAutoCut) out.write(cmdCut())
            if (profile.printerOpenCashDrawer) out.write(cmdOpenDrawer())
            sendBytes(out.toByteArray(), copies = 1)
        }
    }

    suspend fun printSalesInvoice(
        profile: StoreProfileEntity,
        invoice: SaleInvoiceEntity,
        items: List<SaleItemEntity>
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            if (!ensureConnectionForPrint(profile)) {
                error("Printer not connected. Connect printer in Printer Setup or use System Print PDF.")
            }
            val cols = resolveCols(profile)
            val out = ByteArrayOutputStream()
            out.write(cmdInit())
            appendStoreHeader(out, profile, cols)
            out.write(cmdFontSize(profile.printerFontSize))
            out.write(cmdAlign(0))
            out.write(twoCol("Bill #: ${invoice.invoiceNumber}", invoice.paymentMode, cols).toByteArray())
            if (profile.printerShowDateTime) {
                out.write(twoCol("Date:", formatWithPattern(invoice.saleDate, profile.printerDateTimeFormat), cols).toByteArray())
            }
            if (profile.printerShowCustomerName) {
                out.write(twoCol("Customer:", invoice.customerName, cols).toByteArray())
                if (invoice.customerPhone.isNotBlank()) {
                    out.write(twoCol("Phone:", invoice.customerPhone, cols).toByteArray())
                }
            }
            if (profile.printerShowSellerName) {
                val seller = invoice.createdBy.ifBlank { profile.adminName.ifBlank { "Admin" } }
                out.write(twoCol("Seller:", seller, cols).toByteArray())
            }
            if (profile.printerShowOwnerPhone && profile.ownerName.isNotBlank()) {
                out.write(twoCol("Owner:", profile.ownerName, cols).toByteArray())
            }
            if (profile.printerShowWarranty) {
                val warLabel = if (invoice.hasWarranty) {
                    val expStr = invoice.warrantyExpiryDate?.let { formatWarrantyShort(it) }
                    when {
                        expStr != null && invoice.warrantyMonths > 0 -> "YES (${invoice.warrantyMonths}M till $expStr)"
                        expStr != null -> "YES (Till $expStr)"
                        invoice.warrantyMonths > 0 -> "YES (${invoice.warrantyMonths} Months)"
                        else -> "YES"
                    }
                } else "NO"
                out.write(twoCol("Warranty:", warLabel, cols).toByteArray())
            }
            out.write(divider(cols).toByteArray())
            out.write(cmdBold(true))
            out.write(twoCol("Item", "Total", cols).toByteArray())
            out.write(cmdBold(false))
            out.write(divider(cols).toByteArray())

            items.forEach { item ->
                out.write(cmdBold(true))
                val title = if (profile.printerShowItemSku && item.sku.isNotBlank()) {
                    "${item.productName} [${item.sku}]"
                } else item.productName
                out.write("$title\n".toByteArray())
                out.write(cmdBold(false))
                val left = " ${UnitConverter.formatQuantity(item.quantitySold)} ${item.unitUsed} x ${fmtMoney(item.unitPrice, profile.currency)}"
                val right = fmtMoney(item.lineTotal, profile.currency)
                out.write(twoCol(left, right, cols).toByteArray())
            }

            out.write(divider(cols).toByteArray())
            out.write(twoCol("Subtotal:", fmtMoney(invoice.subtotal, profile.currency), cols).toByteArray())
            if (invoice.discountAmount > 0) {
                out.write(twoCol("Discount:", "-${fmtMoney(invoice.discountAmount, profile.currency)}", cols).toByteArray())
            }
            if (invoice.additionalCharges > 0) {
                out.write(twoCol("Charges:", fmtMoney(invoice.additionalCharges, profile.currency), cols).toByteArray())
            }
            out.write(cmdBold(true))
            out.write(twoCol("GRAND TOTAL:", fmtMoney(invoice.netTotal, profile.currency), cols).toByteArray())
            out.write(cmdBold(false))
            out.write(twoCol("Paid / Received:", fmtMoney(invoice.paidAmount, profile.currency), cols).toByteArray())
            if (invoice.remainingBalance > 0) {
                out.write(twoCol("Balance Due:", fmtMoney(invoice.remainingBalance, profile.currency), cols).toByteArray())
            }
            out.write(divider(cols).toByteArray())
            if (profile.printerShowWarranty && invoice.hasWarranty && invoice.warrantyTerms.isNotBlank()) {
                out.write(cmdAlign(1))
                out.write("WARRANTY: ${invoice.warrantyTerms}\n".toByteArray())
            }
            if (profile.printerShowBarcode) {
                out.write(cmdAlign(1))
                out.write(cmdBarcode128(invoice.invoiceNumber.take(14)))
                out.write("\n".toByteArray())
            }
            if (profile.printerShowFooter && profile.invoiceFooter.isNotBlank()) {
                out.write(cmdAlign(1))
                out.write("${profile.invoiceFooter}\n".toByteArray())
            }
            out.write("\n".repeat(profile.printerFeedLines.coerceIn(1, 8)).toByteArray())
            if (profile.printerAutoCut) out.write(cmdCut())
            if (profile.printerOpenCashDrawer) out.write(cmdOpenDrawer())
            sendBytes(out.toByteArray(), profile.printerCopies.coerceIn(1, 5))
        }
    }

    suspend fun printPurchaseInvoice(
        profile: StoreProfileEntity,
        invoice: PurchaseInvoiceEntity,
        items: List<PurchaseItemEntity>
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            if (!ensureConnectionForPrint(profile)) {
                error("Printer not connected. Connect printer in Printer Setup first.")
            }
            val cols = resolveCols(profile)
            val out = ByteArrayOutputStream()
            out.write(cmdInit())
            appendStoreHeader(out, profile, cols)
            out.write(cmdFontSize(profile.printerFontSize))
            out.write(cmdAlign(1))
            out.write(cmdBold(true))
            out.write("PURCHASE INVOICE\n".toByteArray())
            out.write(cmdBold(false))
            out.write(cmdAlign(0))
            out.write("Bill#: ${invoice.invoiceNumber}\n".toByteArray())
            out.write("Date:  ${formatDate(invoice.purchaseDate)}\n".toByteArray())
            out.write("Supp:  ${invoice.supplierName}\n".toByteArray())
            out.write(divider(cols).toByteArray())
            items.forEach { item ->
                out.write("${item.productName}\n".toByteArray())
                val left = "${UnitConverter.formatQuantity(item.quantityPurchased)} ${item.unitUsed} x ${item.unitCost}"
                out.write(twoCol(left, fmtMoney(item.lineTotal, profile.currency), cols).toByteArray())
            }
            out.write(divider(cols).toByteArray())
            out.write(twoCol("Total:", fmtMoney(invoice.netTotal, profile.currency), cols).toByteArray())
            out.write(twoCol("Paid:", fmtMoney(invoice.paidAmount, profile.currency), cols).toByteArray())
            out.write(twoCol("Balance:", fmtMoney(invoice.remainingBalance, profile.currency), cols).toByteArray())
            out.write("\n".repeat(profile.printerFeedLines.coerceIn(1, 8)).toByteArray())
            if (profile.printerAutoCut) out.write(cmdCut())
            sendBytes(out.toByteArray(), 1)
        }
    }

    suspend fun printCustomerLedger(
        profile: StoreProfileEntity,
        customer: CustomerEntity,
        entries: List<LedgerEntryEntity>
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            if (!ensureConnectionForPrint(profile)) {
                error("Printer not connected. Connect printer in Printer Setup first.")
            }
            val cols = resolveCols(profile)
            val out = ByteArrayOutputStream()
            out.write(cmdInit())
            appendStoreHeader(out, profile, cols)
            out.write(cmdFontSize(profile.printerFontSize))
            out.write(cmdAlign(1))
            out.write(cmdBold(true))
            out.write("CUSTOMER LEDGER\n".toByteArray())
            out.write(cmdBold(false))
            out.write(cmdAlign(0))
            out.write("Customer: ${customer.name}\n".toByteArray())
            out.write("Phone: ${customer.phone}\n".toByteArray())
            out.write(twoCol("Balance:", fmtMoney(customer.currentBalance, profile.currency), cols).toByteArray())
            out.write(divider(cols).toByteArray())
            entries.take(25).forEach { e ->
                out.write("${formatShortDate(e.date)} ${e.entryType}\n".toByteArray())
                val amt = if (e.debit > 0) "+${e.debit}" else "-${e.credit}"
                out.write(twoCol(amt, "Bal:${UnitConverter.roundMoney(e.balanceAfter)}", cols).toByteArray())
            }
            out.write("\n".repeat(profile.printerFeedLines.coerceIn(1, 8)).toByteArray())
            if (profile.printerAutoCut) out.write(cmdCut())
            sendBytes(out.toByteArray(), 1)
        }
    }

    suspend fun printFinancialReport(
        profile: StoreProfileEntity,
        title: String,
        report: PeriodFinancialReport
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            if (!ensureConnectionForPrint(profile)) {
                error("Printer not connected. Connect printer in Printer Setup first.")
            }
            val cols = resolveCols(profile)
            val out = ByteArrayOutputStream()
            out.write(cmdInit())
            appendStoreHeader(out, profile, cols)
            out.write(cmdFontSize(profile.printerFontSize))
            out.write(cmdAlign(1))
            out.write(cmdBold(true))
            out.write("$title\n".toByteArray())
            out.write(cmdBold(false))
            out.write(cmdAlign(0))
            out.write(divider(cols).toByteArray())
            out.write(twoCol("Net Sales:", fmtMoney(report.netSales, profile.currency), cols).toByteArray())
            out.write(twoCol("COGS:", fmtMoney(report.costOfGoodsSold, profile.currency), cols).toByteArray())
            out.write(twoCol("Gross Profit:", fmtMoney(report.grossProfit, profile.currency), cols).toByteArray())
            out.write(twoCol("Expenses:", fmtMoney(report.operatingExpenses, profile.currency), cols).toByteArray())
            out.write(cmdBold(true))
            out.write(twoCol("Net Profit:", fmtMoney(report.netProfit, profile.currency), cols).toByteArray())
            out.write(cmdBold(false))
            out.write(divider(cols).toByteArray())
            out.write(twoCol("Purchases:", fmtMoney(report.totalPurchases, profile.currency), cols).toByteArray())
            out.write(twoCol("Cash Flow:", fmtMoney(report.netCashFlow, profile.currency), cols).toByteArray())
            out.write(twoCol("Cust Due:", fmtMoney(report.customerOutstanding, profile.currency), cols).toByteArray())
            out.write(twoCol("Supp Due:", fmtMoney(report.supplierOutstanding, profile.currency), cols).toByteArray())
            out.write("\n".repeat(profile.printerFeedLines.coerceIn(1, 8)).toByteArray())
            if (profile.printerAutoCut) out.write(cmdCut())
            sendBytes(out.toByteArray(), 1)
        }
    }

    fun buildLiveReceiptPreview(profile: StoreProfileEntity, sampleInvoice: SaleInvoiceEntity? = null): List<String> {
        val cols = resolveCols(profile)
        val div = "-".repeat(cols)
        val lines = mutableListOf<String>()
        lines.add(alignText(profile.storeName.ifBlank { "TASAWAR ELECTRIC STORE" }, profile.printerAlignment, cols))
        if (profile.printerShowHeader && profile.invoiceHeader.isNotBlank()) {
            lines.add(alignText(profile.invoiceHeader, profile.printerAlignment, cols))
        }
        if (profile.printerShowAddress && profile.address.isNotBlank()) {
            lines.add(alignText("${profile.address} ${profile.city}".trim(), profile.printerAlignment, cols))
        }
        if (profile.printerShowOwnerPhone && profile.phone.isNotBlank()) {
            lines.add(alignText("Tel: ${profile.phone}", profile.printerAlignment, cols))
        }
        lines.add(div)
        val invNum = sampleInvoice?.invoiceNumber ?: "INV-2026-0001"
        val custName = sampleInvoice?.customerName ?: "Walk-in Customer"
        lines.add(twoCol("Bill #: $invNum", sampleInvoice?.paymentMode ?: "CASH", cols).trimEnd('\n'))
        if (profile.printerShowDateTime) {
            lines.add(twoCol("Date:", formatWithPattern(sampleInvoice?.saleDate ?: System.currentTimeMillis(), profile.printerDateTimeFormat), cols).trimEnd('\n'))
        }
        if (profile.printerShowCustomerName) {
            lines.add(twoCol("Customer:", custName, cols).trimEnd('\n'))
            if (!sampleInvoice?.customerPhone.isNullOrBlank()) {
                lines.add(twoCol("Phone:", sampleInvoice!!.customerPhone, cols).trimEnd('\n'))
            }
        }
        if (profile.printerShowSellerName) {
            val seller = sampleInvoice?.createdBy?.ifBlank { null } ?: profile.adminName.ifBlank { "Admin" }
            lines.add(twoCol("Seller:", seller, cols).trimEnd('\n'))
        }
        if (profile.printerShowOwnerPhone && profile.ownerName.isNotBlank()) {
            lines.add(twoCol("Owner:", profile.ownerName, cols).trimEnd('\n'))
        }
        if (profile.printerShowWarranty) {
            val hasWar = sampleInvoice?.hasWarranty ?: profile.defaultWarrantyEnabled
            val warVal = if (hasWar) {
                val m = sampleInvoice?.warrantyMonths?.takeIf { it > 0 } ?: profile.defaultWarrantyMonths
                "YES (${m}M Warranty)"
            } else "NO Warranty"
            lines.add(twoCol("Warranty:", warVal, cols).trimEnd('\n'))
        }
        lines.add(div)
        lines.add(twoCol("Item", "Total", cols).trimEnd('\n'))
        lines.add(div)
        lines.add(if (profile.printerShowItemSku) "Copper Wire 3/29 [TES-1001]" else "Copper Wire 3/29")
        lines.add(twoCol(" 10 Ft x ${fmtMoney(55.0, profile.currency)}", fmtMoney(550.0, profile.currency), cols).trimEnd('\n'))
        lines.add(if (profile.printerShowItemSku) "LED Bulb 12W [TES-1022]" else "LED Bulb 12W")
        lines.add(twoCol(" 2 Pcs x ${fmtMoney(350.0, profile.currency)}", fmtMoney(700.0, profile.currency), cols).trimEnd('\n'))
        lines.add(div)
        val net = sampleInvoice?.netTotal ?: 1250.0
        lines.add(twoCol("Subtotal:", fmtMoney(sampleInvoice?.subtotal ?: net, profile.currency), cols).trimEnd('\n'))
        lines.add(twoCol("GRAND TOTAL:", fmtMoney(net, profile.currency), cols).trimEnd('\n'))
        lines.add(twoCol("Paid / Received:", fmtMoney(sampleInvoice?.paidAmount ?: net, profile.currency), cols).trimEnd('\n'))
        lines.add(div)
        if (profile.printerShowFooter && profile.invoiceFooter.isNotBlank()) {
            lines.add(alignText(profile.invoiceFooter.take(cols), "CENTER", cols))
        }
        return lines
    }

    private fun alignText(text: String, align: String, cols: Int): String {
        val trimmed = text.take(cols)
        val pad = (cols - trimmed.length).coerceAtLeast(0)
        return when (align) {
            "LEFT" -> trimmed
            "RIGHT" -> " ".repeat(pad) + trimmed
            else -> " ".repeat(pad / 2) + trimmed
        }
    }

    private fun sendBytes(data: ByteArray, copies: Int) {
        val os = outputStream ?: error("Printer is not connected. Pair & connect printer first.")
        repeat(copies.coerceAtLeast(1)) {
            os.write(data)
            os.flush()
        }
    }

    private fun appendStoreHeader(out: ByteArrayOutputStream, profile: StoreProfileEntity, cols: Int) {
        val alignCode = when (profile.printerAlignment) {
            "LEFT" -> 0
            "RIGHT" -> 2
            else -> 1
        }
        if (profile.printerShowLogo) {
            out.write(cmdAlign(1))
            loadStoreLogoBitmap(profile.logoPath)?.let { bmp ->
                out.write(bitmapToEscPosRaster(bmp, maxWidthPx = if (cols >= 48) 200 else 136))
                out.write("\n".toByteArray())
            }
        }
        out.write(cmdAlign(alignCode))
        out.write(cmdBold(true))
        out.write("${profile.storeName}\n".toByteArray())
        out.write(cmdBold(false))
        if (profile.printerShowOwnerPhone) {
            if (profile.ownerName.isNotBlank()) out.write("Owner: ${profile.ownerName}\n".toByteArray())
            if (profile.phone.isNotBlank()) out.write("Ph: ${profile.phone}\n".toByteArray())
        }
        if (profile.printerShowAddress && profile.address.isNotBlank()) {
            out.write("${profile.address} ${profile.city}\n".toByteArray())
        }
        if (profile.printerShowHeader && profile.invoiceHeader.isNotBlank()) {
            out.write("${profile.invoiceHeader}\n".toByteArray())
        }
        out.write(divider(cols).toByteArray())
    }

    private fun loadStoreLogoBitmap(path: String): Bitmap? {
        return try {
            val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
            if (path.isNotBlank() && File(path).exists()) {
                BitmapFactory.decodeFile(path, opts) ?: BitmapFactory.decodeFile(path)
            } else {
                BitmapFactory.decodeResource(context.resources, R.drawable.ic_electric_store_icon, opts)
            }
        } catch (_: Throwable) {
            null
        }
    }

    private fun bitmapToEscPosRaster(src: Bitmap, maxWidthPx: Int): ByteArray {
        val ratio = maxWidthPx.toFloat() / src.width.coerceAtLeast(1)
        val targetW = ((maxWidthPx / 8) * 8).coerceAtLeast(8)
        val targetH = (src.height * ratio).toInt().coerceAtLeast(8)
        val scaled = Bitmap.createScaledBitmap(src, targetW, targetH, true)
        val bytesPerRow = targetW / 8
        val out = ByteArrayOutputStream()
        out.write(byteArrayOf(0x1D, 0x76, 0x30, 0x00, (bytesPerRow and 0xFF).toByte(), ((bytesPerRow shr 8) and 0xFF).toByte(), (targetH and 0xFF).toByte(), ((targetH shr 8) and 0xFF).toByte()))
        for (y in 0 until targetH) {
            for (bx in 0 until bytesPerRow) {
                var slice = 0
                for (bit in 0 until 8) {
                    val pixel = scaled.getPixel(bx * 8 + bit, y)
                    val lum = (Color.red(pixel) * 0.299 + Color.green(pixel) * 0.587 + Color.blue(pixel) * 0.114)
                    if (lum < 135) slice = slice or (1 shl (7 - bit))
                }
                out.write(slice)
            }
        }
        return out.toByteArray()
    }

    private fun cmdInit() = byteArrayOf(0x1B, 0x40)
    private fun cmdAlign(align: Int) = byteArrayOf(0x1B, 0x61, align.toByte())
    private fun cmdBold(on: Boolean) = byteArrayOf(0x1B, 0x45, if (on) 1 else 0)
    private fun cmdFontSize(level: Int): ByteArray {
        return when (level) {
            0 -> byteArrayOf(0x1B, 0x4D, 0x01, 0x1D, 0x21, 0x00) // Font B condensed small
            2 -> byteArrayOf(0x1B, 0x4D, 0x00, 0x1D, 0x21, 0x01) // Double height readable large
            else -> byteArrayOf(0x1B, 0x4D, 0x00, 0x1D, 0x21, 0x00) // Standard Font A
        }
    }
    private fun cmdBarcode128(code: String): ByteArray {
        val clean = code.filter { it.code in 32..126 }.ifBlank { "TES1001" }
        val bytes = ("{B$clean").toByteArray(Charsets.US_ASCII)
        return byteArrayOf(0x1D, 0x68, 48, 0x1D, 0x77, 2, 0x1D, 0x6B, 73, bytes.size.toByte()) + bytes
    }
    private fun cmdCut() = byteArrayOf(0x1D, 0x56, 0x41, 0x10)
    private fun cmdOpenDrawer() = byteArrayOf(0x1B, 0x70, 0x00, 0x19, 0xFA.toByte())
    private fun divider(cols: Int) = "-".repeat(cols) + "\n"
    private fun twoCol(left: String, right: String, cols: Int): String {
        val cleanLeft = left.trimEnd()
        val cleanRight = right.trim()
        if (cleanLeft.length + cleanRight.length + 1 <= cols) {
            val space = (cols - cleanLeft.length - cleanRight.length).coerceAtLeast(1)
            return cleanLeft + " ".repeat(space) + cleanRight + "\n"
        }
        val rightPad = (cols - cleanRight.length).coerceAtLeast(1)
        return cleanLeft + "\n" + " ".repeat(rightPad) + cleanRight + "\n"
    }
    private fun fmtMoney(amount: Double, currency: String) = "$currency ${UnitConverter.roundMoney(amount)}"
    private fun formatDate(ts: Long) = SimpleDateFormat("dd-MM-yy HH:mm", Locale.getDefault()).format(Date(ts))
    private fun formatShortDate(ts: Long) = SimpleDateFormat("dd/MM", Locale.getDefault()).format(Date(ts))
    private fun formatWarrantyShort(ts: Long) = SimpleDateFormat("dd MMM yy", Locale.getDefault()).format(Date(ts))
    private fun formatWithPattern(ts: Long, pattern: String): String {
        return runCatching {
            SimpleDateFormat(pattern.ifBlank { "dd MMM yyyy • hh:mm a" }, Locale.getDefault()).format(Date(ts))
        }.getOrElse {
            formatDate(ts)
        }
    }
}
