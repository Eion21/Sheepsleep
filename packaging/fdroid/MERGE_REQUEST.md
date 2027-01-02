<!--
Merge Request Setup Notes (do not include this comment block in the MR body):
- MR Title: New app: Sheepsleep
- Source fork: public fork of fdroid/fdroiddata
- Source branch: unprotected branch (e.g. add-io.github.reposo)
- Target branch: fdroid/fdroiddata:master
- File to add: metadata/io.github.reposo.yml (copy from packaging/fdroid/io.github.reposo.yml)
-->

## Abstract for new app inclusion

**Please introduce the functions and usage of your app in summary, and also attach some screenshots.**

Sheepsleep (`io.github.reposo`) is a free, open-source (MIT), 100% local Android sleep tracker, layered sound mixer, and gentle smart alarm built in Kotlin and Jetpack Compose (Material 3) with a custom claymorphism UI (Light, Dark, and pure black AMOLED themes). No accounts, no cloud sync, no ads, and no Google Play Services are required. All sleep logs, notes, and optional snore clips stay strictly inside the app's local storage on the device.

Key features and usage:
- **Layered Sound Mixer**: Mix 8 locally synthesized seamless-loop sounds (white, pink, and brown noise, rain, waves, wind, night forest, and crackling fire) with per-layer volume controls and screen-off fade-out timers.
- **Overnight Tracking & Smart Alarm**: Samples the accelerometer during an active sleep session to generate a continuous 3-band sleep curve, pairs with a gentle wake window (exact, 15, or 30 min), face-down auto-dimming night mode (4 unlockable scenes), and a slide-to-wake bar.
- **Optional Local Snore Detection & 4-7-8 Breathing**: Volume-triggered WAV snore recording kept strictly inside the app sandbox, plus a guided 4-7-8 breathing exercise.
- **Cozy Gamification (100% local)**: Weekly Meadow & Guardian Sheep (`Básico 1` → `Maestro 5`), bedtime stamp card (`-90` to `+30` min window, weekly `S–D` regularity, up to 2 sessions per logical day), 3-step Morning Research reveal, and a 24-pose **Borregodex** (`1★–4★`) unlocked by Drowsy Power.
- **Full Data Control**: Session tags and notes, CSV/JSON export, and one-tap data wipe anytime.

Screenshots (from upstream `fastlane/metadata/android/en-US/images/phoneScreenshots/`):

