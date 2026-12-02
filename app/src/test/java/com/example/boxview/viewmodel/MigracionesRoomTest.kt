package com.example.boxview.viewmodel

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import io.mockk.*
import java.sql.Connection
import java.sql.DriverManager
import java.sql.SQLException
import org.junit.Assert.*
import org.junit.Test

/** Ejecuta las migraciones reales contra SQLite JVM. El esquema inicial se reconstruye
 * a partir de las columnas originales del esquema exportado 26 y las migraciones. */
class MigracionesRoomTest {
    private fun Connection.sql(texto: String) { createStatement().use { it.execute(texto) } }
    private fun Connection.texto(consulta: String): String = createStatement().use { st ->
        st.executeQuery(consulta).use { rs -> assertTrue(rs.next()); rs.getString(1) }
    }
    private fun Connection.numero(consulta: String): Int = texto(consulta).toInt()
    private fun migracion(version: Int): Migration {
        val campo = AppDatabase::class.java.getDeclaredField("MIGRACION_${version}_${version+1}")
        campo.isAccessible = true
        return campo.get(null) as Migration
    }
    @Test fun migrarConservaStockPermisosYPreparaciones() {
        Class.forName("org.sqlite.JDBC")
        DriverManager.getConnection("jdbc:sqlite::memory:").use { conexion ->
            val base = requireNotNull(javaClass.getResourceAsStream("/esquema_v1_prueba.sql"))
            base.bufferedReader().useLines { lineas -> lineas.filter { it.isNotBlank() }.forEach { conexion.sql(it) } }
            listOf(
                "INSERT INTO sucursales VALUES(1,'Alameda'),(2,'Providencia')",
                "INSERT INTO bodegas VALUES(1,1,'Bodega A',1),(2,2,'Bodega B',1)",
                "INSERT INTO usuarios VALUES(1,'Jefe','jefe@demo.cl','hash','sal','JEFE_BODEGA',1),(2,'Operador','op@demo.cl','hash','sal','OPERADOR_BODEGA',1)",
                "INSERT INTO usuario_bodega VALUES(1,1),(1,2),(2,1)",
                "INSERT INTO posiciones VALUES(11,1,'A1')",
                "INSERT INTO productos VALUES(3,'ROP-003','Polera','Vestuario',5)",
                "INSERT INTO existencias(productoId,posicionId,cantidad) VALUES(3,11,8)",
                "INSERT INTO cajas(id,codigo,tipo,origen,bodegaOrigenId,bodegaDestinoId,solicitadoPor,asignadoA,estado,fecha) VALUES(9,'CAJ-009','SALIDA','Alameda',1,1,'Jefe',2,'ORDEN_ASIGNADA',1)",
                "INSERT INTO detalle_caja(cajaId,productoId,cantidadEsperada,cantidadVerificada,posicionId) VALUES(9,3,4,2,11)"
            ).forEach { conexion.sql(it) }
            val db = mockk<SupportSQLiteDatabase>()
            every { db.execSQL(any<String>()) } answers { conexion.sql(firstArg()) }
            for (version in 1..27) {
                migracion(version).migrate(db)
                assertEquals("Stock preservado en versión ${version+1}",8,conexion.numero("SELECT SUM(cantidad) FROM existencias"))
            }
            assertEquals("ROP-003",conexion.texto("SELECT qrVinculado FROM productos WHERE id=3"))
            assertEquals(0,conexion.numero("SELECT pendienteCatalogo FROM productos WHERE id=3"))
            assertEquals(1,conexion.numero("SELECT COUNT(*) FROM usuario_bodega WHERE usuarioId=1"))
            assertEquals(1,conexion.numero("SELECT sucursalResponsableId FROM usuarios WHERE id=2"))
            assertEquals(1,conexion.numero("SELECT sucursalDestinoId FROM cajas WHERE id=9"))
            assertEquals(0,conexion.numero("SELECT bodegaDestinoId FROM cajas WHERE id=9"))
            assertEquals(2,conexion.numero("SELECT cantidad FROM preparaciones_caja WHERE cajaId=9"))
            assertEquals("RECEPCION",conexion.texto("SELECT tipo FROM posiciones WHERE id=-1"))
            assertEquals("ok",conexion.texto("PRAGMA integrity_check"))
            val fallo = runCatching { conexion.sql("INSERT INTO usuario_bodega VALUES(1,2)") }.exceptionOrNull()
            assertTrue("Una jefatura no puede tener dos bodegas",fallo is SQLException)
        }
    }
}
