# Sheepsleep 1.4 — Guion Técnico (`MOTION.md`)

Especificación estilo **OpenMotion ("Video as Code")** para renderizar los videos promocionales con **Three.js** + Motion Graphics HTML/CSS usando las tipografías reales (`Varela Round`, `Nunito Sans`) y las capturas reales de Sheepsleep `1.4.1`.

## Especificaciones de salida
- **Duración total**: `26.0 s` (`780 fotogramas` a `30 fps`)
- **Variantes**:
  1. `sheepsleep-1.4-promo-16x9-es-sub-en.mp4` — `1920×1080`, español + subtítulos en inglés
  2. `sheepsleep-1.4-promo-9x16-es-sub-en.mp4` — `1080×1920`, español + subtítulos en inglés (zona segura Reels/TikTok/Shorts)
  3. `sheepsleep-1.4-promo-16x9-en.mp4` — `1920×1080`, inglés internacional (F-Droid / r/fossdroid)
- **Codec**: H.264 (`yuv420p`, CRF 18) + AAC estéreo `192 kbps` (`+faststart`)

## Paleta *claymorphism* nocturna
| Token | Hex | Uso |
| --- | --- | --- |
| `--bg-top` | `#09070F` | Cielo nocturno superior |
| `--bg-mid` | `#171129` | Gradiente intermedio lavanda oscuro |
| `--bg-bottom` | `#231940` | Horizonte cálido inferior |
| `--accent` | `#CFBCFF` | Lavanda principal |
| `--accent-strong` | `#8F73F0` | Resplandor y curvas |
| `--mint` | `#4FC3F7` | Banda *Soñadora* |
| `--amber` | `#FFB74D` | Banda *Inquieta* y corona dorada |
| `--text` | `#F4EEFF` | Tipografía principal |
| `--muted` | `#B2A8CF` | Etiquetas secundarias |

## Escaleta y cues de animación

| Escena | Tiempo | 3D (Three.js) | Motion Graphics (2D) | Audio cue |
| --- | --- | --- | --- | --- |
| **1. Gancho** | `0.0 – 4.2 s` | Luna de arcilla 3D con cráteres y ojos dormidos + estrellas + luciérnagas doradas | Logo `Sheepsleep 1.4` con rebote elástico + *"Dormir bien no debería costar tu privacidad."* | Acorde `Fmaj7` + lecho lluvia/olas |
| **2. Prado y Audio** | `4.2 – 8.6 s` | Teléfono 3D entra en órbita mostrando `Inicio` + Oveja Guardiana 3D con corona | Pastillas flotantes (*Lluvia · Olas · Fogata · Ruido marrón*) + barra `Básico 1 → Maestro 5` | Campanita + acorde `Em7` |
| **3. Borregodex y Curva** | `8.6 – 13.4 s` | Teléfono 3D gira suavemente hacia `Borregodex` | Curva continua de 3 bandas (*Inquieta / Soñadora / Sosegada*) dibujándose + contador `0 → 1 020 000` Poder de Descanso | Campanita + acorde `Dm9` |
| **4. Modo Noche y Alarma** | `13.4 – 18.0 s` | Teléfono 3D muestra `Modo noche` con luna más cercana y luciérnagas | 7 sellos `L M X J V S D` estampándose en secuencia + insignia `S` + pulso `Alarma inteligente · 15 min` | Campanita + acorde `Cmaj9` |
| **5. 100 % Local y FOSS** | `18.0 – 22.2 s` | Teléfono 3D muestra `Resumen` + cámara se aleja suavemente | 4 tarjetas *clay* (*100 % Local · Sin cuentas · Sin anuncios · Código abierto MIT*) | Acorde `Fmaj7` suave |
| **6. Cierre / CTA** | `22.2 – 26.0 s` | Oveja Guardiana 3D y Luna 3D flanquean el logo centrado | Logo `Sheepsleep` + *"Gratis en GitHub · Obtainium · F-Droid"* + `github.com/Eion21/Sheepsleep` | Arpegio final cálido + fade out |

## Subtítulos (variante ES + Sub EN)
1. `0.2 – 4.0 s`: "Sleeping well shouldn't cost your privacy."
2. `4.4 – 8.4 s`: "Grow your Guardian Sheep & mix 8 seamless soothing sounds."
3. `8.8 – 13.2 s`: "Collect 24 sheep sleep poses with a 3-band sleep curve."
4. `13.6 – 17.8 s`: "Bedtime stamp card, smart wake window & face-down night mode."
5. `18.2 – 22.0 s`: "100% local. No accounts, no ads, open-source MIT."
6. `22.4 – 25.8 s`: "Free on GitHub, Obtainium & F-Droid."
