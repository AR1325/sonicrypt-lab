# Historial de cambios

## 0.3.0-alpha06

- El sondeo genérico LSB busca hasta 256 posiciones iniciales por flujo (PCM intercalado y canales individuales), además de probar ambos órdenes de bits.
- El decodificador heurístico conserva el prefijo UTF-8 válido y ya no exige que todo el bloque posterior del audio también sea UTF-8 válido.
- Los candidatos se ordenan por puntuación de legibilidad y longitud para favorecer mensajes completos frente a fragmentos cortos.
- Añadidas tres pruebas: inicio desplazado, límite de búsqueda y texto válido seguido por muestras aleatorias.
- Ajustados los recursos de Gradle para equipos modestos y Build Tools 36.0.0 para la configuración actual de AGP.

## 0.3.0-alpha04

- Añadido método experimental `SCU1` de ocultamiento por tonos de banda alta (20.5/22.5 kHz), independiente de LSB, con recuperación y CRC-32; el formato parte de la primera muestra y no busca resincronización tras recortes o desplazamientos.
- Añadida interfaz para generar WAV con SCU1 desde Audio Lab y buscarlo desde Audio Steganalysis.
- Añadidas pruebas de recuperación mono/estéreo, requisitos de muestreo, ausencia de firma y corrupción de contenido.
- Actualizadas las explicaciones sobre límites de audibilidad, respuesta de hardware y fragilidad frente a filtros/códecs.

## 0.3.0-alpha03

- Añadido análisis opcional de energía espectral en bandas de 16–20 kHz y >20 kHz, con límites de Nyquist explicados.
- Añadidos ROT47 y Rail Fence al laboratorio de criptografía, con guía didáctica.
- Ampliado el criptoanálisis con URL encoding, texto invertido y búsqueda de Rail Fence entre 2 y 8 rieles.
- Ajustada la puntuación lingüística para favorecer candidatos plausibles en español e inglés.
- Añadidas pruebas para bandas altas, URL encoding, ROT47 y texto invertido.

## 0.2.0-alpha02

- Espectrograma FFT 2048, selección de canal y envolvente de forma de onda precalculada.
- Sondeo genérico de texto LSB por canal, desplazamiento de bits y orden de bits.
- Recepción de audio desde `SEND`, `SEND_MULTIPLE` y `VIEW`.
- AES-GCM con PBKDF2-HMAC-SHA256 de 600 000 iteraciones y lectura del sobre anterior.

## 0.1.0-alpha01

- Primera estructura Android nativa con Material 3.
- Audio Lab y Crypto Lab separados.
- Cifrados clásicos, AES-GCM, esteganografía LSB SCL1, espectrograma y criptoanálisis inicial.
