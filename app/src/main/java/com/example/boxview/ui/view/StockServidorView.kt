package com.example.boxview.ui.view

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import com.example.boxview.remoto.*
import com.example.boxview.ui.components.*
import com.example.boxview.viewmodel.OperadorViewModel
import kotlinx.coroutines.CancellationException

// Empty, loading and failed are different states. Never silently fall back to Room.
class ConsultaServidor<T> {
    var datos by mutableStateOf<T?>(null)
    var cargando by mutableStateOf(true)
    var error by mutableStateOf("")
    var revision by mutableIntStateOf(0)
        private set
    fun actualizar() { revision++ }
}
@Composable
fun <T> recordarConsultaServidor(clave: Any?, consultar: suspend () -> T): ConsultaServidor<T> {
    val estado = remember(clave) { ConsultaServidor<T>() }
    val actual by rememberUpdatedState(consultar)
    LaunchedEffect(clave, estado.revision) {
        estado.cargando = true; estado.error = ""; estado.datos = null
        try { estado.datos = actual() }
        catch (e: CancellationException) { throw e }
        catch (e: Exception) { estado.error = mensajeServidor(e) }
        finally { estado.cargando = false }
    }
    return estado
}
@Composable
fun EstadoConsultaServidor(estado: ConsultaServidor<*>) {
    BotonAccion("Actualizar", outlined = true, cargando = estado.cargando, onClick = { estado.actualizar() })
    AnimatedVisibility(estado.error.isNotBlank()) { Text(estado.error, color = MaterialTheme.colorScheme.error) }
}
@Composable
fun PantallaStockServidor(base: OperadorViewModel, tipo: String, ubicacion: Long?, nombre: String) {
    val sid = base.sucursalSesion ?: return
    val consulta = recordarConsultaServidor(sid) { base.stockServidor(sid) }
    var filtro by remember(sid, ubicacion) { mutableStateOf("") }
    var camara by remember { mutableStateOf(false) }
    if (camara) ModalEscaner("Escanear producto", cerrar = { camara = false }) { qr -> filtro = qr.trim(); camara = false }
    ColumnaOperador {
        TituloSeccion("EXISTENCIAS", if (tipo == "BODEGA") "Stock de bodega" else "Stock de tienda", nombre)
        EstadoConsultaServidor(consulta)
        CampoFormulario("Buscar nombre, código o QR", filtro, { filtro = it })
        BotonAccion("Escanear producto", outlined = true, onClick = { camara = true })
        consulta.datos?.let { datos ->
            val visibles = datos.productos.filter { it.activo && (it.nombre.contains(filtro, true) || it.codigo.contains(filtro, true) || it.qrVinculado?.equals(filtro, true) == true) }
            if (visibles.isEmpty()) Text("No hay productos que coincidan con la búsqueda.")
            visibles.forEach { p -> key(p.id) { TarjetaPanel {
                Text("${p.codigo} · ${p.nombre}", fontWeight = FontWeight.SemiBold)
                Text(p.categoria, style = MaterialTheme.typography.bodySmall)
                val cantidad = datos.cantidad(p.id, tipo, ubicacion)
                EtiquetaEstado("$cantidad unidades", warning = cantidad == 0L, success = cantidad > 0)
                if (datos.cantidad(p.id) <= datos.minimo(p)) EtiquetaEstado("Sucursal bajo mínimo (${datos.minimo(p)})", warning = true)
            } } }
        }
        Text("Existencias oficiales confirmadas en el servidor. Los conteos y traslados locales anteriores no se suman a estos saldos.", style = MaterialTheme.typography.bodySmall)
    }
}
