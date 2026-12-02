# Seguridad y límites

- La aplicación no solicita permiso de Internet ni sube audios o mensajes.
- No registres contraseñas, claves ni contenido de archivos en logs.
- César, ROT47, Atbash, afín, Vigenère y Rail Fence son métodos clásicos/didácticos; XOR repetitivo tampoco es un cifrado seguro.
- AES-256-GCM autentica el contenido. El formato `SCL-AES2` usa sal aleatoria de 16 bytes, IV aleatorio de 12 bytes y PBKDF2-HMAC-SHA256 con 600 000 iteraciones; el costo queda guardado en el sobre. Se mantiene lectura del formato `SCL-AES1` anterior (210 000 iteraciones). Cambiar contraseña, sal, IV o ciphertext hace que la autenticación falle.
- AES-GCM exige una contraseña suficientemente robusta y no se recupera si se pierde. La implementación aún requiere revisión criptográfica independiente antes de datos críticos.
- Los datos LSB y los tonos SCU1 se pueden destruir con operaciones de audio comunes. Para los métodos incluidos, la exportación WAV PCM sin pérdida es necesaria. SCU1 usa portadoras de 20.5/22.5 kHz; que superen 20 kHz no garantiza inaudibilidad, y la respuesta del hardware puede filtrarlas. El formato actual se alinea en la primera muestra y no busca resincronización, por lo que recortes o desplazamientos iniciales pueden desalinear los símbolos.
- Los extractores SCL1 y SCU1 reconocen únicamente los contenedores del proyecto. El sondeo genérico busca texto UTF-8 legible en LSB intercalado o por canal; puede dar falsos positivos y no detecta mensajes cifrados/comprimidos ni otros métodos de ocultamiento.
- El análisis de energía por encima de 20 kHz es una métrica de señal, no una prueba de datos ocultos. Depende de la frecuencia de muestreo; no asegura que un micrófono o altavoz pueda captar/reproducir esas frecuencias.
- Los resultados de criptoanálisis son hipótesis ordenadas con puntuación heurística, no veredictos ni prueba pericial.
- Límites de memoria, formatos de audio y trabajos pesados deben probarse en el Galaxy A55 antes de una publicación.
