package com.example.data.repository

import android.content.Context
import androidx.room.withTransaction
import com.example.data.local.AppDatabase
import com.example.data.model.AccountingPeriodType
import com.example.data.model.AccountingSummary
import com.example.data.model.AppSetting
import com.example.data.model.PeriodBarData
import com.example.data.model.Product
import com.example.data.model.Sale
import com.example.data.model.SaleItem
import com.example.data.model.SaleWithItems
import com.example.data.model.TopProductSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class AccountingRepository(private val database: AppDatabase) {

    private val productDao = database.productDao()
    private val saleDao = database.saleDao()
    private val settingDao = database.settingDao()

    companion object {
        const val MASTER_ACTIVATION_PASSWORD = "Braindj2026**"
        private const val KEY_ACTIVATED = "is_system_activated"
        private const val KEY_BUSINESS_NAME = "business_name"
        private const val KEY_CURRENCY = "currency_symbol"
        private const val KEY_BUSINESS_RUT = "business_rut"
        private const val KEY_RECEIPT_FOOTER = "receipt_footer"
    }

    // --- Activation & Setup ---
    suspend fun isSystemActivated(): Boolean = withContext(Dispatchers.IO) {
        val activated = settingDao.getSetting(KEY_ACTIVATED)
        activated == "true"
    }

    suspend fun verifyAndActivate(password: String): Boolean = withContext(Dispatchers.IO) {
        if (password.trim() == MASTER_ACTIVATION_PASSWORD) {
            settingDao.setSetting(AppSetting(KEY_ACTIVATED, "true"))
            settingDao.setSetting(AppSetting(KEY_BUSINESS_NAME, "MiPyME Éxito Comercial"))
            settingDao.setSetting(AppSetting(KEY_CURRENCY, "$"))
            settingDao.setSetting(AppSetting(KEY_RECEIPT_FOOTER, "¡Gracias por su compra! Vuelva pronto."))
            seedDefaultProductsIfEmpty()
            true
        } else {
            false
        }
    }

    private suspend fun seedDefaultProductsIfEmpty() {
        if (productDao.getProductCount() == 0) {
            val sampleProducts = listOf(
                Product(barcode = "7701234567890", name = "Café Tostado Especial 250g", category = "Abarrotes", costPrice = 3.20, salePrice = 5.50, stock = 30, unit = "bolsa"),
                Product(barcode = "7701234567891", name = "Agua Mineral sin Gas 600ml", category = "Bebidas", costPrice = 0.45, salePrice = 1.00, stock = 50, unit = "botella"),
                Product(barcode = "7701234567892", name = "Pan Artesanal Tradicional", category = "Panadería", costPrice = 0.80, salePrice = 1.60, stock = 24, unit = "paquete"),
                Product(barcode = "7701234567893", name = "Leche Entera 1 Litro", category = "Lácteos", costPrice = 1.10, salePrice = 1.85, stock = 40, unit = "tetra"),
                Product(barcode = "7701234567894", name = "Arroz Extra Selección 1kg", category = "Granos", costPrice = 1.00, salePrice = 1.70, stock = 35, unit = "kg"),
                Product(barcode = "7701234567895", name = "Aceite Vegetal Puro 900ml", category = "Abarrotes", costPrice = 2.10, salePrice = 3.40, stock = 20, unit = "botella"),
                Product(barcode = "7701234567896", name = "Snack Papas Onduladas 150g", category = "Snacks", costPrice = 0.90, salePrice = 1.75, stock = 18, unit = "bolsa"),
                Product(barcode = "7701234567897", name = "Refresco Cola 500ml", category = "Bebidas", costPrice = 0.65, salePrice = 1.30, stock = 45, unit = "botella"),
                Product(barcode = "7701234567898", name = "Galletas de Chocolate 120g", category = "Dulces", costPrice = 0.50, salePrice = 1.10, stock = 25, unit = "paquete"),
                Product(barcode = "7701234567899", name = "Jabón Líquido Antibacterial 500ml", category = "Limpieza", costPrice = 1.50, salePrice = 2.90, stock = 15, unit = "frasco")
            )
            productDao.insertProducts(sampleProducts)
        }
    }

    // --- Settings ---
    suspend fun getBusinessName(): String = withContext(Dispatchers.IO) {
        settingDao.getSetting(KEY_BUSINESS_NAME) ?: "MiPyME Comercial"
    }

    suspend fun setBusinessName(name: String) = withContext(Dispatchers.IO) {
        settingDao.setSetting(AppSetting(KEY_BUSINESS_NAME, name))
    }

    suspend fun getCurrencySymbol(): String = withContext(Dispatchers.IO) {
        settingDao.getSetting(KEY_CURRENCY) ?: "$"
    }

    suspend fun setCurrencySymbol(symbol: String) = withContext(Dispatchers.IO) {
        settingDao.setSetting(AppSetting(KEY_CURRENCY, symbol))
    }

    suspend fun getReceiptFooter(): String = withContext(Dispatchers.IO) {
        settingDao.getSetting(KEY_RECEIPT_FOOTER) ?: "¡Gracias por su compra!"
    }

    suspend fun setReceiptFooter(footer: String) = withContext(Dispatchers.IO) {
        settingDao.setSetting(AppSetting(KEY_RECEIPT_FOOTER, footer))
    }

    // --- Products ---
    fun getAllProducts(): Flow<List<Product>> = productDao.getAllProducts().flowOn(Dispatchers.IO)

    fun searchProducts(query: String): Flow<List<Product>> = productDao.searchProducts(query).flowOn(Dispatchers.IO)

    suspend fun getProductByBarcode(barcode: String): Product? = withContext(Dispatchers.IO) {
        productDao.getProductByBarcode(barcode.trim())
    }

    suspend fun saveProduct(product: Product): Long = withContext(Dispatchers.IO) {
        if (product.id == 0L) {
            productDao.insertProduct(product)
        } else {
            productDao.updateProduct(product)
            product.id
        }
    }

    suspend fun deleteProduct(product: Product) = withContext(Dispatchers.IO) {
        productDao.deleteProduct(product)
    }

    suspend fun adjustStock(productId: Long, quantityToAdd: Int) = withContext(Dispatchers.IO) {
        productDao.addStock(productId, quantityToAdd)
    }

    // --- Sales & POS ---
    data class CartItem(
        val product: Product,
        val quantity: Int
    ) {
        val subtotal: Double
            get() = product.salePrice * quantity

        val cost: Double
            get() = product.costPrice * quantity

        val profit: Double
            get() = subtotal - cost
    }

    suspend fun checkoutSale(
        cartItems: List<CartItem>,
        paymentMethod: String,
        customerName: String?,
        notes: String?
    ): SaleWithItems = withContext(Dispatchers.IO) {
        var totalAmount = 0.0
        var totalCost = 0.0

        for (item in cartItems) {
            totalAmount += item.subtotal
            totalCost += item.cost
        }

        val totalProfit = totalAmount - totalCost
        val count = saleDao.getTotalSalesCount() + 1
        val saleNumber = String.format(Locale.getDefault(), "V-%05d", count)

        val sale = Sale(
            saleNumber = saleNumber,
            timestamp = System.currentTimeMillis(),
            totalAmount = totalAmount,
            totalCost = totalCost,
            profit = totalProfit,
            paymentMethod = paymentMethod,
            customerName = customerName?.ifBlank { null },
            notes = notes?.ifBlank { null }
        )

        // Run atomic transaction:
        val saleId = saleDao.insertSale(sale)

        val saleItems = cartItems.map { cart ->
            // deduct stock
            productDao.deductStock(cart.product.id, cart.quantity)
            SaleItem(
                saleId = saleId,
                productId = cart.product.id,
                productBarcode = cart.product.barcode,
                productName = cart.product.name,
                unitCost = cart.product.costPrice,
                unitPrice = cart.product.salePrice,
                quantity = cart.quantity,
                subtotal = cart.subtotal,
                profit = cart.profit
            )
        }
        saleDao.insertSaleItems(saleItems)

        val persistedSale = sale.copy(id = saleId)
        SaleWithItems(sale = persistedSale, items = saleItems)
    }

    fun getRecentSales(limit: Int = 30): Flow<List<Sale>> =
        saleDao.getRecentSales(limit).flowOn(Dispatchers.IO)

    suspend fun getSaleDetails(saleId: Long): SaleWithItems? = withContext(Dispatchers.IO) {
        saleDao.getSaleWithItemsById(saleId)
    }

    // --- Accounting Calculations (Diario, Semanal, Mensual) ---

    fun observeSalesBetween(startTime: Long, endTime: Long): Flow<List<SaleWithItems>> =
        saleDao.getSalesBetweenDates(startTime, endTime).flowOn(Dispatchers.IO)

    suspend fun getAccountingSummary(
        periodType: AccountingPeriodType,
        targetTimestamp: Long = System.currentTimeMillis()
    ): AccountingSummary = withContext(Dispatchers.IO) {
        val calendar = Calendar.getInstance()
        calendar.timeInMillis = targetTimestamp

        val (startTime, endTime, title, subtitle) = when (periodType) {
            AccountingPeriodType.DIARIO -> {
                calendar.set(Calendar.HOUR_OF_DAY, 0)
                calendar.set(Calendar.MINUTE, 0)
                calendar.set(Calendar.SECOND, 0)
                calendar.set(Calendar.MILLISECOND, 0)
                val start = calendar.timeInMillis

                calendar.set(Calendar.HOUR_OF_DAY, 23)
                calendar.set(Calendar.MINUTE, 59)
                calendar.set(Calendar.SECOND, 59)
                calendar.set(Calendar.MILLISECOND, 999)
                val end = calendar.timeInMillis

                val df = SimpleDateFormat("EEEE, d 'de' MMMM yyyy", Locale("es", "ES"))
                Quadruple(start, end, "Contabilidad Diaria", df.format(Date(targetTimestamp)).replaceFirstChar { it.uppercase() })
            }
            AccountingPeriodType.SEMANAL -> {
                // Beginning of current week (Monday)
                calendar.firstDayOfWeek = Calendar.MONDAY
                calendar.set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
                calendar.set(Calendar.HOUR_OF_DAY, 0)
                calendar.set(Calendar.MINUTE, 0)
                calendar.set(Calendar.SECOND, 0)
                calendar.set(Calendar.MILLISECOND, 0)
                val start = calendar.timeInMillis

                calendar.add(Calendar.DAY_OF_WEEK, 6)
                calendar.set(Calendar.HOUR_OF_DAY, 23)
                calendar.set(Calendar.MINUTE, 59)
                calendar.set(Calendar.SECOND, 59)
                val end = calendar.timeInMillis

                val df = SimpleDateFormat("d MMM", Locale("es", "ES"))
                val weekSubtitle = "${df.format(Date(start))} - ${df.format(Date(end))}"
                Quadruple(start, end, "Contabilidad Semanal", "Semana del $weekSubtitle")
            }
            AccountingPeriodType.MENSUAL -> {
                calendar.set(Calendar.DAY_OF_MONTH, 1)
                calendar.set(Calendar.HOUR_OF_DAY, 0)
                calendar.set(Calendar.MINUTE, 0)
                calendar.set(Calendar.SECOND, 0)
                calendar.set(Calendar.MILLISECOND, 0)
                val start = calendar.timeInMillis

                val maxDay = calendar.getActualMaximum(Calendar.DAY_OF_MONTH)
                calendar.set(Calendar.DAY_OF_MONTH, maxDay)
                calendar.set(Calendar.HOUR_OF_DAY, 23)
                calendar.set(Calendar.MINUTE, 59)
                calendar.set(Calendar.SECOND, 59)
                val end = calendar.timeInMillis

                val df = SimpleDateFormat("MMMM yyyy", Locale("es", "ES"))
                Quadruple(start, end, "Contabilidad Mensual", df.format(Date(targetTimestamp)).replaceFirstChar { it.uppercase() })
            }
        }

        val salesWithItems = saleDao.getSalesBetweenDatesSync(startTime, endTime)

        var totalRev = 0.0
        var totalCost = 0.0
        val paymentMap = mutableMapOf<String, Double>()
        val productMap = mutableMapOf<String, TopProductSummary>()
        val salesList = mutableListOf<Sale>()

        for (saleWithItem in salesWithItems) {
            val sale = saleWithItem.sale
            salesList.add(sale)
            totalRev += sale.totalAmount
            totalCost += sale.totalCost

            val method = sale.paymentMethod
            paymentMap[method] = (paymentMap[method] ?: 0.0) + sale.totalAmount

            for (item in saleWithItem.items) {
                val current = productMap[item.productBarcode]
                if (current == null) {
                    productMap[item.productBarcode] = TopProductSummary(
                        productName = item.productName,
                        barcode = item.productBarcode,
                        quantitySold = item.quantity,
                        revenue = item.subtotal,
                        profit = item.profit
                    )
                } else {
                    productMap[item.productBarcode] = current.copy(
                        quantitySold = current.quantitySold + item.quantity,
                        revenue = current.revenue + item.subtotal,
                        profit = current.profit + item.profit
                    )
                }
            }
        }

        val netProfit = totalRev - totalCost
        val margin = if (totalRev > 0) (netProfit / totalRev) * 100.0 else 0.0
        val avgTicket = if (salesList.isNotEmpty()) totalRev / salesList.size else 0.0
        val topProducts = productMap.values.sortedByDescending { it.quantitySold }.take(10)

        // Generate period breakdown bars
        val periodBars = when (periodType) {
            AccountingPeriodType.DIARIO -> buildHourlyBreakdown(salesList, startTime)
            AccountingPeriodType.SEMANAL -> buildDailyBreakdown(salesList, startTime)
            AccountingPeriodType.MENSUAL -> buildWeeklyBreakdown(salesList, startTime, endTime)
        }

        AccountingSummary(
            title = title,
            periodSubtitle = subtitle,
            totalRevenue = totalRev,
            totalCost = totalCost,
            netProfit = netProfit,
            marginPercent = margin,
            salesCount = salesList.size,
            averageTicket = avgTicket,
            paymentBreakdown = paymentMap,
            topProducts = topProducts,
            periodBreakdown = periodBars,
            salesList = salesList
        )
    }

    private fun buildHourlyBreakdown(sales: List<Sale>, dayStart: Long): List<PeriodBarData> {
        val cal = Calendar.getInstance()
        val hourMap = mutableMapOf<Int, Pair<Double, Double>>() // hour -> (revenue, profit)
        for (h in 8..20) {
            hourMap[h] = Pair(0.0, 0.0)
        }
        for (sale in sales) {
            cal.timeInMillis = sale.timestamp
            val hour = cal.get(Calendar.HOUR_OF_DAY)
            val current = hourMap[hour] ?: Pair(0.0, 0.0)
            hourMap[hour] = Pair(current.first + sale.totalAmount, current.second + sale.profit)
        }
        return hourMap.entries.sortedBy { it.key }.map { (h, data) ->
            PeriodBarData(
                label = "${h}h",
                amount = data.first,
                profit = data.second
            )
        }
    }

    private fun buildDailyBreakdown(sales: List<Sale>, weekStart: Long): List<PeriodBarData> {
        val cal = Calendar.getInstance()
        val dayNames = arrayOf("Lun", "Mar", "Mié", "Jue", "Vie", "Sáb", "Dom")
        val dailyMap = dayNames.associateWith { Pair(0.0, 0.0) }.toMutableMap()

        val dayFormatter = SimpleDateFormat("EEE", Locale("es", "ES"))
        for (sale in sales) {
            cal.timeInMillis = sale.timestamp
            val dayStr = dayFormatter.format(Date(sale.timestamp)).replaceFirstChar { it.uppercase() }.take(3)
            val key = dayNames.firstOrNull { it.startsWith(dayStr, ignoreCase = true) } ?: dayStr
            val current = dailyMap[key] ?: Pair(0.0, 0.0)
            dailyMap[key] = Pair(current.first + sale.totalAmount, current.second + sale.profit)
        }

        return dayNames.map { name ->
            val data = dailyMap[name] ?: Pair(0.0, 0.0)
            PeriodBarData(label = name, amount = data.first, profit = data.second)
        }
    }

    private fun buildWeeklyBreakdown(sales: List<Sale>, monthStart: Long, monthEnd: Long): List<PeriodBarData> {
        val cal = Calendar.getInstance()
        val weeks = mutableListOf<PeriodBarData>()
        val weekTotals = mutableMapOf<Int, Pair<Double, Double>>()
        for (w in 1..5) {
            weekTotals[w] = Pair(0.0, 0.0)
        }

        for (sale in sales) {
            cal.timeInMillis = sale.timestamp
            val weekOfMonth = cal.get(Calendar.WEEK_OF_MONTH).coerceIn(1, 5)
            val current = weekTotals[weekOfMonth] ?: Pair(0.0, 0.0)
            weekTotals[weekOfMonth] = Pair(current.first + sale.totalAmount, current.second + sale.profit)
        }

        for (w in 1..5) {
            val data = weekTotals[w] ?: Pair(0.0, 0.0)
            weeks.add(PeriodBarData(label = "Sem $w", amount = data.first, profit = data.second))
        }
        return weeks
    }
}

private data class Quadruple<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
