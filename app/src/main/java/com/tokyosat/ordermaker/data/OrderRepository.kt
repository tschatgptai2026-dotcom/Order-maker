package com.tokyosat.ordermaker.data

import android.content.Context
import androidx.room.withTransaction
import com.tokyosat.ordermaker.util.CalcUtils
import com.tokyosat.ordermaker.util.CsvXlsxImporter
import kotlinx.coroutines.flow.Flow

data class DraftOrderLine(
    val localId: Long,
    val itemCode: String,
    val itemName: String,
    val unit: String = "PCS",
    val saleQty: String = "1",
    val focQty: String = "0",
    val unitPrice: String = "0.00"
)

class OrderRepository(private val db: AppDatabase) {
    private val companyDao = db.companyDao()
    private val itemDao = db.itemDao()
    private val orderDao = db.orderDao()

    suspend fun ensureSeeded() {
        companyDao.insertAllIgnore(AppDatabase.DEFAULT_COMPANIES)
    }

    suspend fun seedOrUpgradeBuiltInItems(context: Context, prefs: PrefsManager) {
        ensureSeeded()
        val targetVersion = AppDatabase.CATALOG_VERSION
        val installedVersion = prefs.settings.value.lastLoadedCatalogVersion
        val needsUpgrade = installedVersion < targetVersion

        val pairs = listOf(
            CompanyIds.TOKYO_SAT to "tokyosat_items.csv",
            CompanyIds.MAHABUB_PERFUMES to "mahabub_items.csv"
        )
        var allSucceeded = true
        for ((companyId, assetName) in pairs) {
            if (needsUpgrade || itemDao.getItemCount(companyId) == 0) {
                try {
                    val result = context.assets.open(assetName).use { stream ->
                        CsvXlsxImporter.parseCsv(stream, companyId)
                    }
                    if (result.items.isNotEmpty()) {
                        // Replace catalog so updated prices & new/removed items reflect Admin's release.
                        // Past orders in order_items keep their own snapshot prices and are untouched.
                        importItems(companyId, result.items, replaceAll = true)
                    } else {
                        allSucceeded = false
                    }
                } catch (_: Exception) {
                    allSucceeded = false
                }
            }
        }
        if (needsUpgrade && allSucceeded) {
            prefs.setLastLoadedCatalogVersion(targetVersion)
        }
    }

    suspend fun reloadBuiltInItems(context: Context, companyId: Long, replaceAll: Boolean): Int {
        val assetName = if (companyId == CompanyIds.MAHABUB_PERFUMES) {
            "mahabub_items.csv"
        } else {
            "tokyosat_items.csv"
        }
        val result = context.assets.open(assetName).use { stream ->
            CsvXlsxImporter.parseCsv(stream, companyId)
        }
        return importItems(companyId, result.items, replaceAll = replaceAll)
    }

    suspend fun updateItemPrice(itemId: Long, newPriceRaw: String) {
        val formatted = CalcUtils.formatMoneyPlain(CalcUtils.parseDecimal(newPriceRaw))
        itemDao.updateItemPrice(itemId, formatted)
    }

    fun observeCompanies(): Flow<List<CompanyEntity>> = companyDao.observeCompanies()
    fun observeCompany(companyId: Long): Flow<CompanyEntity?> = companyDao.observeCompany(companyId)
    suspend fun getCompany(companyId: Long): CompanyEntity? = companyDao.getCompany(companyId)
    suspend fun getAllCompanies(): List<CompanyEntity> = companyDao.getAllCompanies()
    suspend fun updateCompany(company: CompanyEntity) = companyDao.update(company)

    fun observeItems(companyId: Long): Flow<List<ItemEntity>> = itemDao.observeItemsByCompany(companyId)
    suspend fun getItems(companyId: Long): List<ItemEntity> = itemDao.getItemsByCompany(companyId)
    fun observeItemCount(companyId: Long): Flow<Int> = itemDao.observeItemCount(companyId)

    suspend fun saveItem(item: ItemEntity): Long = itemDao.upsert(
        item.copy(
            itemCode = item.itemCode.trim().uppercase(),
            itemName = item.itemName.trim(),
            unit = item.unit.trim().uppercase().ifEmpty { "PCS" },
            price = CalcUtils.formatMoneyPlain(CalcUtils.parseDecimal(item.price))
        )
    )

    suspend fun deleteItem(item: ItemEntity) = itemDao.delete(item)

    suspend fun importItems(
        companyId: Long,
        newItems: List<ItemEntity>,
        replaceAll: Boolean
    ): Int {
        val cleaned = newItems
            .map {
                it.copy(
                    id = 0,
                    companyId = companyId,
                    itemCode = it.itemCode.trim().uppercase(),
                    itemName = it.itemName.trim(),
                    unit = it.unit.trim().uppercase().ifEmpty { "PCS" },
                    price = CalcUtils.formatMoneyPlain(CalcUtils.parseDecimal(it.price))
                )
            }
            .filter { it.itemCode.isNotEmpty() && it.itemName.isNotEmpty() }
            .distinctBy { it.itemCode }

        db.withTransaction {
            if (replaceAll) {
                itemDao.deleteAllForCompany(companyId)
            }
            if (cleaned.isNotEmpty()) {
                itemDao.upsertAll(cleaned)
            }
        }
        return cleaned.size
    }

    fun observeOrders(companyId: Long): Flow<List<OrderWithItems>> =
        orderDao.observeOrdersByCompany(companyId)

    fun observeOrdersInRange(companyId: Long, startMs: Long, endMs: Long): Flow<List<OrderEntity>> =
        orderDao.observeOrdersInRange(companyId, startMs, endMs)

