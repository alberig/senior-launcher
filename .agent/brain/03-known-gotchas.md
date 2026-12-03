# Trampas Conocidas y Aprendizajes (Known Gotchas)

1. **Android 11+ visibilidad de paquetes (`<queries>`):**
   - No usar `QUERY_ALL_PACKAGES`. Cualquier app externa que deba abrirse desde `:app` o `:mi-dia` (WhatsApp, `com.seniorlauncher.midia`, cámara, marcador, reloj) debe estar declarada explícitamente en `<queries>` del `AndroidManifest.xml`.
2. **Dispositivos Samsung y marcador/emergencias (`112`):**
   - El rol `ROLE_DIALER` requiere `DialerTrampolineActivity` declarando los `intent-filter` de `ACTION_DIAL` y `ACTION_VIEW` (`tel:`). Además, `InCallActivity` necesita `showOnLockScreen`, `showWhenLocked` y `turnScreenOn` para aparecer con la pantalla bloqueada.
3. **Escalado de fuente del sistema (`fontScale` hasta `2.0x`):**
   - La usuaria puede tener tamaño de fuente grande en Android. Todos los botones y tarjetas deben usar alturas mínimas (`heightIn(min = 60.dp)`) en lugar de alturas fijas estrechas para evitar recortes de texto.
4. **Ciclo de vida de `ExoPlayer` y `TextToSpeech`:**
   - En `:mi-dia`, `RadioPlayerManager` (Media3 ExoPlayer) y `DailySpeechNarrator` (TTS) deben liberarse siempre en `DisposableEffect` / `onCleared()` para evitar fugas de audio o narraciones solapadas al cambiar de pantalla.
5. **Degradación de SOS sin GPS:**
   - Si falta permiso de ubicación o el GPS tarda demasiado en `LocationSosHelper`, el flujo SOS **nunca** debe bloquearse ni pedir permiso a la usuaria: debe proceder con la llamada/SMS de auxilio inmediatamente y reportar la incidencia al cuidador.
6. **OTA con `FileProvider`:**
   - Ambos módulos (`:app` y `:mi-dia`) declaran `REQUEST_INSTALL_PACKAGES` y su propio `FileProvider` (`${applicationId}.fileprovider`). La instalación OTA debe gestionarse desde el flujo de cuidador/silencioso sin interrumpir a la usuaria con lenguaje técnico.

## Deuda Técnica y Hallazgos Detectados en Auditoría Inicial
7. **[RESUELTO] Credenciales Telegram y OTA en primer plano:** Retirados `DEFAULT_BOT_TOKEN`/`DEFAULT_CHAT_ID` en `SeniorAnalyticsManager.kt`, silenciada instalación OTA en `SeniorAnalyticsReceiver` (solo aviso al cuidador) y sanitizados logs/POST en `TelegramNoteService.kt`.
8. **Fugas de `TextToSpeech` y `Media3 ExoPlayer`:**
   - `:app`: `MainActivity.kt:179-187` instancia `SeniorTtsHelper(this@MainActivity)` y `SpeechRecognitionHelper(this@MainActivity)` dentro de recomposición (`WhatsAppViewModel.Factory`), filtrando TTS y reteniendo contexto de `Activity`; además `SeniorTtsHelper.kt` no fija `setSpeechRate(0.85f–0.90f)`.
   - `:mi-dia`: `RadioPlayerManager` y `DailySpeechNarrator` solo se liberan en `MiDiaApp.onTerminate()` (nunca ejecutado en Android real).
10. **Seguridad de Manifiesto en `:mi-dia`:** `mi-dia/src/main/AndroidManifest.xml:20,26` mantiene `allowBackup="true"` (expone DataStore con API keys y `caregiverPin` en plano) y `usesCleartextTraffic="true"`.
11. **Incumplimientos cognitivos pendientes:** Falta debounce anti-doble-pulsación en `MiDiaViewModel.markMedicationTaken` / `acknowledgeNote`; botones `< 60.dp` y gestos ocultos (`detectTransformGestures`, `onDoubleTap`) en `:mi-dia`; `Toast` efímeros en `SeniorInCallService` / `DialerTrampolineActivity`; mensajes técnicos en UI (`RecuerdosScreen`, `HoyScreen`, `NoticiasScreen`, `ImmichRepository`, `GrandchildCalendarService`, `RadioPlayerManager`, `:app` strings).
