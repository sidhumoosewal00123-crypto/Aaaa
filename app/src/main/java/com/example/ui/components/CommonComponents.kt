package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.ProductEntity
import com.example.domain.ChartPoint
import com.example.domain.UnitConverter
import com.example.ui.theme.*
import com.example.util.BarcodeHelper
import java.io.File

@Composable
fun StoreLogoAvatar(
    logoPath: String,
    size: Dp = 44.dp,
    modifier: Modifier = Modifier
) {
    val fileExists = remember(logoPath) { logoPath.isNotBlank() && File(logoPath).exists() }
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(14.dp))
            .background(NavyDeep)
            .border(1.5.dp, Brush.linearGradient(listOf(ElectricYellowBright, ElectricYellowDark)), RoundedCornerShape(14.dp)),
        contentAlignment = Alignment.Center
    ) {
        if (fileExists) {
            AsyncImage(
                model = File(logoPath),
                contentDescription = "Store Logo",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Image(
                painter = painterResource(id = R.drawable.ic_electric_store_icon),
                contentDescription = "Tasawar Electric Store Logo",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
fun MetricKpiCard(
    title: String,
    value: String,
    icon: ImageVector,
    accentColor: Color = ElectricYellow,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        tonalElevation = 4.dp,
        border = androidx.compose.foundation.BorderStroke(1.dp, accentColor.copy(alpha = 0.28f))
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .background(Brush.horizontalGradient(listOf(accentColor, accentColor.copy(alpha = 0.15f))))
            )
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(accentColor.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleLarge.copy(fontFamily = MonoFontFamily),
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = accentColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun SimpleBarChartCard(
    title: String,
    points: List<ChartPoint>,
    barColor: Color,
    currency: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    UnitConverter.formatMoney(points.sumOf { it.value }, currency),
                    style = MaterialTheme.typography.labelMedium,
                    color = barColor
                )
            }

            if (points.isEmpty() || points.all { it.value == 0.0 }) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(110.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "No activity recorded yet in this period",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                val maxVal = points.maxOf { kotlin.math.abs(it.value) }.coerceAtLeast(1.0)
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp)
                ) {
                    val count = points.size.coerceAtLeast(1)
                    val slotW = size.width / count
                    val barW = (slotW * 0.52f).coerceAtLeast(12f)
                    val chartH = size.height - 10f

                    points.forEachIndexed { idx, pt ->
                        val ratio = (kotlin.math.abs(pt.value) / maxVal).toFloat().coerceIn(0.04f, 1f)
                        val barH = chartH * ratio
                        val left = idx * slotW + (slotW - barW) / 2f
                        val top = chartH - barH
                        val color = if (pt.value < 0) LossCoral else barColor
                        drawRoundRect(
                            brush = Brush.verticalGradient(listOf(color, color.copy(alpha = 0.55f))),
                            topLeft = Offset(left, top),
                            size = Size(barW, barH),
                            cornerRadius = CornerRadius(8f, 8f)
                        )
                    }
                }
                Row(modifier = Modifier.fillMaxWidth()) {
                    points.forEach { pt ->
                        Text(
                            text = pt.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SimpleLineChartCard(
    title: String,
    points: List<ChartPoint>,
    lineColor: Color,
    currency: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    UnitConverter.formatMoney(points.lastOrNull()?.value ?: 0.0, currency),
                    style = MaterialTheme.typography.labelMedium,
                    color = lineColor
                )
            }
            if (points.isEmpty() || points.all { it.value == 0.0 }) {
                Box(
                    modifier = Modifier.fillMaxWidth().height(110.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "No trend data recorded yet",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                val minVal = points.minOf { it.value }.coerceAtMost(0.0)
                val maxVal = points.maxOf { it.value }.coerceAtLeast(1.0)
                val span = (maxVal - minVal).coerceAtLeast(1.0)
                Canvas(modifier = Modifier.fillMaxWidth().height(120.dp)) {
                    val stepX = if (points.size > 1) size.width / (points.size - 1) else size.width
                    val path = Path()
                    val coords = points.mapIndexed { idx, pt ->
                        val x = idx * stepX
                        val normY = ((pt.value - minVal) / span).toFloat()
                        val y = size.height - 14f - normY * (size.height - 28f)
                        Offset(x, y)
                    }
                    coords.forEachIndexed { idx, offset ->
                        if (idx == 0) path.moveTo(offset.x, offset.y) else path.lineTo(offset.x, offset.y)
                    }
                    drawPath(path = path, color = lineColor, style = Stroke(width = 5f, cap = StrokeCap.Round))
                    coords.forEach { pt ->
                        drawCircle(color = CrispWhite, radius = 7f, center = pt)
                        drawCircle(color = lineColor, radius = 4.5f, center = pt)
                    }
                }
                Row(modifier = Modifier.fillMaxWidth()) {
                    points.forEach { pt ->
                        Text(
                            text = pt.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun WireQuantityStepper(
    quantity: Double,
    onQuantityChange: (Double) -> Unit,
    modifier: Modifier = Modifier
) {
    val increments = listOf(-10.0, -5.0, -2.0, -1.0, 1.0, 2.0, 5.0, 10.0)
    var textValue by remember(quantity) {
        mutableStateOf(
            if (quantity == quantity.toLong().toDouble()) quantity.toLong().toString()
            else UnitConverter.formatQuantity(quantity).replace(",", "")
        )
    }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = textValue,
            onValueChange = { raw ->
                textValue = raw
                raw.toDoubleOrNull()?.let { parsed ->
                    if (parsed >= 0.0) onQuantityChange(parsed)
                }
            },
            label = { Text("Decimal / Exact Quantity") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("quantity_decimal_input")
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            increments.forEach { step ->
                val label = if (step > 0) "+${step.toInt()}" else "${step.toInt()}"
                val isPositive = step > 0
                FilledTonalButton(
                    onClick = { onQuantityChange((quantity + step).coerceAtLeast(0.1)) },
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = if (isPositive) ElectricYellowContainer else MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = if (isPositive) ElectricYellow else MaterialTheme.colorScheme.onSurface
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(36.dp)
                ) {
                    Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                }
            }
        }
    }
}

@Composable
fun VisualBarcodeCard(code: String, modifier: Modifier = Modifier) {
    val pattern = remember(code) { BarcodeHelper.encodeToPattern(code) }
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = CrispWhite,
        shape = RoundedCornerShape(10.dp)
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                val barW = size.width / pattern.size.coerceAtLeast(1)
                var x = 0f
                pattern.forEach { isBar ->
                    if (isBar) {
                        drawRect(Color.Black, topLeft = Offset(x, 0f), size = Size(barW, size.height))
                    }
                    x += barW
                }
            }
            Text(
                text = code.ifBlank { "NO BARCODE" },
                style = MaterialTheme.typography.labelMedium,
                color = Color.Black
            )
        }
    }
}

@Composable
fun PinVerificationDialog(
    title: String,
    expectedPin: String,
    onVerified: () -> Unit,
    onDismiss: () -> Unit
) {
    var entered by remember { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.Lock, contentDescription = null, tint = ElectricYellow) },
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Enter Owner/Admin PIN to continue:", style = MaterialTheme.typography.bodyMedium)
                OutlinedTextField(
                    value = entered,
                    onValueChange = { entered = it; error = false },
                    label = { Text("Admin PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    isError = error,
                    singleLine = true,
                    modifier = Modifier.testTag("pin_dialog_input")
                )
                if (error) {
                    Text("Incorrect PIN", color = LossCoral, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (entered == expectedPin) onVerified() else error = true
                },
                modifier = Modifier.testTag("pin_dialog_confirm")
            ) {
                Text("Verify")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun EmptyPlaceholderState(
    title: String,
    subtitle: String,
    icon: ImageVector = Icons.Default.Bolt,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(ElectricYellow.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = ElectricYellow, modifier = Modifier.size(34.dp))
        }
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(
            subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

fun formatStockSummary(product: ProductEntity): String {
    val dispUnit = product.displayUnit.ifBlank { product.baseUnit }
    val qtyInDisp = UnitConverter.fromBaseUnit(product.currentStock, dispUnit, product)
    return if (product.isWireProduct && dispUnit == "Meter") {
        val ft = UnitConverter.fromBaseUnit(product.currentStock, "Foot", product)
        "${UnitConverter.formatQuantity(qtyInDisp)} m (${UnitConverter.formatQuantity(ft)} ft)"
    } else if (product.isWireProduct && dispUnit == "Foot") {
        val m = product.currentStock
        "${UnitConverter.formatQuantity(qtyInDisp)} ft (${UnitConverter.formatQuantity(m)} m)"
    } else {
        "${UnitConverter.formatQuantity(qtyInDisp)} $dispUnit"
    }
}
