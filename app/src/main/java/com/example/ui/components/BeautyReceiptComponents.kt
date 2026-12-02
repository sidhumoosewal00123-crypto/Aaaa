package com.example.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.SaleInvoiceEntity
import com.example.data.local.SaleItemEntity
import com.example.data.local.StoreProfileEntity
import com.example.domain.UnitConverter
import com.example.ui.theme.*
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val KaryanaEmerald = Color(0xFF0A5C36)
private val KaryanaSurfaceBg = Color(0xFFEEF3EF)
private val KaryanaWarmCream = Color(0xFFFFF4DC)
private val KaryanaInkDark = Color(0xFF0F172A)
private val KaryanaInkMuted = Color(0xFF475569)
private val KaryanaDivider = Color(0xFFD5DDD8)

fun addMonthsToTimestamp(baseMillis: Long, months: Int): Long {
    val cal = Calendar.getInstance().apply {
        timeInMillis = baseMillis
        add(Calendar.MONTH, months.coerceAtLeast(0))
    }
    return cal.timeInMillis
}

fun formatReceiptTimestamp(ts: Long, pattern: String): String {
    return runCatching {
        SimpleDateFormat(pattern.ifBlank { "dd MMM yyyy • hh:mm a" }, Locale.getDefault()).format(Date(ts))
    }.getOrElse {
        SimpleDateFormat("dd MMM yyyy • hh:mm a", Locale.getDefault()).format(Date(ts))
    }
}

fun formatShortWarrantyDate(ts: Long): String {
    return SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(ts))
}

