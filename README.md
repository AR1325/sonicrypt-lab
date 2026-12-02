# SoniCrypt Lab

**Laboratorio Android local de análisis de audio, esteganografía y criptografía.**

> Estado: `0.3.0-alpha06` · Alpha de desarrollo · El núcleo tiene pruebas auxiliares; la compilación Android completa y las pruebas en un A55 siguen pendientes.

SoniCrypt mantiene dos laboratorios independientes y dos espacios de investigación:

- **Audio Lab:** importar, reproducir y estudiar pistas con forma de onda, espectrograma por canal y herramientas de ocultamiento LSB.
- **Crypto Lab:** cifrados clásicos y AES-GCM, cifrar/descifrar mensajes y aprender los métodos paso a paso.
- **Audio Steganalysis:** examinar audios sospechosos, revisar métricas, sondear LSB genérico y buscar energía en bandas altas.
- **Cryptanalysis:** probar automáticamente codificaciones y transformaciones clásicas conocidas, ordenar hipótesis y explicar sus límites.

## Plataforma objetivo

- Android nativo con Kotlin y Jetpack Compose.
- Material Design 3 con colores dinámicos Material You en Android 12 o superior.
- `minSdk 26`, `compileSdk 37.1`, `targetSdk 37`, Android SDK Build Tools 36.0.0.
- Galaxy A55 como primer dispositivo de validación previsto.
- Sin permisos generales de almacenamiento ni permiso de Internet. Los archivos se abren mediante Storage Access Framework y se procesan localmente.

## Funciones implementadas en este corte

### Audio Lab

- Importar pistas con el selector de documentos de Android (`audio/*`).
- Decodificar localmente a PCM mediante `MediaExtractor` y `MediaCodec`, con tope de 12 millones de muestras PCM por sesión y rechazo explícito en vez de exportar audio truncado.
- Reproducir el archivo de origen con `MediaPlayer`.
- Mostrar forma de onda con envolvente de picos precalculada durante la importación.
- Generar espectrograma STFT con FFT radix-2 de 2048 puntos, ventana Hann, eje logarítmico y selección independiente de canal. La vista se limita a 75 segundos y 420 columnas para mantener el coste visual razonable en móviles.
- Ocultar texto UTF-8 en los bits menos significativos de PCM y exportar un WAV PCM de 16 bits sin pérdida.
- Ocultar texto con una modulación experimental de dos tonos de banda alta (20.5/22.5 kHz), en símbolos de 30 ms, con contenedor `SCU1`, longitud y CRC-32. Es independiente de LSB y necesita PCM mono/estéreo de 48 kHz o más; la cabecera se alinea en la primera muestra y no se busca resincronización si un recorte o desplazamiento desajusta los símbolos.
- Extraer los contenedores propios `SCL1` y `SCU1`, que validan longitud y CRC-32.

### Audio Steganalysis

- Recibir audios compartidos desde otras aplicaciones con `ACTION_SEND`, `ACTION_SEND_MULTIPLE` y `ACTION_VIEW`.
- Revisar propiedades del archivo, proporción de LSB en 1, clipping, componente DC y espectrograma por canal.
- Ejecutar un sondeo heurístico de texto LSB genérico. Prueba PCM intercalado y canales individuales, ambas órdenes de bits y hasta 256 posiciones iniciales por flujo. Decodifica el prefijo UTF-8 válido para tolerar bits de audio aleatorios después del texto, ordena hasta ocho candidatos por legibilidad y longitud. No recupera datos cifrados, comprimidos ni cualquier esquema arbitrario.
- Hacer un barrido opcional de energía espectral entre 16–20 kHz y por encima de 20 kHz, usando hasta 48 ventanas distribuidas por la pista. Se ejecuta a petición del usuario para no gastar CPU innecesariamente.
- Buscar el contenedor experimental `SCU1`, leer su cabecera, discriminar las portadoras con correlación y validar el texto UTF-8 con CRC-32.
- El informe muestra la frecuencia de Nyquist: una banda superior a 20 kHz solo puede representarse cuando la frecuencia de muestreo supera 40 kHz.

### Crypto Lab

- César, ROT47, Atbash, cifrado afín, Vigenère y Rail Fence.
- XOR repetitivo con salida en Base64 para estudiar operaciones binarias.
- Codificación y decodificación Base64.
- AES-GCM con clave de 256 bits, sal aleatoria de 16 bytes, IV de 12 bytes y PBKDF2-HMAC-SHA256 con 600 000 iteraciones. El sobre `SCL-AES2` guarda el costo para futuras migraciones y conserva lectura del formato anterior `SCL-AES1`.
- Guía de aprendizaje por algoritmo con explicación, fórmula y ejemplo adaptado a la clave.
- Recibir texto compartido desde otras aplicaciones y proponer automáticamente análisis.

### Cryptanalysis

- Detectar sobres `SCL-AES2`/`SCL-AES1` y `SCL-XOR1`, indicando que hace falta la clave correcta.
- Probar Base64, hexadecimal, binario y URL encoding.
- Probar ROT47, texto invertido, 25 desplazamientos César, Atbash, las 312 claves afines válidas y Rail Fence de 2 a 8 rieles.
- Estimar claves Vigenère de 2 a 8 letras mediante perfiles de frecuencia de español e inglés.
- Ordenar los candidatos mediante una puntuación heurística, no una probabilidad matemática ni una garantía de que el texto sea el original.

