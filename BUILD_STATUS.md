# Estado de compilación · SoniCrypt Lab 0.3.0-alpha06

## Verificado en este entorno

- Núcleo Kotlin de `CryptoEngine.kt`, `StegCodec.kt`, `AudioEngine.kt`, `FrequencyAnalysis.kt` y `UltrasonicStegCodec.kt` compilado con `kotlinc-jvm 1.9.0`.
- 44 pruebas del núcleo ejecutadas con un runner JVM local y stubs mínimos para las APIs Android necesarias en tiempo de compilación.
- Los stubs no simulan los códecs multimedia reales ni equivalen a Android SDK/Gradle/AGP.
- Pruebas de criptografía clásica y AES-GCM, autenticación, migración de formato, criptoanálisis, LSB, canales estéreo, órdenes de bit, desplazamientos de inicio, tolerancia a muestras aleatorias posteriores, espectrograma, canales, WAV PCM, bandas altas y modulación experimental SCU1.
- Pruebas de análisis LSB específicas nuevas: mensaje que comienza en muestra 37, cumplimiento del límite de búsqueda y mensaje UTF-8 seguido de muestras pseudoaleatorias.
- XML del manifiesto y recursos parseados; scripts de shell verificados con `sh -n`.
- Se han revisado los archivos Kotlin/Compose con análisis sintáctico local; esto no valida la resolución de dependencias AndroidX ni el sistema de tipos real de Compose.
- Configuración del proyecto: AGP 9.4.0, Gradle 9.8.1, Kotlin/Compose plugin 2.5.0, SDK Platform 37.1, Build Tools 36.0.0 y JDK 17/21.

## No verificado

- Build Android completo con Gradle, AGP, Android SDK y dependencias AndroidX reales.
- Compilación tipada de Jetpack Compose y resolución completa de dependencias.
- Ejecución del workflow de GitHub Actions; el repositorio `AR1325/sonicrypt-lab` ya existe; falta subir el código alpha06.
- Pruebas de intents `SEND`, `SEND_MULTIPLE` y `VIEW` en dispositivo.
- Decodificación con `MediaCodec`, reproducción, exportación WAV, instalación y funcionamiento real en el Galaxy A55.
- Temperaturas, consumo de RAM, autonomía y rendimiento sostenido en hardware real.

Este entorno tiene JDK 21 y Kotlin/JVM local, pero no Android SDK ni Gradle instalado y no dispone de conectividad saliente funcional para descargarlos. **No se ha producido un APK ni se afirma que esta alpha ya compile como aplicación Android.**

## Siguiente ciclo

1. Crear en GitHub un repositorio vacío llamado `AR1325/sonicrypt-lab` y subir el contenido de esta carpeta.
2. Ejecutar el workflow `Android APK` o abrir el proyecto en Android Studio Quail 4 o posterior con SDK Platform 37.1 y Build Tools 36.0.0.
3. Ejecutar `./gradlew --no-daemon :app:testDebugUnitTest :app:assembleDebug`.
4. Corregir incompatibilidades Android reales y revisar logs de Gradle.
5. Instalar el APK debug en el Galaxy A55 y probar importación, reproducción, exportación, extracción y recepción mediante Compartir.
6. Medir memoria y temperatura en tareas cortas y largas, y ajustar los límites si hace falta.
