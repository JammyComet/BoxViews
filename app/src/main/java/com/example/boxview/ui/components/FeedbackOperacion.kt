package com.example.boxview.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

// SnackbarHost incorpora una animación de entrada y salida.
@Composable
fun FeedbackOperacion(estado: SnackbarHostState, modifier: Modifier = Modifier) {
    SnackbarHost(hostState = estado, modifier = modifier) { datos ->
        Snackbar(
            shape = RoundedCornerShape(16.dp),
            containerColor = VERDE,
            contentColor = androidx.compose.ui.graphics.Color.White
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(Icons.Default.CheckCircle, contentDescription = "Operación realizada", modifier = Modifier.size(24.dp))
                Text(datos.visuals.message)
            }
        }
    }
}
