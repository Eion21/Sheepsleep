# Solicitud de inclusión en IzzyOnDroid — Sheepsleep

Copia y pega esta plantilla en (elige **App Inclusion Request**):
<https://codeberg.org/IzzyOnDroid/repodata/issues/new/choose>

> **Notas importantes antes de enviar**:
> - **Política de IA**: la [App Inclusion Policy](https://izzyondroid.org/docs/general/AppInclusionPolicy/#ai-policy) de IzzyOnDroid rechaza apps cuyo código haya sido escrito con IA generativa y exige declararlo con transparencia en el formulario.
> - **Auto-actualizador (`REQUEST_INSTALL_PACKAGES`)**: IzzyOnDroid restringe ese permiso salvo que sea estrictamente *opt-in* con aviso claro, o que se distribuya un APK limpio sin ese permiso (flavor `fdroid`).

---

**Título del issue**: `Add Sheepsleep (io.github.reposo)`

```markdown
- **App Name**: Sheepsleep
- **Package ID**: `io.github.reposo`
- **Source Code**: https://github.com/Eion21/Sheepsleep
- **Releases**: https://github.com/Eion21/Sheepsleep/releases
- **License**: MIT
- **Latest Tag**: `v1.4.1` (`versionCode = 8`, `versionName = 1.4.1`)
- **APK Size**: ~4.1 MB (well under the 30 MB limit)
- **Fastlane Metadata**: Yes (`fastlane/metadata/android/en-US` and `es-ES`, including icon, `featureGraphic`, 5 screenshots, and changelogs)
- **DependenciesInfo block disabled**: Yes (`includeInApk = false`, `includeInBundle = false`)
- **APK Signing Cert SHA-256**: `2a912a4564706322c5f41ad40147b83eea8088246a007b9695087b6e7e74614c`

### Short description
Free, open-source, 100% local sleep tracker, layered sound mixer & smart alarm.

### Privacy & permissions notes
- No accounts, no analytics, no ads, no Google Play Services, no proprietary blobs.
- Sleep sessions, movement buckets, Borregodex discoveries, bedtime stamps, and snore audio WAV clips stay strictly inside the app sandbox (`Room` + `filesDir`).
- `INTERNET`: used only for optional in-app GitHub release checks (`github` flavor only; disabled in `fdroid` flavor), optional downloads from the open R2 sound catalog (SHA-256 verified), and user-initiated release downloads.
- `REQUEST_INSTALL_PACKAGES`: present **only** in the `github` flavor APK for optional GitHub Releases self-updates (omitted from the `fdroid` flavor APK).
- `RECORD_AUDIO` / `FOREGROUND_SERVICE_MICROPHONE`: optional, only started when the user enables snore recording.
- `FOREGROUND_SERVICE_SPECIAL_USE`: keeps accelerometer sampling active during an open sleep session.
- `SCHEDULE_EXACT_ALARM` / `USE_EXACT_ALARM`: used for the daily wake-up alarm and optional smart wake-up window.
- `POST_NOTIFICATIONS` / `RECEIVE_BOOT_COMPLETED`: ongoing sleep/audio/snore notifications, bedtime reminders, and alarm rescheduling after reboot.
```
