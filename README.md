# BoxView v35

Aplicación Android en Kotlin con Jetpack Compose y Room.

## Funcionalidad
- Bodega inicia solicitudes que Administración cotiza antes de enviarlas a Gerencia.
- Administración también puede iniciar solicitudes de productos existentes o nuevos, incluyendo motivo, proveedor y precio unitario en un solo formulario; estas van directamente a Gerencia.
- Los productos nuevos reciben un código ROP provisional; no aparecen en el catálogo hasta confirmar la recepción física.
- Se conservan cotización y aprobación de Gerencia.
- En bodega se registra la llegada, se vincula un QR libre y se confirma la cantidad realmente recibida.
- La recepción activa el producto en su sucursal y actualiza las existencias.

## Estado del proyecto
Esta versión utiliza Room local y todavía no sincroniza entre dispositivos. La compilación y las pruebas de integración en Android Studio están pendientes. El backend Spring Boot y Retrofit no están incluidos todavía.

## Abrir
Abrir la carpeta `BoxView_v35` en Android Studio, sincronizar Gradle y ejecutar en un dispositivo o emulador.
