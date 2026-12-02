package com.example.boxview.ui.view
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.text.font.FontWeight
import com.example.boxview.ui.components.*
import com.example.boxview.viewmodel.OperadorViewModel
import java.text.NumberFormat
import java.util.Locale

@Composable
fun TarjetaIndicadorExterno(base: OperadorViewModel) {
    val consulta = recordarConsultaServidor("dolar-publico") { base.dolarExterno() }
    TarjetaPanel {
        Text("Referencia de compras internacionales", fontWeight = FontWeight.SemiBold)
        Text("Dólar observado · mindicador.cl", style = MaterialTheme.typography.bodySmall)
        consulta.datos?.let { d ->
            Text("1 USD = ${NumberFormat.getCurrencyInstance(Locale("es", "CL")).format(d.valor)} CLP", fontWeight = FontWeight.Bold)
            Text("Fecha del dato: ${d.fecha.take(10)}", style = MaterialTheme.typography.bodySmall)
        }
        if (consulta.error.isNotBlank()) Text("Indicador no disponible. Las compras en CLP siguen funcionando.", color = MaterialTheme.colorScheme.error)
        BotonAccion("Actualizar indicador", outlined = true, cargando = consulta.cargando, onClick = { consulta.actualizar() })
        Text("Solo informativo: no modifica precios, pedidos ni inventarios.", style = MaterialTheme.typography.bodySmall)
    }
}
