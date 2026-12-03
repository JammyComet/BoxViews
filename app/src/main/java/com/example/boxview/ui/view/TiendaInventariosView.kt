package com.example.boxview.ui.view

import androidx.compose.runtime.*
import com.example.boxview.viewmodel.InventarioMensualViewModel
import com.example.boxview.viewmodel.JefeTiendaViewModel
import com.example.boxview.viewmodel.OperadorViewModel
import com.example.boxview.viewmodel.TrabajadorTiendaViewModel

@Composable
fun PantallaInventariosTienda(
    base: OperadorViewModel,
    tienda: TrabajadorTiendaViewModel,
    jefe: JefeTiendaViewModel,
    conteos: InventarioMensualViewModel
) {
    val sede = tienda.tiendaActiva ?: return
    val esJefe = base.sesion?.rol == "JEFE_TIENDA"
    val equipo = if (esJefe) {
        val personas by remember(sede.id) { jefe.equipo(sede.id) }.collectAsState(initial = emptyList())
        personas
    } else emptyList()
    InventarioMensual("TIENDA", sede.id, sede.id, sede.nombre, conteos, jefatura = esJefe, personal = equipo)
}
