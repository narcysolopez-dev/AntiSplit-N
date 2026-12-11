<div align="center">
  <img src="app/src/main/res/mipmap-xxxhdpi/ic_launcher.png" width="112" height="112" alt="Icono de AntiSplit N">
  <h1>AntiSplit N</h1>
  <p><strong>De un paquete dividido a un solo APK</strong></p>
  <p><em>Combina los módulos de un archivo .apks, .xapk o .apkm en un solo .apk instalable en Android. También puedes partir de una aplicación dividida que ya tengas instalada.</em></p>
  <p>
    <img alt="Plataforma Android" src="https://img.shields.io/badge/Plataforma-Android-4CAF50?style=flat">
    <img alt="Lenguaje Kotlin" src="https://img.shields.io/badge/Lenguaje-Kotlin-971FFD?style=flat">
    <img alt="Última versión publicada" src="https://img.shields.io/github/v/release/narcysolopez-dev/AntiSplit-N?label=Versi%C3%B3n&color=0288D1">
    <img alt="Arquitectura arm64-v8a" src="https://img.shields.io/badge/Arquitectura-arm64--v8a-E53935?style=flat">
    <img alt="By. Narc Lopez" src="https://img.shields.io/badge/By.-Narc%20Lopez-F57C00?style=flat">
  </p>
  <p><a href="https://github.com/narcysolopez-dev/AntiSplit-N/releases/latest"><strong>Descargar la última versión</strong></a></p>
</div>

<!-- RELEASE_NOTES_START -->

## Novedades en v2.3.9

- El botón principal muestra «Seleccionar Archivo APKS» en ambos idiomas
- Extraer APK originales de apps instaladas en v2.3.9 build 2
- Build 3 (243): mostrar solo APK estándar al extraer y actualizar la cabecera a «Seleccionar APKS dividido para Combinar/AntiSplit»
- Build 4 (244): filtrar aplicaciones extraíbles, incluir apps del sistema opcionalmente y traducir la pantalla principal
- Build 5 (245): avisar al inicio de nuevas versiones y descargar el APK con progreso

<!-- RELEASE_NOTES_END -->

## Características principales

- **Tres acciones en la pantalla principal**
  - `Inicio → Seleccionar Archivo APKS` abre el selector de archivos de Android. Admite contenedores ZIP con extensión `.apks`, `.xapk` o `.apkm` que incluyan módulos APK legibles. Si el archivo contiene APK en `splits/`, la aplicación da prioridad a esa carpeta. Los datos adicionales, como archivos OBB, quedan fuera de la combinación.
  - `Inicio → Seleccionar APKS instalados` muestra las aplicaciones que tienen divisiones. Puedes buscar por nombre o identificador de paquete y ver cuántas divisiones tiene cada una. La combinación utiliza el APK base y los módulos instalados en ese dispositivo.
  - `Inicio → Extraer APK de apps instaladas` guarda el APK original como `NombreApp_vVersión.apk`, o usa el identificador de paquete si falta la versión. Respeta el método de guardado configurado. La lista y la búsqueda muestran únicamente aplicaciones de un solo APK.

- **Control de las divisiones**
  - En `Ajustes` puedes activar el diálogo de selección para revisar los módulos antes de combinar. El APK base es obligatorio.
  - La selección automática elige las divisiones de configuración según la arquitectura compatible, la densidad de pantalla y los idiomas del dispositivo. Con el diálogo activo puedes revisar esa selección. Por defecto se incluyen todos los módulos encontrados.
  - `Ajustes → Forzar combinación de divisiones inconsistentes` permite intentar la operación con distintos identificadores de paquete o códigos de versión. La comprobación de un único módulo base sigue activa.

- **Guardado, compresión y nombre de salida**
  - `Ajustes → Método de guardado de archivos` permite elegir el destino cada vez o guardar directamente en `Download/AntiSplit N/`.
  - `Ajustes → Select compression level` ofrece cuatro opciones. Puedes conservar el valor por defecto, priorizar la rapidez con **Sin compresión** o elegir **Compresión normal** o **Compresión máxima**.
  - `Ajustes → Sufijo` controla el texto que se añade al nombre de la aplicación. Con el valor inicial `_antisplit`, una aplicación llamada `MiApp` se guarda como `MiApp_antisplit.apk`.

