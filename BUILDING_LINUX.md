# Compilar SoniCrypt Lab en Linux Mint

Guía para generar el APK debug localmente en Linux Mint. Esta alpha todavía no tiene una compilación Android verificada; estos pasos ejecutan la primera validación con herramientas reales.

## 1. Preparar el equipo

Se necesita:

- JDK 17 o 21 (`java -version`).
- Android SDK Platform 37.1 (`platforms;android-37.1`).
- Android SDK Build Tools 36.0.0 (`build-tools;36.0.0`).
- Android SDK Platform Tools (`adb`).
- `curl`, `unzip` y `sha256sum`.

La forma más sencilla de instalar el SDK es mediante Android Studio → **Tools → SDK Manager**. En **SDK Platforms**, instala Android API 37.1. En **SDK Tools**, instala Android SDK Build-Tools 36.0.0 y Android SDK Platform-Tools.

Comprueba Java:

```bash
java -version
```

Si todavía no tienes las utilidades básicas:

```bash
sudo apt update
sudo apt install curl unzip git openjdk-21-jdk
```

## 2. Abrir el proyecto

Extrae el ZIP y entra a la carpeta raíz del proyecto `sonicrypt-lab`. Ábrela desde Android Studio. El IDE configurará `local.properties` para apuntar al SDK local; ese archivo no debe subirse a GitHub.

## 3. Ejecutar pruebas y compilar

Desde la terminal integrada de Android Studio o una terminal situada en la carpeta raíz:

```bash
chmod +x gradlew build-apk.sh
./gradlew --no-daemon :app:testDebugUnitTest :app:assembleDebug
```

El lanzador `gradlew` de este repositorio es un bootstrapper sencillo propio del proyecto: descarga Gradle 9.8.1 si no está en caché y valida su SHA-256. No es el wrapper estándar y por eso no requiere `gradle-wrapper.jar`.

También puedes ejecutar:

```bash
./build-apk.sh
```

## 4. Localizar el APK

La compilación debug debería crear:

```text
app/build/outputs/apk/debug/app-debug.apk
```

Comprueba su hash:

```bash
sha256sum app/build/outputs/apk/debug/app-debug.apk
```

## 5. Instalar en el Galaxy A55

Activa las Opciones de desarrollador y la Depuración USB en el teléfono, conéctalo por cable y autoriza el ordenador. Comprueba la conexión:

```bash
adb devices
```

Instala o actualiza la aplicación:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

La primera instalación será una alpha debug. No la uses para guardar información crítica. Empieza con archivos WAV de prueba y revisa que importación, reproducción, espectrograma, exportación y extracción se comporten correctamente.

## 6. Recursos del equipo

`gradle.properties` limita Gradle a un heap de 2 GB, dos workers y compilación no paralela. Si el equipo se queda corto de memoria, cierra otras aplicaciones antes de compilar. No aumentes el heap a ciegas.
