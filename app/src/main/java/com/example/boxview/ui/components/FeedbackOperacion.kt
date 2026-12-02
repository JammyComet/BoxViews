package com.example.boxview.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

// El resultado proviene del ViewModel, nunca del simple clic en un botón.
private data class AvisoOperacion(
    override val message: String,
    val correcto: Boolean,
    override val actionLabel: String? = null,
    override val withDismissAction: Boolean = true,
    override val duration: SnackbarDuration = SnackbarDuration.Long
) : SnackbarVisuals

internal val LocalAvisosOperacion = staticCompositionLocalOf<(Boolean, String) -> Unit> { { _, _ -> } }

@Composable
fun recordarAvisoOperacion(): (Boolean, String) -> Unit {
    return LocalAvisosOperacion.current
}

@Composable
internal fun recordarEmisorAvisos(host: SnackbarHostState): (Boolean, String) -> Unit {
    val scope = rememberCoroutineScope()
    return remember(host, scope) {
        { correcto: Boolean, mensaje: String ->
            val detalle = mensaje.ifBlank { if (correcto) "Cambios confirmados." else "Intenta nuevamente." }
            scope.launch { host.showSnackbar(AvisoOperacion(detalle, correcto)) }
            Unit
        }
    }
}

// SnackbarHost anima la entrada y la salida, sin oscurecer ni bloquear la pantalla.
@Composable
internal fun AvisosOperacionHost(host: SnackbarHostState) {
    SnackbarHost(hostState = host) { datos ->
        val correcto = (datos.visuals as? AvisoOperacion)?.correcto == true
        val acento = if (correcto) VERDE else MaterialTheme.colorScheme.error
        Snackbar(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            shape = RoundedCornerShape(16.dp),
            containerColor = ARENA,
            contentColor = TINTA,
            dismissAction = {
                IconButton(onClick = { datos.dismiss() }) {
                    Icon(Icons.Default.Close, contentDescription = "Cerrar aviso", tint = CAFE)
                }
            }
        ) {
            Row(verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(if (correcto) Icons.Default.CheckCircle else Icons.Default.ErrorOutline,
                    contentDescription = null, tint = acento, modifier = Modifier.size(23.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(if (correcto) "Operación realizada" else "No se pudo completar",
                        fontWeight = FontWeight.SemiBold, color = TINTA,
                        style = MaterialTheme.typography.labelLarge)
                    Text(datos.visuals.message, style = MaterialTheme.typography.bodySmall, color = TINTA)
                }
            }
        }
    }
}
