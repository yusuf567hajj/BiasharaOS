package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "offline_sales_queue")
data class OfflineSaleEntity(
    @PrimaryKey val clientTxnId: String,
    val businessId: String,
    val ownerId: String,
    val receiptNumber: String,
    val itemsSummary: String,
    val itemCount: Int,
    val itemsJson: String, // JSON array of {productId, productName, qty, unitPrice, costPrice}
    val subtotal: Double,
    val discountAmount: Double,
    val taxAmount: Double,
    val totalAmount: Double,
    val cogsTotal: Double,
    val amountPaid: Double,
    val balanceDue: Double,
    val paymentMethod: String,
    val paymentReference: String?,
    val customerId: String?,
    val customerName: String?,
    val branchName: String?,
    val cashierUid: String,
    val cashierName: String,
    val syncState: String, // PENDING_SYNC, SYNCED, FAILED, REQUIRES_REVIEW
    val errorMessage: String?,
    val createdAtEpochMs: Long
)

@Dao
interface OfflineOutboxDao {
    @Query("SELECT * FROM offline_sales_queue WHERE businessId = :businessId ORDER BY createdAtEpochMs DESC")
    fun observeOutbox(businessId: String): Flow<List<OfflineSaleEntity>>

    @Query("SELECT * FROM offline_sales_queue WHERE businessId = :businessId AND syncState IN ('PENDING_SYNC', 'FAILED') ORDER BY createdAtEpochMs ASC")
    suspend fun getPendingForSync(businessId: String): List<OfflineSaleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(sale: OfflineSaleEntity)

    @Query("UPDATE offline_sales_queue SET syncState = :syncState, errorMessage = :errorMessage WHERE clientTxnId = :clientTxnId")
    suspend fun updateSyncState(clientTxnId: String, syncState: String, errorMessage: String?)

    @Query("DELETE FROM offline_sales_queue WHERE clientTxnId = :clientTxnId")
    suspend fun deleteById(clientTxnId: String)
}

@Database(entities = [OfflineSaleEntity::class], version = 1, exportSchema = false)
abstract class OfflineDatabase : RoomDatabase() {
    abstract fun offlineOutboxDao(): OfflineOutboxDao

    companion object {
        @Volatile
        private var INSTANCE: OfflineDatabase? = null

        fun getInstance(context: Context): OfflineDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    OfflineDatabase::class.java,
                    "biashara_offline_db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
