# Publicar en GitHub

El código está preparado para un repositorio independiente llamado `sonicrypt-lab` bajo la cuenta `AR1325`.

1. En GitHub, crea un repositorio vacío llamado `sonicrypt-lab` (sin README, licencia ni `.gitignore`, porque ya vienen en este proyecto).
2. Desde esta carpeta, ejecuta:

   ```bash
   git init -b main
   git add .
   git commit -m "Initial SoniCrypt Lab Android app"
   git remote add origin https://github.com/AR1325/sonicrypt-lab.git
   git push -u origin main
   ```

3. En GitHub, abre **Actions**. El workflow `Android APK` ejecutará las pruebas y construirá `app-debug.apk`.
4. Descarga el archivo desde **Actions → ejecución completada → Artifacts → SoniCrypt-Lab-debug-apk**.

El APK de CI es una compilación debug para pruebas, no un paquete de publicación firmado.
