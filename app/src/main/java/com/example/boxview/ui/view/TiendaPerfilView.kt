package com.example.boxview.ui.view

// Pantallas: Perfil del trabajador de tienda.
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import com.example.boxview.modelo.*
import com.example.boxview.ui.components.*
import com.example.boxview.viewmodel.OperadorViewModel
import com.example.boxview.viewmodel.TrabajadorTiendaViewModel

// Muestra la pantalla de perfil tienda.
@Composable
fun PantallaPerfilTienda(
    vm: OperadorViewModel,
    tiendaVm: TrabajadorTiendaViewModel,
    ir: (String) -> Unit,
    cerrar: () -> Unit
) {
    val usuario = vm.sesion ?: return AccesoNoDisponible(cerrar)
    ColumnaOperador {
        TituloSeccion("MI CUENTA", "Perfil")
        TarjetaPerfil(usuario, tiendaVm.tiendaActiva?.nombre)
        AccionesPerfil(vm, cerrar, cambio = { ir(Destinos.Seleccion.ruta) }, textoCambio = "Cambiar tienda")
    }
}
