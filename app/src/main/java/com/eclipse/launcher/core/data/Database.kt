package com.eclipse.launcher.core.data

import android.content.Context
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

/**
 * One game file in the library. [uri] is the Storage Access Framework document URI; ECLIPSE never
 * copies game files. Play stats are only what ECLIPSE can really observe: when it launched a game.
 */
@Entity(
    tableName = "games",
    indices = [Index("systemId"), Index("titleKey"), Index("lastPlayedAt"), Index("addedAt")],
)
data class GameEntity(
    @PrimaryKey val uri: String,
    val systemId: String,
    val title: String,
    val titleKey: String,
    val fileName: String,
    val region: String?,
    val sizeBytes: Long,
    val folderUri: String,
    val addedAt: Long,
    val lastSeenAt: Long,
    val favorite: Boolean = false,
    val hidden: Boolean = false,
    val launchCount: Int = 0,
    val lastPlayedAt: Long? = null,
    val coverPath: String? = null,
    val heroPath: String? = null,
    val emulatorPackage: String? = null,
    /** When ECLIPSE last looked for art (null = never). Stops it asking the internet again for every game on every scan. */
    val artCheckedAt: Long? = null,
    /** Time spent in the game, counted from when ECLIPSE opened it until ECLIPSE came back to the front. */
    @ColumnInfo(defaultValue = "0") val playSeconds: Long = 0,
    /** A transparent title logo (SteamGridDB), drawn over the art instead of plain text when present. */
    val logoPath: String? = null,
    /** Game info from ScreenScraper. Only real scraped data; null when no source had it. */
    val description: String? = null,
    val genre: String? = null,
    val releaseYear: Int? = null,
    val developer: String? = null,
    val players: String? = null,
)

/** A ROM folder the user picked. */
@Entity(tableName = "sources")
data class SourceEntity(
    @PrimaryKey val treeUri: String,
    val label: String,
    val addedAt: Long,
    val lastScanAt: Long? = null,
    val lastScanCount: Int = 0,
    val lastScanError: String? = null,
)

data class SystemCount(val systemId: String, val count: Int)

@Dao
interface GameDao {
    @Query("SELECT * FROM games WHERE hidden = 0 ORDER BY titleKey")
    fun all(): Flow<List<GameEntity>>

    @Query("SELECT * FROM games WHERE systemId = :systemId AND hidden = 0 ORDER BY titleKey")
    fun forSystem(systemId: String): Flow<List<GameEntity>>

    @Query("SELECT * FROM games WHERE uri = :uri")
    fun byUri(uri: String): Flow<GameEntity?>

    @Query("SELECT systemId, COUNT(*) AS count FROM games WHERE hidden = 0 GROUP BY systemId")
    fun systemCounts(): Flow<List<SystemCount>>

    @Query("SELECT * FROM games WHERE lastPlayedAt IS NOT NULL AND hidden = 0 ORDER BY lastPlayedAt DESC LIMIT :limit")
    fun recentlyPlayed(limit: Int): Flow<List<GameEntity>>

    @Query("SELECT * FROM games WHERE hidden = 0 ORDER BY addedAt DESC LIMIT :limit")
    fun recentlyAdded(limit: Int): Flow<List<GameEntity>>

    @Query("SELECT * FROM games WHERE favorite = 1 AND hidden = 0 ORDER BY titleKey")
    fun favorites(): Flow<List<GameEntity>>

    @Query("SELECT * FROM games WHERE hidden = 0 AND (titleKey LIKE '%' || :q || '%' OR fileName LIKE '%' || :q || '%') ORDER BY titleKey LIMIT 60")
    fun search(q: String): Flow<List<GameEntity>>

    @Query("SELECT * FROM games WHERE folderUri = :folder")
    suspend fun inFolder(folder: String): List<GameEntity>

    @Upsert suspend fun upsert(games: List<GameEntity>)

    @Query("DELETE FROM games WHERE folderUri = :folder AND lastSeenAt < :scanStart")
    suspend fun removeMissing(folder: String, scanStart: Long): Int

    @Query("UPDATE games SET favorite = :fav WHERE uri = :uri")
    suspend fun setFavorite(uri: String, fav: Boolean)

    @Query("UPDATE games SET launchCount = launchCount + 1, lastPlayedAt = :at WHERE uri = :uri")
    suspend fun markLaunched(uri: String, at: Long)

    @Query("UPDATE games SET emulatorPackage = :pkg WHERE uri = :uri")
    suspend fun setEmulator(uri: String, pkg: String?)

    @Query("DELETE FROM games WHERE folderUri = :folder")
    suspend fun removeFolder(folder: String)

    @Query("SELECT * FROM games WHERE hidden = 0 AND (coverPath IS NULL OR heroPath IS NULL OR (:info AND description IS NULL)) AND (artCheckedAt IS NULL OR artCheckedAt < :before) ORDER BY lastPlayedAt DESC, titleKey LIMIT :limit")
    suspend fun needingArt(before: Long, limit: Int, info: Boolean = false): List<GameEntity>

    @Query("""UPDATE games SET description = COALESCE(:description, description), genre = COALESCE(:genre, genre),
        releaseYear = COALESCE(:year, releaseYear), developer = COALESCE(:developer, developer), players = COALESCE(:players, players) WHERE uri = :uri""")
    suspend fun setInfo(uri: String, description: String?, genre: String?, year: Int?, developer: String?, players: String?)

