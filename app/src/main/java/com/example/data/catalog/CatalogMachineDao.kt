package com.example.data.catalog

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface CatalogMachineDao {
    @Query("SELECT * FROM catalog_machines ORDER BY releaseYear DESC, releaseMonth DESC, name ASC")
    fun observeAll(): Flow<List<CatalogMachineEntity>>

    @Query("SELECT * FROM catalog_machines")
    suspend fun getAllOnce(): List<CatalogMachineEntity>

    @Query("SELECT COUNT(*) FROM catalog_machines")
    suspend fun count(): Int

    @Query("DELETE FROM catalog_machines")
    suspend fun deleteAll()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(machines: List<CatalogMachineEntity>)

    @Transaction
    suspend fun replaceCatalog(machines: List<CatalogMachineEntity>) {
        deleteAll()
        insertAll(machines)
    }
}
