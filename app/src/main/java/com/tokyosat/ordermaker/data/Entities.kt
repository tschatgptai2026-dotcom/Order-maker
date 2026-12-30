package com.tokyosat.ordermaker.data

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

object CompanyIds {
    const val TOKYO_SAT = 1L
    const val MAHABUB_PERFUMES = 2L
}

enum class InvoiceType(val label: String) {
    CREDIT("CREDIT"),
    CASH("CASH"),
    ADVANCE("ADVANCE");

    companion object {
        fun fromString(value: String): InvoiceType {
            return entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: CASH
        }
    }
}

@Entity(tableName = "companies")
data class CompanyEntity(
    @PrimaryKey val id: Long,
    val key: String,
    val nameEn: String,
    val nameAr: String,
    val taglineEn: String,
    val taglineAr: String,
    val tel: String,
    val telAr: String,
    val fax: String,
    val faxAr: String,
    val poBox: String,
    val shopNo: String,
    val addressLine1: String,
    val addressLine2: String,
    val addressLine1Ar: String,
    val addressLine2Ar: String,
    val email: String,
    val trn: String,
    val orderPrefix: String,
    val nextOrderSeq: Int
)

@Entity(
    tableName = "items",
    indices = [
        Index(value = ["companyId", "itemCode"], unique = true),
        Index(value = ["companyId", "itemName"])
    ]
)
data class ItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val companyId: Long,
    val itemCode: String,
    val itemName: String,
    val unit: String = "PCS",
    val price: String = "0.00"
)

@Entity(
    tableName = "orders",
    indices = [
        Index(value = ["companyId", "orderTimestamp"]),
        Index(value = ["orderNumber"])
    ]
)
data class OrderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val companyId: Long,
    val orderNumber: String,
    val orderTimestamp: Long,
    val invoiceType: String,
    val carNo: String,
    val salesmanId: String = "",
    val salesmanName: String = "",
    val customerCode: String,
    val customerName: String,
    val subtotal: String,
    val vatTotal: String,
    val grandTotal: String,
    val totalSaleQty: String,
    val totalFocQty: String,
    val vatRatePercent: String = "5",
    val notes: String = "",
    val pdfFileName: String = ""
)

@Entity(
    tableName = "order_items",
    foreignKeys = [
        ForeignKey(
            entity = OrderEntity::class,
            parentColumns = ["id"],
            childColumns = ["orderId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["orderId"])]
)
data class OrderItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val orderId: Long,
    val itemCode: String,
    val itemName: String,
    val unit: String = "PCS",
    val saleQty: String,
    val focQty: String,
    val unitPrice: String,
    val lineSubtotal: String,
    val lineVat: String,
    val lineTotal: String
)

data class OrderWithItems(
    @Embedded val order: OrderEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "orderId"
    )
    val items: List<OrderItemEntity>
)

data class CustomerSuggestion(
    val customerCode: String,
    val customerName: String
)
