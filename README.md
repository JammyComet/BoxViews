# BoxView

Aplicación Android de gestión de inventario y abastecimiento. Kotlin, Jetpack Compose, MVVM, Room y Retrofit.

## Cuentas de demostración

Contraseña inicial local: `DemoBoxView2026!` (si no se ha modificado).

| Rol | Alameda | Providencia |
|---|---|---|
| Administración | admin.alameda@boxview.cl | admin.providencia@boxview.cl |
| Jefatura de bodega | jefe.bodega@boxview.cl | jefe.providencia@boxview.cl |
| Operador de bodega | bodega@boxview.cl | bodega.providencia@boxview.cl |
| Jefatura de tienda | jefe.tienda.alameda@boxview.cl | jefe.tienda.providencia@boxview.cl |
| Trabajador de tienda | tienda.alameda@boxview.cl | tienda.providencia@boxview.cl |
| Gerencia | gerencia@boxview.cl | — |

## Ejecución local

Abrir en Android Studio, sincronizar Gradle y ejecutar con el backend iniciado.
La URL del emulador es `http://10.0.2.2:8080/`.

## Pruebas

```powershell
.\gradlew.bat clean :app:assembleDebug :app:testDebugUnitTest :app:jacocoTestReport
.\gradlew.bat :app:jacocoCoverageVerification
```

Informe JaCoCo: `app/build/reports/jacoco/logica/html/index.html`.

[Detalles de integración y pruebas](DOCUMENTACION.md).
