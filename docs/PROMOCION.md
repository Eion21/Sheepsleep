# Guía de promoción y envío a tiendas open source — Sheepsleep 1.4.1

Esta guía reúne los pasos exactos y textos listos para copiar y pegar desde el navegador (incluso desde tu tablet).

---

## 1. Obtainium (inmediato — 1 minuto)

- **Enlace directo de instalación en 1 toque** (ya incluido en el `README.md`):
  `https://apps.obtainium.imranr.dev/redirect?r=obtainium://add/https://github.com/Eion21/Sheepsleep`
- **Directorio público de Obtainium**: importa [sheepsleep-obtainium.json](../packaging/obtainium/sheepsleep-obtainium.json) o envía un PR en `https://github.com/ImranR98/apps.obtainium.imranr.dev`.

---

## 2. IzzyOnDroid (con restricciones de política)

IzzyOnDroid distribuye directamente tu APK firmado (`sheepsleep-1.4.1.apk`, ~4.1 MB, cumple el límite de 30 MB) y lee `fastlane/metadata/android/` automáticamente.

1. Crea/inicia sesión en **Codeberg**.
2. Abre un nuevo issue en <https://codeberg.org/IzzyOnDroid/repodata/issues/new/choose> y elige **App Inclusion Request**.
3. Copia y pega el contenido de [packaging/izzyondroid/SUBMISSION.md](../packaging/izzyondroid/SUBMISSION.md).

