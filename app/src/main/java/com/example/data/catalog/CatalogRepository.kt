package com.example.data.catalog

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

class CatalogRepository(
    private val dao: CatalogMachineDao
) {
    fun observeCatalogMachines(): Flow<List<CatalogMachineEntity>> = dao.observeAll()

    suspend fun ensureSeeded() = withContext(Dispatchers.IO) {
        val target = CatalogSeedData.machines
        val existingByCode = dao.getAllOnce().associateBy { it.code }
        val targetByCode = target.associateBy { it.code }
        if (existingByCode != targetByCode) {
            dao.replaceCatalog(target)
        }
    }
}
