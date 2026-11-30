package com.splishsplash.toonshelf.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.Update
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

class Converters {
    @TypeConverter
    fun fromTitles(list: List<String>): String = list.joinToString(SEP)

    @TypeConverter
    fun toTitles(value: String): List<String> =
        if (value.isEmpty()) emptyList() else value.split(SEP).filter { it.isNotEmpty() }

    @TypeConverter
    fun fromType(type: ComicType?): String? = type?.name

    @TypeConverter
    fun toType(value: String?): ComicType? = ComicType.fromName(value)

    @TypeConverter
    fun fromKind(kind: MediaKind): String = kind.name

    @TypeConverter
    fun toKind(value: String?): MediaKind = MediaKind.fromName(value)

    @TypeConverter
    fun fromGame(g: CardGame): String = g.name

    @TypeConverter
    fun toGame(value: String?): CardGame = CardGame.fromName(value)

    @TypeConverter
    fun fromFinish(f: CardFinish): String = f.name

    @TypeConverter
    fun toFinish(value: String?): CardFinish = CardFinish.fromName(value)

    @TypeConverter
    fun fromCondition(c: CardCondition?): String? = c?.name

    @TypeConverter
    fun toCondition(value: String?): CardCondition? = CardCondition.fromName(value)

    @TypeConverter
    fun fromGrader(g: Grader?): String? = g?.name

    @TypeConverter
    fun toGrader(value: String?): Grader? = Grader.fromName(value)

    @TypeConverter
    fun fromBinderKind(k: BinderKind): String = k.name

    @TypeConverter
    fun toBinderKind(value: String): BinderKind = BinderKind.fromName(value)

    @TypeConverter
    fun fromStatus(status: ReadStatus): String = status.name

    @TypeConverter
    fun toStatus(value: String?): ReadStatus = ReadStatus.fromName(value) ?: ReadStatus.READING

    companion object {
        const val SEP = "\u001F"
    }
}

@Dao
interface ComicDao {
    @Query("SELECT * FROM comics")
    fun observeAll(): Flow<List<Comic>>

    @Query("SELECT * FROM comics ORDER BY addedAt, id")
    suspend fun getAll(): List<Comic>

    @Query("SELECT * FROM comics WHERE id = :id")
    fun observe(id: Long): Flow<Comic?>

    @Query("SELECT * FROM comics WHERE id = :id")
    suspend fun get(id: Long): Comic?

    @Insert
    suspend fun insert(comic: Comic): Long

    @Insert
    suspend fun insertAll(comics: List<Comic>): List<Long>

    @Update
    suspend fun update(comic: Comic)

    @Update
    suspend fun updateAll(comics: List<Comic>)

    @Delete
    suspend fun delete(comic: Comic)

    @Query("DELETE FROM comics WHERE id IN (:ids)")
    suspend fun deleteIds(ids: List<Long>)
}

@Database(entities = [Comic::class, Card::class, Binder::class, PricePoint::class, ValuePoint::class], version = 10, exportSchema = false)
@TypeConverters(Converters::class)
abstract class ToonDatabase : RoomDatabase() {
    abstract fun comics(): ComicDao
    abstract fun cards(): CardDao
    abstract fun prices(): PriceDao

    companion object {
        fun create(context: Context): ToonDatabase =
            Room.databaseBuilder(context, ToonDatabase::class.java, "toonshelf.db")
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10)
                // One database file (no -wal side file), so Android's app backup always copies a complete shelf.
                .setJournalMode(RoomDatabase.JournalMode.TRUNCATE)
                .build()

