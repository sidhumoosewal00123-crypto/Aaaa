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
import com.example.domain.AccountingCalculator
import com.example.domain.UnitConverter
import com.example.ui.StoreViewModel
import com.example.ui.components.EmptyPlaceholderState
import com.example.ui.components.MetricKpiCard
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ExpensesScreen(
    viewModel: StoreViewModel,
    profile: StoreProfileEntity,
    expenses: List<ExpenseEntity>
) {
    val context = LocalContext.current
    val currency = profile.currency
    val defaultCategories = listOf(
        "Shop Rent", "Electricity Bill", "Employee Salary",
        "Transport", "Maintenance", "Internet", "Other"
    )
    var showAddDialog by remember { mutableStateOf(false) }
    var deleteConfirm by remember { mutableStateOf<ExpenseEntity?>(null) }

    val monthStart = remember { AccountingCalculator.startOfMonth() }
    val monthTotal = remember(expenses) { expenses.filter { it.date >= monthStart }.sumOf { it.amount } }
    val categoryTotals = remember(expenses) {
        expenses.filter { it.date >= monthStart }.groupBy { it.category }.mapValues { (_, list) -> list.sumOf { it.amount } }
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                containerColor = ElectricYellow,
                contentColor = NavyDeep,
                modifier = Modifier.testTag("add_expense_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add Expense")
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    MetricKpiCard("Monthly Expenses", UnitConverter.formatMoney(monthTotal, currency), Icons.Default.MoneyOff, LossCoral, modifier = Modifier.weight(1f))
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("Export Report", style = MaterialTheme.typography.labelLarge)
                            Button(onClick = { viewModel.shareExpensesPdf(uiContext = context) }) {
                                Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Expense PDF")
                            }
                        }
                    }
                }
            }

            if (categoryTotals.isNotEmpty()) {
                item {
                    Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("This Month by Category", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            categoryTotals.forEach { (cat, sum) ->
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(cat, style = MaterialTheme.typography.bodyMedium)
                                    Text(UnitConverter.formatMoney(sum, currency), style = MaterialTheme.typography.labelLarge, color = LossCoral)
                                }
                            }
                        }
                    }
                }
            }

            if (expenses.isEmpty()) {
                item {
                    EmptyPlaceholderState("No Expenses Recorded", "Tap + to record shop rent, electricity bills, salaries, transport, or custom expenses.", Icons.Default.Receipt)
                }
            } else {
                items(expenses, key = { it.id }) { exp ->
                    Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(exp.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text("${exp.category} • ${exp.paymentMethod}", style = MaterialTheme.typography.bodySmall, color = InfoCyan)
                                Text(SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(exp.date)), style = MaterialTheme.typography.labelSmall, color = MutedBlueGrey)
                            }
                            Text(UnitConverter.formatMoney(exp.amount, currency), style = MaterialTheme.typography.titleSmall, color = LossCoral, fontWeight = FontWeight.Bold)
                            IconButton(onClick = { deleteConfirm = exp }) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = "Delete Expense", tint = LossCoral)
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(72.dp)) }
        }
    }

    if (showAddDialog) {
        var selectedCat by remember { mutableStateOf(defaultCategories.first()) }
        var customCat by remember { mutableStateOf("") }
        var title by remember { mutableStateOf("") }
        var amount by remember { mutableStateOf("") }
        var method by remember { mutableStateOf("CASH") }
        var notes by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Record Shop Expense") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(defaultCategories) { c ->
                            FilterChip(selected = selectedCat == c && customCat.isBlank(), onClick = { selectedCat = c; customCat = "" }, label = { Text(c) })
                        }
                    }
                    OutlinedTextField(value = customCat, onValueChange = { customCat = it }, label = { Text("Or Custom Category") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Expense Title *") }, modifier = Modifier.fillMaxWidth().testTag("exp_title_input"))
                    OutlinedTextField(value = amount, onValueChange = { amount = it }, label = { Text("Amount ($currency) *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth().testTag("exp_amount_input"))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("CASH", "BANK", "WALLET").forEach { m ->
                            FilterChip(selected = method == m, onClick = { method = m }, label = { Text(m) })
                        }
                    }
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes") }, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(onClick = {
                    val cat = customCat.trim().ifBlank { selectedCat }
                    val amt = amount.toDoubleOrNull() ?: 0.0
                    if (amt > 0.0) {
                        viewModel.recordExpense(cat, title.trim().ifBlank { cat }, amt, method, notes)
                        showAddDialog = false
                    }
                }, modifier = Modifier.testTag("save_expense_btn")) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAddDialog = false }) { Text("Cancel") } }
        )
    }

    deleteConfirm?.let { exp ->
        AlertDialog(
            onDismissRequest = { deleteConfirm = null },
            title = { Text("Delete Expense?") },
            text = { Text("Remove '${exp.title}' (${UnitConverter.formatMoney(exp.amount, currency)})?") },
            confirmButton = {
                Button(onClick = { viewModel.deleteExpense(exp); deleteConfirm = null }, colors = ButtonDefaults.buttonColors(containerColor = LossCoral)) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { deleteConfirm = null }) { Text("Cancel") } }
        )
    }
}