| Home & Meadow | Borregodex | Night Mode | Stats & Curve | Sleep Summary |
| --- | --- | --- | --- | --- |
| ![Home](https://raw.githubusercontent.com/Eion21/Sheepsleep/main/fastlane/metadata/android/en-US/images/phoneScreenshots/1.png) | ![Borregodex](https://raw.githubusercontent.com/Eion21/Sheepsleep/main/fastlane/metadata/android/en-US/images/phoneScreenshots/2.png) | ![Night Mode](https://raw.githubusercontent.com/Eion21/Sheepsleep/main/fastlane/metadata/android/en-US/images/phoneScreenshots/3.png) | ![Stats](https://raw.githubusercontent.com/Eion21/Sheepsleep/main/fastlane/metadata/android/en-US/images/phoneScreenshots/4.png) | ![Summary](https://raw.githubusercontent.com/Eion21/Sheepsleep/main/fastlane/metadata/android/en-US/images/phoneScreenshots/5.png) |

**Please elaborate why you wrote this app. Please highlight the unique functions it provides over other similar apps in F-Droid.**

I built Sheepsleep because most cozy sleep-tracking apps (such as Pokémon Sleep or Sleep Cycle) require accounts, subscriptions, cloud processing, or proprietary SDKs, while existing FOSS options on F-Droid cover only a single piece of the bedtime routine:
- **Plees Tracker** tracks manual sleep start/stop logs without sound synthesis, accelerometer curves, smart wake windows, or snore clips.
- **Noice** focuses solely on ambient sound playback and loads sound packs from a non-libre remote server.
- **Chroma Doze** is strictly a noise generator without sleep logging, alarms, or breathing tools.

Sheepsleep unifies offline synthesized soundscapes, overnight accelerometer tracking with a 3-band sleep curve, a light-sleep smart wake window, optional local WAV snore recording, 4-7-8 breathing, and Pokémon Sleep-inspired local gamification (Guardian Sheep, bedtime stamps, and 24-pose Borregodex) in a single ~4.1 MB MIT-licensed app with zero trackers or accounts.

### Notes for reviewers

- **Unused `foojay` plugin stripped in `prebuild`**: `v1.4.1`'s `settings.gradle.kts` includes the unused `org.gradle.toolchains.foojay-resolver-convention` plugin (the project sets `compileOptions` Java 17 and `jvmTarget = JVM_17` directly without Java toolchains). The `prebuild` command strips that `plugins { ... }` block cleanly for `v1.4.1`, and I plan to remove it upstream in the next release.
- **UI language disclosure**: Upstream Fastlane metadata is provided in both `en-US` and `es-ES`, while the in-app UI strings (`app/src/main/res/values/`) are currently in Spanish. I am happy to clarify this in `en-US/full_description.txt` and/or add English UI strings if maintainers recommend it.
- **Permissions & network audit (`fdroid` flavor)**:
  - `INTERNET`: Zero network requests happen on startup in the `fdroid` flavor (`BuildConfig.ENABLE_IN_APP_UPDATES = false`). The permission is only exercised when the user explicitly opens the optional extra-sounds catalog screen (`SoundsScreen`), which fetches `https://pub-adf16aee20c94a88a1c2e3d4a0c773ff.r2.dev/catalog.json` (static Cloudflare R2 bucket serving entries with author/license/source metadata and mandatory SHA-256 verification). All 8 core sounds are synthesized locally and work 100% offline. I am happy to add `NonFreeNet` or disable the remote catalog in the `fdroid` flavor if maintainers prefer.
  - `RECORD_AUDIO` / `FOREGROUND_SERVICE_MICROPHONE`: Optional runtime permission, only used when the user enables local snore recording (saved as WAV inside app storage).
  - `FOREGROUND_SERVICE_SPECIAL_USE`: Used by `SleepTrackingService` with `android.app.PROPERTY_SPECIAL_USE_FGS_SUBTYPE` set for overnight accelerometer sampling during an active sleep session.
  - `SCHEDULE_EXACT_ALARM` / `USE_EXACT_ALARM` / `RECEIVE_BOOT_COMPLETED`: Used for the daily wake-up alarm / smart window and restoring active sleep tracking after a reboot.
  - `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`: Used only by the optional battery-exclusion shortcut button in Settings.
  - `REQUEST_INSTALL_PACKAGES`: Present **only** in the `github` flavor (`app/src/github/AndroidManifest.xml`); completely omitted from the `fdroid` flavor.
  - `dependenciesInfo`: Disabled (`includeInApk = false`, `includeInBundle = false`).

## Checklist

### Policy

*Please check if the app meets all the policies before opening the MR*

- [ ] The app complies with the inclusion policy. We require the app to be actively maintained for at least 6 month in public. If the exceptions apply here, please declare that.
  - *Honest disclosure*: The repository `Eion21/Sheepsleep` has been public since **2026-10-18** (~2.5 months as of 2027-01-02; it reaches 6 months on **2027-04-18**). There have been 7 tagged releases (`v1.0.0` → `v1.4.1`) with active maintenance and automated tests. Please let me know if an exception applies or if maintainers prefer to keep this MR on hold / defer until April 2027.
- [x] The original app author has been notified (and does not oppose the inclusion). *(I am the original app author, `Eion21`.)*
- [x] The upstream app source code repo contains the app metadata in a Fastlane or Triple-T folder structure. The summary and description must be included and images, icon, and changelog should also be provided for better user experience. The `en-US` locale must be included. *(Both `en-US` and `es-ES` are included under `fastlane/metadata/android/` at `v1.4.1`, with title, short/full description, icon, featureGraphic, 5 screenshots, and changelogs `7.txt` & `8.txt`. Note: in-app UI is currently Spanish-only.)*

### Docs

- [x] Please read the guide first if this is your first contribution.
- [x] Please make sure your metadata follows the best practice in our templates.
- [x] Please read the Build Metadata Reference and make sure your metadata is valid.
- [x] Please read the Quick Start Guide.

### Merge Request Setup

- [x] The title of this merge request should follow `"New app: app name"` format. *(`New app: Sheepsleep`)*
- [x] Please make sure your `fdroiddata` fork is public and your branch is not protected. *(Verify before submitting.)*
- [x] Please read our Git guide if you don't know how to rebase your branch. Don't rebase your branch if there is no conflict.
- [x] All related `fdroiddata` and RFP issues have been referenced in this merge request. *(None exist for `Sheepsleep` / `io.github.reposo`.)*
- [x] Please only submit one app in one MR.

### Metadata

- [x] Metadata must be put in `metadata/<applicationId>.yml`. *(`metadata/io.github.reposo.yml`)*
- [x] Metadata must be a valid YAML file.
- [x] Metadata must use LF as line ending.
- [x] Don't add summary/description/changelog/images or anything that should be provided in upstream repo. Please check the Changes tab to make sure there is no other unrelated files added in the MR.
- [x] Releases are tagged and auto update is enabled unless there is a special reason. *(`AutoUpdateMode: Version`, `UpdateCheckMode: Tags`)*
- [x] There is an issue tracker and contact info of the author so that we can report bugs and contact the author. *(`IssueTracker`, `WebSite`, `AuthorWebSite`)*
- [x] An `AuthorName` must be added. It doesn't need to be the real name. *(`AuthorName: Eion21`)*
- [ ] External repos are added as git submodules instead of `srclibs`. *(N/A — no external repos or `srclibs` used.)*
- [ ] Enable Reproducible Builds. *(Not enabled for `v1.4.1`: the GitHub Release currently publishes only `sheepsleep-1.4.1.apk`, which is the `github` flavor with optional in-app update checks and `REQUEST_INSTALL_PACKAGES`, whereas F-Droid builds the clean `fdroid` flavor. I am aware that signing with F-Droid's key prevents enabling RB later; if maintainers prefer RB from day 1, I can cut `v1.4.2` publishing a signed `sheepsleep-1.4.2-fdroid.apk` with `AllowedAPKSigningKeys` and remove the unused `foojay` plugin upstream before merge.)*
- [ ] Setup abi split if the APK is large and the splitted ones can be much smaller. *(N/A — pure Kotlin/Jetpack Compose universal APK, ~4.1 MB with R8 and `isShrinkResources = true`, no native JNI libraries.)*
- [x] Only the latest versions should be kept in the metadata before it's merged. *(`1.4.1` / `versionCode: 8` only.)*
- [x] Don't add any disabled versions in the metadata.
- [x] The `commit` field should be the full hash. *(`808fcec5eff257520a3e7a870f8dd5c8a1b7da1d`)*
- [x] Choose exact categories from the list. *(`Health Manager` and `Ambient Sound`)*

### Pipeline

- [ ] All pipelines should pass. *(Check after pushing to your fork.)*
- [ ] All warnings and errors in the Reports tab should be fixed or explained. *(Check after CI finishes.)*
- [ ] F-Droid CI runners are under GitLab's FOSS program, so there's no need for you to pay for any CI time. If GitLab starts asking for phone numbers or credit cards don't submit anything, just leave a note in the MR so we know we need to trigger the CI.
