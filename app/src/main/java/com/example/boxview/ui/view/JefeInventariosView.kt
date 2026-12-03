package com.example.boxview.ui.view

import androidx.compose.runtime.*
import com.example.boxview.viewmodel.InventarioMensualViewModel
import com.example.boxview.viewmodel.JefeBodegaViewModel
import com.example.boxview.viewmodel.OperadorViewModel

@Composable
fun PantallaInventariosJefe(
    base: OperadorViewModel,
    jefe: JefeBodegaViewModel,
    conteos: InventarioMensualViewModel
) {
    val bodega = base.bodegaActiva ?: return
    val operadores by remember(bodega.id) { jefe.operadores(bodega.id) }.collectAsState(initial = emptyList())
    InventarioMensual("BODEGA", bodega.id, bodega.sucursalId, bodega.nombre, conteos, jefatura = true, personal = operadores)
}
