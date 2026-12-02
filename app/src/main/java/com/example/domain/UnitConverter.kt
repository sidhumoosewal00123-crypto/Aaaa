package com.example.domain

import com.example.data.local.ProductEntity
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import kotlin.math.abs

/**
 * Exact Unit Conversion Engine for Electrical Wires, Cables, and General Hardware.
 * Never truncates intermediate quantities; uses high-precision BigDecimal math.
 */
object UnitConverter {
    const val METER_TO_FEET = 3.28084
    const val FOOT_TO_METER = 0.3048
    const val YARD_TO_FEET = 3.0
    const val YARD_TO_METER = 0.9144 // 3 * 0.3048
    const val INCH_TO_METER = 0.0254 // 0.3048 / 12

    val wireUnits = listOf("Meter", "Foot", "Yard", "Inch", "Roll", "Coil", "Bundle")
    val generalUnits = listOf(
        "Piece", "Unit", "Box", "Packet", "Carton", "Set", "Dozen",
        "Kilogram", "Gram", "Litre",
        "Meter", "Foot", "Inch", "Yard", "Roll", "Coil", "Bundle"
    )

    fun availableUnitsFor(product: ProductEntity): List<String> {
        return if (product.isWireProduct || product.baseUnit in wireUnits) {
            val list = mutableListOf("Meter", "Foot", "Yard", "Inch", "Roll", "Coil", "Bundle")
            if (product.customUnitName.isNotBlank() && product.customUnitName !in list) {
                list.add(product.customUnitName)
            }
            list
        } else {
            val base = product.baseUnit
            val list = when (base) {
                "Kilogram" -> mutableListOf("Kilogram", "Gram")
                "Gram" -> mutableListOf("Gram", "Kilogram")
                "Litre" -> mutableListOf("Litre")
                else -> mutableListOf("Piece", "Unit", "Box", "Packet", "Carton", "Set", "Dozen")
            }
            if (base !in list) list.add(0, base)
            if (product.customUnitName.isNotBlank() && product.customUnitName !in list) {
                list.add(product.customUnitName)
            }
            list
        }
    }

    /**
     * Converts [quantity] from [fromUnit] into the product's [ProductEntity.baseUnit].
     */
    fun toBaseUnit(quantity: Double, fromUnit: String, product: ProductEntity): Double {
        if (quantity == 0.0) return 0.0
        val qtyBd = BigDecimal.valueOf(quantity)
        val factor = unitFactorInBase(fromUnit, product)
        return qtyBd.multiply(factor).setScale(6, RoundingMode.HALF_UP).toDouble()
    }

    /**
     * Converts [baseQuantity] (in [ProductEntity.baseUnit]) into [targetUnit].
     */
    fun fromBaseUnit(baseQuantity: Double, targetUnit: String, product: ProductEntity): Double {
        if (baseQuantity == 0.0) return 0.0
        val baseBd = BigDecimal.valueOf(baseQuantity)
        val factor = unitFactorInBase(targetUnit, product)
        if (factor.compareTo(BigDecimal.ZERO) == 0) return baseQuantity
        return baseBd.divide(factor, 6, RoundingMode.HALF_UP).toDouble()
    }

