package com.tokyosat.ordermaker.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface CompanyDao {
    @Query("SELECT * FROM companies ORDER BY id ASC")
    fun observeCompanies(): Flow<List<CompanyEntity>>

    @Query("SELECT * FROM companies ORDER BY id ASC")
    suspend fun getAllCompanies(): List<CompanyEntity>

    @Query("SELECT * FROM companies WHERE id = :id LIMIT 1")
    fun observeCompany(id: Long): Flow<CompanyEntity?>

    @Query("SELECT * FROM companies WHERE id = :id LIMIT 1")
    suspend fun getCompany(id: Long): CompanyEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIgnore(companies: List<CompanyEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(companies: List<CompanyEntity>)

    @Update
    suspend fun update(company: CompanyEntity)

    @Query("UPDATE companies SET nextOrderSeq = :nextSeq WHERE id = :companyId")
    suspend fun updateNextOrderSeq(companyId: Long, nextSeq: Int)
}

@Dao
interface ItemDao {
    @Query("SELECT * FROM items WHERE companyId = :companyId ORDER BY itemCode ASC")
    fun observeItemsByCompany(companyId: Long): Flow<List<ItemEntity>>

    @Query("SELECT * FROM items WHERE companyId = :companyId ORDER BY itemCode ASC")
    suspend fun getItemsByCompany(companyId: Long): List<ItemEntity>

    @Query("SELECT * FROM items ORDER BY companyId ASC, itemCode ASC")
    suspend fun getAllItems(): List<ItemEntity>

    @Query("SELECT COUNT(*) FROM items WHERE companyId = :companyId")
    fun observeItemCount(companyId: Long): Flow<Int>

    @Query("SELECT COUNT(*) FROM items WHERE companyId = :companyId")
    suspend fun getItemCount(companyId: Long): Int

    @Query("UPDATE items SET price = :newPrice WHERE id = :itemId")
    suspend fun updateItemPrice(itemId: Long, newPrice: String)

    @Query("SELECT * FROM items WHERE companyId = :companyId AND itemCode = :itemCode LIMIT 1")
    suspend fun getItemByCode(companyId: Long, itemCode: String): ItemEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: ItemEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<ItemEntity>)

    @Delete
    suspend fun delete(item: ItemEntity)

    @Query("DELETE FROM items WHERE companyId = :companyId")
    suspend fun deleteAllForCompany(companyId: Long)

    @Query("DELETE FROM items")
    suspend fun deleteAll()
}

@Dao
interface OrderDao {
    @Transaction
    @Query("SELECT * FROM orders WHERE companyId = :companyId ORDER BY orderTimestamp DESC, id DESC")
    fun observeOrdersByCompany(companyId: Long): Flow<List<OrderWithItems>>

    @Transaction
    @Query("SELECT * FROM orders WHERE id = :orderId LIMIT 1")
    suspend fun getOrderWithItems(orderId: Long): OrderWithItems?

    @Transaction
    @Query("SELECT * FROM orders ORDER BY orderTimestamp DESC, id DESC")
    suspend fun getAllOrdersWithItems(): List<OrderWithItems>

    @Transaction
    @Query("SELECT * FROM orders WHERE companyId = :companyId AND orderTimestamp >= :startMs AND orderTimestamp <= :endMs ORDER BY orderTimestamp ASC, id ASC")
    suspend fun getOrdersInRangeForCompany(companyId: Long, startMs: Long, endMs: Long): List<OrderWithItems>

    @Transaction
    @Query("SELECT * FROM orders WHERE orderTimestamp >= :startMs AND orderTimestamp <= :endMs ORDER BY companyId ASC, orderTimestamp ASC, id ASC")
    suspend fun getOrdersInRangeAll(startMs: Long, endMs: Long): List<OrderWithItems>

    @Query("SELECT COUNT(*) FROM orders WHERE companyId = :companyId AND orderTimestamp >= :startMs AND orderTimestamp <= :endMs")
    fun observeOrderCountInRange(companyId: Long, startMs: Long, endMs: Long): Flow<Int>

    @Query("SELECT DISTINCT customerCode, customerName FROM orders WHERE companyId = :companyId AND (customerCode != '' OR customerName != '') ORDER BY id DESC")
    suspend fun getCustomerSuggestions(companyId: Long): List<CustomerSuggestion>

    @Query("SELECT * FROM orders WHERE companyId = :companyId AND orderTimestamp >= :startMs AND orderTimestamp <= :endMs")
    fun observeOrdersInRange(companyId: Long, startMs: Long, endMs: Long): Flow<List<OrderEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrder(order: OrderEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrderItems(items: List<OrderItemEntity>)

    @Query("DELETE FROM order_items WHERE orderId = :orderId")
    suspend fun deleteItemsForOrder(orderId: Long)

    @Query("DELETE FROM orders WHERE id = :orderId")
    suspend fun deleteOrderById(orderId: Long)

    @Query("DELETE FROM orders")
    suspend fun deleteAllOrders()

    @Query("DELETE FROM order_items")
    suspend fun deleteAllOrderItems()
}
