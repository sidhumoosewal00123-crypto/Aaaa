package com.example.data.local

/**
 * Seeds all 12 official Electrical Product Categories (A-L) and every listed product item,
 * default Cash/Bank accounts, and initial StoreProfile.
 * NOTE: Never invents fake market prices — all prices initialize at 0.0 for Owner entry.
 */
object CatalogSeeder {

    data class CategorySeed(
        val name: String,
        val urduName: String,
        val isWire: Boolean,
        val iconKey: String,
        val defaultUnit: String,
        val items: List<String>
    )

    val catalog: List<CategorySeed> = listOf(
        CategorySeed(
            name = "Wires and Cables",
            urduName = "تاریں اور کیبلز",
            isWire = true,
            iconKey = "cable",
            defaultUnit = "Meter",
            items = listOf(
                "Copper Wire", "Aluminium Wire", "Flexible Wire", "Single Core Wire",
                "Double Core Wire", "Three Core Wire", "Four Core Wire", "House Wiring Cable",
                "Industrial Cable", "Solar Cable", "DC Cable", "AC Cable", "Coaxial Cable",
                "Networking Cable", "Telephone Cable", "Submersible Cable", "Welding Cable",
                "Extension Wire", "Earthing Wire", "Underground Cable", "Armoured Cable"
            )
        ),
        CategorySeed(
            name = "Lighting",
            urduName = "لائٹنگ اور بلب",
            isWire = false,
            iconKey = "lightbulb",
            defaultUnit = "Piece",
            items = listOf(
                "LED Bulbs", "Energy Saver Bulbs", "LED Tube Lights", "Batten Lights",
                "LED Panels", "Downlights", "Spotlights", "Flood Lights", "Street Lights",
                "Emergency Lights", "Rechargeable Lights", "Decorative Lights", "Strip Lights",
                "Ceiling Lights", "Chandeliers", "Garden Lights", "Solar Lights",
                "Night Lamps", "Sensor Lights", "Outdoor Lights"
            )
        ),
        CategorySeed(
            name = "Switches and Sockets",
            urduName = "سوئچ اور ساکٹ",
            isWire = false,
            iconKey = "toggle",
            defaultUnit = "Piece",
            items = listOf(
                "One Way Switch", "Two Way Switch", "Bell Push", "Dimmer Switch",
                "Fan Regulator", "Power Socket", "Universal Socket", "USB Socket",
                "Switch Boards", "Modular Plates", "Plug Tops", "Multi Plugs",
                "Extension Boards", "Industrial Sockets", "Waterproof Sockets"
            )
        ),
        CategorySeed(
            name = "Circuit Breakers and Protection",
            urduName = "سرکٹ بریکرز اور پروٹیکشن",
            isWire = false,
            iconKey = "shield",
            defaultUnit = "Piece",
            items = listOf(
                "MCB", "MCCB", "RCCB", "ELCB", "RCBO", "Fuse", "Fuse Holder",
                "Distribution Board", "Changeover Switch", "Contactors", "Relays",
                "Overload Relays", "Circuit Breakers", "Surge Protectors",
                "Voltage Protectors", "Phase Protectors", "Timer Switches", "Magnetic Starters"
            )
        ),
        CategorySeed(
            name = "Fans and Accessories",
            urduName = "پنکھے اور لوازمات",
            isWire = false,
            iconKey = "fan",
            defaultUnit = "Piece",
            items = listOf(
                "Ceiling Fans", "Pedestal Fans", "Exhaust Fans", "Wall Fans",
                "Bracket Fans", "Table Fans", "Industrial Fans", "Fan Regulators",
                "Fan Capacitors", "Fan Motors", "Fan Blades", "Fan Shafts",
                "Fan Hooks", "Fan Dimmer"
            )
        ),
        CategorySeed(
            name = "Electrical Accessories",
            urduName = "الیکٹریکل لوازمات",
            isWire = false,
            iconKey = "build",
            defaultUnit = "Piece",
            items = listOf(
                "Insulation Tape", "Cable Ties", "Cable Clips", "PVC Pipes",
                "PVC Conduits", "Flexible Pipes", "Junction Boxes", "Switch Boxes",
                "Saddles", "Bends", "Elbows", "Cable Glands", "Connectors",
                "Terminal Blocks", "Cable Lugs", "Ferrules", "Earthing Accessories",
                "Cable Trays", "Trunking"
            )
        ),
        CategorySeed(
            name = "Solar Products",
            urduName = "سولر مصنوعات",
            isWire = false,
            iconKey = "solar",
            defaultUnit = "Piece",
            items = listOf(
                "Solar Panels", "Solar Inverters", "Hybrid Inverters", "On-Grid Inverters",
                "Off-Grid Inverters", "Solar Batteries", "Solar DC Cables", "MC4 Connectors",
                "DC Breakers", "Solar Charge Controllers", "Mounting Structures",
                "Solar Lights", "Solar Accessories"
            )
        ),
        CategorySeed(
            name = "Electrical Tools",
            urduName = "الیکٹریکل اوزار",
            isWire = false,
            iconKey = "tools",
            defaultUnit = "Piece",
            items = listOf(
                "Digital Multimeters", "Clamp Meters", "Voltage Testers", "Line Testers",
                "Wire Strippers", "Wire Cutters", "Pliers", "Screwdrivers",
                "Crimping Tools", "Measuring Tape", "Soldering Irons", "Solder Wire",
                "Heat Guns", "Drill Machines", "Electrical Tool Kits"
            )
        ),
        CategorySeed(
            name = "Batteries and Power Equipment",
            urduName = "بیٹریاں اور پاور آلات",
            isWire = false,
            iconKey = "battery",
            defaultUnit = "Piece",
            items = listOf(
                "UPS", "Inverters", "Batteries", "Battery Chargers", "Stabilizers",
                "Power Supplies", "Adapters", "Transformers", "Voltage Regulators",
                "Power Backup Equipment"
            )
        ),
        CategorySeed(
            name = "Bell and Security",
            urduName = "بیل اور سیکیورٹی",
            isWire = false,
            iconKey = "security",
            defaultUnit = "Piece",
            items = listOf(
                "Electric Bells", "Door Bells", "Wireless Door Bells", "CCTV Cameras",
                "CCTV Power Supplies", "Motion Sensors", "PIR Sensors", "Security Lights",
                "Alarm Systems", "Automatic Switches"
            )
        ),
        CategorySeed(
            name = "Motor and Industrial Products",
            urduName = "موٹر اور انڈسٹریل مصنوعات",
            isWire = false,
            iconKey = "motor",
            defaultUnit = "Piece",
            items = listOf(
                "Electric Motors", "Water Pump Motors", "Submersible Pumps", "Capacitors",
                "Motor Starters", "Contactors", "Relays", "Bearings",
                "Industrial Plugs", "Industrial Switches", "Control Panels",
                "Motor Protection Devices"
            )
        ),
        CategorySeed(
            name = "Household Electrical Items",
            urduName = "گھریلو برقی اشیاء",
            isWire = false,
            iconKey = "home",
            defaultUnit = "Piece",
            items = listOf(
                "Electric Kettles", "Electric Irons", "Heaters", "Electric Fans",
                "Rechargeable Emergency Fans", "Electric Timers", "Door Chimes",
                "Household Electrical Accessories"
            )
        )
    )