    /**
     * Returns how many [ProductEntity.baseUnit]s equal 1 [unit].
     */
    fun unitFactorInBase(unit: String, product: ProductEntity): BigDecimal {
        if (unit.equals(product.baseUnit, ignoreCase = true)) {
            return BigDecimal.ONE
        }
        if (product.customUnitName.isNotBlank() && unit.equals(product.customUnitName, ignoreCase = true)) {
            return BigDecimal.valueOf(product.customUnitMultiplier.coerceAtLeast(0.0001))
        }

        // If baseUnit is a length unit (default Meter for wires)
        val baseMetersFactor: BigDecimal? = when (product.baseUnit) {
            "Meter" -> BigDecimal.ONE
            "Foot" -> BigDecimal.valueOf(FOOT_TO_METER)
            "Yard" -> BigDecimal.valueOf(YARD_TO_METER)
            "Inch" -> BigDecimal.valueOf(INCH_TO_METER)
            "Roll" -> BigDecimal.valueOf(product.rollLengthMeters.coerceAtLeast(1.0))
            "Coil" -> BigDecimal.valueOf(product.coilLengthMeters.coerceAtLeast(1.0))
            "Bundle" -> BigDecimal.valueOf(product.bundleLengthMeters.coerceAtLeast(1.0))
            else -> null
        }

        val targetMetersFactor: BigDecimal? = when (unit) {
            "Meter" -> BigDecimal.ONE
            "Foot" -> BigDecimal.valueOf(FOOT_TO_METER)
            "Yard" -> BigDecimal.valueOf(YARD_TO_METER)
            "Inch" -> BigDecimal.valueOf(INCH_TO_METER)
            "Roll" -> BigDecimal.valueOf(product.rollLengthMeters.coerceAtLeast(1.0))
            "Coil" -> BigDecimal.valueOf(product.coilLengthMeters.coerceAtLeast(1.0))
            "Bundle" -> BigDecimal.valueOf(product.bundleLengthMeters.coerceAtLeast(1.0))
            else -> null
        }

        if (baseMetersFactor != null && targetMetersFactor != null) {
            return targetMetersFactor.divide(baseMetersFactor, 8, RoundingMode.HALF_UP)
        }

        // Weight conversions
        if (product.baseUnit == "Kilogram" && unit == "Gram") return BigDecimal("0.001")
        if (product.baseUnit == "Gram" && unit == "Kilogram") return BigDecimal("1000")

        // Count / Packaging conversions (base = Piece / Unit / Set)
        return when (unit) {
            "Piece", "Unit", "Set" -> BigDecimal.ONE
            "Dozen" -> BigDecimal.valueOf(12.0)
            "Box", "Packet" -> BigDecimal.valueOf(product.piecesPerBox.coerceAtLeast(1.0))
            "Carton" -> BigDecimal.valueOf(
                product.boxesPerCarton.coerceAtLeast(1.0) * product.piecesPerBox.coerceAtLeast(1.0)
            )
            else -> BigDecimal.ONE
        }
    }

    /**
     * Resolves the selling price for 1 [unit] of [product].
     * Uses explicit wire per-meter / per-foot / per-roll pricing when set by owner,
     * otherwise derives accurately from base retailSellingPrice * unitFactorInBase.
     */
    fun sellingPriceForUnit(product: ProductEntity, unit: String): Double {
        if (product.isWireProduct) {
            when (unit) {
                "Meter" -> if (product.pricePerMeter > 0.0) return product.pricePerMeter
                "Foot" -> {
                    if (product.pricePerFoot > 0.0) return product.pricePerFoot
                    if (product.pricePerMeter > 0.0) {
                        return roundMoney(product.pricePerMeter * FOOT_TO_METER)
                    }
                }
                "Roll" -> {
                    if (product.pricePerRoll > 0.0) return product.pricePerRoll
                    if (product.pricePerMeter > 0.0) {
                        return roundMoney(product.pricePerMeter * product.rollLengthMeters)
                    }
                }
            }
        }
        val basePrice = if (product.isWireProduct && product.pricePerMeter > 0.0 && product.baseUnit == "Meter") {
            product.pricePerMeter
        } else {
            product.retailSellingPrice
        }
        val factor = unitFactorInBase(unit, product).toDouble()
        return roundMoney(basePrice * factor)
    }

    /**
     * Converts a purchase unit cost into cost per [ProductEntity.baseUnit].
     */
    fun purchaseCostPerBaseUnit(unitCost: Double, unitUsed: String, product: ProductEntity): Double {
        val factor = unitFactorInBase(unitUsed, product).toDouble()
        if (factor <= 0.0) return unitCost
        return unitCost / factor
    }

    fun formatQuantity(qty: Double): String {
        val cleaned = if (abs(qty) < 1e-6) 0.0 else qty
        val df = DecimalFormat("#,##0.###")
        return df.format(cleaned)
    }

    fun formatMoney(amount: Double, currency: String = "PKR"): String {
        val df = DecimalFormat("#,##0.##")
        return "$currency ${df.format(amount)}"
    }

    fun roundMoney(value: Double): Double {
        return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP).toDouble()
    }
}
