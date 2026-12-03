---
trigger: always_on
description: Invariantes técnicos del stack Android multimódulo (:app y :mi-dia).
---

# Invariantes Técnicos del Stack Android

1. **Versiones estrictas (`gradle/libs.versions.toml`):**
   - Kotlin `2.0.21` (AGP `8.9.1`).
   - Jetpack Compose BOM `2024.12.01` + Material 3 + Material Icons Extended.
   - Arquitectura MVVM unidireccional estricta: `ViewModel` + `StateFlow` + Kotlin Coroutines (`viewModelScope`).
   - Persistencia: `androidx.datastore:datastore-preferences` `1.1.1` + `kotlinx-serialization-json` `1.7.3`.
   - Multimedia / Imágenes: `coil-compose` `2.7.0` y `media3-exoplayer` / `media3-exoplayer-hls` `1.5.1`.
2. **Red ligera y resiliente:**
   - **Prohibido** añadir librerías HTTP pesadas (Retrofit, OkHttp, Ktor, Volley).
   - Usar exclusivamente `HttpURLConnection` nativo con `connectTimeout` y `readTimeout` explícitos, ejecutado en `Dispatchers.IO`, con cierre seguro de streams/conexiones y degradación elegante si no hay red o el servidor falla.
3. **Separación modular estricta:**
   - `:app` (**Inicio Fácil**): Launcher principal para la persona mayor. Es el único módulo autorizado a usar `play-services-location` (`21.3.0`) y únicamente para el flujo de emergencia **SOS**.
   - `:mi-dia` (**Mi Día**): Módulo de rutina diaria, fotos, entretenimiento, tiempo y medicación/agenda. **Prohibido** añadir permisos de ubicación (`ACCESS_FINE_LOCATION` / `ACCESS_COARSE_LOCATION`) o `play-services-location` en `:mi-dia`.
