# BoxView v36 — Paso 10: inicio de sesión centralizado

Aplicación Android Kotlin, Jetpack Compose y Room. Basada en el paso 9 validado con Retrofit. Se conserva la UI original, navegación, applicationId, tablas Room y operaciones existentes.

## Qué cambia
- El login habitual usa `POST /api/auth/login` y confirma la identidad con `GET /api/auth/me`.
- Spring Boot valida las credenciales. No existe alternativa de autenticación con contraseña de Room.
- `SesionServidorRepository` guarda un único token Bearer en memoria y centraliza las llamadas autenticadas. No se guardan credenciales remotas ni tokens en Room, preferencias o archivos. Si el proceso se cierra, hay que iniciar sesión nuevamente.
- El perfil Room se busca por correo (NO por ID del servidor); se comprueban rol, actividad y sucursal autorizada. `GERENCIA` del backend equivale a `GERENTE` en Android.
- Las selecciones de sucursal/bodega y marcos de rol están limitados a la sucursal autenticada.
- Cada minuto se vuelve a comprobar la sesión con `/api/auth/me`; si no se puede verificar, el dispositivo cierra el acceso y vuelve al login. El servidor mantiene su expiración de 8 horas. Logout intenta revocar el token; si no se confirma, se avisa y se descarta el token local.
- La URL se define en la compilación, no en el formulario. Debug: `http://10.0.2.2:8080/`. Release requiere una URL HTTPS explícita.
- Se eliminó la vista temporal, destino, entrada de menú y ViewModel de Catálogo remoto del paso 9. Los contratos del catálogo siguen disponibles para el siguiente paso.

## Alcance y límites de transición
El catálogo oficial, inventario, personal, solicitudes, recepciones y otras operaciones siguen en Room. No hay sincronización ni migración de datos de inventario en este paso. El servidor es la autoridad de la autenticación, pero el perfil y los permisos operativos locales todavía se comprueban con Room. Esta no es aún una aplicación lista para producción. Las cuentas creadas solo en Room no pueden iniciar sesión hasta que exista una cuenta compatible en el servidor. Las ediciones locales de personal no actualizan MySQL. Los usuarios remotos sin perfil local tampoco ingresan. Se conserva la base de datos instalada; no borrar datos para hacer la prueba.

## Ejecutar y validar
1. Actualizar el backend al **paso 10**, dentro del mismo proyecto/directorio que el paso 8 para conservar el volumen Docker y su `.env`. No ejecutar `docker compose down -v`. Detener Spring Boot anterior.
2. En terminal de IntelliJ IDEA, en la raíz del backend:
   ```powershell
   docker compose up -d mysql
   docker compose ps
   mvn clean test
   mvn spring-boot:run "-Dspring-boot.run.profiles=local"
   ```
   Mantener el backend levantado. En segunda terminal: `Invoke-RestMethod http://localhost:8080/api/estado`.
3. Abrir el proyecto Android en Android Studio y sincronizar Gradle. Terminal en la raíz de Android:
   ```powershell
   .\gradlew.bat clean assembleDebug testDebugUnitTest
   ```
4. Ejecutar Run con el emulador. Iniciar sesión en la pantalla habitual, sin pantallas intermedias de autenticación (la selección de sucursal/bodega existente sí se conserva).
5. Para pruebas locales usar las cuentas demo del servidor. Contraseña predeterminada del perfil local: `DemoBoxView2026!`, salvo configuración distinta o cuenta ya modificada en MySQL. La antigua contraseña Room `12345` no autentica en el servidor salvo que se haya configurado allí explícitamente.

| Perfil | Alameda | Providencia |
|---|---|---|
| Admin | admin.alameda@boxview.cl | admin.providencia@boxview.cl |
| Jefe bodega | jefe.bodega@boxview.cl | jefe.providencia@boxview.cl |
| Operador | bodega@boxview.cl | bodega.providencia@boxview.cl |
| Jefe tienda | jefe.tienda.alameda@boxview.cl | jefe.tienda.providencia@boxview.cl |
| Trabajador tienda | tienda.alameda@boxview.cl | tienda.providencia@boxview.cl |
| Gerencia | gerencia@boxview.cl | sin sucursal asignada |

