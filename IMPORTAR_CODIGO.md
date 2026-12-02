# Incorporar el código fuente alpha06

El repositorio ya tiene su primer commit y un workflow de GitHub Actions. Falta copiar el proyecto Android completo desde el ZIP alpha06.

En Linux Mint, descarga el ZIP de esta conversación y colócalo en `~/Descargas/`. Luego ejecuta:

```bash
cd ~/Descargas
unzip -q SoniCrypt-Lab-source-v0.3.0-alpha06.zip -d /tmp/sonicrypt-import

git clone https://github.com/AR1325/sonicrypt-lab.git ~/sonicrypt-lab-work
cp -a /tmp/sonicrypt-import/sonicrypt-lab/. ~/sonicrypt-lab-work/

cd ~/sonicrypt-lab-work
git restore .github/workflows/android.yml
sed -i 's/todavía no está creado/ya existe; falta incorporar el código fuente/' BUILD_STATUS.md

git add -A
git commit -m "feat: import SoniCrypt Lab alpha06 source"
git push origin main
```

Si Git solicita autenticación, usa el inicio de sesión de GitHub en tu propio equipo. No compartas contraseñas ni tokens en el chat.

Después del push, abre la pestaña **Actions** de este repositorio. El workflow **Android APK** ejecutará las pruebas y tratará de compilar el APK debug. Si falla, conserva el enlace de la ejecución y el primer error completo del log para corregirlo.

El workflow usa JDK 17, Gradle 9.9.3, Android SDK Platform 37.1 y Build Tools 36.0.0. El APK, cuando una ejecución termine correctamente, se descargará en el artefacto `SoniCrypt-Lab-debug-apk`.