    suspend fun getOrderWithItems(orderId: Long): OrderWithItems? =
        orderDao.getOrderWithItems(orderId)

    suspend fun getOrdersInRange(companyId: Long?, startMs: Long, endMs: Long): List<OrderWithItems> =
        if (companyId == null) orderDao.getOrdersInRangeAll(startMs, endMs)
        else orderDao.getOrdersInRangeForCompany(companyId, startMs, endMs)

    suspend fun getCustomerSuggestions(companyId: Long): List<CustomerSuggestion> =
        orderDao.getCustomerSuggestions(companyId)

    suspend fun saveOrder(
        existingOrderId: Long?,
        companyId: Long,
        invoiceType: InvoiceType,
        carNo: String,
        salesmanId: String = "",
        salesmanName: String = "",
        customerCode: String,
        customerName: String,
        notes: String,
        vatRatePercent: String,
        lines: List<DraftOrderLine>,
        existingOrderNumber: String? = null,
        existingTimestamp: Long? = null
    ): Long {
        val vatRate = CalcUtils.parseDecimal(vatRatePercent.ifBlank { "5" })
        val summary = CalcUtils.calculateOrder(lines, vatRate)

        return db.withTransaction {
            val company = companyDao.getCompany(companyId)
                ?: throw IllegalStateException("Company not found")

            val orderNumber: String
            val orderTimestamp: Long

            if (existingOrderId != null && existingOrderNumber != null) {
                orderNumber = existingOrderNumber
                orderTimestamp = existingTimestamp ?: System.currentTimeMillis()
            } else {
                val seq = company.nextOrderSeq.coerceAtLeast(1)
                orderNumber = "${company.orderPrefix}${seq.toString().padStart(4, '0')}"
                orderTimestamp = System.currentTimeMillis()
                companyDao.updateNextOrderSeq(companyId, seq + 1)
            }

            val safeCustomer = customerCode.trim().replace(Regex("[^A-Za-z0-9_-]"), "_")
                .ifEmpty { "CUST" }
            val pdfName = "${company.key}_${orderNumber}_${safeCustomer}.pdf"

            val entity = OrderEntity(
                id = existingOrderId ?: 0L,
                companyId = companyId,
                orderNumber = orderNumber,
                orderTimestamp = orderTimestamp,
                invoiceType = invoiceType.name,
                carNo = carNo.trim(),
                salesmanId = salesmanId.trim().uppercase(),
                salesmanName = salesmanName.trim(),
                customerCode = customerCode.trim().uppercase(),
                customerName = customerName.trim(),
                subtotal = CalcUtils.formatMoneyPlain(summary.subtotal),
                vatTotal = CalcUtils.formatMoneyPlain(summary.vatTotal),
                grandTotal = CalcUtils.formatMoneyPlain(summary.grandTotal),
                totalSaleQty = CalcUtils.formatQty(summary.totalSaleQty),
                totalFocQty = CalcUtils.formatQty(summary.totalFocQty),
                vatRatePercent = CalcUtils.formatQty(vatRate),
                notes = notes.trim(),
                pdfFileName = pdfName
            )

            val savedOrderId = orderDao.insertOrder(entity)
            if (existingOrderId != null) {
                orderDao.deleteItemsForOrder(savedOrderId)
            }
            val itemEntities = summary.lines.map { calcLine ->
                OrderItemEntity(
                    orderId = savedOrderId,
                    itemCode = calcLine.line.itemCode.trim().uppercase(),
                    itemName = calcLine.line.itemName.trim(),
                    unit = calcLine.line.unit.trim().uppercase().ifEmpty { "PCS" },
                    saleQty = CalcUtils.formatQty(calcLine.saleQty),
                    focQty = CalcUtils.formatQty(calcLine.focQty),
                    unitPrice = CalcUtils.formatMoneyPlain(calcLine.unitPrice),
                    lineSubtotal = CalcUtils.formatMoneyPlain(calcLine.lineSubtotal),
                    lineVat = CalcUtils.formatMoneyPlain(calcLine.lineVat),
                    lineTotal = CalcUtils.formatMoneyPlain(calcLine.lineTotal)
                )
            }
            orderDao.insertOrderItems(itemEntities)
            savedOrderId
        }
    }

    suspend fun deleteOrder(orderId: Long) = orderDao.deleteOrderById(orderId)

    suspend fun getBackupSnapshot(): Triple<List<CompanyEntity>, List<ItemEntity>, List<OrderWithItems>> {
        return Triple(
            companyDao.getAllCompanies(),
            itemDao.getAllItems(),
            orderDao.getAllOrdersWithItems()
        )
    }

    suspend fun restoreBackup(
        companies: List<CompanyEntity>,
        items: List<ItemEntity>,
        orders: List<OrderWithItems>
    ) {
        db.withTransaction {
            orderDao.deleteAllOrderItems()
            orderDao.deleteAllOrders()
            itemDao.deleteAll()
            if (companies.isNotEmpty()) {
                companyDao.upsertAll(companies)
            } else {
                companyDao.insertAllIgnore(AppDatabase.DEFAULT_COMPANIES)
            }
            if (items.isNotEmpty()) {
                itemDao.upsertAll(items)
            }
            for (ow in orders) {
                val newOrderId = orderDao.insertOrder(ow.order.copy(id = 0))
                val fixedItems = ow.items.map { it.copy(id = 0, orderId = newOrderId) }
                if (fixedItems.isNotEmpty()) {
                    orderDao.insertOrderItems(fixedItems)
                }
            }
        }
    }
}