        /** v2 adds an id column per extra metadata source; existing rows keep everything. */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE comics ADD COLUMN mangadexId TEXT")
                db.execSQL("ALTER TABLE comics ADD COLUMN mangaUpdatesId INTEGER")
                db.execSQL("ALTER TABLE comics ADD COLUMN kitsuId TEXT")
                db.execSQL("ALTER TABLE comics ADD COLUMN malId INTEGER")
            }
        }

        /** v3 adds the media kind (every existing row is a comic) and TMDB / TVmaze ids. */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE comics ADD COLUMN kind TEXT NOT NULL DEFAULT 'COMIC'")
                db.execSQL("ALTER TABLE comics ADD COLUMN tmdbId INTEGER")
                db.execSQL("ALTER TABLE comics ADD COLUMN tvmazeId INTEGER")
            }
        }

        /** v4 adds genres and the online cover link (for shared shelves). */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE comics ADD COLUMN coverUrl TEXT")
                db.execSQL("ALTER TABLE comics ADD COLUMN genres TEXT NOT NULL DEFAULT ''")
            }
        }

        /** v5 adds minutes per episode, for watch time. */
        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE comics ADD COLUMN episodeMinutes INTEGER")
            }
        }

        /** v6 adds the card collection: cards and binders (statements copied from Room's generated schema). */
        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                CARD_TABLES.forEach(db::execSQL)
            }
        }

        /** Binders gain kinds (binder / smart folder / group), groups, pocket layouts and covers; cards gain a pocket. */
        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `binders` ADD COLUMN `kind` TEXT NOT NULL DEFAULT 'BINDER'")
                db.execSQL("ALTER TABLE `binders` ADD COLUMN `parentId` INTEGER")
                db.execSQL("ALTER TABLE `binders` ADD COLUMN `rule` TEXT")
                db.execSQL("ALTER TABLE `binders` ADD COLUMN `columns` INTEGER NOT NULL DEFAULT 3")
                db.execSQL("ALTER TABLE `binders` ADD COLUMN `rows` INTEGER NOT NULL DEFAULT 3")
                db.execSQL("ALTER TABLE `binders` ADD COLUMN `coverCardId` INTEGER")
                db.execSQL("ALTER TABLE `cards` ADD COLUMN `slot` INTEGER")
            }
        }

        /** Folder options: icon, progress, variants, fixed pages, skipped first page, private. */
        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `binders` ADD COLUMN `icon` TEXT")
                db.execSQL("ALTER TABLE `binders` ADD COLUMN `trackProgress` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `binders` ADD COLUMN `trackVariants` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `binders` ADD COLUMN `pageCount` INTEGER")
                db.execSQL("ALTER TABLE `binders` ADD COLUMN `skipFirstPage` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `binders` ADD COLUMN `isPrivate` INTEGER NOT NULL DEFAULT 0")
            }
        }

        /** Started and completed dates for Read / Watch entries. */
        val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `comics` ADD COLUMN `startedAt` INTEGER")
                db.execSQL("ALTER TABLE `comics` ADD COLUMN `completedAt` INTEGER")
            }
        }

        /** Release check, trade list, price alerts and price history. */
        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `comics` ADD COLUMN `latestRelease` REAL")
                db.execSQL("ALTER TABLE `comics` ADD COLUMN `newReleaseAt` INTEGER")
                db.execSQL("ALTER TABLE `comics` ADD COLUMN `releaseNote` TEXT")
                db.execSQL("ALTER TABLE `cards` ADD COLUMN `forTrade` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `cards` ADD COLUMN `alertAbove` REAL")
                db.execSQL("ALTER TABLE `cards` ADD COLUMN `alertBelow` REAL")
                db.execSQL("CREATE TABLE IF NOT EXISTS `price_points` (`cardId` INTEGER NOT NULL, `day` INTEGER NOT NULL, `price` REAL NOT NULL, PRIMARY KEY(`cardId`, `day`))")
                db.execSQL("CREATE TABLE IF NOT EXISTS `value_points` (`day` INTEGER NOT NULL, `value` REAL NOT NULL, PRIMARY KEY(`day`))")
            }
        }

        /** Copied verbatim from Room's generated createAllTables() for schema version 6. */
        val CARD_TABLES = listOf(
            "CREATE TABLE IF NOT EXISTS `cards` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `game` TEXT NOT NULL, `name` TEXT NOT NULL, " +
                "`setName` TEXT, `setCode` TEXT, `number` TEXT, `rarity` TEXT, `setTotal` INTEGER, `imageUrl` TEXT, `imageUri` TEXT, " +
                "`sourceId` TEXT, `finish` TEXT NOT NULL, `condition` TEXT, `language` TEXT, `quantity` INTEGER NOT NULL, " +
                "`purchasePrice` REAL, `marketPrice` REAL, `priceUpdatedAt` INTEGER, `priceAtAdd` REAL, `manualValue` REAL, " +
                "`grader` TEXT, `grade` TEXT, `certNumber` TEXT, `binderId` INTEGER, `wishlist` INTEGER NOT NULL, `year` TEXT, " +
                "`subject` TEXT, `team` TEXT, `notes` TEXT NOT NULL, `addedAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL)",
            "CREATE INDEX IF NOT EXISTS `index_cards_binderId` ON `cards` (`binderId`)",
            "CREATE INDEX IF NOT EXISTS `index_cards_game` ON `cards` (`game`)",
            "CREATE TABLE IF NOT EXISTS `binders` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, " +
                "`color` INTEGER NOT NULL, `sortOrder` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL)",
        )
    }
}


