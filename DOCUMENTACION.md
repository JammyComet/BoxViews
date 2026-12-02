# Documentación técnica

## Entorno local

Android Studio, SDK 36 y Gradle Wrapper. Iniciar primero el backend con el perfil `local`. La variante `debug` usa `http://10.0.2.2:8080/`. No desinstalar la aplicación si se necesitan conservar los datos locales de Room.

## Integración

Retrofit consume `/api/auth`, `/api/productos`, `/api/solicitudes`, `/api/sucursales/{id}/existencias` y `/api/sucursales/{id}/minimos`. La sesión se conserva en memoria. La API pública de referencia es MiIndicador (`https://mindicador.cl/api/dolar`). Se utilizan cámara/QR y exportación de informes PDF.

## Pruebas

JUnit 4 y MockK permiten verificar la lógica con dobles de Retrofit y Room. Ejecutar desde la raíz:

```powershell
.\gradlew.bat clean :app:testDebugUnitTest :app:jacocoTestReport
Invoke-Item .\app\build\reports\jacoco\logica\html\index.html
.\gradlew.bat jacocoCoverageVerification
```

AGP habilita `enableUnitTestCoverage` en debug. Los datos de ejecucion se guardan en `app/build/outputs/unit_test_code_coverage/debugUnitTest/testDebugUnitTest.exec`. Los informes de cobertura usan las clases compiladas sin instrumentar y esos datos.

La cobertura incluye los paquetes `remoto`, `viewmodel`, `modelo` y la lógica de mensajes de usuario, excluyendo implementaciones generadas y UI. La comprobación exige 80% de líneas cubiertas en ese alcance; no acredita automáticamente cobertura de la lógica situada en la UI. El porcentaje real queda pendiente de ejecutar y medir.

## Firma del APK

El proyecto admite una clave externa mediante `boxviewKeystore`, `boxviewKeyAlias`, `BOXVIEW_STORE_PASSWORD` y `BOXVIEW_KEY_PASSWORD`. No se incluyen claves privadas ni contraseñas de firma. El APK firmado definitivo y la comprobación en dispositivo físico quedan pendientes.

## Alcance

El catálogo oficial, mínimos, existencias consultadas y abastecimiento externo utilizan el servidor. Traslados internos, ventas, conteos, incidencias, reposiciones internas, asignaciones detalladas y algunos informes aún dependen de Room. Los perfiles operativos locales no se sincronizan automáticamente con otros dispositivos. Verificar los flujos completos, las pruebas y la cobertura antes de la entrega académica.


## Pruebas de ViewModel

`FlujosViewModelMockKTest` comprueba estados de formularios, autorización, operaciones de inventario y abastecimiento, respuestas de error y sesión remota. Las dependencias Room y Retrofit se simulan con MockK; las corrutinas se controlan con kotlinx-coroutines-test. El ejecutor de transacciones de producción utiliza `RoomDatabase.withTransaction`; el ejecutor de prueba permite verificar la lógica sin una base de datos real. La atomicidad de Room debe verificarse en pruebas de integración independientes.

```powershell
.\gradlew.bat clean :app:assembleDebug :app:testDebugUnitTest :app:jacocoTestReport
Invoke-Item .\app\build\reports\jacoco\logica\html\index.html
.\gradlew.bat :app:jacocoCoverageVerification
```

La verificación exige 80 % de líneas cubiertas en los mismos paquetes que la versión anterior. El objetivo de calidad es superar el 85 %. El resultado real se obtiene al ejecutar las pruebas; no se presupone el porcentaje.
