# SoniCrypt Lab 0.3.0-alpha06 · Informe de pruebas

**Resultado: 44 pruebas del núcleo superadas.**

## Cobertura

- Cifrados César, Atbash, afín, Vigenère, ROT47, Rail Fence, XOR y Base64.
- AES-GCM: cifrado/descifrado, autenticación con clave incorrecta y compatibilidad con el sobre antiguo.
- Criptoanálisis: César, afín, Vigenère en español/inglés, Rail Fence, URL encoding, ROT47, texto invertido y detección honesta de AES/XOR.
- Esteganografía LSB: ida y vuelta, integridad CRC-32, capacidad, canal estéreo derecho, MSB-first, búsqueda de posición inicial, respeto del límite de búsqueda y texto seguido de bits pseudoaleatorios.
- Audio: cálculo de espectrograma, inspección de canales, rechazo de audio corto y cabecera WAV PCM16.
- Bandas altas: detección de señal de 22 kHz cuando Nyquist lo permite, ausencia de banda ultrasónica a 32 kHz y rechazo de falso nivel ultrasónico para una señal de 1 kHz.
- SCU1 experimental: recuperación mono/estéreo, UTF-8 con tildes y emoji, requisitos de muestreo/canales, firma ausente, CRC y pérdida de sincronía con desplazamiento superior a un símbolo.

## Cómo se ejecutaron

Los motores Kotlin se compilaron con `kotlinc-jvm 1.9.0`. Las pruebas se ejecutaron con un runner local compatible con las anotaciones y aserciones JUnit utilizadas por el proyecto. Se incluyeron stubs mínimos de Android para compilar los archivos de audio que referencian `Context`, `MediaCodec`, `MediaExtractor`, `MediaFormat`, `Uri` y `ParcelFileDescriptor`.

**Importante:** los stubs no implementan Android multimedia. Estas pruebas no comprueban la decodificación de `MediaCodec`, la interfaz Jetpack Compose, los intents reales, la instalación ni el rendimiento del Galaxy A55. Todavía hace falta una compilación Android completa con Android SDK, Gradle y dependencias reales.
