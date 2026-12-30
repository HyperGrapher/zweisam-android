package com.hypergrapher.zweisam.store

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
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.hypergrapher.zweisam.Person
import com.hypergrapher.zweisam.backend.Message
import kotlinx.coroutines.flow.Flow

/** From A2's database to A3's. */
private val ADD_OUTBOX =
    object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) =
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `outbox` (`clientId` TEXT NOT NULL, `at` REAL NOT NULL, " +
                    "`original` TEXT NOT NULL, `translated` TEXT NOT NULL, `engine` TEXT NOT NULL, " +
                    "`input` TEXT NOT NULL, PRIMARY KEY(`clientId`))",
            )
    }

/** A message as it is kept on the phone. `clientId` is the key, so that a sent one keeps its place. */
@Entity(tableName = "messages")
data class MessageRow(
    @PrimaryKey val clientId: String,
    val id: String,
    val createdAt: Double,
    val author: String,
    val sourceLang: String,
    val original: String,
    val translated: String,
    val engine: String,
    val input: String,
    val readAt: Double?,
    val rating: String?,
)

fun Message.toRow() =
    MessageRow(
        clientId,
        _id,
        _creationTime,
        author,
        sourceLang,
        original,
        translated,
        engine,
        input,
        readAt,
        rating,
    )

/** As the conversation shows it, until the server's copy is there. */
fun UnsentRow.toRow(me: Person) =
    MessageRow(clientId, "", at, me.id, me.lang.code, original, translated, engine, input, null, null)

/** The address of someone's picture, so that it is there without a connection too. */
@Entity(tableName = "avatars")
data class AvatarRow(
    @PrimaryKey val person: String,
    val url: String,
)

/** A message the server hasn't confirmed yet. */
@Entity(tableName = "outbox")
data class UnsentRow(
    @PrimaryKey val clientId: String,
    /** When it was sent, in milliseconds. */
    val at: Double,
    val original: String,
    val translated: String,
    val engine: String,
    val input: String,
)

@Dao
interface OutboxDao {
    /** Oldest first, the order in which they go out. */
    @Query("SELECT * FROM outbox ORDER BY at, rowid")
    fun unsent(): Flow<List<UnsentRow>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun add(row: UnsentRow)

    @Query("DELETE FROM outbox WHERE clientId = :clientId")
    suspend fun remove(clientId: String)
}

@Dao
interface MessageDao {
    @Query("SELECT * FROM messages ORDER BY createdAt DESC LIMIT :limit")
    fun newest(limit: Int): Flow<List<MessageRow>>

    /** Whether something kept is at least this new. */
    @Query("SELECT EXISTS(SELECT 1 FROM messages WHERE createdAt >= :time)")
    fun reaches(time: Double): Boolean

    @Query("DELETE FROM messages WHERE createdAt >= :time")
    fun deleteFrom(time: Double)

    @Query("DELETE FROM messages")
    fun deleteAll()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insert(rows: List<MessageRow>)

    @Query(
        "DELETE FROM messages WHERE clientId NOT IN " +
            "(SELECT clientId FROM messages ORDER BY createdAt DESC LIMIT :keep)",
    )
    fun trim(keep: Int)

    @Query("SELECT * FROM avatars")
    fun avatars(): Flow<List<AvatarRow>>

    @Query("DELETE FROM avatars")
    fun deleteAvatars()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insertAvatars(rows: List<AvatarRow>)
}

@Database(entities = [MessageRow::class, AvatarRow::class, UnsentRow::class], version = 2, exportSchema = false)
abstract class MessageDatabase : RoomDatabase() {
    abstract fun messages(): MessageDao

    abstract fun outbox(): OutboxDao

    companion object {
        /** Without a write-ahead log, so that what is deleted on signing out doesn't stay in a second file. */
        fun open(context: Context): MessageDatabase =
            Room
                .databaseBuilder(context, MessageDatabase::class.java, "messages.db")
                .setJournalMode(JournalMode.TRUNCATE)
                .addMigrations(ADD_OUTBOX)
                .build()
    }
}
