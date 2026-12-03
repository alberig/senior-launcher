---
name: rev-security-privacy
description: Audita credenciales, permisos mínimos, FileProvider OTA y privacidad de datos médicos y de ubicación.
model_tier: Gemini 4 Neon
fallback_model: Claude Sonnet
---

# Skill: Revisor de Seguridad y Privacidad

## Propósito
Auditar el `git diff` cuando el cambio toca red (`Immich`, `Bruno-Sync`, `Telegram`, `GitHub OTA`), `Location`, `DataStore` o `AndroidManifest.xml`.

## Checklist de Auditoría
1. **Credenciales y Secretos:**
   - Verificar que `X-API-Key` de Bruno-Sync, token/chatId de Telegram Bot y credenciales/URLs privadas de `fotos.patunet.eu` (Immich) no estén hardcodeadas en código fuente ni expuestas en commits.
2. **Principio de Mínimo Privilegio:**
   - Permisos de ubicación (`ACCESS_FINE_LOCATION` / `ACCESS_COARSE_LOCATION`) permitidos **únicamente** en `:app` para el flujo **SOS**.
   - `:mi-dia` NO debe declarar permisos de ubicación ni incluir `play-services-location`.
3. **Actualizaciones OTA Seguras:**
   - Verificar configuración de `FileProvider` (`exported="false"`, `grantUriPermissions="true"`, `file_paths.xml` acotado a `cache-path`/`files-path` específico del APK) y que las descargas usen HTTPS.
4. **Privacidad en Logs:**
   - Prohibido registrar en `Log.d`/`Log.i`/`Log.e` datos médicos (medicación, citas), coordenadas GPS, números de teléfono de familiares o tokens de API.

## Salida Obligatoria
Generar `.agent/artifacts/REV_SEC.md` con cabecera:
`STATUS: APPROVED | CHANGES_REQUESTED | ADR_CONFLICT_ESCALATION`
seguido de hallazgos concretos y severidad.
