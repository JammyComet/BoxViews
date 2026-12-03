package com.example.boxview.modelo

// Modelo: Nombres de las rutas usadas al navegar.
sealed class Destinos(val ruta: String) {
    object Splash : Destinos("splash")

    object Login : Destinos("login")

    object Seleccion : Destinos("seleccion")

    object Inicio : Destinos("inicio")

    object Stock : Destinos("stock")

    object Movimientos : Destinos("movimientos")

    object Operaciones : Destinos("operaciones")

    object Ingresos : Destinos("ingresos")

    object Preparacion : Destinos("preparacion")

    object DetalleCaja : Destinos("detalle_caja")

    object Inventario : Destinos("inventario")

    object Historial : Destinos("historial")

    object Escaner : Destinos("escaner")

    object Cuenta : Destinos("cuenta")

    object Perfil : Destinos("perfil")

    object TiendaInicio : Destinos("tienda_inicio")

    object TiendaRecepciones : Destinos("tienda_recepciones")

    object TiendaDetalle : Destinos("tienda_detalle")

    object TiendaStock : Destinos("tienda_stock")

    object TiendaTraslados : Destinos("tienda_traslados")

    object TiendaSalidas : Destinos("tienda_salidas")

    object TiendaInventarios : Destinos("tienda_inventarios")

    object TiendaHistorial : Destinos("tienda_historial")

    object TiendaPerfil : Destinos("tienda_perfil")

    object JefeInicio : Destinos("jefe_inicio")

    object JefeOrdenes : Destinos("jefe_ordenes")

    object JefeInventarios : Destinos("jefe_inventarios")

    object JefeIncidencias : Destinos("jefe_incidencias")

    object JefeStock : Destinos("jefe_stock")

    object JefeUbicaciones : Destinos("jefe_ubicaciones")

    object JefeQrProductos : Destinos("jefe_qr_productos")

    object JefeEquipo : Destinos("jefe_equipo")

    object JefeTiendaInicio : Destinos("jefe_tienda_inicio")

    object JefeTiendaStock : Destinos("jefe_tienda_stock")

    object JefeTiendaReposicion : Destinos("jefe_tienda_reposicion")

    object JefeTiendaEquipo : Destinos("jefe_tienda_equipo")

    object JefeTiendaIncidencias : Destinos("jefe_tienda_incidencias")

    object JefeTiendaUbicaciones : Destinos("jefe_tienda_ubicaciones")

    object AdminInicio : Destinos("admin_inicio")

    object AdminProductos : Destinos("admin_productos")

    object AdminBodegas : Destinos("admin_bodegas")

    object AdminPersonal : Destinos("admin_personal")

    object AdminMinimos : Destinos("admin_minimos")

    object AdminHistorial : Destinos("admin_historial")

    object AdminAbastecimiento : Destinos("admin_abastecimiento")

    object AdminReportes : Destinos("admin_reportes")

    object AdminPrecios : Destinos("admin_precios")

    object JefeAbastecimiento : Destinos("jefe_abastecimiento")

    object GerenciaInicio : Destinos("gerencia_inicio")

    object GerenciaSolicitudes : Destinos("gerencia_solicitudes")

    object GerenciaReportes : Destinos("gerencia_reportes")

    object JefeTiendaHistorial : Destinos("jefe_tienda_historial")
}
