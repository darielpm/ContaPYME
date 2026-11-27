package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "app_settings")
data class AppSetting(
    @PrimaryKey
    val key: String,
    val value: String
)

data class AccountingSummary(
    val title: String,
    val periodSubtitle: String,
    val totalRevenue: Double,
    val totalCost: Double,
    val netProfit: Double,
    val marginPercent: Double,
    val salesCount: Int,
    val averageTicket: Double,
    val paymentBreakdown: Map<String, Double> = emptyMap(),
    val topProducts: List<TopProductSummary> = emptyList(),
    val periodBreakdown: List<PeriodBarData> = emptyList(),
    val salesList: List<Sale> = emptyList()
)

data class TopProductSummary(
    val productName: String,
    val barcode: String,
    val quantitySold: Int,
    val revenue: Double,
    val profit: Double
)

data class PeriodBarData(
    val label: String,
    val amount: Double,
    val profit: Double
)

enum class AccountingPeriodType {
    DIARIO,
    SEMANAL,
    MENSUAL
}
