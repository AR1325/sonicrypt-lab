# SoniCrypt Lab

Laboratorio Android nativo para estudiar audio, esteganografía y criptografía desde el dispositivo.

> **Estado:** 0.3.0-alpha06. El código fuente de esta versión existe como paquete ZIP; la compilación Android completa y las pruebas en un Galaxy A55 siguen pendientes.

## Módulos

- **Audio Lab:** importar y reproducir audio, ver forma de onda y espectrograma por canal, inspeccionar frecuencias y crear WAV PCM.
- **Audio Steganalysis:** revisar propiedades estadísticas, probar extracción de texto LSB y detectar los contenedores propios SCL1/SCU1.
- **Crypto Lab:** cifrados clásicos, XOR/Base64 y cifrado autenticado AES-GCM.
- **Cryptanalysis:** probar transformaciones y cifrados clásicos conocidos, ordenar hipótesis y explicar sus límites.

## Tecnología

Kotlin, Jetpack Compose, Material 3, Android Storage Access Framework y procesamiento local. La app está diseñada para trabajar sin enviar archivos de audio a servidores.

## Estado de verificación

Las pruebas JVM del núcleo reportadas para alpha06 son 44/44 superadas con stubs Android mínimos. Esto **no equivale** a una compilación Android real.

Pendiente:
- Incorporar todos los archivos fuente de alpha06 a este repositorio.
- Ejecutar GitHub Actions: pruebas JVM y build del APK debug.
- Resolver cualquier error de compilación real de Android/Compose.
- Instalar y probar en el Galaxy A55: importación, reproducción, espectrograma, exportación WAV, esteganografía y recepción mediante Compartir.
- Medir memoria, temperatura y estabilidad en el dispositivo.

No se publica todavía ningún APK verificado.

## Compilación local

Requisitos previstos: JDK 17, Android SDK Platform 37.1, Build Tools 36.0.0 y Gradle 9.9.3.

Una vez incorporado el código fuente:

```bash
./gradlew --no-daemon :app:testDebugUnitTest :app:assembleDebug
```

El APK debug se genera en:

```
app/build/outputs/apk/debug/app-debug.apk
```

## Límites técnicos importantes

- La esteganálisis es heurística y específica de los formatos implementados; no detecta cualquier método posible.
- La energía por encima de 20 kHz no demuestra por sí sola que exista un mensaje oculto.
- LSB y SCU1 pueden fallar tras recomprimir, remuestrear, filtrar o editar el audio.
- AES-GCM no se presenta como un cifrado que la app pueda romper sin la contraseña correcta.
- SCU1 es experimental y no se garantiza que sus tonos sean inaudibles ni que todos los equipos puedan reproducirlos o capturarlos.

## Licencia

MIT para el código original de este proyecto. Consulta las licencias de AndroidX, Kotlin y demás dependencias.
