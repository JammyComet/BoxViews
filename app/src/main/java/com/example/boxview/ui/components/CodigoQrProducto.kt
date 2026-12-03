package com.example.boxview.ui.components

// QR del producto: guarda exclusivamente el código del catálogo, no el nombre.
import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter

@Composable
fun CodigoQrProducto(codigo: String) {
    val bitmap = remember(codigo) {
        runCatching {
            val tamano = 320
            val bits = QRCodeWriter().encode(codigo, BarcodeFormat.QR_CODE, tamano, tamano,
                mapOf(EncodeHintType.MARGIN to 2))
            val pixeles = IntArray(tamano * tamano) { indice ->
                if (bits[indice % tamano, indice / tamano]) android.graphics.Color.BLACK
                else android.graphics.Color.WHITE
            }
            Bitmap.createBitmap(pixeles, tamano, tamano, Bitmap.Config.ARGB_8888)
        }.getOrNull()
    }
    Column(
        Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (bitmap != null) {
            Image(bitmap.asImageBitmap(), contentDescription = "QR del producto $codigo",
                modifier = Modifier.size(210.dp))
        } else {
            Text("No fue posible dibujar el QR; el código puede consultarse manualmente.")
        }
        Text(codigo, fontWeight = FontWeight.Bold)
        Text("Este QR contiene el código, no los datos del producto.",
            style = MaterialTheme.typography.bodySmall)
    }
}