### Checklist manual
- [ ] Compilación Android y tests Gradle aprobados.
- [ ] Maven tests aprobados y Spring Boot iniciado con MySQL existente.
- [ ] Contraseña incorrecta rechazada y login válido de admin Alameda.
- [ ] Navegación habitual y catálogo original visibles, sin entrada Catálogo remoto.
- [ ] Admin Providencia solo ve su sucursal; comprobar los perfiles de bodega, tienda y gerencia.
- [ ] Cerrar sesión desde el menú general, volver al login e ingresar con otra cuenta.
- [ ] Detener temporalmente Spring Boot: login no debe aceptar la contraseña local. Si ya había sesión activa, el siguiente control periódico (60 s + latencia) debe cerrar el acceso; volver a levantar el backend.
- [ ] Confirmar que los datos Room y MySQL previos permanecen intactos; no esperar sincronización entre ambas bases todavía.

### Configuración para otros entornos
En debug la URL puede cambiarse al compilar mediante `-PboxviewApiUrl=http://192.168.1.20:8080/` (usar la IP real del PC y configurar escucha/firewall si se prueba con un celular físico). El backend local escucha 127.0.0.1 por defecto, adecuado al emulador. Release: `-PboxviewReleaseApiUrl=https://servidor.example/` con el servidor real y HTTPS. No publicar las credenciales de demostración.

## Pruebas
Se incluyen 12 métodos JUnit de URL, identidad y repositorio de sesión con API falsa. Se ejecutaron 12 comprobaciones aisladas de su lógica mediante Kotlin/JVM y dobles de las dependencias en el entorno de preparación, no mediante Gradle real ni Retrofit HTTP. La compilación Android completa, ejecución JUnit real y pruebas contra el backend quedan pendientes de validación en Android Studio. No realizar el commit hasta comprobarlas.

## Paso 11 — Catálogo oficial y cuentas (integración parcial de administración)

- En el menú habitual de Administración > Catálogo se consulta MySQL, incluidos los inactivos de la sucursal de registro. Se edita nombre, categoría y mínimo y se desactiva/reactiva sin modificar el ROP ni el QR. El alta de un producto continúa siendo una operación de abastecimiento y recepción (aún pendiente de migrar desde Android). El backend aplica sus reglas del paso 8; no se copian IDs de servidor a Room.
- Administración > Personal: alta de credenciales y estado de cuenta en Spring Boot; perfil, RUT, nombre, permisos y asignaciones de bodega/tienda siguen en Room. El correo de acceso no se edita desde esta versión. Si el alta remota se confirma pero falla Room, reintentar con los mismos datos. No hay transacción distribuida. Una cuenta creada en este dispositivo aún necesita su perfil local en otros dispositivos. Los formularios de jefaturas siguen locales.
- Menú lateral > Mi cuenta: cambio de contraseña validando la anterior. Revoca todas las sesiones y exige volver a entrar. No equivale a recuperación de contraseña olvidada.
- Conserva datos locales: no desinstalar ni borrar Room. Actualizar el backend al paso 11. No eliminar el volumen MySQL.
- Comprobar: `./gradlew.bat clean assembleDebug testDebugUnitTest` en PowerShell (usar `.\gradlew.bat`); ejecutar emulador, ingresar con admin Alameda, abrir catálogo original, editar nombre o mínimo, actualizar, desactivar y reactivar. Comprobar que en Providencia no aparece el producto de Alameda. Crear empleado de prueba con correo y RUT únicos, cerrar sesión y entrar con la cuenta creada, cambiar contraseña y volver a entrar. Desactivar desde Administración y comprobar que se rechaza el acceso; reactivar. No cambiar las claves de las cuentas de demo compartidas salvo que se anote para el equipo.
- Se comprobó de forma aislada la compilación de los DTO, repositorio de sesión y validación de clave con Kotlin, corrutinas y API simulada. Gradle, Android SDK y la conexión real deben validarse en el equipo de desarrollo. Se amplió SesionServidorRepositoryTest; no se midió la cobertura.
- Pendiente: inventario, reposición, QR, recepciones, abastecimiento, personal y permisos entre dispositivos, recuperación de contraseña, perfil remoto, microservicios desplegables, verificación de API externa, recursos nativos, cobertura y APK firmado.
