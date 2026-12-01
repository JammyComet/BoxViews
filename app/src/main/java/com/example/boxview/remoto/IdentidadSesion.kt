package com.example.boxview.remoto

/** Room conserva IDs propios. Nunca equivalen automáticamente a los IDs del servidor. */
object IdentidadSesion {
    fun rolLocal(rol: String): String? = when (rol) {
        "GERENCIA" -> "GERENTE"
        "ADMIN_SUCURSAL", "JEFE_BODEGA", "OPERADOR_BODEGA", "JEFE_TIENDA", "TRABAJADOR_TIENDA" -> rol
        else -> null
    }

    fun compatible(correoServidor: String, rolServidor: String, sucursalServidor: Long?,
                   correoLocal: String, rolLocal: String, activo: Boolean,
                   sucursalesLocales: Set<Long>): Boolean =
        activo && correoServidor.equals(correoLocal, ignoreCase = true) &&
            IdentidadSesion.rolLocal(rolServidor) == rolLocal &&
            if (rolServidor == "GERENCIA") sucursalServidor == null
            else sucursalServidor != null && sucursalServidor > 0 && sucursalServidor in sucursalesLocales
}
