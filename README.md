# Música Libre IA — plugin para PipePipe

Plugin independiente que agrega a PipePipe un buscador/reproductor de pistas MP3 de la colección **Netlabels** de Internet Archive. La búsqueda se limita a registros que declaran una licencia abierta compatible (CC BY / CC BY-SA 3.0 o 4.0, y CC0).

## Qué hace esta primera versión

- Busca por título o artista dentro de Netlabels.
- Convierte los archivos MP3 de los álbumes encontrados en resultados individuales.
- Usa el reproductor, cola y controles de audio de PipePipe; no incluye un reproductor duplicado.
- Funciona sin cuenta, sin clave de API y sin pago. Consulta la API pública de metadatos de Internet Archive.
- Muestra el nombre de la licencia en los resultados y la descripción del audio.
- Revalida el permiso declarado y la existencia del archivo antes de reproducir.

## Alcance y derechos

La licencia que muestra el catálogo es la declarada para cada registro por Internet Archive; no es una certificación independiente de titularidad. Antes de reutilizar, redistribuir o publicar audio, hay que revisar la página y las condiciones de la pista concreta. Esta integración no descarga ni incluye música en el plugin. La disponibilidad y los límites de la API dependen de Internet Archive.

La app anfitriona y este plugin derivado usan GPL-3.0. Si se distribuye una versión modificada, se debe cumplir la GPL y publicar el código fuente correspondiente.

## Compilar el plugin

El proyecto sigue la plantilla oficial de plugins de PipePipe. Requiere JDK 25 y Android SDK con `build-tools;37.0.0` y `platforms;android-36`; luego: `./gradlew assembleRepo`. El paquete `.ppp` se genera en `build/repo/`. Para distribuirlo hace falta generar y conservar de forma segura la misma clave de firma para futuras actualizaciones; no se incluye ninguna clave.

## Estado de esta copia

La fuente Java compiló contra el extractor de PipePipe. El `.ppp` incluye DEX, manifiesto e icono y se publica junto con un índice firmado en `repo/`; `tools/smoke_test.py` verifica el catálogo/API, la búsqueda filtrada por artista y la respuesta de audio. **No se instaló en un teléfono ni se comprobó dentro de PipePipe.** La compilación Android se hizo directamente con `javac` y D8; el wrapper Gradle completo todavía no está verificado en CI.

La prueba del 1 de diciembre de 2026 devolvió 3.218 registros Netlabels con licencia compatible y verificó una muestra MP3 con HTTP 206. El total del catálogo cambia con el tiempo.

## Licencia

GPL-3.0. Se conserva la licencia de la plantilla oficial de plugins de PipePipe.
