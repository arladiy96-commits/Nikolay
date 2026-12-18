package kz.nikolay.vault

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity
data class Entry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: String, val category: Int, val income: Long, val cost: Long, val note: String
)

@Dao
interface Ledger {
    @Query("SELECT * FROM Entry ORDER BY date DESC, id DESC")
    fun observe(): Flow<List<Entry>>
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(item: Entry)
    @Delete suspend fun remove(item: Entry)
}

@Database(entities = [Entry::class], version = 1, exportSchema = false)
abstract class VaultDb : RoomDatabase() {
    abstract fun ledger(): Ledger
}

fun List<Entry>.net() = sumOf { it.income - it.cost }
fun List<Entry>.month(key: String) = filter { it.date.startsWith(key) }
