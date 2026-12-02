package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import com.example.R
import com.example.data.local.StoreProfileEntity
import com.example.hardware.BiometricHelper
import com.example.ui.components.StoreLogoAvatar
import com.example.ui.theme.*
import com.example.util.ImageStorageHelper
import kotlinx.coroutines.delay

@Composable
fun SplashScreen(
    storeName: String,
    logoPath: String,
    onFinished: () -> Unit
) {
    val scale = remember { Animatable(0.7f) }
    val alpha = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        scale.animateTo(1f, animationSpec = tween(550))
        alpha.animateTo(1f, animationSpec = tween(450))
        delay(900)
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(NavyDeep, NavySurface, NavyDeep))),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_store_banner),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .alpha(0.14f)
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            NavyDeep.copy(alpha = 0.88f),
                            NavySurface.copy(alpha = 0.78f),
                            NavyDeep.copy(alpha = 0.96f)
                        )
                    )
                )
        )
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(32.dp)
                .scale(scale.value)
                .alpha(alpha.value)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(126.dp)
                    .clip(CircleShape)
                    .border(2.dp, ElectricYellow.copy(alpha = 0.5f), CircleShape)
                    .background(NavyCard.copy(alpha = 0.7f))
            ) {
                StoreLogoAvatar(logoPath = logoPath, size = 104.dp)
            }
            Text(
                text = storeName.ifBlank { "TASAWAR ELECTRIC STORE" },
                style = MaterialTheme.typography.headlineMedium,
                color = CrispWhite,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Surface(
                color = ElectricYellow,
                shape = RoundedCornerShape(50.dp)
            ) {
                Text(
                    text = "100% FREE • OFFLINE ELECTRICAL POS",
                    style = MaterialTheme.typography.labelLarge,
                    color = NavyDeep,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                )
            }
            Spacer(Modifier.height(12.dp))
            CircularProgressIndicator(color = ElectricYellow, strokeWidth = 3.dp, modifier = Modifier.size(30.dp))
            Text(
                text = "Developed by Tasawar Developer",
                style = MaterialTheme.typography.bodySmall,
                color = MutedBlueGrey
            )
        }
    }
}