@Composable
fun KaryanaPaperReceiptCard(
    profile: StoreProfileEntity,
    invoice: SaleInvoiceEntity,
    items: List<SaleItemEntity>,
    modifier: Modifier = Modifier
) {
    val currency = profile.currency.ifBlank { "PKR" }
    val scaleFactor = when (profile.printerFontSize) {
        0 -> 0.88f
        2 -> 1.12f
        else -> 1.0f
    }
    val headerAlignment = when (profile.printerAlignment) {
        "LEFT" -> Alignment.Start
        "RIGHT" -> Alignment.End
        else -> Alignment.CenterHorizontally
    }
    val headerTextAlign = when (profile.printerAlignment) {
        "LEFT" -> TextAlign.Start
        "RIGHT" -> TextAlign.End
        else -> TextAlign.Center
    }
    val fileExists = remember(profile.logoPath) {
        profile.logoPath.isNotBlank() && File(profile.logoPath).exists()
    }

    Surface(
        color = Color.White,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, KaryanaDivider),
        shadowElevation = 2.dp,
        modifier = modifier
            .widthIn(max = if (profile.printerWidthMm >= 80) 380.dp else 305.dp)
            .fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            // Centered Brand Emblem Logo + Store Header
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = headerAlignment,
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                if (profile.printerShowLogo) {
                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .clip(CircleShape)
                            .border(1.5.dp, KaryanaEmerald, CircleShape)
                            .background(Color(0xFF071832)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (fileExists) {
                            AsyncImage(
                                model = File(profile.logoPath),
                                contentDescription = "Store Logo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Image(
                                painter = painterResource(id = R.drawable.ic_electric_store_icon),
                                contentDescription = "Store Logo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                }

                Text(
                    text = profile.storeName.ifBlank { "TASAWAR ELECTRIC STORE" },
                    color = KaryanaInkDark,
                    fontSize = (16 * scaleFactor).sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = headerTextAlign
                )

                if (profile.printerShowHeader && profile.invoiceHeader.isNotBlank()) {
                    Text(
                        text = profile.invoiceHeader,
                        color = KaryanaInkMuted,
                        fontSize = (11.5f * scaleFactor).sp,
                        textAlign = headerTextAlign
                    )
                }

                if (profile.printerShowAddress && (profile.address.isNotBlank() || profile.city.isNotBlank())) {
                    val fullAddress = listOf(profile.address, profile.city)
                        .filter { it.isNotBlank() }
                        .joinToString(", ")
                    Text(
                        text = fullAddress,
                        color = KaryanaInkMuted,
                        fontSize = (11.5f * scaleFactor).sp,
                        textAlign = headerTextAlign
                    )
                }

                if (profile.printerShowOwnerPhone && profile.phone.isNotBlank()) {
                    Text(
                        text = "Tel: ${profile.phone}",
                        color = KaryanaInkMuted,
                        fontSize = (11.5f * scaleFactor).sp,
                        textAlign = headerTextAlign
                    )
                }
            }

            Spacer(Modifier.height(4.dp))
            HorizontalDivider(thickness = 1.dp, color = Color(0xFFCBD5E1))
            Spacer(Modifier.height(2.dp))

            // Bill # & Payment Mode Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Bill #: ${invoice.invoiceNumber}",
                    color = KaryanaInkDark,
                    fontSize = (12.5f * scaleFactor).sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = invoice.paymentMode,
                    color = KaryanaInkDark,
                    fontSize = (12.5f * scaleFactor).sp,
                    fontWeight = FontWeight.Bold
                )
            }

            // Key-Value Meta Rows (Date, Customer, Phone, Seller, Owner, Warranty)
            if (profile.printerShowDateTime) {
                ReceiptMetaRow(
                    label = "Date:",
                    value = formatReceiptTimestamp(invoice.saleDate, profile.printerDateTimeFormat),
                    scaleFactor = scaleFactor
                )
            }
            if (profile.printerShowCustomerName) {
                ReceiptMetaRow(
                    label = "Customer:",
                    value = invoice.customerName.ifBlank { "Walk-in Customer" },
                    scaleFactor = scaleFactor,
                    boldValue = true
                )
                if (invoice.customerPhone.isNotBlank()) {
                    ReceiptMetaRow(
                        label = "Phone:",
                        value = invoice.customerPhone,
                        scaleFactor = scaleFactor
                    )
                }
            }
            if (profile.printerShowSellerName) {
                val seller = invoice.createdBy.ifBlank { profile.adminName.ifBlank { "Admin" } }
                ReceiptMetaRow(
                    label = "Seller:",
                    value = seller,
                    scaleFactor = scaleFactor
                )
            }
            if (profile.printerShowOwnerPhone && profile.ownerName.isNotBlank()) {
                ReceiptMetaRow(
                    label = "Owner:",
                    value = profile.ownerName,
                    scaleFactor = scaleFactor
                )
            }
            if (profile.printerShowWarranty) {
                val warLabel = if (invoice.hasWarranty) {
                    val exp = invoice.warrantyExpiryDate?.let { formatShortWarrantyDate(it) }
                    when {
                        exp != null && invoice.warrantyMonths > 0 -> "YES • ${invoice.warrantyMonths}M (Till $exp)"
                        exp != null -> "YES (Till $exp)"
                        invoice.warrantyMonths > 0 -> "YES (${invoice.warrantyMonths} Months)"
                        else -> "YES (Covered)"
                    }
                } else {
                    "NO Warranty"
                }
                ReceiptMetaRow(
                    label = "Warranty:",
                    value = warLabel,
                    scaleFactor = scaleFactor,
                    valueColor = if (invoice.hasWarranty) KaryanaEmerald else KaryanaInkMuted,
                    boldValue = invoice.hasWarranty
                )
            }

            Spacer(Modifier.height(2.dp))
            HorizontalDivider(thickness = 1.2.dp, color = KaryanaInkDark)

            // Item | Total Table Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Item",
                    color = KaryanaInkDark,
                    fontSize = (12.5f * scaleFactor).sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Total",
                    color = KaryanaInkDark,
                    fontSize = (12.5f * scaleFactor).sp,
                    fontWeight = FontWeight.Bold
                )
            }
            HorizontalDivider(thickness = 1.dp, color = Color(0xFF94A3B8))

            // Line Items
            items.forEach { item ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp),
                    verticalArrangement = Arrangement.spacedBy(1.dp)
                ) {
                    val itemTitle = if (profile.printerShowItemSku && item.sku.isNotBlank()) {
                        "${item.productName} (${item.sku})"
                    } else {
                        item.productName
                    }
                    Text(
                        text = itemTitle,
                        color = KaryanaInkDark,
                        fontSize = (12.5f * scaleFactor).sp,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "  ${UnitConverter.formatQuantity(item.quantitySold)} ${item.unitUsed} x ${UnitConverter.formatMoney(item.unitPrice, currency)}",
                            color = KaryanaInkMuted,
                            fontSize = (11.5f * scaleFactor).sp
                        )
                        Text(
                            text = UnitConverter.formatMoney(item.lineTotal, currency),
                            color = KaryanaInkDark,
                            fontSize = (12.5f * scaleFactor).sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            HorizontalDivider(thickness = 1.dp, color = Color(0xFF94A3B8))

            // Totals Section
            ReceiptMetaRow(
                label = "Subtotal:",
                value = UnitConverter.formatMoney(invoice.subtotal, currency),
                scaleFactor = scaleFactor
            )
            if (invoice.discountAmount > 0.0) {
                ReceiptMetaRow(
                    label = "Discount:",
                    value = "-${UnitConverter.formatMoney(invoice.discountAmount, currency)}",
                    scaleFactor = scaleFactor
                )
            }
            if (invoice.additionalCharges > 0.0) {
                ReceiptMetaRow(
                    label = "Extra Charges:",
                    value = UnitConverter.formatMoney(invoice.additionalCharges, currency),
                    scaleFactor = scaleFactor
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "GRAND TOTAL:",
                    color = KaryanaInkDark,
                    fontSize = (14.5f * scaleFactor).sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = UnitConverter.formatMoney(invoice.netTotal, currency),
                    color = KaryanaInkDark,
                    fontSize = (14.5f * scaleFactor).sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
            ReceiptMetaRow(
                label = "Paid / Received:",
                value = UnitConverter.formatMoney(invoice.paidAmount, currency),
                scaleFactor = scaleFactor
            )
            if (invoice.remainingBalance > 0.0) {
                ReceiptMetaRow(
                    label = "Balance Due:",
                    value = UnitConverter.formatMoney(invoice.remainingBalance, currency),
                    scaleFactor = scaleFactor,
                    valueColor = Color(0xFFB45309),
                    boldValue = true
                )
            }

            HorizontalDivider(thickness = 1.2.dp, color = KaryanaInkDark)

            if (profile.printerShowWarranty && invoice.hasWarranty && invoice.warrantyTerms.isNotBlank()) {
                Surface(
                    color = Color(0xFFECFDF5),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Warranty Note: ${invoice.warrantyTerms}",
                        color = KaryanaEmerald,
                        fontSize = (10.5f * scaleFactor).sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                    )
                }
            }

            if (profile.printerShowFooter && profile.invoiceFooter.isNotBlank()) {
                Text(
                    text = profile.invoiceFooter,
                    color = KaryanaInkMuted,
                    fontSize = (11 * scaleFactor).sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp)
                )
            }

            if (profile.printerShowBarcode) {
                Spacer(Modifier.height(4.dp))
                VisualBarcodeCard(
                    code = invoice.invoiceNumber,
                    modifier = Modifier
                        .fillMaxWidth(0.84f)
                        .align(Alignment.CenterHorizontally)
                )
            }
        }
    }
}

