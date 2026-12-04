package com.example.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File

class HistoryRepository(private val dao: HistoryDao) {
    val allVideos: Flow<List<HistoryVideoEntity>> = dao.observeAll()

    suspend fun insert(item: HistoryVideoEntity): Long = dao.insert(item)

    suspend fun delete(item: HistoryVideoEntity) {
        withContext(Dispatchers.IO) {
            runCatching { File(item.filePath).delete() }
        }
        dao.deleteById(item.id)
    }

    suspend fun clearAll(items: List<HistoryVideoEntity>) {
        withContext(Dispatchers.IO) {
            items.forEach { runCatching { File(it.filePath).delete() } }
        }
        dao.clearAll()
    }
}
