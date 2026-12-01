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
Esta versión utiliza Room local y todavía no sincroniza entre dispositivos. La compilación y las pruebas de integración en Android Studio están pendientes. La etapa 9 incluye un cliente Retrofit de solo lectura que consulta el backend Spring Boot de forma independiente; el flujo principal sigue en Room.

## Abrir
Abrir la carpeta `BoxView_v35` en Android Studio, sincronizar Gradle y ejecutar en un dispositivo o emulador.

## Etapa 9: prueba de Retrofit con Spring Boot (solo desarrollo)
1. Ejecutar **boxview-backend, paso 8** desde IntelliJ con `mvn spring-boot:run "-Dspring-boot.run.profiles=local"` y MySQL con `docker compose up -d mysql`.
2. Abrir Android Studio, sincronizar Gradle, compilar y ejecutar la variante `debug` en un emulador.
3. Iniciar sesión normalmente en **BoxView Android** con el usuario administrador de Alameda y abrir **Administración → Más → Catálogo remoto** (el nombre de la sección puede depender del tamaño de pantalla).
4. Mantener la URL `http://10.0.2.2:8080/` para el emulador. Pulsar **Comprobar /api/estado**. En un teléfono físico, introducir la IP LAN del computador, con Spring Boot escuchando en esa interfaz y el firewall configurado.
5. Para la cuenta remota del backend local, introducir `admin.alameda@boxview.cl` y la contraseña de demostración configurada en el backend (es distinta de la contraseña Room de Android). Pulsar **Conectar y consultar productos**.
6. Deberían verse productos reales del MySQL, incluido `ROP-013` si se conserva la base de datos de los pasos anteriores. Si la lista está vacía pero se muestra una sesión conectada, la llamada HTTP funcionó igualmente.
7. Comprobar el botón **Actualizar** y **Cerrar sesión remota**. No se guardan contraseñas ni tokens en Room.

**Alcance intencional:** esta etapa no sincroniza Room, órdenes ni stock; no sustituye el login de Android. Solo `debug` permite tráfico HTTP local; la variante release debe usar HTTPS. No incluir claves ni tokens reales en commits. Los tests de configuración de URL están en `app/src/test`.
