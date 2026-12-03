---
name: release-deployer
description: Compila APKs de release (:app y :mi-dia), publica GitHub Release OTA y notifica silenciosamente al cuidador por Telegram Bot con rollback automático ante fallos.
model_tier: Gemini 4 Neon
fallback_model: Claude Sonnet
---

# Skill: Release Deployer

## Propósito
Tras el merge `--no-ff` a `main`, compilar los APKs de producción, publicar el release OTA en GitHub Releases y avisar silenciosamente al cuidador por Telegram Bot (nunca mostrando diálogos de actualización a la usuaria).

## Procedimiento
1. **Verificación de Rama:** Confirmar que `HEAD` está en `main` y el árbol de trabajo está limpio. Guardar el commit previo (`PREV_SHA`) para rollback.
2. **Compilación de Release:**
   - Ejecutar `./gradlew assembleRelease`.
   - Verificar que existen y no están vacíos los APKs generados de `:app` (`app/build/outputs/apk/release/*.apk`) y `:mi-dia` (`mi-dia/build/outputs/apk/release/*.apk`).
3. **Publicación GitHub Release OTA:**
   - Calcular tag de versión (`v<versionName>` o `v<YYYY.MM.DD-HHMM>`).
   - Publicar con `gh release create <tag> <app-apk> <mi-dia-apk> --title "<tag>" --notes "<resumen>"`.
4. **Notificación Silenciosa al Cuidador (Telegram Bot):**
   - Si están configuradas las variables de entorno `TELEGRAM_BOT_TOKEN` y `TELEGRAM_CHAT_ID`, enviar notificación silenciosa al cuidador con la versión publicada, resumen de cambios y enlace al GitHub Release.
   - Recordatorio: la app de la usuaria **nunca** muestra avisos técnicos de OTA.
5. **Rollback Automático:**
   - Si falla `./gradlew assembleRelease` o `gh release create`, eliminar cualquier tag/release parcial, revertir el merge si es necesario o registrar el estado en `.agent/artifacts/DEPLOY_REPORT.md` y notificar al cuidador/desarrollador el fallo exacto.

## Salida Obligatoria
Guardar `.agent/artifacts/DEPLOY_REPORT.md` con estado (`SUCCESS` | `ROLLBACK`), rutas/tamaños de ambos APKs, URL del GitHub Release y estado del aviso de Telegram.
