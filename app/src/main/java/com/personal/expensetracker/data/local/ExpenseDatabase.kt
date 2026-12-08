package com.personal.expensetracker.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import com.personal.expensetracker.domain.AvailableBalances
import com.personal.expensetracker.domain.PaymentMethod
import com.personal.expensetracker.domain.Transaction
import com.personal.expensetracker.domain.TransactionType
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "transactions", indices = [Index("timestamp")])
data class TransactionRow(
    @PrimaryKey val id: String,
    val amount: Long,
    val description: String,
    val method: String,
    val type: String,
    val timestamp: Long,
) {
    fun model() = Transaction(
        id, amount, description, PaymentMethod.valueOf(method), TransactionType.valueOf(type), timestamp,
    )
}

fun Transaction.row() = TransactionRow(id, amount, description, method.name, type.name, timestamp)

@Entity(tableName = "available_balances")
data class BalanceRow(
    @PrimaryKey val id: Int = 1,
    val creditCard: Long = 0,
    val cash: Long = 0,
) {
    fun model() = AvailableBalances(creditCard, cash)
}

fun AvailableBalances.row() = BalanceRow(creditCard = creditCard, cash = cash)

@Entity(tableName = "balance_adjustments")
data class BalanceAdjustmentRow(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val method: String,
    val previousAmount: Long,
    val newAmount: Long,
    val timestamp: Long,
)

@Dao
interface LedgerDao {
    @Query("SELECT * FROM transactions ORDER BY timestamp DESC, id DESC")
    fun observeTransactions(): Flow<List<TransactionRow>>

    @Query("SELECT * FROM transactions ORDER BY timestamp DESC, id DESC")
    suspend fun transactions(): List<TransactionRow>

    @Query("SELECT * FROM transactions WHERE id = :id")
    suspend fun transaction(id: String): TransactionRow?

    @Insert
    suspend fun insert(row: TransactionRow)

    @Update
    suspend fun update(row: TransactionRow)

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun delete(id: String)

    @Query("SELECT * FROM available_balances WHERE id = 1")
    fun observeBalances(): Flow<BalanceRow?>

    @Query("SELECT * FROM available_balances WHERE id = 1")
    suspend fun balances(): BalanceRow?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveBalances(row: BalanceRow)

    @Insert
    suspend fun insertAdjustment(row: BalanceAdjustmentRow)

    @Query("SELECT * FROM balance_adjustments ORDER BY id")
    suspend fun adjustments(): List<BalanceAdjustmentRow>
}

@Database(
    entities = [TransactionRow::class, BalanceRow::class, BalanceAdjustmentRow::class],
    version = 1,
    exportSchema = true,
)
abstract class ExpenseDatabase : RoomDatabase() {
    abstract fun ledger(): LedgerDao

    companion object {
        @Volatile private var instance: ExpenseDatabase? = null

        fun get(context: Context): ExpenseDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext,
                ExpenseDatabase::class.java,
                "expense-tracker.db",
            ).build().also { instance = it }
        }
    }
}
