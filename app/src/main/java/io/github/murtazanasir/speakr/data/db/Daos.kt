package io.github.murtazanasir.speakr.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface RecordingDao {
    @Query("SELECT * FROM recordings ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<RecordingEntity>>

    @Query("SELECT * FROM recordings WHERE id = :id")
    fun observeById(id: Long): Flow<RecordingEntity?>

    @Query("SELECT * FROM recordings WHERE id = :id")
    suspend fun getById(id: Long): RecordingEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<RecordingEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: RecordingEntity)

    @Query("DELETE FROM recordings WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM recordings WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)

    @Query("DELETE FROM recordings")
    suspend fun clearAll()

    @Transaction
    suspend fun replaceAll(items: List<RecordingEntity>) {
        clearAll()
        if (items.isNotEmpty()) upsertAll(items)
    }
}

@Dao
interface RecordingDetailDao {
    @Query("SELECT * FROM recording_details WHERE recordingId = :recordingId")
    fun observe(recordingId: Long): Flow<RecordingDetailEntity?>

    @Query("SELECT * FROM recording_details WHERE recordingId = :recordingId")
    suspend fun get(recordingId: Long): RecordingDetailEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(detail: RecordingDetailEntity)

    @Query("DELETE FROM recording_details WHERE recordingId = :recordingId")
    suspend fun delete(recordingId: Long)

    @Query("DELETE FROM recording_details WHERE recordingId NOT IN (SELECT id FROM recordings)")
    suspend fun deleteOrphans()

    @Query("DELETE FROM recording_details")
    suspend fun clearAll()
}

@Dao
interface FolderDao {
    @Query("SELECT * FROM folders ORDER BY name COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<FolderEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<FolderEntity>)

    @Query("DELETE FROM folders")
    suspend fun clearAll()

    @Transaction
    suspend fun replaceAll(items: List<FolderEntity>) {
        clearAll()
        if (items.isNotEmpty()) upsertAll(items)
    }
}

@Dao
interface TagDao {
    @Query("SELECT * FROM tags ORDER BY name COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<TagEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<TagEntity>)

    @Query("DELETE FROM tags")
    suspend fun clearAll()

    @Transaction
    suspend fun replaceAll(items: List<TagEntity>) {
        clearAll()
        if (items.isNotEmpty()) upsertAll(items)
    }
}

@Dao
interface SpeakerDao {
    @Query("SELECT * FROM speakers ORDER BY useCount DESC, name COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<SpeakerEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<SpeakerEntity>)

    @Query("DELETE FROM speakers")
    suspend fun clearAll()

    @Transaction
    suspend fun replaceAll(items: List<SpeakerEntity>) {
        clearAll()
        if (items.isNotEmpty()) upsertAll(items)
    }
}

@Dao
interface PendingOpDao {
    @Query("SELECT * FROM pending_ops ORDER BY opId ASC")
    suspend fun getAll(): List<PendingOpEntity>

    @Query("SELECT COUNT(*) FROM pending_ops")
    fun observeCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(op: PendingOpEntity): Long

    @Query("DELETE FROM pending_ops WHERE opId = :opId")
    suspend fun delete(opId: Long)

    @Query("UPDATE pending_ops SET attempts = attempts + 1, lastError = :err WHERE opId = :opId")
    suspend fun recordFailure(opId: Long, err: String)

    @Query("DELETE FROM pending_ops")
    suspend fun clearAll()
}

@Dao
interface LocalUploadDao {
    @Query("SELECT * FROM local_uploads ORDER BY createdAtMs DESC")
    fun observeAll(): Flow<List<LocalUploadEntity>>

    @Query("SELECT * FROM local_uploads WHERE status IN ('QUEUED', 'FAILED') ORDER BY createdAtMs ASC")
    suspend fun getPending(): List<LocalUploadEntity>

    @Query("SELECT * FROM local_uploads WHERE idempotencyKey = :key")
    suspend fun get(key: String): LocalUploadEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(upload: LocalUploadEntity)

    @Query("UPDATE local_uploads SET status = :status, errorMessage = :err, remoteRecordingId = :remoteId WHERE idempotencyKey = :key")
    suspend fun updateStatus(key: String, status: String, err: String? = null, remoteId: Long? = null)

    /** Uploads cut off by the end of the process. */
    @Query("UPDATE local_uploads SET status = 'QUEUED' WHERE status = 'UPLOADING'")
    suspend fun requeueInterrupted()

    @Query("DELETE FROM local_uploads WHERE idempotencyKey = :key")
    suspend fun delete(key: String)

    @Query("DELETE FROM local_uploads WHERE status = 'UPLOADED'")
    suspend fun clearUploaded()
}
