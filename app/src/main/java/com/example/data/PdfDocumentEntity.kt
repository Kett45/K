package com.example.data

import androidx.compose.runtime.Immutable
import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Immutable
@Entity(
    tableName = "pdf_documents",
    indices = [
        Index(value = ["lastOpenedAt"]),
        Index(value = ["addedAt"])
    ]
)
data class PdfDocumentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val localPath: String,
    val pageCount: Int,
    val currentPage: Int = 0,      // 0-indexed page shown in widget & reader
    val bookmarkPage: Int = 0,     // 0-indexed "read up to here" marker
    val fileSizeBytes: Long = 0L,
    val addedAt: Long = System.currentTimeMillis(),
    val lastOpenedAt: Long = System.currentTimeMillis()
)

@Dao
interface PdfDocumentDao {
    @Query("SELECT * FROM pdf_documents ORDER BY lastOpenedAt DESC, id DESC")
    fun observeAll(): Flow<List<PdfDocumentEntity>>

    @Query("SELECT * FROM pdf_documents ORDER BY lastOpenedAt DESC, id DESC")
    suspend fun getAll(): List<PdfDocumentEntity>

    @Query("SELECT * FROM pdf_documents WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): PdfDocumentEntity?

    @Query("SELECT * FROM pdf_documents WHERE id = :id LIMIT 1")
    fun observeById(id: Long): Flow<PdfDocumentEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(doc: PdfDocumentEntity): Long

    @Update
    suspend fun update(doc: PdfDocumentEntity)

    @Delete
    suspend fun delete(doc: PdfDocumentEntity)

    @Query("UPDATE pdf_documents SET currentPage = :page, lastOpenedAt = :nowMs WHERE id = :id")
    suspend fun updateCurrentPage(id: Long, page: Int, nowMs: Long = System.currentTimeMillis())

    @Query("UPDATE pdf_documents SET bookmarkPage = :page, lastOpenedAt = :nowMs WHERE id = :id")
    suspend fun updateBookmarkPage(id: Long, page: Int, nowMs: Long = System.currentTimeMillis())

    @Query("UPDATE pdf_documents SET currentPage = :page, bookmarkPage = :page, lastOpenedAt = :nowMs WHERE id = :id")
    suspend fun updateCurrentAndBookmarkPage(id: Long, page: Int, nowMs: Long = System.currentTimeMillis())

    @Query("UPDATE pdf_documents SET title = :title WHERE id = :id")
    suspend fun rename(id: Long, title: String)
}