@Composable
private fun ReceiptMetaRow(
    label: String,
    value: String,
    scaleFactor: Float,
    valueColor: Color = KaryanaInkDark,
    boldValue: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            color = KaryanaInkMuted,
            fontSize = (11.5f * scaleFactor).sp,
            modifier = Modifier.padding(end = 8.dp)
        )
        Text(
            text = value,
            color = valueColor,
            fontSize = (11.5f * scaleFactor).sp,
            fontWeight = if (boldValue) FontWeight.Bold else FontWeight.Medium,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BillCustomerDateWarrantyEditor(
    customerName: String,
    onCustomerNameChange: (String) -> Unit,
    customerPhone: String,
    onCustomerPhoneChange: (String) -> Unit,
    sellerName: String?,
    onSellerNameChange: ((String) -> Unit)?,
    billDateMillis: Long,
    onBillDateMillisChange: (Long) -> Unit,
    dateTimeFormat: String,
    hasWarranty: Boolean,
    onHasWarrantyChange: (Boolean) -> Unit,
    warrantyMonths: Int,
    onWarrantyMonthsChange: (Int) -> Unit,
    warrantyExpiryMillis: Long?,
    onWarrantyExpiryMillisChange: (Long?) -> Unit,
    warrantyTerms: String,
    onWarrantyTermsChange: (String) -> Unit
) {
    var showBillDatePicker by remember { mutableStateOf(false) }
    var showBillTimePicker by remember { mutableStateOf(false) }
    var showWarrantyExpiryPicker by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Customer Name & Phone (Editable anytime for walk-in or saved customer!)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = customerName,
                onValueChange = onCustomerNameChange,
                label = { Text("Customer Name") },
                leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.weight(1.2f).testTag("bill_customer_name_input")
            )
            OutlinedTextField(
                value = customerPhone,
                onValueChange = onCustomerPhoneChange,
                label = { Text("Phone") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("bill_customer_phone_input")
            )
        }

        if (sellerName != null && onSellerNameChange != null) {
            OutlinedTextField(
                value = sellerName,
                onValueChange = onSellerNameChange,
                label = { Text("Seller / Admin Name") },
                leadingIcon = { Icon(Icons.Default.Badge, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("bill_seller_name_input")
            )
        }

        // Date & Time Selector Row
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Bill Date & Time", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                Text(
                    formatReceiptTimestamp(billDateMillis, dateTimeFormat),
                    style = MaterialTheme.typography.bodySmall,
                    color = ElectricYellow
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { showBillDatePicker = true },
                        modifier = Modifier.weight(1f).testTag("bill_pick_date_btn")
                    ) {
                        Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Change Date", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { showBillTimePicker = true },
                        modifier = Modifier.weight(1f).testTag("bill_pick_time_btn")
                    ) {
                        Icon(Icons.Default.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Change Time", maxLines = 1)
                    }
                }
            }
        }

        // Warranty / Guarantee NO or YES Selector with Animation
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            border = BorderStroke(
                1.dp,
                if (hasWarranty) ProfitEmerald.copy(alpha = 0.65f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(
                            Icons.Default.VerifiedUser,
                            contentDescription = null,
                            tint = if (hasWarranty) ProfitEmerald else MutedBlueGrey,
                            modifier = Modifier.size(20.dp)
                        )
                        Column {
                            Text("Product Warranty / Guarantee", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                if (hasWarranty) "Warranty Active on Bill" else "No Warranty Selected",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (hasWarranty) ProfitEmerald else MutedBlueGrey
                            )
                        }
                    }
                }

                // Segmented NO / YES Buttons
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    FilterChip(
                        selected = !hasWarranty,
                        onClick = { onHasWarrantyChange(false) },
                        leadingIcon = { Icon(Icons.Default.Cancel, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("NO Warranty", fontWeight = FontWeight.Bold) },
                        modifier = Modifier.weight(1f).testTag("warranty_no_btn")
                    )
                    FilterChip(
                        selected = hasWarranty,
                        onClick = {
                            onHasWarrantyChange(true)
                            if (warrantyExpiryMillis == null) {
                                val m = warrantyMonths.takeIf { it > 0 } ?: 12
                                onWarrantyMonthsChange(m)
                                onWarrantyExpiryMillisChange(addMonthsToTimestamp(billDateMillis, m))
                            }
                        },
                        leadingIcon = { Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("YES Warranty", fontWeight = FontWeight.Bold) },
                        modifier = Modifier.weight(1f).testTag("warranty_yes_btn")
                    )
                }

                AnimatedVisibility(
                    visible = hasWarranty,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Warranty Duration:", style = MaterialTheme.typography.labelMedium)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(listOf(3 to "3M", 6 to "6M", 12 to "1 Year", 24 to "2 Years", 36 to "3 Years")) { (months, label) ->
                                FilterChip(
                                    selected = warrantyMonths == months,
                                    onClick = {
                                        onWarrantyMonthsChange(months)
                                        onWarrantyExpiryMillisChange(addMonthsToTimestamp(billDateMillis, months))
                                    },
                                    label = { Text(label) }
                                )
                            }
                        }

                        val expiryDisplay = warrantyExpiryMillis?.let { formatShortWarrantyDate(it) } ?: "Select Expiry Date"
                        OutlinedButton(
                            onClick = { showWarrantyExpiryPicker = true },
                            modifier = Modifier.fillMaxWidth().testTag("warranty_expiry_date_btn")
                        ) {
                            Icon(Icons.Default.EventAvailable, contentDescription = null, tint = ProfitEmerald)
                            Spacer(Modifier.width(8.dp))
                            Text("Valid Until: $expiryDisplay", fontWeight = FontWeight.Bold)
                        }

                        OutlinedTextField(
                            value = warrantyTerms,
                            onValueChange = onWarrantyTermsChange,
                            label = { Text("Warranty / Guarantee Terms") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }

    if (showBillDatePicker) {
        val state = rememberDatePickerState(initialSelectedDateMillis = billDateMillis)
        DatePickerDialog(
            onDismissRequest = { showBillDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        state.selectedDateMillis?.let { pickedUtc ->
                            val oldCal = Calendar.getInstance().apply { timeInMillis = billDateMillis }
                            val newCal = Calendar.getInstance().apply { timeInMillis = pickedUtc }
                            newCal.set(Calendar.HOUR_OF_DAY, oldCal.get(Calendar.HOUR_OF_DAY))
                            newCal.set(Calendar.MINUTE, oldCal.get(Calendar.MINUTE))
                            onBillDateMillisChange(newCal.timeInMillis)
                        }
                        showBillDatePicker = false
                    }
                ) { Text("Set Date") }
            },
            dismissButton = {
                TextButton(onClick = { showBillDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = state)
        }
    }

    if (showBillTimePicker) {
        val cal = remember(billDateMillis) { Calendar.getInstance().apply { timeInMillis = billDateMillis } }
        val timeState = rememberTimePickerState(
            initialHour = cal.get(Calendar.HOUR_OF_DAY),
            initialMinute = cal.get(Calendar.MINUTE),
            is24Hour = false
        )
        AlertDialog(
            onDismissRequest = { showBillTimePicker = false },
            title = { Text("Select Bill Time") },
            text = {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    TimePicker(state = timeState)
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val updatedCal = Calendar.getInstance().apply {
                            timeInMillis = billDateMillis
                            set(Calendar.HOUR_OF_DAY, timeState.hour)
                            set(Calendar.MINUTE, timeState.minute)
                        }
                        onBillDateMillisChange(updatedCal.timeInMillis)
                        showBillTimePicker = false
                    }
                ) { Text("Set Time") }
            },
            dismissButton = {
                TextButton(onClick = { showBillTimePicker = false }) { Text("Cancel") }
            }
        )
    }

    if (showWarrantyExpiryPicker) {
        val initMillis = warrantyExpiryMillis ?: addMonthsToTimestamp(billDateMillis, warrantyMonths.coerceAtLeast(12))
        val state = rememberDatePickerState(initialSelectedDateMillis = initMillis)
        DatePickerDialog(
            onDismissRequest = { showWarrantyExpiryPicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        state.selectedDateMillis?.let { onWarrantyExpiryMillisChange(it) }
                        showWarrantyExpiryPicker = false
                    }
                ) { Text("Set Expiry") }
            },
            dismissButton = {
                TextButton(onClick = { showWarrantyExpiryPicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = state)
        }
    }
}

