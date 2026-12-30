package com.tokyosat.ordermaker.util

import android.content.Context
import android.net.Uri
import com.tokyosat.ordermaker.data.CompanyEntity
import com.tokyosat.ordermaker.data.ItemEntity
import com.tokyosat.ordermaker.data.OrderEntity
import com.tokyosat.ordermaker.data.OrderItemEntity
import com.tokyosat.ordermaker.data.OrderRepository
import com.tokyosat.ordermaker.data.OrderWithItems
import com.tokyosat.ordermaker.data.PrefsManager
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class RestoreSummary(
    val itemCount: Int,
    val orderCount: Int
)

object BackupManager {

    suspend fun createBackupZip(
        context: Context,
        repository: OrderRepository,
        prefs: PrefsManager
    ): File {
        val (companies, items, orders) = repository.getBackupSnapshot()
        val settings = prefs.settings.value

        val dir = File(context.filesDir, "backups").apply { mkdirs() }
        val file = File(dir, "order_maker_backup_${CalcUtils.formatDateFile(System.currentTimeMillis())}.zip")

        val metaJson = JSONObject().apply {
            put("version", 2)
            put("createdAt", System.currentTimeMillis())
            put("carNo", settings.carNo)
            put("salesmanId", settings.salesmanId)
            put("salesmanName", settings.salesmanName)
            put("vatPercent", settings.defaultVatPercent)
            put("defaultUnit", settings.defaultUnit)
            put("appUpdateUrl", settings.appUpdateUrl)
        }

        val companiesArr = JSONArray()
        for (c in companies) {
            companiesArr.put(JSONObject().apply {
                put("id", c.id)
                put("key", c.key)
                put("nameEn", c.nameEn)
                put("nameAr", c.nameAr)
                put("taglineEn", c.taglineEn)
                put("taglineAr", c.taglineAr)
                put("tel", c.tel)
                put("telAr", c.telAr)
                put("fax", c.fax)
                put("faxAr", c.faxAr)
                put("poBox", c.poBox)
                put("shopNo", c.shopNo)
                put("addressLine1", c.addressLine1)
                put("addressLine2", c.addressLine2)
                put("addressLine1Ar", c.addressLine1Ar)
                put("addressLine2Ar", c.addressLine2Ar)
                put("email", c.email)
                put("trn", c.trn)
                put("orderPrefix", c.orderPrefix)
                put("nextOrderSeq", c.nextOrderSeq)
            })
        }

        val itemsArr = JSONArray()
        for (it in items) {
            itemsArr.put(JSONObject().apply {
                put("companyId", it.companyId)
                put("itemCode", it.itemCode)
                put("itemName", it.itemName)
                put("unit", it.unit)
                put("price", it.price)
            })
        }

        val ordersArr = JSONArray()
        for (ow in orders) {
            val o = ow.order
            val oiArr = JSONArray()
            for (oi in ow.items) {
                oiArr.put(JSONObject().apply {
                    put("itemCode", oi.itemCode)
                    put("itemName", oi.itemName)
                    put("unit", oi.unit)
                    put("saleQty", oi.saleQty)
                    put("focQty", oi.focQty)
                    put("unitPrice", oi.unitPrice)
                    put("lineSubtotal", oi.lineSubtotal)
                    put("lineVat", oi.lineVat)
                    put("lineTotal", oi.lineTotal)
                })
            }
            ordersArr.put(JSONObject().apply {
                put("companyId", o.companyId)
                put("orderNumber", o.orderNumber)
                put("orderTimestamp", o.orderTimestamp)
                put("invoiceType", o.invoiceType)
                put("carNo", o.carNo)
                put("salesmanId", o.salesmanId)
                put("salesmanName", o.salesmanName)
                put("customerCode", o.customerCode)
                put("customerName", o.customerName)
                put("subtotal", o.subtotal)
                put("vatTotal", o.vatTotal)
                put("grandTotal", o.grandTotal)
                put("totalSaleQty", o.totalSaleQty)
                put("totalFocQty", o.totalFocQty)
                put("vatRatePercent", o.vatRatePercent)
                put("notes", o.notes)
                put("pdfFileName", o.pdfFileName)
                put("items", oiArr)
            })
        }

        ZipOutputStream(FileOutputStream(file)).use { zos ->
            writeZipEntry(zos, "metadata.json", metaJson.toString(2))
            writeZipEntry(zos, "companies.json", companiesArr.toString(2))
            writeZipEntry(zos, "items.json", itemsArr.toString(2))
            writeZipEntry(zos, "orders.json", ordersArr.toString(2))
        }
        return file
    }

