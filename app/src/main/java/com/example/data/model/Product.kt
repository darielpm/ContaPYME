package com.example.data.model

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "products",
    indices = [Index(value = ["barcode"], unique = true)]
)
data class Product(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val barcode: String,
    val name: String,
    val category: String = "General",
    val costPrice: Double,
    val salePrice: Double,
    val stock: Int = 0,
    val unit: String = "und"
) {
    val profitPerUnit: Double
        get() = salePrice - costPrice

    val marginPercent: Double
        get() = if (salePrice > 0) ((salePrice - costPrice) / salePrice) * 100.0 else 0.0
}
