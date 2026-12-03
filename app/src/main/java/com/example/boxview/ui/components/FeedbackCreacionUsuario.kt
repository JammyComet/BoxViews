package com.example.boxview.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.boxview.R

// La confirmación permanece dentro de la tarjeta del formulario.
@Composable
fun FeedbackCreacionUsuario(
    creando: Boolean,
    exito: Boolean,
    error: String,
    mensajeExito: String
) {
    AnimatedVisibility(
        visible = creando || exito || error.isNotBlank(),
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically()
    ) {
        val color = when {
            creando -> CAFE
            error.isNotBlank() -> MaterialTheme.colorScheme.error
            else -> VERDE
        }
        Surface(
            color = color.copy(alpha = 0.10f),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (creando) {
                    CircularProgressIndicator(modifier = Modifier.size(28.dp), color = color, strokeWidth = 3.dp)
                } else if (exito) {
                    Image(painterResource(R.drawable.mascota_saludando), null, Modifier.size(52.dp))
                }
                Text(
                    when {
                        creando -> "Registrando cuenta…"
                        error.isNotBlank() -> error
                        else -> mensajeExito
                    },
                    color = color,
                    fontWeight = FontWeight.SemiBold,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }
}