@Composable
fun AccountsScreen(
    viewModel: StoreViewModel,
    profile: StoreProfileEntity,
    accounts: List<CashBankAccountEntity>,
    transactions: List<CashBankTransactionEntity>,
    closings: List<DailyClosingEntity>
) {
    val currency = profile.currency
    var activeTab by remember { mutableStateOf(0) } // 0=Accounts & Cash Book, 1=Daily Closings
    var showAddAcc by remember { mutableStateOf(false) }
    var showTransfer by remember { mutableStateOf(false) }
    var showClosing by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = activeTab) {
            Tab(selected = activeTab == 0, onClick = { activeTab = 0 }, text = { Text("Cash & Bank Book") })
            Tab(selected = activeTab == 1, onClick = { activeTab = 1 }, text = { Text("Daily Closing (${closings.size})") })
        }

        if (activeTab == 0) {
            LazyColumn(contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(onClick = { showAddAcc = true }, modifier = Modifier.weight(1f)) { Text("+ Bank/Wallet") }
                        OutlinedButton(onClick = { showTransfer = true }, modifier = Modifier.weight(1f)) { Text("Transfer") }
                        FilledTonalButton(onClick = { showClosing = true }, modifier = Modifier.weight(1f)) { Text("Close Day") }
                    }
                }
                items(accounts, key = { it.id }) { acc ->
                    Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column {
                                Text(acc.accountName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text("${acc.accountType} ${if (acc.accountNumber.isNotBlank()) "• ${acc.accountNumber}" else ""}", style = MaterialTheme.typography.bodySmall, color = MutedBlueGrey)
                            }
                            Text(UnitConverter.formatMoney(acc.currentBalance, currency), style = MaterialTheme.typography.titleMedium, color = ProfitEmerald, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                item { Text("Cash & Bank Ledger", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
                items(transactions, key = { it.id }) { tx ->
                    val isIn = tx.transactionType in listOf("CASH_IN", "OPENING", "TRANSFER_IN")
                    Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(tx.category, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text("${tx.accountName} • ${tx.referenceNumber}", style = MaterialTheme.typography.bodySmall, color = MutedBlueGrey)
                                Text(SimpleDateFormat("dd MMM yy hh:mm a", Locale.getDefault()).format(Date(tx.date)), style = MaterialTheme.typography.labelSmall, color = SubtleBlueGrey)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    "${if (isIn) "+" else "-"}${UnitConverter.formatMoney(tx.amount, currency)}",
                                    color = if (isIn) ProfitEmerald else LossCoral,
                                    fontWeight = FontWeight.Bold
                                )
                                Text("Bal: ${UnitConverter.formatMoney(tx.balanceAfter, currency)}", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        } else {
            LazyColumn(contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    Button(onClick = { showClosing = true }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.FactCheck, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Perform Daily Cash Closing Now")
                    }
                }
                if (closings.isEmpty()) {
                    item { EmptyPlaceholderState("No Daily Closings", "Close the cash drawer daily to verify counted cash vs expected balance.") }
                } else {
                    items(closings, key = { it.id }) { c ->
                        Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date(c.date)), fontWeight = FontWeight.Bold)
                                Text("Opening: ${UnitConverter.formatMoney(c.openingCash, currency)} | In: ${UnitConverter.formatMoney(c.totalCashIn, currency)} | Out: ${UnitConverter.formatMoney(c.totalCashOut, currency)}", style = MaterialTheme.typography.bodySmall)
                                Text("Expected: ${UnitConverter.formatMoney(c.expectedCash, currency)} | Counted: ${UnitConverter.formatMoney(c.actualCountedCash, currency)}", style = MaterialTheme.typography.bodyMedium)
                                Text("Difference: ${UnitConverter.formatMoney(c.difference, currency)}", color = if (c.difference == 0.0) ProfitEmerald else WarningAmber, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddAcc) {
        var name by remember { mutableStateOf("") }
        var type by remember { mutableStateOf("BANK") }
        var accNum by remember { mutableStateOf("") }
        var bal by remember { mutableStateOf("0") }
        AlertDialog(
            onDismissRequest = { showAddAcc = false },
            title = { Text("Add Bank or Mobile Wallet") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Account Name (e.g. Meezan Bank / JazzCash)") })
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("BANK", "WALLET", "CASH").forEach { t ->
                            FilterChip(selected = type == t, onClick = { type = t }, label = { Text(t) })
                        }
                    }
                    OutlinedTextField(value = accNum, onValueChange = { accNum = it }, label = { Text("Account / IBAN / Wallet #") })
                    OutlinedTextField(value = bal, onValueChange = { bal = it }, label = { Text("Opening Balance ($currency)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (name.isNotBlank()) {
                        viewModel.addAccount(name, type, accNum, bal.toDoubleOrNull() ?: 0.0)
                        showAddAcc = false
                    }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAddAcc = false }) { Text("Cancel") } }
        )
    }

    if (showTransfer && accounts.size >= 2) {
        var fromAcc by remember { mutableStateOf(accounts.first()) }
        var toAcc by remember { mutableStateOf(accounts[1]) }
        var amt by remember { mutableStateOf("") }
        var notes by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showTransfer = false },
            title = { Text("Bank / Cash Transfer") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("From:", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(accounts) { a -> FilterChip(selected = fromAcc.id == a.id, onClick = { fromAcc = a }, label = { Text(a.accountName) }) }
                    }
                    Text("To:", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(accounts) { a -> FilterChip(selected = toAcc.id == a.id, onClick = { toAcc = a }, label = { Text(a.accountName) }) }
                    }
                    OutlinedTextField(value = amt, onValueChange = { amt = it }, label = { Text("Amount ($currency)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes") })
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.transferFunds(fromAcc.id, toAcc.id, amt.toDoubleOrNull() ?: 0.0, notes)
                    showTransfer = false
                }) { Text("Transfer") }
            },
            dismissButton = { TextButton(onClick = { showTransfer = false }) { Text("Cancel") } }
        )
    }

    if (showClosing) {
        val cashAcc = accounts.firstOrNull { it.accountType == "CASH" }
        var counted by remember { mutableStateOf((cashAcc?.currentBalance ?: 0.0).toString()) }
        var notes by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showClosing = false },
            title = { Text("Daily Cash Closing") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("System Cash in Hand: ${UnitConverter.formatMoney(cashAcc?.currentBalance ?: 0.0, currency)}", color = ElectricYellow)
                    OutlinedTextField(value = counted, onValueChange = { counted = it }, label = { Text("Actual Counted Cash ($currency)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Closing Remarks") })
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.recordDailyClosing(counted.toDoubleOrNull() ?: 0.0, notes)
                    showClosing = false
                }) { Text("Close Cash") }
            },
            dismissButton = { TextButton(onClick = { showClosing = false }) { Text("Cancel") } }
        )
    }
}
