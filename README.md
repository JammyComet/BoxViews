# BoxView Android

Aplicación móvil de gestión de inventario, tiendas, bodegas y abastecimiento. Kotlin, Jetpack Compose, Material 3, MVVM, Retrofit y Room. Los datos empresariales se guardan en MySQL mediante el backend; Room almacena el token de sesión.

## 1. Requisitos

- Android Studio con Android SDK 36.
- Un dispositivo virtual Android (API 24 o superior; recomendado API 36).
- El backend de BoxView y MySQL en funcionamiento.
- Conexión a Internet para descargar dependencias la primera vez.

## 2. Iniciar el backend antes de abrir la aplicación

1. Abre Docker Desktop.
2. Abre PowerShell en `BoxView-Backend` y ejecuta:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\iniciar.ps1
```

3. Inicia Spring Boot con IntelliJ (archivo `BoxViewApplication.java`, botón Run) o con este comando desde `BoxView-Backend`:

```powershell
.\mvnw.cmd spring-boot:run
```

4. Comprueba que abre [Swagger](http://localhost:8080/swagger-ui/index.html). Si necesitas más detalles, consulta el README del backend.

Deja Docker y Spring Boot ejecutándose durante el uso de la aplicación.

## 3. Abrir y ejecutar BoxView

1. Abre Android Studio y selecciona **File > Open**.
2. Selecciona la carpeta `BoxView`, la que contiene `settings.gradle.kts`, `gradlew.bat` y `app`.
3. Espera a que finalice la sincronización de Gradle. Si solicita instalar el SDK 36, acepta.
4. Abre **Device Manager**. Si no tienes un emulador, crea un dispositivo virtual y descarga una imagen de Android.
5. Selecciona el emulador y la configuración `app` en la barra superior.
6. Pulsa **Run** (triángulo verde). Espera a que se instale y abra BoxView.

La URL local predeterminada es `http://10.0.2.2:8080/`. Esa dirección conecta el emulador con el backend del computador; no debes cambiarla si usas el entorno local.

## 4. Iniciar sesión

Contraseña inicial de todas las cuentas en una instalación local nueva: **`boxview1234`**.

| Rol | Alameda | Providencia |
|---|---|---|
| Administración | `admin.alameda@boxview.cl` | `admin.providencia@boxview.cl` |
| Jefatura de bodega | `jefe.bodega@boxview.cl` | `jefe.providencia@boxview.cl` |
| Operador de bodega | `bodega@boxview.cl` | `bodega.providencia@boxview.cl` |
| Jefatura de tienda | `jefe.tienda.alameda@boxview.cl` | `jefe.tienda.providencia@boxview.cl` |
| Trabajador de tienda | `tienda.alameda@boxview.cl` | `tienda.providencia@boxview.cl` |
| Gerencia | `gerencia@boxview.cl` | Misma cuenta |

Selecciona la tienda o bodega autorizada cuando la aplicación lo solicite. Si la contraseña se cambió anteriormente, utiliza la clave actual.

## 5. Probar la lectura de QR

En la carpeta `Datos_Iniciales_QR` del paquete de distribución, abre `Catalogo_QR.html` en el navegador. Contiene etiquetas de los diez productos y de la caja de recepción inicial. Puedes imprimirlas o mostrarlas en otra pantalla y escanearlas con la cámara de BoxView.

Concede permiso de cámara al abrir el lector. Para una caja también puedes introducir manualmente el código impreso en la etiqueta. Los productos deben tener vinculado el QR correspondiente en el catálogo.

## 6. Cambiar la dirección del backend (opcional)

Para conectarte a un backend remoto, abre el archivo `gradle.properties` de la raíz de Android y añade:

```properties
BOXVIEW_API_URL=https://tu-backend.example.com/
```

Sustituye la URL de ejemplo por la dirección real del servicio. Conserva la barra final y sincroniza Gradle. Una compilación release debe utilizar un servidor HTTPS accesible desde el dispositivo.

Para volver al emulador local, elimina esa propiedad y sincroniza Gradle nuevamente.

## 7. Ejecutar pruebas

Abre PowerShell en la raíz de `BoxView` y ejecuta:

```powershell
.\gradlew.bat testDebugUnitTest
```

El proyecto contiene 12 pruebas unitarias con JUnit, MockK y Coroutines Test. Puedes consultar el informe en `app/build/reports/tests/testDebugUnitTest/index.html`.

Para compilar un APK de depuración:

```powershell
.\gradlew.bat assembleDebug
```

El APK se genera en `app/build/outputs/apk/debug/`.

## 8. Generar un APK firmado

1. Configura primero la URL HTTPS del backend remoto (paso 6) y verifica el inicio de sesión.
2. En Android Studio, abre **Build > Generate Signed Bundle / APK**.
3. Selecciona **APK** y pulsa **Next**.
4. Selecciona un almacén de claves existente o crea uno con **Create new**. Define una contraseña segura, un alias y una vigencia suficiente.
5. Selecciona la variante **release** y genera el APK.
6. Instala el APK en un dispositivo y comprueba que se conecta al backend remoto.

Conserva el archivo `.jks` y sus contraseñas en un lugar privado. No los incluyas en repositorios públicos. El asistente de Android Studio indica el directorio del APK generado.

## 9. Solución de problemas

| Problema | Qué hacer |
|---|---|
| No se conecta al servidor | Comprueba que Swagger abre en el computador y que `BOXVIEW_API_URL` sea correcta. |
| Credenciales rechazadas | Comprueba el correo, la contraseña y que la cuenta esté activa. |
| Gradle no sincroniza | Comprueba el SDK 36, la conexión a Internet y el JDK de Gradle (17 o compatible con AGP 8.10). |
| No hay dispositivo | Crea o inicia uno desde Device Manager. |
| La cámara no abre | Concede el permiso de cámara desde Ajustes de Android. |
| El QR no se reconoce | Comprueba el código, el enfoque y que la etiqueta siga vinculada al producto. |

Para cerrar el entorno local, detén la aplicación, Spring Boot y luego ejecuta `detener.ps1` del backend. No es necesario eliminar la base de datos.
