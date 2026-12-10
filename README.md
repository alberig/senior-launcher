# Senior Launcher — Inicio Fácil (`:app`), Mi Día (`:mi-dia`) y Portal Homelab (`homelab-portal/`)

Suite Android + Portal Homelab diseñada para una persona mayor (74 años) sin conocimientos técnicos, priorizando sencillez, fiabilidad, privacidad y cero miedo.

## Módulos
1. **`:app` — Inicio Fácil (`com.seniorlauncher`)**
   - Pantalla principal con accesos grandes (Llamar, WhatsApp, Cámara, Fotos, Instagram, Mis Apps), botón naranja a **Mi Día**, **Alarma**, **Citas** y aviso de **Llamadas perdidas**.
   - **EMERGENCIA (SOS):** 1 toque abre una cuenta atrás cancelable de **20 segundos**. Al finalizar, abre el marcador telefónico con el **112** preparado (pulsar el botón verde para llamar) y envía SMS en paralelo con ubicación a los contactos SOS.
   - **Pantalla de llamada gigante (`SeniorInCallService`):** contestar y colgar con un toque; los contactos favoritos suenan siempre (incluso en silencio/No molestar), el resto respeta el perfil del teléfono.
   - **WhatsApp sencillo + Puente Homelab opcional:** lectura en voz alta pausada (`0.88f`) y reproducción de fotos/audios sin abrir el WhatsApp oficial (que permanece instalado sin ocultar para seguir recibiendo llamadas y videollamadas).
2. **`:mi-dia` — Mi Día (`com.seniorlauncher.midia`)**
   - Orientación diaria: fecha, momento del día, tiempo (Open-Meteo), medicación visual, refrán diario, **¿Dónde está Bruno?** (Bruno-Sync), **Recuerdos / Marco de fotos** (Immich), **Radio** (Media3 ExoPlayer), **Noticias** (RSS), **Juego Mental** y notas de la familia vía Telegram.
3. **`homelab-portal/` — Portal Remoto del Cuidador + Puente WhatsApp (Docker)**
   - Portal web multi-dispositivo (N teléfonos ilimitados) con formularios visuales, importación de JSON de versiones anteriores, políticas MDM y autenticación delegada en **Authentik** (`AUTHENTIK_TRUST_PROXY=true` + `AUTHENTIK_ALLOWED_USERS` + `TRUSTED_PROXY_IPS`).
   - **Aviso sobre WAHA (`devlikeapro/waha`):** utiliza automatización no oficial de WhatsApp Web (motor `WEBJS`). Existe riesgo de bloqueo de cuenta si se abusa; todos los chats y adjuntos pasan por tu servidor doméstico. Haz siempre copia de seguridad de WhatsApp antes de vincular una cuenta real.

## Datos que salen del móvil y cómo desactivar la gestión remota
- **Portal Homelab (`https://cuidador.patunet.eu`):** configuración JSON, `deviceId`, versiones instaladas y (si se activa) puente WhatsApp. **Cómo desactivar:** deja vacía la *URL del Portal* en el Panel del Cuidador de `:app` y `:mi-dia`.
- **Immich / Bruno-Sync / Telegram / Open-Meteo / RSS / GitHub Releases:** solo se consultan si están configurados; sin red, las apps degradan localmente con mensajes amables.

## Gestión Remota con Device Owner (MDM opcional)
Permite únicamente **actualizaciones OTA 100% silenciosas** (sin prompts, bloqueadas durante llamadas y en horario diurno) y **ventana nocturna de actualizaciones del SO (02:00–05:00)**. **Nunca** usa Lock Task Mode, modo kiosco ni oculta WhatsApp oficial.

- **Requisitos para activar:** quitar temporalmente las cuentas Google del teléfono (`Ajustes → Cuentas`), conectar por USB con depuración ADB y ejecutar:
  ```bash
  adb shell dpm set-device-owner com.seniorlauncher/.domain.SeniorDeviceAdminReceiver
  ```
  Después puedes volver a añadir la cuenta Google.
- **Cómo quitar Device Owner:** desde el propio dispositivo o por ADB (`adb shell dpm remove-active-admin com.seniorlauncher/.domain.SeniorDeviceAdminReceiver` en builds debuggable, o restableciendo de fábrica en release).

## Compilación, Firma (Keystore) e Instalación
- El keystore de firma **no se incluye en el repositorio** (`~/.android/debug.keystore` en el PC de desarrollo; guarda una copia de seguridad segura fuera de Git, ya que Android exige la misma firma para actualizar las apps instaladas).
- Tests unitarios: `./gradlew testDebugUnitTest` y `node --test homelab-portal/test/server.test.js`
- Instalación por ADB en teléfono de pruebas: `./gradlew installDebug`
- Despliegue del Portal en Homelab (detrás de proxy HTTPS / Authentik / VPN):
  ```bash
  cd homelab-portal && cp .env.example .env && docker compose up -d --build
  ```
