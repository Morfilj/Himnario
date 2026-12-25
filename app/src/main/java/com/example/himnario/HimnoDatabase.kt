package com.example.himnario

import android.content.Context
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
        @Volatile
        private var INSTANCE: HimnoDatabase? = null

        private val databaseScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        private val himnosIniciales = listOf(
            Himno(
                numero = 1,
                titulo = "TE LOAMOS OH DIOS",
                letraConAcordes = "[G]Te loamos, oh, [C]Dios,\ncon [G]una voz u[D]nida...",
                tono = "G"
            ),
            Himno(
                numero = 2,
                titulo = "SANTO, SANTO, SANTO",
                letraConAcordes = "[C]Santo, Santo, [F]Santo, Señor Om[C]nipotente...",
                tono = "C"
            ),
            Himno(
                numero = 3,
                titulo = "CUÁN GRANDE ES ÉL",
                letraConAcordes = "[A]Señor, mi Dios, al con[D]templar los [A]cielos...",
                tono = "A"
            ),
            Himno(
                numero = 4,
                titulo = "GRANDE ES TU FIDELIDAD",
                letraConAcordes = "[C]Oh, Dios e[F]terno, tu mi[C]sericordia...",
                tono = "C"
            ),
            Himno(
                numero = 5,
                titulo = "QUIERO LLENAR TU TRONO",
                letraConAcordes = "[C]Quiero llenar tu [G]trono de a[Am]labanza...",
                tono = "C"
            )
        )

        fun getDatabase(context: Context): HimnoDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    HimnoDatabase::class.java,
                    "himno_database"
                )
                    .addCallback(object : Callback() {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            super.onCreate(db)
                            databaseScope.launch {
                                INSTANCE?.himnoDao()?.insertarTodos(himnosIniciales)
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
    }
}