> **Advertencias importantes antes de enviar**:
> - **Política estricta de IA**: según la [App Inclusion Policy](https://izzyondroid.org/docs/general/AppInclusionPolicy/#ai-policy), IzzyOnDroid rechaza apps cuyo código fuente fue escrito con IA generativa y exige transparencia en el formulario. **F-Droid oficial, Obtainium, OpenAPK y AlternativeTo no tienen esta restricción.**
> - **Auto-actualizador / `REQUEST_INSTALL_PACKAGES`**: IzzyOnDroid restringe ese permiso salvo que sea estrictamente *opt-in* con aviso claro, o que uses un APK del flavor `fdroid` sin ese permiso.

*(No tienes que cambiar el keystore: IzzyOnDroid acepta tu firma SHA-256 `2a912a4564706322c5f41ad40147b83eea8088246a007b9695087b6e7e74614c`.)*

---

## 3. F-Droid oficial (recomendado junto con Obtainium — sin auto-actualizador ni `REQUEST_INSTALL_PACKAGES`)

El proyecto ya incluye el flavor `fdroid` limpio (`BuildConfig.ENABLE_IN_APP_UPDATES = false`, sin `REQUEST_INSTALL_PACKAGES`), `dependenciesInfo` desactivado (`includeInApk = false`, `includeInBundle = false`) y metadatos `fastlane` bilingües.

**Opción A — Más rápida desde móvil/tablet (solicitud en RFP):**
1. Abre un issue en <https://gitlab.com/fdroid/rfp/-/issues/new>.
2. Enlaza el repositorio, la release `v1.4.1` y la receta lista [packaging/fdroid/io.github.reposo.yml](../packaging/fdroid/io.github.reposo.yml).

**Opción B — Merge Request directo en `fdroiddata`:**
1. Crea/inicia sesión en **GitLab** (<https://gitlab.com/fdroid/fdroiddata>).
2. Haz un *Fork* **público** de `fdroid/fdroiddata`.
3. Crea una rama nueva y **no protegida** (ej. `add-io.github.reposo`).
4. Copia [packaging/fdroid/io.github.reposo.yml](../packaging/fdroid/io.github.reposo.yml) en `metadata/io.github.reposo.yml` (respetando saltos de línea LF).
5. Abre un *Merge Request* hacia `fdroid/fdroiddata:master` con el título exacto **`New app: Sheepsleep`** y pega el contenido de [packaging/fdroid/MERGE_REQUEST.md](../packaging/fdroid/MERGE_REQUEST.md).

> **Recordatorios importantes antes de abrir el MR en F-Droid:**
> - **Regla de 6 meses**: el repositorio es público desde el `2026-10-18` (~2.5 meses; cumple 6 meses el `2027-04-18`). Está declarado con transparencia en el checklist de `MERGE_REQUEST.md`.
> - **Reproducible Builds (irreversible)**: si el primer *merge* se firma con la llave de F-Droid, no se podrá activar RB después. Para habilitar RB desde el día 1 conviene sacar `v1.4.2` adjuntando `sheepsleep-1.4.2-fdroid.apk` firmado en GitHub Releases (y quitar `foojay` de `settings.gradle.kts`).
> - **GitLab CI**: si GitLab pide teléfono o tarjeta de crédito para ejecutar pipelines, **no ingreses nada**; deja un comentario en el MR pidiendo a los mantenedores que lancen el CI.

---

## 4. Otros directorios FOSS

- **OpenAPK**: <https://www.openapk.net/> (envío por formulario o repo GitHub `https://github.com/Eion21/Sheepsleep`).
- **AlternativeTo**: <https://alternativeto.net/> — añade **Sheepsleep** como alternativa *Open Source / Free / Offline-first* a *Pokémon Sleep*, *Sleep Cycle* y *Noisli*.

---

## 5. Textos de lanzamiento listos para redes y comunidades

### Inglés (`r/fossdroid`, `r/androidapps`, `r/opensource`, Lemmy)

**Título:**
> Sheepsleep 1.4 — 100% local, open-source sleep tracker & layered sound mixer (inspired by Pokémon Sleep, zero ads/accounts)

**Cuerpo:**
> Hi everyone! I built **Sheepsleep**, a free & open-source (MIT) Android app focused on sleep tracking, layered relaxation audio, and gentle wake-ups — all running **100% locally** on your device with no accounts, no ads, and no Google Play Services.
>
> **What's new in v1.4:**
> - **Weekly Meadow & Guardian Sheep** (`Básico 1` → `Maestro 5`) that evolves as you rest consistently.
> - **Borregodex**: 24 original clay-style sheep sleep poses (1★–4★) unlocked by your sleep score and Drowsy Power.
> - **3-Step Morning Research**: continuous 3-band sleep curve, relative sleep-style classification, animated score, bedtime stamps, and quick tags/notes.
> - **Smart wake-up alarm** (exact / 15 min / 30 min light-sleep window), bedtime stamp card (`S`–`D` weekly regularity), and 4-7-8 breathing.
> - **Enhanced Night Mode**: 4 unlockable scenes, face-down dimming, and slide-to-wake bar.
> - **Layered sound mixer & snore recording**: 8 synthesized looping sounds + volume-triggered WAV snore clips (never leaves your device).
> - **F-Droid ready**: separate `fdroid` flavor without `REQUEST_INSTALL_PACKAGES` or in-app updater, plus `fastlane` metadata.
>
> **Download / Source:** https://github.com/Eion21/Sheepsleep
> **Releases:** https://github.com/Eion21/Sheepsleep/releases/tag/v1.4.1
>
> Feedback and contributions are very welcome!

### Español (Mastodon, Telegram, comunidades Android/FOSS)

> 🐑 Acabo de lanzar **Sheepsleep 1.4** — app de sueño, sonidos relajantes y alarma inteligente para Android, **100 % local, sin anuncios, sin cuentas y de código abierto (MIT)**.
>
> Inspirada en las mecánicas acogedoras de Pokémon Sleep, pero hecha desde cero con diseño *claymorphism* y privacidad total:
> • **Prado semanal** con Oveja Guardiana (`Básico 1` → `Maestro 5`)
> • **Borregodex** con 24 posturas originales para coleccionar
> • **Investigación Matutina** de 3 pasos con curva continua de 3 bandas
> • **Cartilla de hora de dormir** y regularidad semanal (`S`–`D`)
> • **Alarma inteligente real** (15/30 min) + modo boca abajo + desliza para despertar
> • **Mezclador de 8 sonidos** sintetizados + detección local de ronquidos + respiración 4-7-8
> • Lista para **F-Droid / IzzyOnDroid / Obtainium**
>
> Descárgala gratis en GitHub: https://github.com/Eion21/Sheepsleep/releases/tag/v1.4.1