    @Query("UPDATE games SET coverPath = COALESCE(:cover, coverPath), heroPath = COALESCE(:hero, heroPath), logoPath = COALESCE(:logo, logoPath), artCheckedAt = :at WHERE uri = :uri")
    suspend fun setArt(uri: String, cover: String?, hero: String?, at: Long, logo: String? = null)

    @Query("UPDATE games SET coverPath = :path WHERE uri = :uri") suspend fun setCover(uri: String, path: String?)
    @Query("UPDATE games SET heroPath = :path WHERE uri = :uri") suspend fun setHero(uri: String, path: String?)
    @Query("UPDATE games SET logoPath = :path WHERE uri = :uri") suspend fun setLogo(uri: String, path: String?)

    /** One game per system to represent it on Home: the last one played there, else one with art. */
    @Query("""SELECT * FROM games g WHERE g.uri = (SELECT h.uri FROM games h WHERE h.systemId = g.systemId AND h.hidden = 0
        ORDER BY (h.lastPlayedAt IS NULL), h.lastPlayedAt DESC, (h.heroPath IS NULL AND h.coverPath IS NULL), h.titleKey LIMIT 1)""")
    fun systemFaces(): Flow<List<GameEntity>>

    @Query("UPDATE games SET coverPath = NULL, heroPath = NULL, logoPath = NULL, artCheckedAt = NULL WHERE uri = :uri")
    suspend fun clearArt(uri: String)

    @Query("UPDATE games SET artCheckedAt = NULL WHERE coverPath IS NULL OR heroPath IS NULL")
    suspend fun retryArt()

    @Query("SELECT COUNT(*) FROM games WHERE hidden = 0 AND coverPath IS NOT NULL")
    fun withCoverCount(): Flow<Int>

    @Query("UPDATE games SET hidden = :hidden WHERE uri = :uri")
    suspend fun setHidden(uri: String, hidden: Boolean)

    @Query("SELECT * FROM games WHERE hidden = 1 ORDER BY titleKey")
    fun hiddenGames(): Flow<List<GameEntity>>

    @Query("SELECT COALESCE(SUM(playSeconds), 0) FROM games WHERE hidden = 0")
    fun totalPlaySeconds(): Flow<Long>

    @Query("SELECT * FROM games WHERE hidden = 0 AND playSeconds > 0 ORDER BY playSeconds DESC LIMIT 1")
    fun mostPlayed(): Flow<GameEntity?>

    @Query("UPDATE games SET playSeconds = playSeconds + :seconds WHERE uri = :uri")
    suspend fun addPlayTime(uri: String, seconds: Long)

    @Query("SELECT * FROM games")
    suspend fun everything(): List<GameEntity>

    @Query("SELECT * FROM games WHERE systemId = :systemId AND titleKey = :titleKey")
    suspend fun byTitle(systemId: String, titleKey: String): List<GameEntity>

    @androidx.room.Update suspend fun update(game: GameEntity)
}

@Dao
interface SourceDao {
    @Query("SELECT * FROM sources ORDER BY addedAt") fun all(): Flow<List<SourceEntity>>
    @Query("SELECT * FROM sources ORDER BY addedAt") suspend fun list(): List<SourceEntity>
    @Upsert suspend fun upsert(source: SourceEntity)
    @Query("DELETE FROM sources WHERE treeUri = :uri") suspend fun remove(uri: String)
}

/**
 * Schema history: v1 first release; v2 adds artCheckedAt and playSeconds. Future versions must add a Migration (never fallbackToDestructiveMigration):
 * the library is user data. Schemas are exported to app/schemas for migration tests.
 */
@Database(entities = [GameEntity::class, SourceEntity::class], version = 4, exportSchema = true)
abstract class EclipseDatabase : RoomDatabase() {
    abstract fun games(): GameDao
    abstract fun sources(): SourceDao

    companion object {
        const val NAME = "eclipse.db"
        /** v1 → v2 only adds columns, so every existing game, favourite and play count is kept. */
        val MIGRATION_1_2 = object : androidx.room.migration.Migration(1, 2) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE games ADD COLUMN artCheckedAt INTEGER")
                db.execSQL("ALTER TABLE games ADD COLUMN playSeconds INTEGER NOT NULL DEFAULT 0")
            }
        }
        /** v2 → v3 only adds the logo column. */
        val MIGRATION_2_3 = object : androidx.room.migration.Migration(2, 3) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE games ADD COLUMN logoPath TEXT")
            }
        }
        /** v3 → v4 only adds game-info columns. */
        val MIGRATION_3_4 = object : androidx.room.migration.Migration(3, 4) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                for (col in listOf("description TEXT", "genre TEXT", "releaseYear INTEGER", "developer TEXT", "players TEXT"))
                    db.execSQL("ALTER TABLE games ADD COLUMN $col")
            }
        }
        val MIGRATIONS = arrayOf<androidx.room.migration.Migration>(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)

        fun build(context: Context): EclipseDatabase =
            Room.databaseBuilder(context, EclipseDatabase::class.java, NAME)
                .addMigrations(*MIGRATIONS)
                .build()
    }
}