    suspend fun restoreBackupZip(
        context: Context,
        uri: Uri,
        repository: OrderRepository,
        prefs: PrefsManager
    ): RestoreSummary {
        val entries = mutableMapOf<String, String>()
        context.contentResolver.openInputStream(uri)?.use { stream ->
            ZipInputStream(stream).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    entries[entry.name] = zis.readBytes().toString(Charsets.UTF_8)
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
        } ?: throw IllegalStateException("Could not open backup file")

        val metaStr = entries["metadata.json"]
            ?: throw IllegalStateException("Invalid backup file (missing metadata.json)")
        val meta = JSONObject(metaStr)

        val companies = mutableListOf<CompanyEntity>()
        entries["companies.json"]?.let { s ->
            val arr = JSONArray(s)
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                companies.add(
                    CompanyEntity(
                        id = obj.getLong("id"),
                        key = obj.optString("key"),
                        nameEn = obj.optString("nameEn"),
                        nameAr = obj.optString("nameAr"),
                        taglineEn = obj.optString("taglineEn"),
                        taglineAr = obj.optString("taglineAr"),
                        tel = obj.optString("tel"),
                        telAr = obj.optString("telAr"),
                        fax = obj.optString("fax"),
                        faxAr = obj.optString("faxAr"),
                        poBox = obj.optString("poBox"),
                        shopNo = obj.optString("shopNo"),
                        addressLine1 = obj.optString("addressLine1"),
                        addressLine2 = obj.optString("addressLine2"),
                        addressLine1Ar = obj.optString("addressLine1Ar"),
                        addressLine2Ar = obj.optString("addressLine2Ar"),
                        email = obj.optString("email"),
                        trn = obj.optString("trn"),
                        orderPrefix = obj.optString("orderPrefix"),
                        nextOrderSeq = obj.optInt("nextOrderSeq", 1)
                    )
                )
            }
        }

        val items = mutableListOf<ItemEntity>()
        entries["items.json"]?.let { s ->
            val arr = JSONArray(s)
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                items.add(
                    ItemEntity(
                        companyId = obj.getLong("companyId"),
                        itemCode = obj.getString("itemCode"),
                        itemName = obj.getString("itemName"),
                        unit = obj.optString("unit", "PCS"),
                        price = obj.optString("price", "0.00")
                    )
                )
            }
        }

        val orders = mutableListOf<OrderWithItems>()
        entries["orders.json"]?.let { s ->
            val arr = JSONArray(s)
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val order = OrderEntity(
                    companyId = obj.getLong("companyId"),
                    orderNumber = obj.getString("orderNumber"),
                    orderTimestamp = obj.getLong("orderTimestamp"),
                    invoiceType = obj.optString("invoiceType", "CASH"),
                    carNo = obj.optString("carNo"),
                    salesmanId = obj.optString("salesmanId"),
                    salesmanName = obj.optString("salesmanName"),
                    customerCode = obj.optString("customerCode"),
                    customerName = obj.optString("customerName"),
                    subtotal = obj.optString("subtotal", "0.00"),
                    vatTotal = obj.optString("vatTotal", "0.00"),
                    grandTotal = obj.optString("grandTotal", "0.00"),
                    totalSaleQty = obj.optString("totalSaleQty", "0"),
                    totalFocQty = obj.optString("totalFocQty", "0"),
                    vatRatePercent = obj.optString("vatRatePercent", "5"),
                    notes = obj.optString("notes"),
                    pdfFileName = obj.optString("pdfFileName")
                )
                val oiArr = obj.optJSONArray("items") ?: JSONArray()
                val oiList = mutableListOf<OrderItemEntity>()
                for (j in 0 until oiArr.length()) {
                    val io = oiArr.getJSONObject(j)
                    oiList.add(
                        OrderItemEntity(
                            orderId = 0,
                            itemCode = io.getString("itemCode"),
                            itemName = io.getString("itemName"),
                            unit = io.optString("unit", "PCS"),
                            saleQty = io.optString("saleQty", "0"),
                            focQty = io.optString("focQty", "0"),
                            unitPrice = io.optString("unitPrice", "0.00"),
                            lineSubtotal = io.optString("lineSubtotal", "0.00"),
                            lineVat = io.optString("lineVat", "0.00"),
                            lineTotal = io.optString("lineTotal", "0.00")
                        )
                    )
                }
                orders.add(OrderWithItems(order, oiList))
            }
        }

        repository.restoreBackup(companies, items, orders)
        prefs.restoreFromBackup(
            carNo = meta.optString("carNo", ""),
            vatPercent = meta.optString("vatPercent", "5"),
            defaultUnit = meta.optString("defaultUnit", "PCS"),
            salesmanId = meta.optString("salesmanId", ""),
            salesmanName = meta.optString("salesmanName", ""),
            appUpdateUrl = meta.optString("appUpdateUrl", "")
        )
        return RestoreSummary(items.size, orders.size)
    }

    private fun writeZipEntry(zos: ZipOutputStream, name: String, content: String) {
        zos.putNextEntry(ZipEntry(name))
        zos.write(content.toByteArray(Charsets.UTF_8))
        zos.closeEntry()
    }
}