@Composable
fun FirstTimeSetupScreen(
    initialProfile: StoreProfileEntity,
    onCompleteSetup: (StoreProfileEntity, Double) -> Unit
) {
    val context = LocalContext.current
    var storeName by remember { mutableStateOf(initialProfile.storeName.ifBlank { "TASAWAR ELECTRIC STORE" }) }
    var ownerName by remember { mutableStateOf(initialProfile.ownerName) }
    var adminName by remember { mutableStateOf(initialProfile.adminName) }
    var phone by remember { mutableStateOf(initialProfile.phone) }
    var whatsapp by remember { mutableStateOf(initialProfile.whatsapp) }
    var address by remember { mutableStateOf(initialProfile.address) }
    var city by remember { mutableStateOf(initialProfile.city) }
    var logoPath by remember { mutableStateOf(initialProfile.logoPath) }
    var adminPin by remember { mutableStateOf("1234") }
    var adminPassword by remember { mutableStateOf("") }
    var currency by remember { mutableStateOf("PKR") }
    var openingCash by remember { mutableStateOf("0") }
    var printerWidth by remember { mutableStateOf(58) }
    var skipPrinter by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    val logoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            ImageStorageHelper.copyUriToInternalStorage(context, uri, "store_logo")?.let { savedPath ->
                logoPath = savedPath
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = NavyCard,
                border = androidx.compose.foundation.BorderStroke(1.dp, ElectricYellow.copy(alpha = 0.5f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    StoreLogoAvatar(logoPath = logoPath, size = 64.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text("First-Time Store Setup", style = MaterialTheme.typography.headlineSmall, color = ElectricYellow)
                        Text(
                            "Configure your electrical store details. Everything remains editable anytime in Settings.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedBlueGrey
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            logoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }
                    ) {
                        Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Logo")
                    }
                }
            }

            OutlinedTextField(
                value = storeName,
                onValueChange = { storeName = it },
                label = { Text("Store Name *") },
                leadingIcon = { Icon(Icons.Default.Store, contentDescription = null) },
                modifier = Modifier.fillMaxWidth().testTag("setup_store_name")
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = ownerName,
                    onValueChange = { ownerName = it },
                    label = { Text("Owner Name *") },
                    modifier = Modifier.weight(1f).testTag("setup_owner_name")
                )
                OutlinedTextField(
                    value = adminName,
                    onValueChange = { adminName = it },
                    label = { Text("Admin Name") },
                    modifier = Modifier.weight(1f).testTag("setup_admin_name")
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Mobile Number") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.weight(1f).testTag("setup_phone")
                )
                OutlinedTextField(
                    value = whatsapp,
                    onValueChange = { whatsapp = it },
                    label = { Text("WhatsApp Number") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.weight(1f).testTag("setup_whatsapp")
                )
            }
            OutlinedTextField(
                value = address,
                onValueChange = { address = it },
                label = { Text("Store Address") },
                modifier = Modifier.fillMaxWidth().testTag("setup_address")
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = city,
                    onValueChange = { city = it },
                    label = { Text("City") },
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = currency,
                    onValueChange = { currency = it },
                    label = { Text("Currency (e.g. PKR)") },
                    modifier = Modifier.weight(1f)
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = adminPin,
                    onValueChange = { if (it.length <= 6) adminPin = it },
                    label = { Text("Admin PIN (4-6 digits) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.weight(1f).testTag("setup_pin")
                )
                OutlinedTextField(
                    value = openingCash,
                    onValueChange = { openingCash = it },
                    label = { Text("Opening Cash ($currency)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f).testTag("setup_opening_cash")
                )
            }

            OutlinedTextField(
                value = adminPassword,
                onValueChange = { adminPassword = it },
                label = { Text("Backup Password (Optional)") },
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth()
            )

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Thermal Printer Preference", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = !skipPrinter && printerWidth == 58,
                            onClick = { skipPrinter = false; printerWidth = 58 },
                            label = { Text("58mm Thermal") }
                        )
                        FilterChip(
                            selected = !skipPrinter && printerWidth == 80,
                            onClick = { skipPrinter = false; printerWidth = 80 },
                            label = { Text("80mm Thermal") }
                        )
                        FilterChip(
                            selected = skipPrinter,
                            onClick = { skipPrinter = true },
                            label = { Text("Skip Printer Setup") },
                            modifier = Modifier.testTag("setup_skip_printer")
                        )
                    }
                }
            }

            if (errorText != null) {
                Text(errorText!!, color = LossCoral, style = MaterialTheme.typography.bodyMedium)
            }

            Button(
                onClick = {
                    if (storeName.isBlank()) {
                        errorText = "Please enter Store Name"
                        return@Button
                    }
                    if (adminPin.length < 4) {
                        errorText = "Admin PIN must be at least 4 digits"
                        return@Button
                    }
                    val openCashVal = openingCash.toDoubleOrNull() ?: 0.0
                    onCompleteSetup(
                        initialProfile.copy(
                            storeName = storeName.trim(),
                            ownerName = ownerName.trim().ifBlank { "Owner" },
                            adminName = adminName.trim().ifBlank { ownerName.trim().ifBlank { "Admin" } },
                            phone = phone.trim(),
                            whatsapp = whatsapp.trim(),
                            address = address.trim(),
                            city = city.trim(),
                            logoPath = logoPath,
                            adminPin = adminPin.trim(),
                            adminPassword = adminPassword.trim(),
                            currency = currency.trim().ifBlank { "PKR" },
                            printerWidthMm = if (skipPrinter) 58 else printerWidth,
                            isSetupCompleted = true
                        ),
                        openCashVal
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("complete_setup_button"),
                colors = ButtonDefaults.buttonColors(containerColor = ElectricYellow, contentColor = NavyDeep)
            ) {
                Icon(Icons.Default.CheckCircle, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Launch Tasawar Electric Store", fontWeight = FontWeight.Bold)
            }

            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
fun LoginLockScreen(
    profile: StoreProfileEntity,
    onVerifyPin: (String) -> Boolean,
    onBiometricSuccess: () -> Unit
) {
    val context = LocalContext.current
    var pinInput by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var usePasswordMode by remember { mutableStateOf(false) }

    val biometricAvailable = remember { BiometricHelper.isBiometricAvailable(context) }

    LaunchedEffect(profile.biometricEnabled) {
        if (profile.biometricEnabled && biometricAvailable && context is FragmentActivity) {
            BiometricHelper.authenticate(
                activity = context,
                title = "Unlock ${profile.storeName}",
                onSuccess = onBiometricSuccess,
                onError = { /* User can fall back to PIN */ }
            )
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(NavyDeep, NavySurface, NavyDeep)))
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 24.dp, vertical = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 420.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            StoreLogoAvatar(logoPath = profile.logoPath, size = 84.dp)
            Text(
                text = profile.storeName,
                style = MaterialTheme.typography.headlineSmall,
                color = CrispWhite,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Text(
                text = "Owner: ${profile.ownerName.ifBlank { "Admin" }} • Enter Security PIN",
                style = MaterialTheme.typography.bodyMedium,
                color = MutedBlueGrey
            )

            OutlinedTextField(
                value = pinInput,
                onValueChange = { pinInput = it; errorMsg = null },
                label = { Text(if (usePasswordMode) "Admin Password" else "Admin PIN") },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(
                    keyboardType = if (usePasswordMode) KeyboardType.Password else KeyboardType.NumberPassword
                ),
                singleLine = true,
                isError = errorMsg != null,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("login_pin_input")
            )

            if (errorMsg != null) {
                Text(errorMsg!!, color = LossCoral, style = MaterialTheme.typography.bodySmall)
            }

            if (!usePasswordMode) {
                val keypadRows = listOf(
                    listOf("1", "2", "3"),
                    listOf("4", "5", "6"),
                    listOf("7", "8", "9"),
                    listOf("CLR", "0", "DEL")
                )
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    keypadRows.forEach { row ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            row.forEach { key ->
                                FilledTonalButton(
                                    onClick = {
                                        errorMsg = null
                                        when (key) {
                                            "CLR" -> pinInput = ""
                                            "DEL" -> if (pinInput.isNotEmpty()) pinInput = pinInput.dropLast(1)
                                            else -> if (pinInput.length < 8) pinInput += key
                                        }
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.filledTonalButtonColors(
                                        containerColor = if (key == "CLR" || key == "DEL") NavyElevated else NavyCard,
                                        contentColor = if (key == "CLR") WarningAmber else CrispWhite
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(50.dp)
                                ) {
                                    if (key == "DEL") {
                                        Icon(Icons.AutoMirrored.Filled.Backspace, contentDescription = "Backspace", modifier = Modifier.size(18.dp))
                                    } else {
                                        Text(key, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Button(
                onClick = {
                    if (!onVerifyPin(pinInput)) {
                        errorMsg = "Invalid PIN or Password. Default PIN is 1234 if unchanged."
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("login_unlock_button"),
                colors = ButtonDefaults.buttonColors(containerColor = ElectricYellow, contentColor = NavyDeep)
            ) {
                Icon(Icons.Default.LockOpen, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Unlock Store", fontWeight = FontWeight.Bold)
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (profile.adminPassword.isNotBlank()) {
                    TextButton(onClick = { usePasswordMode = !usePasswordMode; pinInput = "" }) {
                        Text(if (usePasswordMode) "Use PIN Instead" else "Use Password")
                    }
                }
                if (biometricAvailable && context is FragmentActivity) {
                    OutlinedButton(
                        onClick = {
                            BiometricHelper.authenticate(
                                activity = context,
                                title = "Unlock ${profile.storeName}",
                                onSuccess = onBiometricSuccess,
                                onError = { errorMsg = it }
                            )
                        }
                    ) {
                        Icon(Icons.Default.Fingerprint, contentDescription = null, tint = ElectricYellow)
                        Spacer(Modifier.width(6.dp))
                        Text("Biometric")
                    }
                }
            }

            Text(
                "100% Free • Developed by Tasawar Developer",
                style = MaterialTheme.typography.labelSmall,
                color = SubtleBlueGrey
            )
        }
    }
}
