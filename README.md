# ForTV Player (Estilo Netflix + Xtream Codes + ExoPlayer Rápido)

App Android (Kotlin + Jetpack Compose + Media3 ExoPlayer) con interfaz estilo Netflix para **Inicio, Películas, Series y TV en Vivo** desde un servidor **Xtream Codes** (`http://fortv.cc:8080` preconfigurado), optimizada para arranque casi instantáneo.

## ¿Por qué reproduce mucho más rápido que Stremio?
- **Streaming HTTP/HLS/TS directo** (sin esperar pares ni descargar torrents).
- **Buffer inicial mínimo (`500 ms`)** configurado en `DefaultLoadControl` de Media3 ExoPlayer.
- **OkHttp con pool de conexiones** y fallback automático `.m3u8` → `.ts` en TV en vivo.
- **Lectura completa de metadatos Xtream**: lee nombres, carátulas, fondos, sinopsis, género, duración, elenco, calificación, temporadas y episodios.

## Cómo compilar el APK con GitHub Actions
1. Creá un repositorio nuevo en GitHub (puede ser privado).
2. Descomprimí este ZIP y subí todo su contenido (incluida la carpeta oculta `.github/`) a la rama `main`.
3. *(Opcional)* Si querés que el APK ya venga con tu usuario y clave cargados, andá a **Settings → Secrets and variables → Actions** en GitHub y agregá `XTREAM_USER` y `XTREAM_PASS`. Si no, los ingresás en la app la primera vez.
4. En la pestaña **Actions** de GitHub ejecutá **Build Android APK** y descargá el archivo **ForTVPlayer-debug-apk** desde **Artifacts**.
