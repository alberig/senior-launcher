# Visión General del Proyecto (Senior Launcher)

## Propósito
Suite Android multimódulo diseñada para una **persona mayor sin conocimientos técnicos**, con **bradipsiquia** (procesamiento cognitivo lento) y **problemas de memoria**, acompañada por un cuidador familiar que gestiona la configuración de forma protegida o remota.

## Módulos de la Suite
1. **`:app` — Inicio Fácil (`com.seniorlauncher`, v1.2 / `versionCode 3`)**:
   - Launcher / pantalla de inicio principal (`HOME`, `DEFAULT`, `LAUNCHER`) y marcador telefónico simplificado (`ROLE_DIALER`, `SeniorInCallService`, `InCallActivity` con botones gigantes sin deslizar).
   - Contactos favoritos con foto, WhatsApp simplificado, alarmas, calendario, linterna, apps permitidas, botón de emergencia **SOS** con cuenta atrás y envío de ubicación/SMS, analítica/reportes al cuidador y panel de cuidador protegido por PIN.
2. **`:mi-dia` — Mi Día (`com.seniorlauncher.midia`, v1.4 / `versionCode 4`)**:
   - Compañero diario de orientación temporal y entretenimiento: vista **Hoy** (fecha, momento del día, tiempo Open-Meteo, medicación, refrán diario, agenda/calendario de nietos con Bruno-Sync), **Recuerdos / Marco de fotos** (Immich `fotos.patunet.eu`), **Radio** (ExoPlayer/HLS), **Noticias** (RSS), **Juego Mental** y notas al cuidador vía **Telegram Bot**.
   - Panel de ajustes del cuidador protegido por PIN (`CaregiverPinScreen` / `CaregiverSettingsScreen`).

## Principios Clínicos Innegociables
- **Zero-Admin UI:** La usuaria nunca ve diálogos de permisos, avisos de actualización OTA, errores técnicos ni ajustes sin bloqueo de cuidador. Todo evento técnico degrada con calma y se notifica silenciosamente al cuidador por Telegram Bot.
- **Cero dependencia de memoria:** Cada pantalla es autocontenida con título claro, estado actual y botón grande de **"Volver"** / **"Inicio"**.
- **Bradipsiquia:** Sin `Toast`/`Snackbar` efímeros; `TextToSpeech` en español pausado (`0.85f`–`0.90f`); botones ≥ `60.dp`, separación ≥ `16.dp`, sin gestos ocultos y con protección anti-doble-pulsación en acciones críticas.
