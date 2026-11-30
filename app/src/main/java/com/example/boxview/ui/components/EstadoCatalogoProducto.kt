package com.example.boxview.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import com.example.boxview.modelo.Producto

/**
 * El QR describe la identificación del producto; el stock es independiente
 * y pertenece exclusivamente a la bodega o tienda consultada.
 * Un alta provisional NO aparece en el catálogo hasta confirmar la recepción.
 */
@Composable
fun EstadoCatalogoProducto(producto: Producto, stockEnUbicacion: Int? = null) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        val qrPendiente = producto.qrVinculado.isNullOrBlank()
        EtiquetaEstado(
            if (qrPendiente) "QR pendiente" else "QR vinculado",
            warning = qrPendiente,
            success = !qrPendiente
        )
        if (stockEnUbicacion != null) {
            EtiquetaEstado(
                if (stockEnUbicacion > 0) "Con stock aquí: $stockEnUbicacion" else "Sin stock aquí",
                warning = stockEnUbicacion <= 0,
                success = stockEnUbicacion > 0
            )
        }
    }
}
