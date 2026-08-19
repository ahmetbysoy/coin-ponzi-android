package com.ramazanflow.core.database

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import com.ramazanflow.core.model.FlowAggregateRecord
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "flow_aggregates", primaryKeys = ["symbol", "bucketStart"])
data class FlowAggregateEntity(
    val symbol: String,
    val bucketStart: Long,
    val buyNotionalMicros: Long,
    val sellNotionalMicros: Long,
    val tradeCount: Int,
    val vwapMicros: Long,
)

fun FlowAggregateRecord.toEntity() = FlowAggregateEntity(
    symbol, bucketStart, buyNotionalMicros, sellNotionalMicros, tradeCount, vwapMicros,
)

@Dao
interface FlowAggregateDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: FlowAggregateEntity)

    @Query("SELECT * FROM flow_aggregates WHERE symbol = :symbol AND bucketStart >= :since ORDER BY bucketStart ASC")
    fun observeSince(symbol: String, since: Long): Flow<List<FlowAggregateEntity>>

    @Query("DELETE FROM flow_aggregates WHERE bucketStart < :before")
    suspend fun deleteBefore(before: Long)
}

@Database(entities = [FlowAggregateEntity::class], version = 1, exportSchema = true)
abstract class TradingDatabase : RoomDatabase() {
    abstract fun flowAggregateDao(): FlowAggregateDao
}
