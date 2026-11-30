package com.example.boxview.modelo

// Modelo: Consultas Room de productos y existencias.
import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface ProductosDao {
    @Query("SELECT COUNT(*) FROM productos")
    suspend fun numeroProductos(): Int


    @Query("SELECT * FROM productos WHERE id=:id LIMIT 1")
    suspend fun productoPorId(id: Long): Producto?

    // Catálogo global: evita repetir códigos, aunque se escriban con otras mayúsculas.
    @Query("SELECT * FROM productos WHERE codigo = :codigo COLLATE NOCASE LIMIT 1")
    suspend fun productoPorCodigo(codigo: String): Producto?

    @Query("SELECT * FROM productos WHERE qrVinculado = :qr COLLATE NOCASE LIMIT 1")
    suspend fun productoPorQr(qr: String): Producto?

    @Query("UPDATE productos SET qrVinculado=:qr WHERE id=:productoId")
    suspend fun vincularQrProducto(productoId: Long, qr: String): Int

    @Query("SELECT COALESCE(MAX(id), 0) + 1 FROM productos")
    suspend fun siguienteIdProducto(): Long

    @Insert suspend fun guardarSucursal(valor: Sucursal)

    @Insert suspend fun guardarBodega(valor: Bodega)

    @Insert suspend fun guardarPosicion(valor: Posicion)

    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun guardarPosicionSiFalta(valor: Posicion): Long

    // Reetiquetar solo las posiciones originales de muestra, sin inventarios previos.
    @Query("""SELECT (SELECT COUNT(*) FROM inventarios_bodega WHERE bodegaId=:bid) +
        (SELECT COUNT(*) FROM campanias_mensuales WHERE tipo='BODEGA' AND ubicacionId=:bid)""")
    suspend fun historicosInventarioBodega(bid: Long): Int

    @Query("""UPDATE posiciones SET codigo=:codigo, nombre=:nombre, padreId=:padreId
        WHERE id=:id AND bodegaId=:bid AND codigo=:nombreAntiguo
          AND (nombre='' OR nombre=:nombreAntiguo) AND tipo='ESTANTERIA'""")
    suspend fun mejorarEstanteDemoBodega(id: Long, bid: Long, nombreAntiguo: String,
                                         codigo: String, nombre: String, padreId: Long): Int

    // Nuevo registro de stock por posicion.
    @Insert suspend fun guardarProducto(valor: Producto)

    // Actualiza los datos descriptivos sin modificar ID ni código QR ya emitido.
    @Query("UPDATE productos SET nombre=:nombre, categoria=:categoria, minimo=:minimo WHERE id=:id")
    suspend fun actualizarDetallesProducto(id: Long, nombre: String, categoria: String, minimo: Int): Int

    // Cambiar la categoría con stock en posiciones existentes podría violar su compatibilidad.
    @Query("""SELECT
        (SELECT COUNT(*) FROM existencias WHERE productoId=:id AND cantidad>0) +
        (SELECT COUNT(*) FROM existencias_tienda WHERE productoId=:id AND cantidad>0) +
        (SELECT COUNT(*) FROM existencias_ubicacion_tienda WHERE productoId=:id AND cantidad>0)""")
    suspend fun ubicacionesConStockProducto(id: Long): Int

    // Insercion en el historial.
    @Insert suspend fun guardarExistencia(valor: Existencia): Long

    @Insert suspend fun guardarMovimiento(valor: Movimiento): Long

    @Insert suspend fun guardarEntrega(valor: EntregaAutorizada)

    @Query("SELECT * FROM bodegas WHERE activa=1 ORDER BY nombre")
    fun todasBodegas(): Flow<List<Bodega>>

    @Query("SELECT * FROM sucursales ORDER BY nombre")
    fun sucursales(): Flow<List<Sucursal>>

    @Query("SELECT * FROM sucursales ORDER BY id")
    suspend fun sucursalesActuales(): List<Sucursal>

    // Un pedido rechazado no debe bloquear para siempre volver a solicitar el mismo nombre.
    // Su ficha provisional se conserva para auditoría, pero ya no reserva ese nombre.
    @Query("""SELECT COUNT(*) FROM productos p WHERE p.nombre=:nombre COLLATE NOCASE
        AND (p.sucursalRegistroId IS NULL OR p.sucursalRegistroId=:sid)
        AND (p.pendienteCatalogo=0 OR EXISTS (
            SELECT 1 FROM lineas_solicitud_externa l
            JOIN solicitudes_externas s ON s.id=l.solicitudId
            WHERE l.productoId=p.id AND s.estado!='RECHAZADA'))""")
    suspend fun nombreDisponibleSucursal(nombre: String, sid: Long): Int

    @Query("""SELECT COUNT(*) FROM productos p WHERE p.id!=:id AND p.nombre=:nombre COLLATE NOCASE
        AND (p.sucursalRegistroId IS NULL OR p.sucursalRegistroId=:sid)
        AND (p.pendienteCatalogo=0 OR EXISTS (
            SELECT 1 FROM lineas_solicitud_externa l
            JOIN solicitudes_externas s ON s.id=l.solicitudId
            WHERE l.productoId=p.id AND s.estado!='RECHAZADA'))""")
    suspend fun nombreDuplicadoEnSucursal(id: Long, nombre: String, sid: Long): Int

    // Catalogo observable de productos.
    @Query("SELECT * FROM productos WHERE pendienteCatalogo=0 ORDER BY nombre")
    fun productos(): Flow<List<Producto>>

    // Productos comunes heredados + los activados para esta sucursal.
    @Query("""SELECT * FROM productos WHERE pendienteCatalogo=0
        AND (sucursalRegistroId IS NULL OR sucursalRegistroId=:sid) ORDER BY nombre""")
    fun productosSucursal(sid: Long): Flow<List<Producto>>

    // También incorpora las fichas provisionales de un pedido para las pantallas de control.
    @Query("""SELECT p.* FROM productos p JOIN lineas_solicitud_externa l ON l.productoId=p.id
        WHERE l.solicitudId=:solicitudId ORDER BY p.nombre""")
    fun productosDeSolicitud(solicitudId: Long): Flow<List<Producto>>

    @Query("""SELECT COUNT(*) FROM detalle_caja d JOIN productos p ON p.id=d.productoId
        WHERE d.cajaId=:cajaId AND p.pendienteCatalogo=1""")
    fun nuevosEnCaja(cajaId: Long): Flow<Int>

    // El operador ve la ficha pendiente SOLO cuando pertenece a la caja que está recibiendo.
    @Query("""SELECT * FROM productos WHERE
        (pendienteCatalogo=0 AND (sucursalRegistroId IS NULL OR sucursalRegistroId=:sid))
        OR (pendienteCatalogo=1 AND sucursalRegistroId=:sid AND id IN
            (SELECT productoId FROM detalle_caja WHERE cajaId=:cajaId)) ORDER BY nombre""")
    fun productosParaCaja(cajaId: Long, sid: Long): Flow<List<Producto>>

    // La recepción completada es el único punto donde entra la ficha en el catálogo.
    @Query("UPDATE productos SET pendienteCatalogo=0 WHERE id=:id AND pendienteCatalogo=1 AND qrVinculado IS NOT NULL")
    suspend fun activarProductoRecibido(id: Long): Int

    // Solo nuevos productos incluidos en entregas esperadas de esta bodega.
    @Query("""SELECT DISTINCT p.* FROM productos p
        JOIN lineas_solicitud_externa l ON l.productoId=p.id
        JOIN solicitudes_externas s ON s.id=l.solicitudId
        JOIN cajas c ON c.id=s.entregaCajaId
        WHERE p.pendienteCatalogo=1 AND p.sucursalRegistroId=s.sucursalId
          AND s.bodegaId=:bid AND s.estado='ENTREGA_PROGRAMADA'
          AND c.estado IN ('ESPERADA','EN_TRANSITO','EN_REVISION')
        ORDER BY p.codigo""")
    fun productosPendientesEntregaBodega(bid: Long): Flow<List<Producto>>

    @Query("""SELECT COUNT(*) FROM productos p
        JOIN lineas_solicitud_externa l ON l.productoId=p.id
        JOIN solicitudes_externas s ON s.id=l.solicitudId
        JOIN cajas c ON c.id=s.entregaCajaId
        WHERE p.id=:pid AND p.pendienteCatalogo=1
          AND s.bodegaId=:bid AND s.sucursalId=p.sucursalRegistroId
          AND s.estado='ENTREGA_PROGRAMADA' AND c.estado='EN_REVISION'""")
    suspend fun productoPendienteEnRevision(bid: Long, pid: Long): Int

    // Posiciones observables por bodega.
    @Query("SELECT * FROM posiciones WHERE bodegaId=:bid ORDER BY codigo")
    fun posiciones(bid: Long): Flow<List<Posicion>>

    @Query("SELECT COALESCE(MAX(id),0)+1 FROM posiciones")
    suspend fun siguienteIdPosicion(): Long

    @Query("UPDATE posiciones SET nombre=:nombre WHERE id=:id AND bodegaId=:bid")
    suspend fun renombrarPosicion(id: Long, bid: Long, nombre: String): Int

    @Query("UPDATE posiciones SET activa=:activa WHERE id=:id AND bodegaId=:bid")
    suspend fun estadoPosicion(id: Long, bid: Long, activa: Boolean): Int

    // Consulta de existencias por bodega.
    @Query("SELECT e.* FROM existencias e JOIN posiciones p ON e.posicionId=p.id WHERE p.bodegaId=:bid ORDER BY e.productoId, e.posicionId")
    fun existencias(bid: Long): Flow<List<Existencia>>

    // Historial del operador en la bodega.
    @Query("SELECT * FROM movimientos WHERE usuarioId=:uid AND bodegaId=:bid ORDER BY fecha DESC")
    fun movimientos(uid: Long, bid: Long): Flow<List<Movimiento>>

    @Query("SELECT * FROM posiciones WHERE id=:id LIMIT 1")
    suspend fun posicionPorId(id: Long): Posicion?

    @Query("SELECT * FROM existencias WHERE productoId=:pid AND posicionId=:pos LIMIT 1")
    suspend fun existencia(pid: Long, pos: Long): Existencia?

    // Descuento condicionado por stock disponible.
    @Query("UPDATE existencias SET cantidad=cantidad-:cantidad WHERE id=:id AND cantidad>=:cantidad")
    suspend fun restarSiAlcanza(id: Long, cantidad: Int): Int

    // Actualizacion de unidades existentes.
    @Query("UPDATE existencias SET cantidad=cantidad+:cantidad WHERE id=:id")
    suspend fun sumar(id: Long, cantidad: Int)

    @Query("SELECT COUNT(*) FROM bodegas WHERE id=:bid AND activa=1")
    suspend fun existeBodega(bid: Long): Int

    @Query("SELECT * FROM posiciones WHERE bodegaId=:bid ORDER BY codigo")
    suspend fun posicionesActuales(bid: Long): List<Posicion>

    @Query("SELECT e.* FROM existencias e JOIN posiciones p ON p.id=e.posicionId WHERE p.bodegaId=:bid")
    suspend fun existenciasActuales(bid: Long): List<Existencia>
    @Query("SELECT DISTINCT categoria FROM productos WHERE pendienteCatalogo=0 ORDER BY categoria")
    suspend fun categoriasProductos(): List<String>

}
