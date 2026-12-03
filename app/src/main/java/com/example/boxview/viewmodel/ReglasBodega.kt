package com.example.boxview.viewmodel

// Lógica: Comprueba RUT y reglas de ubicación de bodega.
fun rutValido(rut: String): Boolean {
    val limpio = rut.replace(".", "").replace("-", "").trim().uppercase()
    if (!limpio.matches(Regex("[0-9]{7,8}[0-9K]"))) return false
    var suma = 0
    var factor = 2
    for (digito in limpio.dropLast(1).reversed()) {
        suma += (digito - '0') * factor
        factor = if (factor == 7) 2 else factor + 1
    }
    val resto = 11 - suma % 11
    val verificador = when (resto) { 11 -> "0"; 10 -> "K"; else -> resto.toString() }
    return limpio.last().toString() == verificador
}


// categoria de ubicaciones anidadas
