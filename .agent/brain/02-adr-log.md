# Registro de Decisiones de Arquitectura (ADR Log)

## ADR-001: Separación en dos aplicaciones independientes (`:app` y `:mi-dia`)
- **Decisión:** Mantener `:app` (Inicio Fácil) y `:mi-dia` (Mi Día) como dos APKs independientes con `applicationId` propios (`com.seniorlauncher` y `com.seniorlauncher.midia`).
- **Motivo:** Aislar permisos críticos (ubicación, telefonía, `ROLE_DIALER`, `HOME`) exclusivamente en `:app`, permitiendo evolucionar `:mi-dia` (fotos, radio, medicación, noticias) sin riesgo sobre el launcher ni las llamadas de emergencia.

## ADR-002: Red nativa con `HttpURLConnection` sin librerías HTTP externas
- **Decisión:** Usar `HttpURLConnection` en `Dispatchers.IO` con timeouts explícitos en lugar de Retrofit/OkHttp/Ktor.
- **Motivo:** Reducir tamaño del APK, dependencias transitivas y superficie de fallos en dispositivos de gama media/baja, manteniendo control directo sobre timeouts y degradación offline.

## ADR-003: Zero-Admin UI y canal silencioso por Telegram Bot
- **Decisión:** Nunca mostrar a la usuaria diálogos de permisos, avisos de actualización OTA ni errores técnicos; silenciarlos en la UI y notificar al cuidador vía Telegram Bot.
- **Motivo:** La usuaria no sabe manejar el móvil y tiene bradipsiquia y problemas de memoria; cualquier diálogo técnico le genera bloqueo o ansiedad.

## ADR-004: Reemplazo de la pantalla de llamada nativa (`SeniorInCallService` + `InCallActivity`)
- **Decisión:** Implementar `InCallService` y `DialerTrampolineActivity` para contestar/colgar llamadas con botones gigantes de un solo toque sin gesto de deslizar.
- **Motivo:** Los gestos de *swipe* del marcador nativo son inaccesibles para personas mayores con bradipsiquia o dificultad motora.

## ADR-005: Persistencia ligera con DataStore Preferences + Kotlinx Serialization
- **Decisión:** Almacenar configuración, contactos, medicación y estado en `DataStore Preferences` serializado con `kotlinx-serialization-json`.
- **Motivo:** Evitar complejidad de migraciones SQL/Room y facilitar copias de seguridad portátiles JSON (`BackupRepository`). Toda evolución de claves debe ser estrictamente no destructiva.
