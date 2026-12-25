# BiliTVNative-fix

**语言 / Language:**
[简体中文](README.md) · [繁體中文](README-zh-TW.md) · [English](README-en.md) · [日本語](README-ja.md) · [Español](README-es.md) · [한국어](README-ko.md)

**Origen y créditos:**
- **[BiliTVNative](https://github.com/Hyper-Beast/BiliTVNative)** — autor original [Hyper-Beast](https://github.com/Hyper-Beast) (kirin); toda la lógica de UI y la experiencia del reproductor de este proyecto proceden de él.
- **[MyTVB](https://github.com/qianxuntudou-ops/MyTVB)** — autor original [qianxuntudou-ops](https://github.com/qianxuntudou-ops); el enfoque de corrección de la API (firma WBI, appkey de TV, todos los niveles de playurl, control de riesgo buvid, etc.) procede de él.
- **[SponsorBlock](https://github.com/ajayyy/SponsorBlock)** — el SponsorSkip sigue su protocolo de segmentos omitidos por hashID (k-anonimato); gracias a Ajay Ramachandran y a la comunidad por las contribuciones de segmentos.
- **[BilibiliSponsorBlock](https://github.com/hanydd/BilibiliSponsorBlock)** — la instancia de segmentos omitidos de Bilibili y el ecosistema comunitario toman como referencia este proyecto.

Este fork aplica correcciones y ajustes sobre selección de flujo en vídeos largos, degradación de reproducción, adaptación al mando de TV y localización de la interfaz en varios idiomas, sobre el trabajo de upstream, y añade compatibilidad con Dolby Vision y HDR. En tabletas sigue funcionando; las mejoras relacionadas con la reproducción también se aplican en ellas, pero las nuevas funciones de interfaz e interacción (UI/UE) ya no se adaptan a las tabletas.

**Requisitos:** Android 6.0 (API 23) o superior. Actualizar por encima de una versión anterior de este proyecto conserva el inicio de sesión y el progreso de reproducción; este paquete usa una firma distinta a la original de upstream, así que si al instalar sobre la original hay conflicto de firma, desinstala la original primero.

**Elección del paquete:**
- `armeabi-v7a` (32 bits): TVs antiguos/comunes, cajas de TV y otros dispositivos de 32 bits.
- `arm64-v8a` (64 bits): tabletas, TVs y otros dispositivos de 64 bits; elige este si tu dispositivo soporta 64 bits.
- `universal` (universal): incluye tanto so de 32 bits como de 64 bits; se instala directamente sin elegir ABI. Mayor tamaño que los paquetes por ABI; elígelo si no conoces la arquitectura del dispositivo.

## Descripción del proyecto (de BiliTVNative upstream)

> El siguiente contenido procede del README del proyecto upstream [BiliTVNative](https://github.com/Hyper-Beast/BiliTVNative).

BiliTVNative es un proyecto experimental de cliente nativo de Bilibili para Android TV y tabletas Android, construido con Kotlin, Jetpack Compose, Compose for TV y Media3 para una experiencia de visualización en pantalla grande.

El proyecto empezó centrado en la interacción con el mando de TV y ahora incluye la interfaz táctil para tabletas, junto con una refactorización MVVM progresiva. TV y tabletas comparten el mismo Repository, ViewModel, reproductor y modelos de negocio; la shell de navegación, la cuadrícula de vídeos, la entrada de búsqueda y la capa de control del reproductor se adaptan por dispositivo y método de entrada para que ambos estilos de interacción no interfieran entre sí.

El objetivo no es una carcasa mínima, sino equilibrar los problemas reales en pantallas grandes: estabilidad de reproducción, control de foco con el mando de TV, eficiencia táctil en tableta, rendimiento del danmaku, calidad visual de la página de inicio y fluidez en distintos niveles de hardware.

La transmisión en vivo queda aplazada y fuera del alcance de la versión actual.

## Capturas de pantalla

> Las capturas muestran principalmente la interfaz TV / Remote; en las tabletas se cambia automáticamente a barra de navegación superior, cuadrícula Touch, entrada de búsqueda del sistema y capa de control táctil del reproductor.

<img width="2048" height="1104" alt="image" src="screenshots/screenshot-01.png" />

<img width="2244" height="1216" alt="image" src="screenshots/screenshot-02.png" />

<img width="2238" height="1218" alt="image" src="screenshots/screenshot-03.png" />

<img width="2248" height="1220" alt="image" src="screenshots/screenshot-04.png" />

<img width="2248" height="1212" alt="image" src="screenshots/screenshot-05.png" />

<img width="2242" height="1216" alt="image" src="screenshots/screenshot-06.png" />

<img width="2230" height="1232" alt="image" src="screenshots/screenshot-07.png" />

## Funciones

- Feed de inicio: recomendaciones, tendencias, categorías y animes (PGC); las categorías permiten desplazarse hacia abajo para cargar más páginas.
- Página de seguimiento: los creadores seguidos se muestran en fila horizontal; entra en su página de espacio para ver sus subidas.
- Búsqueda: teclado en pantalla de TV y entrada del sistema en tableta; sugerencias, historial, ordenación y paginación.
- Dinámicas, historial e inicio de sesión con código QR de cuenta.
- Reproductor bajo demanda Media3 con reproducción DASH, guardado de progreso y recuperación de foco al volver.
- Calidad predeterminada, preferencia de códec, velocidad de reproducción, danmaku y miniaturas de vista previa de avance rápido.
- Renderizado nativo de danmaku con DanmakuRenderEngine de ByteDance, evitando nodos Compose para el danmaku de alta frecuencia.
- Anime: lista de episodios y reproducción por episodio.
- SponsorSkip: avisos de fragmentos a saltar y rangos marcados en la barra de progreso.
- Reproducción automática del siguiente episodio, de recomendaciones relacionadas y salida automática al terminar.
- Confirmación doble al salir de reproducción y de la aplicación.
- Actualización en la aplicación: comprobación manual desde ajustes y comprobación silenciosa en segundo plano al iniciar; descarga el paquete de la arquitectura correcta e instala tras verificarlo.
- Icono de launcher de Android TV y banner de TV.

## Idiomas

La interfaz admite los siguientes idiomas, conmutables en **Ajustes → Idioma**; sin una elección manual, sigue por defecto el idioma del sistema:

- Seguir el sistema
- Chino simplificado
- Chino tradicional (Hong Kong), Chino tradicional (Taiwán)
- English
- 日本語
- Español
- 한국어

Al cambiar a chino simplificado, tradicional (HK) o tradicional (TW), los títulos de vídeo, el danmaku y los nombres de creadores se convierten entre simplificado/tradicional y la terminología regional; en otros idiomas este contenido se muestra en su original.

## Compatibilidad con TV y tableta

La aplicación combina el formato del dispositivo, el `uiMode` de TV, la pantalla táctil y el método de entrada para generar un `InteractionProfile` y elegir la ruta de interacción Remote o Touch.

La ruta TV / Remote conserva:

- Barra lateral de navegación de TV, movimiento de foco determinista con D-pad y desplazamiento entre filas.
- Recuperación de foco al entrar al contenido desde la barra lateral y al volver del reproductor a la tarjeta de origen.
- Barra de control del reproductor específica de TV, panel del mando y confirmación de salida.

La ruta tableta / Touch ofrece:

- Barra de navegación superior independiente, sin la barra lateral de TV.
- Cuadrícula de 2 / 3 / 4 columnas que se adapta al ancho disponible.
- Paginación al final, refresco al tirar, entrada de búsqueda del sistema e historial/sugerencias/ordenación táctiles.
- Toque para mostrar/ocultar controles, doble toque para reproducir/pausar, pulsación larga para 2× temporal, deslizamiento horizontal para buscar, zonas izquierda/derecha para brillo/volumen, barra de progreso arrastrable y panel lateral táctil.

Ambos extremos comparten los mismos datos y estado de negocio; no se duplican la recomendación, la búsqueda, las dinámicas, el historial ni la lógica de peticiones de reproducción. El código de foco de TV no entra en la cuadrícula Touch, ni los gestos Touch y el refresco al tirar entran en la cuadrícula de TV.

## Arquitectura y MVVM

El proyecto usa MVVM progresivo en lugar de forzar que "todo el estado esté en el ViewModel". Límites actuales:

- `RecommendViewModel`, `SearchViewModel`, `DynamicFeedViewModel`, `HistoryFeedViewModel` gestionan la carga, refresco, paginación, filtrado y estado de negocio recuperable.
- `PlaybackSessionViewModel` guarda la `PlaybackRequest` actual con `SavedStateHandle` para restaurar la sesión tras recrear la Activity.
- `AppShellNavigationViewModel` gestiona destinos de la aplicación, estado de visita e información de la tarjeta de origen; el arranque en frío sigue yendo a la página de recomendaciones.
- Los Repository gestionan red, información de reproducción, progreso, comentarios y datos de cuenta; DataStore gestiona ajustes, sesión, historial de búsqueda y progreso local.
- Las peticiones de foco de TV, el desplazamiento de LazyGrid/LazyColumn, los gestos Touch, `ExoPlayer`, `PlayerView`, `SurfaceView`, WakeLock y la posición de reproducción de alta frecuencia permanecen en el runtime de UI, al estar ligados directamente al ciclo de vida Compose/Android y los controles reales.

Esta separación permite probar la lógica de datos por separado y reutilizarla en TV/tableta, evitando meter el estado de alta frecuencia del reproductor en un `StateFlow` amplio que provoque recomposiciones innecesarias.

El proyecto no usa Room, Koin ni Compose Navigation. Continúa con un `AppContainer` explícito, Repository, Flow, DataStore y ViewModels ligeros; la nueva infraestructura solo se evalúa si surge una necesidad clara.

## UI y visual

Hay cuatro temas de inicio:

- Rosa predeterminado
- Negro profundo
- Gris premium
- Gris azulado

El rendimiento visual tiene tres niveles:

- Fluido: para TV y tabletas de gama baja; desactiva animaciones pesadas, brillo, sombras, precarga de portadas y caché de imagen; miniaturas de menor tamaño y RGB_565.
- Equilibrado: nivel recomendado por defecto, conserva color de tema, superficies de cristal, escalado ligero, bordes, transición de color de texto, aclarado de portadas y desplazamiento suave.
- Refinado: nivel visual alto activado manualmente, con atmósfera de cristal más marcada, luces ambientales, miniaturas de mayor calidad, brillo diagonal del color de tema, bordes de cristal líquido y ligero aumento y elevación de tarjetas.

En Android 13+, el control experimental de cristal líquido puede activarse por separado en el nivel Refinado. Al activarlo, la barra lateral, las píldoras de categoría de inicio, las tarjetas de vídeo, las filas de ajustes y el panel del reproductor usan superficies de cristal líquido real; si se desactiva o no es compatible, cae de vuelta a cristal translúcido dibujado, bordes y luces.

El tema de inicio solo afecta a inicio, búsqueda, dinámicas, historial, ajustes, barra lateral y pestañas. El reproductor mantiene su colores estables propios para no afectar el rendimiento y la compatibilidad; los controles, paneles y diálogos usan cristal líquido o superficies de respaldo según el nivel visual.

## Experiencia del reproductor

El reproductor usa Media3 ExoPlayer con decodificación por hardware priorizada, y conserva la ruta SurfaceView para compatibilidad y rendimiento.

La UI del reproductor incluye:

- Título superior, creador, fecha de publicación, reproducciones y hora actual.
- Barra de progreso grande inferior en TV, botones de control, estado de calidad y danmaku, además de la capa de control Touch específica de tableta.
- Mini barra de progreso oculta al cerrar controles, desactivable en ajustes y activada por defecto.
- Paneles laterales de ajustes, episodios, más vídeos del creador y recomendaciones relacionadas.
- Subpaneles de calidad, danmaku y velocidad; las listas largas se desplazan sin reducir la fuente.
- Recomendaciones y más vídeos del creador usan paneles más anchos y portadas mayores; reproducciones, número de danmaku y duración se muestran cerca de las tarjetas de inicio.
- Al entrar, la portada de la tarjeta de origen se amplía a pantalla completa; al salir, el fotograma actual de `SurfaceView` se encoge de vuelta a la tarjeta con la misma clave compartida. El nivel Fluido desactiva esta animación y la captura de fotograma y cambia de página directamente.

La capa de danmaku la aloja el DanmakuView nativo; la decodificación y el análisis del XML se realizan en un hilo de fondo, y la capa de aplicación no redibuja el danmaku con un retardo fijo.

## Grupos de ajustes

Los ajustes se dividen en tres grupos semánticos:

- Reproducción: calidad predeterminada, códec, vista previa de avance rápido, SponsorSkip, confirmación de salida, auto-continuar, auto-recomendar, salida al terminar, mostrar hora, mini barra de progreso.
- UI/UX: nivel de efecto, cristal líquido, tema de inicio, confirmación automática al cambiar, refresco automático al cambiar.
- Sistema: borrar caché, idioma, comprobar actualizaciones.

Los interruptores de categoría de inicio se muestran a la derecha; se conserva al menos una categoría.

## Compilación

Entorno de compilación:

- JDK 17
- Android SDK 36 (`compileSdk = 36`, `minSdk = 23`)
- Gradle Wrapper incluido en el repositorio

Primero define las variables de entorno:

```powershell
$env:JAVA_HOME = "<ruta de JDK 17>"
$env:ANDROID_HOME = "<ruta del Android SDK>"
$env:ANDROID_SDK_ROOT = $env:ANDROID_HOME
```

Compilación Debug:

```powershell
.\gradlew.bat :app:assembleDebug
```

El Release tiene tres variantes: se elige un solo ABI con `-PtargetAbi`, o se omite para universal (32 y 64 bits en un mismo paquete).

```powershell
# 32 bits: TV y cajas antiguas
.\gradlew.bat :app:assembleRelease -PtargetAbi=armeabi-v7a -x lintVitalRelease --console=plain

# 64 bits: TV modernos y tabletas
.\gradlew.bat :app:assembleRelease -PtargetAbi=arm64-v8a -x lintVitalRelease --console=plain

# universal: sin targetAbi
.\gradlew.bat :app:assembleRelease -x lintVitalRelease --console=plain
```

Todas las variantes generan el mismo nombre de archivo, así que renómbralo y guárdalo justo después de cada compilación o la siguiente lo sobrescribirá:

```text
%USERPROFILE%\.gradle\bilitv-native-build\app\outputs\apk\release\app-release.apk
```

El directorio raíz se puede cambiar con `-PbilitvBuildRoot=<directorio>`. Los APK publicados se nombran `BiliTVNative-v<versión>-fix-<abi>.apk`, y la variante universal lleva `-universal`.

`build-release.bat` cubre las tres variantes: sin argumentos compila `armeabi-v7a` y luego `arm64-v8a`, y `.\build-release.bat universal` genera el paquete universal; todos los APK se copian a `%USERPROFILE%\.gradle\bilitv-native-build\release-apks\`.

El Release activa R8, reducción de recursos, filtrado de recursos de idioma y un Baseline Profile conservador.

## Stack técnico

| Nombre | Uso | Enlace |
| --- | --- | --- |
| Kotlin | Lenguaje principal | https://kotlinlang.org/ |
| Gradle / Android Gradle Plugin | Sistema de compilación | https://gradle.org/ |
| AndroidX / Jetpack | Activity, Lifecycle, ViewModel, SavedStateHandle, DataStore, etc. | https://developer.android.com/jetpack/androidx |
| Jetpack Compose | UI declarativa | https://developer.android.com/develop/ui/compose |
| Compose for TV | UI de TV y foco con mando | https://developer.android.com/develop/ui/compose/tv |
| Media3 | ExoPlayer y reproducción DASH | https://developer.android.com/media/media3 |
| OkHttp | HTTP, WebSocket, peticiones de datos de reproducción | https://square.github.io/okhttp/ |
| Coil | Carga de imágenes | https://coil-kt.github.io/coil/ |
| Kotlin Coroutines | Tareas asíncronas | https://github.com/Kotlin/kotlinx.coroutines |
| kotlinx.serialization | Parseo JSON | https://github.com/Kotlin/kotlinx.serialization |
| DanmakuRenderEngine | Renderizado nativo de danmaku | https://github.com/bytedance/DanmakuRenderEngine |
| OpenCC4J | Conversión simplificado/tradicional | https://github.com/houbb/opencc4j |
| AndroidLiquidGlass / Backdrop | Controles de cristal líquido experimentales Android 13+ | https://github.com/Kyant0/AndroidLiquidGlass |
| ZXing | Generación de código QR | https://github.com/zxing/zxing |

Las librerías de terceros siguen sus propias licencias.

## Notas de desarrollo

Este proyecto se completa íntegramente con ayuda de IA. Los documentos de la raíz conservan contexto y restricciones:

- `AGENTS.md`: restricciones y reglas del proyecto.
- `DEVELOPMENT_PLAN.md`: producto, arquitectura y hoja de ruta técnica.
- `DEVELOPMENT_PROGRESS.md`: progreso por etapas y decisiones previas.

Conviene avanzar con pasos pequeños: editar, compilar, instalar y verificar en el dispositivo; no reescribir módulos grandes de una vez. El reproductor, el danmaku, el foco de TV, los gestos Touch de tableta y el cristal líquido deben considerar el nivel de rendimiento y el aislamiento entre extremos.

## Descargo de responsabilidad

Este no es un proyecto oficial de Bilibili ni tiene afiliación oficial con Bilibili.

Se ofrece solo como referencia para estudio personal, investigación e implementación de un cliente de uso propio. Los usuarios asumen por sí mismos los riesgos de cuenta, API, compatibilidad de reproducción y mantenimiento futuro.

## License

El código de este proyecto se publica bajo la Licencia MIT. Ver [LICENSE](LICENSE).