@Composable
fun BeautyReceiptModalDialog(
    profile: StoreProfileEntity,
    invoice: SaleInvoiceEntity,
    items: List<SaleItemEntity>,
    onUpdateInvoiceDetails: (SaleInvoiceEntity) -> Unit,
    onPrintBill: (SaleInvoiceEntity) -> Unit,
    onSystemPrint: (SaleInvoiceEntity) -> Unit,
    onSavePdfUri: (SaleInvoiceEntity, android.net.Uri) -> Unit,
    onShareWhatsAppImage: (SaleInvoiceEntity) -> Unit = {},
    onShareWhatsAppPdf: (SaleInvoiceEntity) -> Unit,
    onShareWhatsAppText: (SaleInvoiceEntity) -> Unit,
    onShareGenericPdf: (SaleInvoiceEntity) -> Unit,
    onNewBill: () -> Unit,
    onDismiss: () -> Unit
) {
    var showInlineEditor by remember { mutableStateOf(false) }
    var showShareSheet by remember { mutableStateOf(false) }

    var editCustomerName by remember(invoice) { mutableStateOf(invoice.customerName) }
    var editCustomerPhone by remember(invoice) { mutableStateOf(invoice.customerPhone) }
    var editSellerName by remember(invoice) {
        mutableStateOf(invoice.createdBy.ifBlank { profile.adminName.ifBlank { "Owner" } })
    }
    var editSaleDate by remember(invoice) { mutableStateOf(invoice.saleDate) }
    var editHasWarranty by remember(invoice) { mutableStateOf(invoice.hasWarranty) }
    var editWarrantyMonths by remember(invoice) {
        mutableStateOf(if (invoice.warrantyMonths > 0) invoice.warrantyMonths else profile.defaultWarrantyMonths.coerceAtLeast(12))
    }
    var editWarrantyExpiry by remember(invoice) { mutableStateOf(invoice.warrantyExpiryDate) }
    var editWarrantyTerms by remember(invoice) {
        mutableStateOf(invoice.warrantyTerms.ifBlank { profile.defaultWarrantyNote })
    }

    val livePreviewInvoice = remember(
        invoice,
        editCustomerName,
        editCustomerPhone,
        editSellerName,
        editSaleDate,
        editHasWarranty,
        editWarrantyMonths,
        editWarrantyExpiry,
        editWarrantyTerms
    ) {
        invoice.copy(
            customerName = editCustomerName.ifBlank { "Walk-in Customer" },
            customerPhone = editCustomerPhone,
            createdBy = editSellerName.ifBlank { "Owner" },
            saleDate = editSaleDate,
            hasWarranty = editHasWarranty,
            warrantyMonths = if (editHasWarranty) editWarrantyMonths else 0,
            warrantyExpiryDate = if (editHasWarranty) editWarrantyExpiry else null,
            warrantyTerms = if (editHasWarranty) editWarrantyTerms else ""
        )
    }

    val savePdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        uri?.let { onSavePdfUri(livePreviewInvoice, it) }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = KaryanaSurfaceBg,
            border = BorderStroke(1.dp, Color(0xFFCBD5CE)),
            tonalElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .widthIn(max = 520.dp)
                .heightIn(max = 760.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Top Header Bar matching Karyana Store Pro Modal
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = livePreviewInvoice.invoiceNumber,
                            color = KaryanaEmerald,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${livePreviewInvoice.customerName} • ${profile.printerWidthMm}mm Thermal • ${profile.printerCopies}x",
                            color = KaryanaInkMuted,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(
                            onClick = { showInlineEditor = !showInlineEditor },
                            modifier = Modifier.testTag("receipt_edit_toggle_btn")
                        ) {
                            Icon(
                                imageVector = if (showInlineEditor) Icons.Default.Check else Icons.Default.Edit,
                                contentDescription = "Edit Customer, Date & Warranty",
                                tint = KaryanaEmerald
                            )
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("receipt_close_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Close Receipt",
                                tint = KaryanaInkDark
                            )
                        }
                    }
                }

                // Scrollable Body: Optional Live Inline Editor + Crisp White Paper Receipt Card
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    AnimatedVisibility(
                        visible = showInlineEditor,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically()
                    ) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = NavyCard,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    "Adjust Customer, Date/Time & Warranty",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = ElectricYellow,
                                    fontWeight = FontWeight.Bold
                                )
                                BillCustomerDateWarrantyEditor(
                                    customerName = editCustomerName,
                                    onCustomerNameChange = { editCustomerName = it },
                                    customerPhone = editCustomerPhone,
                                    onCustomerPhoneChange = { editCustomerPhone = it },
                                    sellerName = editSellerName,
                                    onSellerNameChange = { editSellerName = it },
                                    billDateMillis = editSaleDate,
                                    onBillDateMillisChange = { editSaleDate = it },
                                    dateTimeFormat = profile.printerDateTimeFormat,
                                    hasWarranty = editHasWarranty,
                                    onHasWarrantyChange = { editHasWarranty = it },
                                    warrantyMonths = editWarrantyMonths,
                                    onWarrantyMonthsChange = { editWarrantyMonths = it },
                                    warrantyExpiryMillis = editWarrantyExpiry,
                                    onWarrantyExpiryMillisChange = { editWarrantyExpiry = it },
                                    warrantyTerms = editWarrantyTerms,
                                    onWarrantyTermsChange = { editWarrantyTerms = it }
                                )
                                Button(
                                    onClick = {
                                        onUpdateInvoiceDetails(livePreviewInvoice)
                                        showInlineEditor = false
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = ElectricYellow, contentColor = NavyDeep),
                                    modifier = Modifier.fillMaxWidth().testTag("receipt_save_edits_btn")
                                ) {
                                    Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Apply & Save Bill Changes", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    KaryanaPaperReceiptCard(
                        profile = profile,
                        invoice = livePreviewInvoice,
                        items = items
                    )
                }

                // 2x2 Action Buttons matching Screenshot 2
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                if (livePreviewInvoice != invoice) onUpdateInvoiceDetails(livePreviewInvoice)
                                onPrintBill(livePreviewInvoice)
                            },
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = KaryanaEmerald, contentColor = Color.White),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("receipt_print_bill_btn")
                        ) {
                            Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Print Bill", fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = {
                                if (livePreviewInvoice != invoice) onUpdateInvoiceDetails(livePreviewInvoice)
                                savePdfLauncher.launch("Invoice_${livePreviewInvoice.invoiceNumber}.pdf")
                            },
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, Color(0xFFD0D8D3)),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = Color.White,
                                contentColor = KaryanaEmerald
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("receipt_save_pdf_btn")
                        ) {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Save PDF", fontWeight = FontWeight.SemiBold, maxLines = 1)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                if (livePreviewInvoice != invoice) onUpdateInvoiceDetails(livePreviewInvoice)
                                showShareSheet = true
                            },
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, Color(0xFFD0D8D3)),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = Color.White,
                                contentColor = KaryanaEmerald
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("receipt_share_bill_btn")
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Share Bill", fontWeight = FontWeight.SemiBold, maxLines = 1)
                        }
                        Button(
                            onClick = onNewBill,
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = KaryanaWarmCream,
                                contentColor = Color(0xFF451A03)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("receipt_new_bill_btn")
                        ) {
                            Icon(Icons.Default.AddCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("New Bill", fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }
                }
            }
        }
    }

    if (showShareSheet) {
        AlertDialog(
            onDismissRequest = { showShareSheet = false },
            icon = { Icon(Icons.Default.Share, contentDescription = null, tint = ProfitEmerald) },
            title = { Text("Share or System Print") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { showShareSheet = false; onShareWhatsAppImage(livePreviewInvoice) },
                        colors = ButtonDefaults.buttonColors(containerColor = KaryanaEmerald, contentColor = Color.White),
                        modifier = Modifier.fillMaxWidth().testTag("share_whatsapp_img_btn")
                    ) {
                        Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("WhatsApp White Bill (Image)", fontWeight = FontWeight.Bold)
                    }
                    FilledTonalButton(
                        onClick = { showShareSheet = false; onShareWhatsAppPdf(livePreviewInvoice) },
                        modifier = Modifier.fillMaxWidth().testTag("share_whatsapp_pdf_btn")
                    ) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("WhatsApp Share PDF (White Bill)", fontWeight = FontWeight.Bold)
                    }
                    FilledTonalButton(
                        onClick = { showShareSheet = false; onShareWhatsAppText(livePreviewInvoice) },
                        modifier = Modifier.fillMaxWidth().testTag("share_whatsapp_text_btn")
                    ) {
                        Icon(Icons.Default.Sms, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("WhatsApp Text Bill")
                    }
                    OutlinedButton(
                        onClick = { showShareSheet = false; onShareGenericPdf(livePreviewInvoice) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Share PDF (Any App)")
                    }
                    OutlinedButton(
                        onClick = { showShareSheet = false; onSystemPrint(livePreviewInvoice) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.LocalPrintshop, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("System Print (A4 / Wi-Fi / USB)")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showShareSheet = false }) { Text("Close") }
            }
        )
    }
}