@Dao
interface CardDao {
    @Query("SELECT * FROM cards")
    fun observeAll(): Flow<List<Card>>

    @Query("SELECT * FROM cards ORDER BY addedAt, id")
    suspend fun getAll(): List<Card>

    @Query("SELECT * FROM cards WHERE id = :id")
    fun observe(id: Long): Flow<Card?>

    @Query("SELECT * FROM cards WHERE id = :id")
    suspend fun get(id: Long): Card?

    @Insert
    suspend fun insert(card: Card): Long

    @Insert
    suspend fun insertAll(cards: List<Card>): List<Long>

    @Update
    suspend fun update(card: Card)

    @Update
    suspend fun updateAll(cards: List<Card>)

    @Delete
    suspend fun delete(card: Card)

    @Query("SELECT * FROM binders ORDER BY sortOrder, id")
    fun observeBinders(): Flow<List<Binder>>

    @Query("SELECT * FROM binders ORDER BY sortOrder, id")
    suspend fun getBinders(): List<Binder>

    @Insert
    suspend fun insertBinder(b: Binder): Long

    @Update
    suspend fun updateBinder(b: Binder)

    @Delete
    suspend fun deleteBinder(b: Binder)

    /** Deleting a binder keeps its cards: they move to "No binder". */
    @Query("UPDATE cards SET binderId = NULL, slot = NULL WHERE binderId = :binderId")
    suspend fun unbind(binderId: Long)

    /** Deleting a group moves its folders to the top level. */
    @Query("UPDATE binders SET parentId = NULL WHERE parentId = :groupId")
    suspend fun ungroup(groupId: Long)
}


@Dao
interface PriceDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putPrices(points: List<PricePoint>)

    @Query("SELECT * FROM price_points WHERE cardId = :cardId ORDER BY day")
    fun observeCard(cardId: Long): Flow<List<PricePoint>>

    /** Each card's price on or after [day], oldest first: the start of the "movers" window. */
    @Query("SELECT * FROM price_points WHERE day >= :day ORDER BY day")
    suspend fun since(day: Long): List<PricePoint>

    @Query("SELECT * FROM price_points WHERE day >= :day ORDER BY day")
    fun observeSince(day: Long): Flow<List<PricePoint>>

    @Query("DELETE FROM price_points WHERE cardId = :cardId")
    suspend fun forget(cardId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putValue(point: ValuePoint)

    @Query("SELECT * FROM value_points ORDER BY day")
    fun observeValue(): Flow<List<ValuePoint>>
}
