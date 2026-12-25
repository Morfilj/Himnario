package com.example.himnario

import android.content.Context
import android.util.Log
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

@Database(entities = [Himno::class], version = 2, exportSchema = false)
abstract class HimnoDatabase : RoomDatabase() {

    abstract fun himnoDao(): HimnoDao

    companion object {
        private const val TAG = "HimnoDatabase"
        private const val SEED_ASSET_FILE = "himnos.json"

        @Volatile
        private var INSTANCE: HimnoDatabase? = null

        private val databaseScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        fun getDatabase(context: Context): HimnoDatabase {
            val appContext = context.applicationContext
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    appContext,
                    HimnoDatabase::class.java,
                    "himno_database"
                )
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
                    // TODO: Antes de publicar en producción, reemplazar por migraciones explícitas
                    // para no borrar los himnos guardados por el usuario al cambiar la versión.
                    .fallbackToDestructiveMigration()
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
