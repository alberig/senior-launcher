# Arquitectura y Módulos

## Stack Técnico (`gradle/libs.versions.toml`)
- **Build:** AGP `8.9.1`, Kotlin `2.0.21`, `compileSdk = 36`, `targetSdk = 36`, `minSdk = 26`, Java/JVM `17`.
- **UI:** Jetpack Compose BOM `2024.12.01`, Material 3, Material Icons Extended, `activity-compose 1.10.0`.
- **Arquitectura:** MVVM unidireccional (`ViewModel` + `StateFlow` + `viewModelScope`).
- **Persistencia:** `datastore-preferences 1.1.1` + `kotlinx-serialization-json 1.7.3`.
- **Red:** `HttpURLConnection` nativo (prohibidas librerías HTTP pesadas como Retrofit/OkHttp/Ktor).
- **Media / Imágenes:** `coil-compose 2.7.0`, `media3-exoplayer` + `media3-exoplayer-hls` `1.5.1` (solo en `:mi-dia`).
- **Ubicación:** `play-services-location 21.3.0` (exclusivo de `:app` para SOS).
- **Tests:** JUnit `4.13.2`, `androidx.test.ext:junit 1.2.1`, Espresso `3.6.1`, `androidx.compose.ui:ui-test-junit4`.
- **Línea base verificada (auditoría inicial):** `testDebugUnitTest` **48/48 PASS** (`:app`: 38/38 en 7 suites; `:mi-dia`: 10/10 en 1 suite); `lintDebug` **0 errores** (`:app`: 97 warnings; `:mi-dia`: 12 warnings). Cumple red nativa `HttpURLConnection` sin librerías HTTP externas y aislamiento de ubicación en `:app`.

## Módulo `:app` (`com.seniorlauncher`)
- **Persistencia (`data/local`):** `LauncherDataStore`, `ContactRepository`, `WhatsAppRepository`, `BackupRepository`, `PinSecurityHelper`.
- **Dominio (`domain`):**
  - Telefonía y llamadas: `CallManager`, `CallRingerManager`, `SeniorInCallService`, `MissedCallsReader`, `DialerTrampolineActivity`, `InCallActivity`.
  - Emergencias: `LocationSosHelper`, `SosSmsStatusReceiver`, `SosViewModel`, `SosCountdownScreen`.
  - Notificaciones y reportes: `SeniorNotificationListener`, `WhatsAppNotificationHelper`, `CaregiverReportHelper`, `CaregiverReportReceiver`, `SeniorAnalyticsManager`, `SeniorAnalyticsReceiver`.
  - Sistema y OTA: `DefaultLauncherHelper`, `AppPackageManager`, `SystemAppLauncher`, `BatteryMonitor`, `CalendarReader`, `FlashlightController`, `SeniorTtsHelper`, `SpeechRecognitionHelper`, `SeniorUpdateManager`, `SeniorUpdateReceiver`.
- **FileProvider:** `${applicationId}.fileprovider` (`@xml/file_paths`) para copias de seguridad y APK OTA.

## Módulo `:mi-dia` (`com.seniorlauncher.midia`)
- **Persistencia (`data/local`):** `MiDiaConfigStore` + `MiDiaModels` (`@Serializable`).
- **Dominio (`domain`):**
  - Integraciones externas: `ImmichRepository` (`fotos.patunet.eu`), `GrandchildCalendarService` (Bruno-Sync con `X-API-Key`), `WeatherService` (Open-Meteo), `NewsRssService` (RSS), `TelegramNoteService` (Telegram Bot).
  - Motores locales: `MedicationEngine`, `BrainExerciseEngine`, `DailyProverbProvider`, `SeasonAndPeriodEngine`, `DailySpeechNarrator` (TTS), `RadioPlayerManager` (Media3 ExoPlayer).
  - OTA: `MiDiaUpdateManager`, `MiDiaUpdateReceiver`, `FileProvider` (`${applicationId}.fileprovider`).
- **Pantallas (`ui/screens`):** `HoyScreen`, `RecuerdosScreen`, `PhotoFrameScreen`, `RadioScreen`, `NoticiasScreen`, `JuegoMentalScreen`, `CaregiverPinScreen`, `CaregiverSettingsScreen` + `MiDiaTopBackBar`.
- **Separación de permisos:** `:mi-dia` solo declara `INTERNET`, `ACCESS_NETWORK_STATE`, `READ_CALENDAR`, `WAKE_LOCK`, `REQUEST_INSTALL_PACKAGES` (cero permisos de ubicación).
