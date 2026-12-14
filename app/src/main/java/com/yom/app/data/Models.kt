package com.yom.app.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "tasks")
data class TaskEntity(@PrimaryKey(autoGenerate = true) val id: Long = 0, val text: String, val done: Boolean = false, @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis())

@Entity(tableName = "water")
data class WaterEntity(@PrimaryKey val date: String, val count: Int)

@Entity(tableName = "expenses")
data class ExpenseEntity(@PrimaryKey(autoGenerate = true) val id: Long = 0, val amount: Double, val label: String = "", @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis())

@Dao interface YomDao {
    @Query("SELECT * FROM tasks ORDER BY created_at ASC, id ASC") fun tasks(): Flow<List<TaskEntity>>
    @Insert suspend fun addTask(task: TaskEntity)
    @Update suspend fun updateTask(task: TaskEntity)
    @Query("DELETE FROM tasks WHERE id = :id") suspend fun deleteTask(id: Long)
    @Query("DELETE FROM tasks") suspend fun clearTasks()

    @Query("SELECT * FROM water WHERE date = :date LIMIT 1") suspend fun waterFor(date: String): WaterEntity?
    @Query("SELECT * FROM water WHERE date = :date LIMIT 1") fun waterFlow(date: String): Flow<WaterEntity?>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun setWater(value: WaterEntity)
    @Query("DELETE FROM water") suspend fun clearWater()

    @Query("SELECT * FROM expenses ORDER BY created_at DESC") fun expenses(): Flow<List<ExpenseEntity>>
    @Insert suspend fun addExpense(expense: ExpenseEntity)
    @Query("DELETE FROM expenses WHERE id = :id") suspend fun deleteExpense(id: Long)
    @Query("DELETE FROM expenses") suspend fun clearExpenses()
    @Query("DELETE FROM water WHERE date < :date") suspend fun pruneWater(date: String)
}

@Database(entities = [TaskEntity::class, WaterEntity::class, ExpenseEntity::class], version = 1, exportSchema = false)
abstract class YomDatabase : RoomDatabase() {
    abstract fun dao(): YomDao
    companion object {
        @Volatile private var INSTANCE: YomDatabase? = null
        fun get(context: android.content.Context): YomDatabase = INSTANCE ?: synchronized(this) {
            INSTANCE ?: Room.databaseBuilder(context.applicationContext, YomDatabase::class.java, "yom.db").build().also { INSTANCE = it }
        }
    }
}
