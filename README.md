<div align="center">

<img src="Logo/sheep-sleep-1.png" width="140" alt="Sheepsleep logo">

# Sheepsleep

**Sleep and relaxation for Android. Free, open source, 100 % local.**

[![Versión](https://img.shields.io/badge/versi%C3%B3n-1.4.1-blue?style=flat-square)](https://github.com/Eion21/Sheepsleep/releases/latest)
[![Android](https://img.shields.io/badge/Android-8.0%2B-3DDC84?style=flat-square&logo=android&logoColor=white)](https://developer.android.com)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.4-7F52FF?style=flat-square&logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?style=flat-square&logo=jetpackcompose&logoColor=white)](https://developer.android.com/jetpack/compose)
[![Licencia](https://img.shields.io/badge/licencia-MIT-green?style=flat-square)](LICENSE)
[![Tests](https://img.shields.io/badge/tests-87%20passing-brightgreen?style=flat-square)](#pruebas)
[![Obtainium](https://img.shields.io/badge/Obtainium-Instalar-8F73F0?style=flat-square&logo=android&logoColor=white)](https://apps.obtainium.imranr.dev/redirect?r=obtainium://add/https://github.com/Eion21/Sheepsleep)

[Español](#español) · [English](#english)

</div>

---

## Español

**Monitoreo del sueño y relajación para Android. Gratis, de código abierto y 100 % local.**

Sin cuentas · Sin nube · Sin servicios de Google · Sin anuncios

### Descargar

- **GitHub Releases**: [Descargar `sheepsleep-1.4.1.apk`](https://github.com/Eion21/Sheepsleep/releases/latest) (APK firmado con comprobación opcional de actualizaciones).
- **Obtainium (1 toque)**: [Añadir Sheepsleep a Obtainium](https://apps.obtainium.imranr.dev/redirect?r=obtainium://add/https://github.com/Eion21/Sheepsleep).
- **F-Droid / IzzyOnDroid**: receta lista en [`packaging/fdroid/io.github.reposo.yml`](packaging/fdroid/io.github.reposo.yml) y guía de envío en [`docs/PROMOCION.md`](docs/PROMOCION.md).

### Contenido

- [Descargar](#descargar)
- [Características](#características)
- [Privacidad](#privacidad)
- [Capturas de pantalla](#capturas-de-pantalla)
- [Compilar](#compilar)
- [Sonidos](#sonidos)
- [Pruebas](#pruebas)
- [Publicar una versión](#publicar-una-versión)
- [Tipografía](#tipografía)
- [Contribuir](#contribuir)
- [Licencia](#licencia)

### Características

| Área | Qué ofrece |
| --- | --- |
| 🎧 **Mezclas** | Ocho sonidos en capas con volumen independiente. Cada capa usa su propio `ExoPlayer` dentro de un servicio en segundo plano con notificación y fundidos fiables con la pantalla apagada. |
| 🌙 **Dormir** | Salvapantallas nocturno con 4 escenas desbloqueables, reloj, luna animada, detección boca abajo y deslizador para despertar. |
| 🐑 **Ovejitas y Prado** | Contador para conciliar el sueño, respiración 4-7-8 y **Prado semanal** con una Oveja Guardiana (`Básico 1` → `Maestro 5`) que crece con tu descanso. |
| 📘 **Borregodex** | Colección de 24 posturas originales de ovejas (sosegada, soñadora e inquieta, 1★–4★) que se descubren según tu Poder de Descanso. |
| 📊 **Estadísticas** | Noches y siestas (tope diario de 100 pts), actividad reciente, calendario de 12 semanas, curva continua de 3 bandas, ritmo semanal (`S`–`D`) y detalle de cada sesión con etiquetas y notas. |
| 🌅 **Investigación Matutina** | Flujo de 3 pasos al despertar: curva continua y sello ganado, puntaje animado con Poder de Descanso (clasificación relativa al historial) y revelado de borregas. |
| 🎙️ **Ronquidos** | Grabación activada por volumen: guarda solo lo que suena fuerte, no toda la noche. |
| 🛏️ **Movimiento** | Acelerómetro con buckets de 10 s para estimar fases, tiempo hasta dormirse y momentos inquietos. |
| ⏰ **Rutina y alarma inteligente** | Recordatorio y cartilla semanal de hora de dormir (`-90` a `+30 min`), alarma exacta con `setAlarmClock` y ventana inteligente opcional (15 / 30 min). |
| 📤 **Tus datos** | Exportación en CSV o JSON (incluye puntaje, estilo, etiquetas y notas) y borrado total desde Ajustes. |

**Diseño**: tema propio *claymorphism* — superficies mates con luz cálida, grano de
plastilina, controles que se hunden al pulsarlos y rebote al soltar. Temas claro,
oscuro y AMOLED.

### Privacidad

Todo se queda en tu dispositivo:

- Las sesiones, el movimiento y el audio de los ronquidos viven en el sandbox de la app.
- No se sube nada a ningún servidor.
- Puedes exportarlos (CSV/JSON) o borrarlos por completo en **Ajustes → Tus datos de sueño**.

El flavor `github` realiza una única conexión opcional contra GitHub Releases para avisar de nuevas versiones (`REQUEST_INSTALL_PACKAGES`). El flavor `fdroid` omite `REQUEST_INSTALL_PACKAGES` y desactiva en tiempo de compilación el comprobador de actualizaciones (`BuildConfig.ENABLE_IN_APP_UPDATES = false`).

### Capturas de pantalla

| Inicio | Borregodex | Modo noche | Estadísticas |
| :---: | :---: | :---: | :---: |
| <img src="docs/img/inicio.jpg" width="190" alt="Pantalla de inicio"> | <img src="docs/img/borregodex.jpg" width="190" alt="Borregodex"> | <img src="docs/img/modo-noche.jpg" width="190" alt="Salvapantallas nocturno"> | <img src="docs/img/estadisticas.jpg" width="190" alt="Pantalla de estadísticas"> |
| Prado semanal, mezclas y objetivo | 24 posturas coleccionables | Reloj, luna y alarma inteligente | Calor, actividad y curva de 3 bandas |

### Compilar

**Requisitos**: Android Studio Ladybug o superior, JDK 17, `compileSdk 37`, `minSdk 26`.

```bash
./gradlew :app:assembleGithubDebug     # APK debug (flavor github)
./gradlew :app:assembleGithubRelease   # APK release con auto-actualizador GitHub
./gradlew :app:assembleFdroidRelease   # APK release FOSS limpio (sin REQUEST_INSTALL_PACKAGES)
```

Para firmar el APK de release con tu propio keystore, sigue [docs/FIRMA.md](docs/FIRMA.md).
Si no existe `keystore.properties`, el build genera un APK sin firmar en lugar de fallar.

### Sonidos

Ocho sonidos, todos sintetizados por código con `tools/make_sounds.py`:

| Categoría | Sonidos |
| --- | --- |
| **Ruido** | Blanco · Rosa · Marrón |
| **Naturaleza** | Lluvia · Olas · Viento · Bosque de noche |
| **Hogar** | Fogata |

Sintetizarlos en lugar de descargarlos evita cualquier problema de licencia: son
originales y se distribuyen con la licencia del proyecto. Se regeneran con:

```bash
python3 tools/make_sounds.py     # escribe WAV en app/src/main/res/raw/
```

El script cierra cada pieza en un bucle sin cortes (fundido cruzado entre el final
y el principio) y normaliza a ~-20 dBFS para que se puedan mezclar varias capas sin
saturar. Los WAV se convierten a OGG para el APK:

```bash
for f in app/src/main/res/raw/*.wav; do
  ffmpeg -y -i "$f" -c:a libvorbis -q:a 3 "${f%.wav}.ogg"
done
rm app/src/main/res/raw/*.wav
```

**Añadir sonidos propios**: desde la app (*Crear mezcla* → *Añadir sonido propio*,
se guarda en `filesDir/custom_audio`) o dejando el archivo en `res/raw/` y
declarándolo en `SoundCatalog`.

> [!NOTE]
> `res/raw/keep.xml` mantiene los `.ogg` en el APK de release. El catálogo resuelve
> los sonidos por nombre con `getIdentifier()`, una referencia que R8 no puede ver.

Para descargar más hay un catálogo remoto opcional (`tools/make_catalog.py`),
validado con SHA-256 antes de publicar cada archivo.

### Pruebas

```bash
./gradlew :app:testDebugUnitTest
```

87 pruebas centradas en lo que puede afectar al usuario:

| Archivo | Qué comprueba |
| --- | --- |
| `VersionComparatorTest` | Detección de versiones nuevas; un prelanzamiento (`1.0.0-beta`) no se ofrece sobre la estable. |
| `HashVerifiedDownloadTest` | Un SHA-256 incorrecto no publica el archivo ni deja restos. |
| `CatalogValidationTest` | Las entradas inválidas del catálogo (rutas, extensiones, hashes) se descartan. |
| `ClipRetentionTest` | La retención configurada se persiste y acota; el corte de limpieza la respeta. |
| `SleepGoalTest` | El objetivo de sueño (8 h por defecto) se persiste y recorta a un rango válido. |
| `SettingsAndMixStoreTest` | Persistencia de ajustes de alarma/recordatorio y limpieza completa de `MixStore`. |
| `SleepSessionDaoTest` | Las sesiones atascadas se cierran con tope de duración y sin tocar las cerradas. |
| `Migration3To4Test` | La migración de Room `3 -> 4` conserva datos previos y habilita sellos, notas y Borregodex. |
| `SleepAnalysisTest` | Puntaje 0–100, estilo relativo, curva suave, tiempo hasta dormirse, sesiones cortas y tope diario con siestas. |
| `BedtimeStampsTest` | Corte lógico a las 04:00, cruce de medianoche, cartilla semanal y grado de regularidad (`S`–`D`). |
| `MeadowAndBorregodexTest` | Fuerza semanal, progresión de rangos, descubrimiento determinista del Borregodex y desbloqueo de escenas. |
| `SmartAlarmEvaluatorTest` | Ventana inteligente, sueño ligero frente a profundo y protección contra doble disparo. |
| `SleepTrackingBootReceiverTest` | Tras reiniciar, el seguimiento solo se reanuda si quedó una noche abierta. |
| `SoundCatalogTest` | Los sonidos sin archivo no aparecen en la lista y todo lo listado se puede reproducir. |
| `SnoreDetectorTest` | El silencio no dispara grabaciones, un pico aislado tampoco y un sonido sostenido abre y cierra el clip. |

### Publicar una versión

`AppUpdateChecker` consulta GitHub Releases de [Eion21/Sheepsleep](https://github.com/Eion21/Sheepsleep).

1. Sube `versionCode` y `versionName` en `app/build.gradle.kts`.
2. Compila y firma el APK de release.
3. Crea la release en GitHub con la etiqueta `vX.Y.Z` y adjunta el APK.

### Tipografía

- **Nunito Sans**: cuerpo de texto
- **Varela Round**: títulos

Ambas empaquetadas en `app/src/main/res/font/` bajo SIL Open Font License 1.1 (ver [OFL.txt](OFL.txt)).

### Contribuir

¡Las contribuciones son bienvenidas! Abre un *issue* para reportar errores o proponer
ideas, o envía un *pull request*. Antes de enviarlo, ejecuta las pruebas:

```bash
./gradlew :app:testDebugUnitTest
```

### Licencia

MIT — ver [LICENSE](LICENSE).

### Temas del repositorio

Para que el proyecto se encuentre en GitHub, los temas recomendados son:

```
android  kotlin  jetpack-compose  sleep  white-noise  sleep-tracker
snore-detection  alarm  offline-first  privacy  material-you
claymorphism  open-source  no-ads
```

Se configuran en **Settings → Topics** del repositorio (interfaz web, sin token).

### Descripción del repositorio

La frase que GitHub muestra en los resultados de búsqueda y en las tarjetas:

> Sleep and relaxation for Android — layered sound mixer, night screensaver,
> snore detection and sleep stats. 100 % local, no accounts, no ads.

---

## English

**Sleep and relaxation for Android. Free, open source, 100 % local.**

No accounts · No cloud · No Google services · No ads

Sheepsleep is a sleep companion that runs entirely on your phone. It mixes
background sounds, tracks your night, and shows what happened while you slept —
without sending a single byte to a server.

### Features

| Area | What it does |
| --- | --- |
| 🎧 **Sound mixer** | Eight layered sounds with independent volume. Each layer runs on its own `ExoPlayer` inside a foreground service, with reliable screen-off fades. |
| 🌙 **Night mode** | A screensaver with 4 unlockable scenes, a clock, an animated moon, face-down dimming and a slide-to-wake bar. |
| 🐑 **Sheep & Meadow** | Sheep counter, 4-7-8 breathing exercise, and a weekly **Guardian Sheep** (`Básico 1` → `Maestro 5`) powered by your sleep. |
| 📘 **Borregodex** | 24 original clay sheep sleep poses (calm, dreamy and restless, 1★–4★) unlocked with your Drowsy Power. |
| 📊 **Statistics** | Logged nights and naps (100-pt daily cap), recent activity, 12-week calendar, continuous 3-band sleep curve, weekly rhythm (`S`–`D`), and session details with tags and notes. |
| 🌅 **Morning research** | A 3-step morning flow: sleep curve and bedtime stamp, animated score and Drowsy Power (relative baseline style), and pose reveals. |
| 🎙️ **Snore detection** | Volume-triggered recording: only loud passages are saved, not the whole night. |
| 🛏️ **Movement tracking** | Accelerometer sampled into 10-second buckets to estimate sleep stages, sleep latency and restless moments. |
| ⏰ **Routine & smart alarm** | Bedtime reminder and weekly stamp card (`-90` to `+30 min`), exact `setAlarmClock` alarm, and optional smart wake window (15 / 30 min). |
| 📤 **Your data** | Export to CSV or JSON (including score, style, tags and notes), or delete everything from Settings. |

### Download

- **GitHub Releases**: [Download `sheepsleep-1.4.1.apk`](https://github.com/Eion21/Sheepsleep/releases/latest) (signed APK with optional update checks).
- **Obtainium (1-tap)**: [Add Sheepsleep to Obtainium](https://apps.obtainium.imranr.dev/redirect?r=obtainium://add/https://github.com/Eion21/Sheepsleep).
- **F-Droid / IzzyOnDroid**: recipe ready at [`packaging/fdroid/io.github.reposo.yml`](packaging/fdroid/io.github.reposo.yml) and submission guide at [`docs/PROMOCION.md`](docs/PROMOCION.md).

### Design

A custom *claymorphism* theme: matte surfaces with warm light, a subtle plasticine
grain, and controls that press in and spring back. Light, dark and AMOLED themes.

### Privacy

Everything stays on your device:

- Sleep sessions, movement data and snore audio live inside the app sandbox.
- Nothing is uploaded anywhere.
- Export them (CSV/JSON) or wipe them completely in **Settings → Your sleep data**.

The `github` flavor makes a single optional request to GitHub Releases to check for updates (`REQUEST_INSTALL_PACKAGES`). The `fdroid` flavor omits `REQUEST_INSTALL_PACKAGES` and disables the in-app update checker at compile time (`BuildConfig.ENABLE_IN_APP_UPDATES = false`).

### Build

**Requirements**: Android Studio Ladybug or newer, JDK 17, `compileSdk 37`, `minSdk 26`.

```bash
./gradlew :app:assembleGithubDebug     # debug APK (github flavor)
./gradlew :app:assembleGithubRelease   # release APK with GitHub updater
./gradlew :app:assembleFdroidRelease   # clean FOSS APK (no REQUEST_INSTALL_PACKAGES)
```

See [docs/FIRMA.md](docs/FIRMA.md) for release signing. Without
`keystore.properties` the build produces an unsigned APK instead of failing.

### Sounds

All eight sounds are synthesized in code by `tools/make_sounds.py` — white, pink
and brown noise, rain, ocean waves, wind, night forest and a crackling fireplace.
Generating them avoids any licensing question: they are original and ship under the
project license. The script loops each piece seamlessly with a crossfade at the seam
and normalizes to about −20 dBFS so layers can be mixed without clipping.

### Tests

```bash
./gradlew :app:testDebugUnitTest
```

87 unit tests covering version comparison, download integrity (SHA-256), catalog
validation, clip retention, settings/mix persistence, Room `3 -> 4` migration,
sleep scoring and relative baseline, bedtime stamps and regularity, weekly meadow
and Borregodex discovery, smart wake window evaluation, session recovery, sound
availability and snore detection.

### License

MIT — see [LICENSE](LICENSE).

---

<div align="center">

Made for people who need quiet to sleep.

[⬆ Back to top](#sheepsleep)

</div>
