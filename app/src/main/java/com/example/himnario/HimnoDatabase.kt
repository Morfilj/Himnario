package com.example.himnario

import android.content.Context
import android.util.Log
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

@Database(
    entities = [Himno::class, ListaCulto::class, ListaCultoItem::class],
    version = 6,
    exportSchema = false
)
abstract class HimnoDatabase : RoomDatabase() {

    abstract fun himnoDao(): HimnoDao
    abstract fun setlistDao(): SetlistDao

    companion object {
        private const val TAG = "HimnoDatabase"
        private const val SEED_ASSET_FILE = "himnos.json"

        @Volatile
        private var INSTANCE: HimnoDatabase? = null

        private val databaseScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE himnos ADD COLUMN esFavorito INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE himnos ADD COLUMN revisado INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `listas_culto` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `nombre` TEXT NOT NULL,
                        `creadoEn` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `lista_culto_items` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `listaId` INTEGER NOT NULL,
                        `himnoId` INTEGER NOT NULL,
                        `orden` INTEGER NOT NULL,
                        `semitonosOffset` INTEGER NOT NULL,
                        FOREIGN KEY(`listaId`) REFERENCES `listas_culto`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`himnoId`) REFERENCES `himnos`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_lista_culto_items_listaId` ON `lista_culto_items` (`listaId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_lista_culto_items_himnoId` ON `lista_culto_items` (`himnoId`)")
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE himnos ADD COLUMN cantante TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE himnos ADD COLUMN tempo TEXT NOT NULL DEFAULT ''")
            }
        }

        fun getDatabase(context: Context): HimnoDatabase {
            val appContext = context.applicationContext
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    appContext,
                    HimnoDatabase::class.java,
                    "himno_database"
                )
                    .addMigrations(MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)
                    .addCallback(object : Callback() {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            super.onCreate(db)
                            databaseScope.launch {
                                val iniciales = cargarHimnosDesdeAssets(appContext)
                                if (iniciales.isNotEmpty()) {
                                    INSTANCE?.himnoDao()?.insertarTodos(iniciales)
                                }
                            }
                        }
                    })
                    .fallbackToDestructiveMigrationOnDowngrade()
                    .build()
                INSTANCE = instance
                instance
            }
        }

        private fun cargarHimnosDesdeAssets(context: Context): List<Himno> {
            return try {
                val jsonText = context.assets.open(SEED_ASSET_FILE).bufferedReader().use { it.readText() }
                HimnoIoUtils.parseJson(jsonText)
            } catch (e: Exception) {
                Log.e(TAG, "Error al cargar $SEED_ASSET_FILE", e)
                emptyList()
            }
        }
    }
}