    suspend fun seedIfNeeded(db: AppDatabase) {
        val profileDao = db.storeProfileDao()
        if (profileDao.getProfile() == null) {
            profileDao.upsertProfile(StoreProfileEntity(id = 1))
        }

        val cashBankDao = db.cashBankDao()
        if (cashBankDao.getAccounts().isEmpty()) {
            cashBankDao.insertAccounts(
                listOf(
                    CashBankAccountEntity(
                        accountName = "Cash Drawer",
                        accountType = "CASH",
                        currentBalance = 0.0,
                        isDefault = true
                    ),
                    CashBankAccountEntity(
                        accountName = "Shop Bank Account",
                        accountType = "BANK",
                        currentBalance = 0.0,
                        isDefault = false
                    ),
                    CashBankAccountEntity(
                        accountName = "Mobile Wallet (JazzCash/EasyPaisa)",
                        accountType = "WALLET",
                        currentBalance = 0.0,
                        isDefault = false
                    )
                )
            )
        }

        val categoryDao = db.categoryDao()
        val productDao = db.productDao()
        if (categoryDao.getAll().isEmpty() && productDao.countAll() == 0) {
            val categoryEntities = catalog.mapIndexed { idx, cat ->
                CategoryEntity(
                    name = cat.name,
                    urduName = cat.urduName,
                    isWireCategory = cat.isWire,
                    iconKey = cat.iconKey,
                    isPreloaded = true,
                    sortOrder = idx
                )
            }
            val insertedIds = categoryDao.insertAll(categoryEntities)
            val products = mutableListOf<ProductEntity>()
            var skuCounter = 1001
            catalog.forEachIndexed { catIndex, cat ->
                val catId = insertedIds[catIndex]
                cat.items.forEach { itemName ->
                    val sku = "TES-$skuCounter"
                    val isWireItem = cat.isWire || itemName.contains("Cable", ignoreCase = true) ||
                        itemName.contains("Wire", ignoreCase = true) ||
                        itemName.contains("Pipe", ignoreCase = true) ||
                        itemName.contains("Conduit", ignoreCase = true) ||
                        itemName.contains("Trunking", ignoreCase = true) ||
                        itemName.contains("Strip Light", ignoreCase = true)
                    val baseUnit = if (isWireItem) "Meter" else cat.defaultUnit
                    val barcode = generateSeedEan13(skuCounter)
                    products.add(
                        ProductEntity(
                            name = itemName,
                            categoryId = catId,
                            categoryName = cat.name,
                            sku = sku,
                            barcode = barcode,
                            purchasePrice = 0.0,
                            lastPurchasePrice = 0.0,
                            averagePurchaseCost = 0.0,
                            wholesalePrice = 0.0,
                            retailSellingPrice = 0.0,
                            minSellingPrice = 0.0,
                            currentStock = 0.0,
                            minStock = if (isWireItem) 20.0 else 5.0,
                            baseUnit = baseUnit,
                            displayUnit = baseUnit,
                            isWireProduct = isWireItem,
                            rollLengthMeters = 90.0,
                            coilLengthMeters = 50.0,
                            bundleLengthMeters = 100.0
                        )
                    )
                    skuCounter++
                }
            }
            productDao.insertAll(products)
        }
    }

    private fun generateSeedEan13(seq: Int): String {
        val base12 = "8960000" + seq.toString().padStart(5, '0')
        var sum = 0
        for (i in base12.indices) {
            val digit = base12[i] - '0'
            sum += if (i % 2 == 0) digit else digit * 3
        }
        val check = (10 - (sum % 10)) % 10
        return base12 + check
    }
}
