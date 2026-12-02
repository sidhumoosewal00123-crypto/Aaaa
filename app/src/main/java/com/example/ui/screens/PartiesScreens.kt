package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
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
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun CustomersScreen(
    viewModel: StoreViewModel,
    profile: StoreProfileEntity,
    customers: List<CustomerEntity>,
    ledgerEntries: List<LedgerEntryEntity>
) {
    val context = LocalContext.current
    val currency = profile.currency
    var search by remember { mutableStateOf("") }
    var editingCustomer by remember { mutableStateOf<CustomerEntity?>(null) }
    var selectedCustomer by remember { mutableStateOf<CustomerEntity?>(null) }
    var collectingFor by remember { mutableStateOf<CustomerEntity?>(null) }

    val filtered = remember(customers, search) {
        val q = search.trim().lowercase()
        customers.filter { q.isEmpty() || it.name.lowercase().contains(q) || it.phone.contains(q) }
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = { editingCustomer = CustomerEntity(name = "") },
                containerColor = ElectricYellow,
                contentColor = NavyDeep,
                modifier = Modifier.testTag("add_customer_fab")
            ) {
                Icon(Icons.Default.PersonAdd, contentDescription = "Add Customer")
            }
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Search customers by name or phone...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(12.dp)
            )

            if (filtered.isEmpty()) {
                EmptyPlaceholderState("No Customers Yet", "Tap + to add a customer for credit sales, ledgers, and statements.", Icons.Default.People)
            } else {
                LazyColumn(contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(filtered, key = { it.id }) { c ->
                        Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(c.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        Text("${c.phone} ${if (c.city.isNotBlank()) "• ${c.city}" else ""}", style = MaterialTheme.typography.bodySmall, color = MutedBlueGrey)
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            UnitConverter.formatMoney(c.currentBalance, currency),
                                            style = MaterialTheme.typography.titleMedium,
                                            color = if (c.currentBalance > 0) WarningAmber else ProfitEmerald,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text("Outstanding", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedButton(onClick = { selectedCustomer = c }, modifier = Modifier.weight(1f)) {
                                        Text("Ledger")
                                    }
                                    Button(onClick = { collectingFor = c }, modifier = Modifier.weight(1f)) {
                                        Text("Collect")
                                    }
                                    IconButton(onClick = { editingCustomer = c }) {
                                        Icon(Icons.Default.Edit, contentDescription = "Edit Customer")
                                    }
                                }
                            }
                        }
                    }
                    item { Spacer(Modifier.height(72.dp)) }
                }
            }
        }
    }

    editingCustomer?.let { cust ->
        var name by remember { mutableStateOf(cust.name) }
        var phone by remember { mutableStateOf(cust.phone) }
        var whatsapp by remember { mutableStateOf(cust.whatsapp) }
        var address by remember { mutableStateOf(cust.address) }
        var city by remember { mutableStateOf(cust.city) }
        var opening by remember { mutableStateOf(if (cust.openingBalance == 0.0) "" else cust.openingBalance.toString()) }

        AlertDialog(
            onDismissRequest = { editingCustomer = null },
            title = { Text(if (cust.id == 0L) "Add Customer" else "Edit Customer") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Customer Name *") }, modifier = Modifier.testTag("cust_name_input"))
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone Number") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone))
                    OutlinedTextField(value = whatsapp, onValueChange = { whatsapp = it }, label = { Text("WhatsApp") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone))
                    OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Address") })
                    OutlinedTextField(value = city, onValueChange = { city = it }, label = { Text("City") })
                    if (cust.id == 0L) {
                        OutlinedTextField(value = opening, onValueChange = { opening = it }, label = { Text("Opening Receivable ($currency)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (name.isNotBlank()) {
                        viewModel.saveCustomer(cust.copy(name = name.trim(), phone = phone.trim(), whatsapp = whatsapp.trim(), address = address.trim(), city = city.trim(), openingBalance = opening.toDoubleOrNull() ?: 0.0))
                        editingCustomer = null
                    }
                }, modifier = Modifier.testTag("save_customer_btn")) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { editingCustomer = null }) { Text("Cancel") } }
        )
    }

    collectingFor?.let { cust ->
        var amount by remember { mutableStateOf("") }
        var method by remember { mutableStateOf("CASH") }
        var notes by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { collectingFor = null },
            title = { Text("Collect Payment: ${cust.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Current Balance: ${UnitConverter.formatMoney(cust.currentBalance, currency)}", color = WarningAmber)
                    OutlinedTextField(
                        value = amount,
                        onValueChange = { amount = it },
                        label = { Text("Amount Received ($currency)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.testTag("collect_amount_input")
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("CASH", "BANK", "WALLET").forEach { m ->
                            FilterChip(selected = method == m, onClick = { method = m }, label = { Text(m) })
                        }
                    }
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes") })
                }
            },
            confirmButton = {
                Button(onClick = {
                    val amt = amount.toDoubleOrNull() ?: 0.0
                    if (amt > 0) viewModel.collectCustomerPayment(cust.id, amt, method, notes)
                    collectingFor = null
                }, modifier = Modifier.testTag("confirm_collect_btn")) { Text("Record Receipt") }
            },
            dismissButton = { TextButton(onClick = { collectingFor = null }) { Text("Cancel") } }
        )
    }

    selectedCustomer?.let { cust ->
        val entries = remember(ledgerEntries, cust.id) {
            ledgerEntries.filter { it.partyType == "CUSTOMER" && it.partyId == cust.id }
        }
        AlertDialog(
            onDismissRequest = { selectedCustomer = null },
            title = { Text("Ledger: ${cust.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Outstanding: ${UnitConverter.formatMoney(cust.currentBalance, currency)}", fontWeight = FontWeight.Bold, color = WarningAmber)
                    LazyColumn(modifier = Modifier.heightIn(max = 280.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(entries, key = { it.id }) { e ->
                            Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.surface) {
                                Row(Modifier.fillMaxWidth().padding(8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Column(Modifier.weight(1f)) {
                                        Text("${e.entryType} (${e.referenceNumber})", style = MaterialTheme.typography.labelMedium)
                                        Text(SimpleDateFormat("dd/MM/yy", Locale.getDefault()).format(Date(e.date)), style = MaterialTheme.typography.labelSmall, color = MutedBlueGrey)
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        if (e.debit > 0) Text("+${UnitConverter.formatMoney(e.debit, currency)}", color = WarningAmber, style = MaterialTheme.typography.labelSmall)
                                        if (e.credit > 0) Text("-${UnitConverter.formatMoney(e.credit, currency)}", color = ProfitEmerald, style = MaterialTheme.typography.labelSmall)
                                        Text("Bal: ${UnitConverter.formatMoney(e.balanceAfter, currency)}", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = { viewModel.generateAndShareCustomerPdf(cust, uiContext = context) }) { Text("PDF Statement") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { viewModel.printCustomerLedgerThermal(cust) }) { Text("Print") }
                    TextButton(onClick = { viewModel.generateAndShareCustomerPdf(cust, viaWhatsApp = true, uiContext = context) }) { Text("WA") }
                    TextButton(onClick = { selectedCustomer = null }) { Text("Close") }
                }
            }
        )
    }
}

@Composable
fun SuppliersScreen(
    viewModel: StoreViewModel,
    profile: StoreProfileEntity,
    suppliers: List<SupplierEntity>,
    ledgerEntries: List<LedgerEntryEntity>
) {
    val context = LocalContext.current
    val currency = profile.currency
    var search by remember { mutableStateOf("") }
    var editingSupplier by remember { mutableStateOf<SupplierEntity?>(null) }
    var selectedSupplier by remember { mutableStateOf<SupplierEntity?>(null) }
    var payingSupplier by remember { mutableStateOf<SupplierEntity?>(null) }

    val filtered = remember(suppliers, search) {
        val q = search.trim().lowercase()
        suppliers.filter { q.isEmpty() || it.name.lowercase().contains(q) || it.company.lowercase().contains(q) }
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = { editingSupplier = SupplierEntity(name = "") },
                containerColor = ElectricYellow,
                contentColor = NavyDeep,
                modifier = Modifier.testTag("add_supplier_fab")
            ) {
                Icon(Icons.Default.AddBusiness, contentDescription = "Add Supplier")
            }
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Search suppliers...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(12.dp)
            )
            if (filtered.isEmpty()) {
                EmptyPlaceholderState("No Suppliers Yet", "Tap + to add electrical wholesalers and wire manufacturers.", Icons.Default.Storefront)
            } else {
                LazyColumn(contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(filtered, key = { it.id }) { s ->
                        Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(s.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        Text("${s.company} • ${s.phone}", style = MaterialTheme.typography.bodySmall, color = MutedBlueGrey)
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            UnitConverter.formatMoney(s.currentBalance, currency),
                                            style = MaterialTheme.typography.titleMedium,
                                            color = if (s.currentBalance > 0) LossCoral else ProfitEmerald,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text("Payable", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedButton(onClick = { selectedSupplier = s }, modifier = Modifier.weight(1f)) { Text("Ledger") }
                                    Button(onClick = { payingSupplier = s }, modifier = Modifier.weight(1f)) { Text("Pay") }
                                    IconButton(onClick = { editingSupplier = s }) { Icon(Icons.Default.Edit, contentDescription = "Edit") }
                                }
                            }
                        }
                    }
                    item { Spacer(Modifier.height(72.dp)) }
                }
            }
        }
    }

    editingSupplier?.let { sup ->
        var name by remember { mutableStateOf(sup.name) }
        var company by remember { mutableStateOf(sup.company) }
        var phone by remember { mutableStateOf(sup.phone) }
        var address by remember { mutableStateOf(sup.address) }
        var opening by remember { mutableStateOf(if (sup.openingBalance == 0.0) "" else sup.openingBalance.toString()) }

        AlertDialog(
            onDismissRequest = { editingSupplier = null },
            title = { Text(if (sup.id == 0L) "Add Supplier" else "Edit Supplier") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Supplier Name *") })
                    OutlinedTextField(value = company, onValueChange = { company = it }, label = { Text("Company / Brand") })
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone))
                    OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Address") })
                    if (sup.id == 0L) {
                        OutlinedTextField(value = opening, onValueChange = { opening = it }, label = { Text("Opening Payable ($currency)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (name.isNotBlank()) {
                        viewModel.saveSupplier(sup.copy(name = name.trim(), company = company.trim(), phone = phone.trim(), address = address.trim(), openingBalance = opening.toDoubleOrNull() ?: 0.0))
                        editingSupplier = null
                    }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { editingSupplier = null }) { Text("Cancel") } }
        )
    }

    payingSupplier?.let { sup ->
        var amount by remember { mutableStateOf("") }
        var method by remember { mutableStateOf("CASH") }
        var notes by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { payingSupplier = null },
            title = { Text("Pay Supplier: ${sup.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Remaining Payable: ${UnitConverter.formatMoney(sup.currentBalance, currency)}", color = LossCoral)
                    OutlinedTextField(value = amount, onValueChange = { amount = it }, label = { Text("Amount Paid ($currency)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("CASH", "BANK", "WALLET").forEach { m ->
                            FilterChip(selected = method == m, onClick = { method = m }, label = { Text(m) })
                        }
                    }
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes") })
                }
            },
            confirmButton = {
                Button(onClick = {
                    val amt = amount.toDoubleOrNull() ?: 0.0
                    if (amt > 0) viewModel.paySupplier(sup.id, amt, method, notes)
                    payingSupplier = null
                }) { Text("Confirm Payment") }
            },
            dismissButton = { TextButton(onClick = { payingSupplier = null }) { Text("Cancel") } }
        )
    }

    selectedSupplier?.let { sup ->
        val entries = remember(ledgerEntries, sup.id) {
            ledgerEntries.filter { it.partyType == "SUPPLIER" && it.partyId == sup.id }
        }
        AlertDialog(
            onDismissRequest = { selectedSupplier = null },
            title = { Text("Supplier Ledger: ${sup.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Payable: ${UnitConverter.formatMoney(sup.currentBalance, currency)}", fontWeight = FontWeight.Bold, color = LossCoral)
                    LazyColumn(modifier = Modifier.heightIn(max = 280.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(entries, key = { it.id }) { e ->
                            Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.surface) {
                                Row(Modifier.fillMaxWidth().padding(8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Column(Modifier.weight(1f)) {
                                        Text("${e.entryType} (${e.referenceNumber})", style = MaterialTheme.typography.labelMedium)
                                        Text(SimpleDateFormat("dd/MM/yy", Locale.getDefault()).format(Date(e.date)), style = MaterialTheme.typography.labelSmall, color = MutedBlueGrey)
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        if (e.credit > 0) Text("+${UnitConverter.formatMoney(e.credit, currency)}", color = LossCoral, style = MaterialTheme.typography.labelSmall)
                                        if (e.debit > 0) Text("-${UnitConverter.formatMoney(e.debit, currency)}", color = ProfitEmerald, style = MaterialTheme.typography.labelSmall)
                                        Text("Bal: ${UnitConverter.formatMoney(e.balanceAfter, currency)}", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { Button(onClick = { viewModel.generateAndShareSupplierPdf(sup, uiContext = context) }) { Text("PDF Statement") } },
            dismissButton = { TextButton(onClick = { selectedSupplier = null }) { Text("Close") } }
        )
    }
}
