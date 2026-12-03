package com.example.boxview.viewmodel

import android.content.Context
import androidx.room.*
import com.example.boxview.modelo.TokenDao
import com.example.boxview.modelo.TokenSesion

@Database(entities = [TokenSesion::class], version = 1, exportSchema = false)
abstract class SesionDatabase : RoomDatabase() {
    abstract fun tokenDao(): TokenDao

    companion object {
        @Volatile
        private var instancia: SesionDatabase? = null

        fun getDatabase(context: Context): SesionDatabase = instancia ?: synchronized (this) {
            instancia ?: Room.databaseBuilder(context.applicationContext, SesionDatabase::class.java, "boxview_sesion.db")
                .build().also { instancia = it }
        }
    }
}