- **Firma y seguimiento**
  - `Ajustes → Firmar el APK después de combinar` está activado por defecto. AntiSplit N firma el resultado con una clave destinada a los APK combinados y verifica la firma. Si la aplicación original instalada tiene otro certificado, Android impedirá instalar el resultado como actualización.
  - `Ajustes → Habilitar registros` muestra los mensajes de combinación, guardado y firma debajo de la tarjeta principal.
  - `Ajustes → Buscar actualizaciones automáticamente` consulta la versión publicada en GitHub Releases y permite abrirla cuando hay una versión posterior.

- **Idioma y apariencia**
  - `Ajustes → Language` permite elegir español, inglés o el idioma del sistema.
  - `Ajustes → Theme` ofrece Claro, Oscuro, AMOLED Black y Sistema. Sistema es el ajuste inicial y sigue la apariencia de Android.

## Cómo usar AntiSplit N

1. Abre **AntiSplit N**. Para obtener un APK instalable, deja activada la opción **Firmar el APK después de combinar**.
2. Toca **Seleccionar Archivo APKS** y elige el archivo dividido. Si la aplicación ya está en tu teléfono, toca **Seleccionar APKS instalados**, búscala y selecciónala.
3. Si activaste el diálogo de selección, conserva el APK base, marca las divisiones que necesitas y toca **Combinar**. Con los ajustes iniciales, la combinación comienza al elegir el origen.
4. Al terminar, elige la ubicación en el selector de Android. Si configuraste el guardado automático, encontrarás el archivo en `Download/AntiSplit N/`.
5. Para instalar el resultado, abre el archivo `.apk` desde el gestor de archivos y sigue las indicaciones del instalador de Android. La compatibilidad depende de los módulos que hayas incluido.

## Compilación e instalación

### Instalar desde GitHub Releases

AntiSplit N usa el identificador `com.AntiSplitN.vip`, requiere **Android 7.0 (API 24)** o posterior y configura la arquitectura **arm64-v8a**. En la publicación, abre **Assets**, descarga el archivo `AntiSplit-N-v<versión>.apk` y ábrelo en el dispositivo. Si Android solicita autorización para instalar desde esa fuente, concédela al navegador o al gestor de archivos que usaste. [Abrir GitHub Releases](https://github.com/narcysolopez-dev/AntiSplit-N/releases/latest)

### Compilar desde el código fuente

El proyecto usa **Kotlin**, **Jetpack Compose** y **Material 3**. El motor incorpora **ARSCLib**, una biblioteca Java incluida como submódulo. Para compilar necesitas **Git**, **JDK 17** y el **SDK de Android con la plataforma 35**. El repositorio incluye el wrapper de Gradle.

```bash
git clone --recurse-submodules https://github.com/narcysolopez-dev/AntiSplit-N.git
cd AntiSplit-N
./gradlew assembleDebug
```

El APK de depuración se genera en `app/build/outputs/apk/debug/app-debug.apk`. Esta compilación sirve para verificar el proyecto. Al abrir la aplicación, incluso en modo de depuración, se exige el certificado esperado. Para usarla en el teléfono, descarga el APK oficial firmado.

Para generar la edición de producción, el mantenedor configura `KEYSTORE_PATH`, `KEYSTORE_PASSWORD`, `KEY_ALIAS` y `KEY_PASSWORD` para el almacén de claves de producción y ejecuta `./gradlew assembleRelease`. El flujo de GitHub Actions realiza la compilación, verifica la firma y publica el APK cuando llega una versión nueva a `main`. [Ver el flujo de publicación](.github/workflows/release.yml)

## Créditos

<div align="center">
  <strong>Desarrollado por Narc Lopez</strong>
</div>
