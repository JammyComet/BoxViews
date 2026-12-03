package com.example.boxview.modelo

import androidx.room.*

@Entity(tableName = "token")
data class TokenSesion(@PrimaryKey val id: Int = 1, val token: String)

@Dao
interface TokenDao {
    @Query("SELECT token FROM token WHERE id = 1")
    suspend fun leer(): String?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun guardar(token: TokenSesion)

    @Query("DELETE FROM token")
    suspend fun borrar()
}