## Límites conocidos y honestos

- **La esteganálisis no es universal.** Los extractores `SCL1` y `SCU1` reconocen los formatos propios; el sondeo genérico solo busca texto UTF-8 sencillo en LSB dentro de las primeras 256 posiciones iniciales de cada flujo. Puede recuperar texto aunque después haya bits aleatorios, pero no detecta ni recupera automáticamente todo método LSB, DCT, DWT, espectral, comprimido o propietario.
- **El análisis >20 kHz no demuestra esteganografía.** La energía en esas bandas también puede venir de ruido, armónicos, instrumentos o artefactos. Una señal digital por encima de 20 kHz tampoco garantiza que los altavoces o micrófonos puedan reproducirla o capturarla.
- **LSB y SCU1 son frágiles.** Recompresión MP3/AAC, normalización, remuestreo, edición, filtros anti-alias y conversión pueden destruir los datos ocultos. La exportación WAV PCM sin pérdida es necesaria para los métodos incluidos.
- **SCU1 es experimental.** Usa tonos de 20.5 y 22.5 kHz, aproximadamente 30 ms por bit y modulación de baja amplitud. Aunque las portadoras superan 20 kHz, no se garantiza que resulten inaudibles para todas las personas; la capacidad es baja y altavoces, micrófonos o códecs pueden filtrarlas.
- Los indicadores de señal describen propiedades estadísticas; no prueban que exista un mensaje oculto.
- El decodificador limita el PCM a 12 millones de muestras por sesión para controlar memoria y temperatura. La capacidad efectiva depende de frecuencia de muestreo y número de canales.
- La exportación WAV PCM admite de 1 a 8 canales.
- El criptoanálisis automático es acotado: no resuelve sustitución general, Vigenère con cualquier clave ni cifrados modernos. Los resultados pueden incluir falsos positivos.
- AES-GCM requiere la contraseña correcta. La app reconoce su formato, pero no intenta romper AES.
- AES-GCM es una implementación local inicial; antes de datos críticos debe someterse a revisión criptográfica independiente.
- **Todavía no hay APK verificado.** La compilación Android completa y las pruebas de hardware en el Galaxy A55 no se han ejecutado en este entorno.

## Requisitos de desarrollo

- Android Studio Quail 4 (2026.1.4) o posterior.
- JDK 17 o 21.
- Android SDK Platform 37.1 (`platforms;android-37.1`) y Build Tools 36.0.0.
- AGP 9.4.0 y Gradle 9.8.1.

El proyecto usa Compose BOM `2026.11.01`; esta versión requiere `compileSdk 37.1`. Android Studio Quail 4 soporta AGP 9.4.0. La configuración solicita Android SDK Platform 37.1 y Build Tools 36.0.0. Consulta los requisitos de versiones de las herramientas antes de actualizar el entorno.

## Compilar

1. Instala Android Studio y los componentes SDK indicados arriba mediante **Tools → SDK Manager**. Para línea de comandos: `sdkmanager "platforms;android-37.1" "build-tools;36.0.0" "platform-tools"`.
2. Abre la carpeta raíz `sonicrypt-lab` como proyecto.
3. Sincroniza Gradle y ejecuta **Build → Build Bundle(s) / APK(s) → Build APK(s)**.
4. También puedes usar en Linux/macOS:

   ```bash
   ./gradlew --no-daemon :app:testDebugUnitTest :app:assembleDebug
   ```

   En Windows, usa `gradlew.bat`. Estos son lanzadores ligeros propios del proyecto (no el wrapper estándar generado por `gradle wrapper`): descargan Gradle 9.8.1 de la distribución oficial, verifican SHA-256 y guardan la distribución en la caché del usuario. No necesitan `gradle-wrapper.jar`.

5. El APK debug debería quedar en `app/build/outputs/apk/debug/app-debug.apk`.

El APK debug sirve para pruebas; no es una versión de publicación firmada con una clave propia.

Consulta también [`BUILDING_LINUX.md`](BUILDING_LINUX.md) para instalar y probar la alpha desde Linux Mint.

## Compilación automática en GitHub

El workflow `.github/workflows/android.yml` instala JDK, Android SDK, Build Tools y Gradle, ejecuta pruebas y genera `app-debug.apk`. Al publicar este proyecto en un repositorio y ejecutar Actions, el APK aparece como artefacto descargable de la ejecución.

## Estructura

```text
app/src/main/java/com/ar1325/sonicrypt/
├── MainActivity.kt
├── audio/
│   ├── AudioEngine.kt
│   ├── FrequencyAnalysis.kt
│   ├── StegCodec.kt
│   └── UltrasonicStegCodec.kt
├── crypto/
│   └── CryptoEngine.kt
└── ui/
    └── SonicTheme.kt
```

## Licencia

El código original de este repositorio se publica bajo licencia MIT. Las bibliotecas AndroidX/Jetpack y Kotlin mantienen sus respectivas licencias; consulta sus avisos antes de redistribuir una compilación.
