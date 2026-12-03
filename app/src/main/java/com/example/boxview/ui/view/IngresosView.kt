package com.example.boxview.ui.view

// Pantallas: Ingresos autorizados y lectura de cajas.
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.*
import androidx.compose.runtime.*
import com.example.boxview.modelo.Destinos
import com.example.boxview.ui.components.*
import com.example.boxview.viewmodel.OperadorViewModel

// recepcion de cajas
// Muestra la pantalla de ingresos autorizados.
@Composable
fun PantallaIngresosAutorizados(vm: OperadorViewModel, ir: (String) -> Unit) {
    // Datos observados por esta pantalla.
    val cajas by remember(vm.bodegaActiva?.id) { vm.cajasIngreso() }.collectAsState(initial = null)
    var codigo by remember(vm.bodegaActiva?.id) { mutableStateOf("") }
    var camara by remember { mutableStateOf(false) }
    var ocupado by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    fun abrir(valor: String) {
        if (ocupado || valor.isBlank()) return
        ocupado = true
        error = ""
        // Abre el flujo de recepcion de la caja.
        vm.abrirCaja(valor, "INGRESO") { ok, msg ->
            ocupado = false
            if (ok) {
                camara = false;
                ir(Destinos.DetalleCaja.ruta)
            } else error = msg
        }
    }
    if (camara) ModalEscaner("Escanear QR de caja de bodega", cerrar = { camara = false }) { leido ->
        camara = false
        codigo = leido.trim()
        abrir(leido)
    }
    ColumnaOperador {
        TituloSeccion("ZONA DE RECEPCIÓN", "Ingresos pendientes", "Cajas esperadas en ${vm.bodegaActiva?.nombre.orEmpty()}")
        TarjetaPanel {
            Text("Registrar llegada", style = MaterialTheme.typography.titleMedium)
            BotonAccion(
                "Escanear QR de caja",
                enabled = !ocupado,
                icon = Icons.Default.QrCodeScanner,
                onClick = { camara = true }
            )
            HorizontalDivider()
            Text("O ingresa el código impreso debajo del QR de la etiqueta.",
                style = MaterialTheme.typography.bodySmall)
            CampoFormulario(
                "Código de la caja (manual)",
                codigo,
                { codigo = it; error = "" },
                enabled = !ocupado,
                error = error.takeIf { it.isNotBlank() }
            )
            BotonAccion(
                if (ocupado) "Buscando caja…" else "Registrar llegada con código",
                outlined = true,
                enabled = codigo.isNotBlank() && !ocupado,
                cargando = ocupado,
                onClick = { abrir(codigo.trim()) }
            )
            Text("La mercancía solo entra al stock al confirmar la comprobación física.",
                style = MaterialTheme.typography.bodySmall)
        }
        TituloSeccion("ENTREGAS", if (cajas == null) "Cajas pendientes" else "Cajas pendientes (${cajas.orEmpty().size})")
        if (cajas == null) Text("Consultando entregas…", style = MaterialTheme.typography.bodySmall)
        else if (cajas.orEmpty().isEmpty()) Text("No hay cajas pendientes en esta bodega.")
        cajas.orEmpty().forEach { caja ->
            val nuevos by remember(caja.id) { vm.productosNuevosCaja(caja.id) }.collectAsState(initial = 0)
            val registrada = caja.estado == "EN_REVISION"
            val estado = when (caja.estado) {
                "EN_REVISION" -> "Recibida en bodega · por comprobar"
                "EN_TRANSITO" -> "En tránsito · registra al llegar"
                else -> "Esperada · registra al llegar"
            }
            FilaOpcion(
                caja.codigo,
                "${caja.origen} · $estado" + (if (nuevos > 0) " · PRODUCTO NUEVO (requiere QR)" else ""),
                icon = Icons.Default.Inventory2,
                badge = if (registrada) "Reanudar" else if (nuevos > 0) "Nuevo producto" else "Pendiente",
                warning = !registrada,
                onClick = if (registrada) ({ abrir(caja.codigo) }) else null
            )
        }
    }
}
