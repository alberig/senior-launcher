# Inicio Fácil — Launcher Android para Personas Mayores

Launcher (pantalla de inicio) para Android desarrollado con **Kotlin + Jetpack Compose (Material 3)** y arquitectura **MVVM**, diseñado específicamente para personas mayores con poca experiencia tecnológica.

## Características principales

- **Simplicidad extrema y Accesibilidad Gerontológica:** Pantalla principal sin gestos ocultos, con botones gigantes (`>= 72dp`), contraste WCAG AAA, adaptación fluida a `fontScale 1.0` hasta `2.0` y modo noche de alto contraste sobre negro puro.
- **Cabecera clara:** Reloj gigante, fecha completa en español, estado de batería con aviso de recarga, acceso a Alarma simplificada y barra de Citas médicas/agenda para hoy y mañana.
- **6 accesos principales adaptados:** Llamar (con confirmación de foto y nombre), WhatsApp Ultra-Sencillo con dictado por voz y TTS, Cámara, Fotos, Instagram y Mis Apps (autorizadas por el cuidador).
- **Flujo SOS de máxima seguridad:** Botón rojo fijo con activación por pulsación mantenida de 3s (con tolerancia a temblor esencial), cuenta atrás cancelable de 20 segundos, apertura inmediata del marcador del sistema con el 112 preparado (sin bucles de selección de apps ni bloqueo por SMS) y envío paralelo en segundo plano de SMS con ubicación GPS a contactos SOS.
- **Modo Cuidador y Gestión de Permisos:** Todos los permisos del sistema (Llamadas, SMS, Ubicación, Contactos, Registro de llamadas, Calendario, Micrófono, Notificaciones, etc.) se gestionan desde el Modo Cuidador y el Onboarding inicial para que la persona mayor nunca vea ventanas emergentes de permisos del sistema.
- **Gestión avanzada de llamadas:** Integración con `InCallService` (botones gigantes para contestar/colgar con opción de desactivarlo para usar el marcador del sistema) y `CallRingerManager` con soporte de modo "No Molestar" (DND), garantizando que los contactos favoritos suenen siempre con volumen audible.
- **Ayuda contextual:** Pantalla de ayuda con textos que reflejan fielmente los nombres, colores y botones visibles configurados en el launcher.
- **Copia de seguridad y privacidad:** Exportación e importación en JSON de toda la configuración, contactos y alarmas (excluyendo mensajes privados de WhatsApp).

> **Aviso importante:** La llamada real de emergencia (`112` o número configurado) y el envío real de SMS deben probarse en un **teléfono físico real con tarjeta SIM activa**, ya que el emulador no cursa llamadas reales a la red de emergencias.

---

## Requisitos y Compilación

- **Android Studio** (o JDK 17 + Android SDK con `compileSdk 36`, `minSdk 26`).
- **Gradle Wrapper** incluido (`./gradlew`).

### Compilar APK de depuración
```bash
./gradlew assembleDebug
```

### Ejecutar tests unitarios
```bash
./gradlew testDebugUnitTest
```

### Instalar en emulador o móvil conectado por ADB
```bash
./gradlew installDebug
```

---

## Establecer como Launcher predeterminado

1. Al abrir la app por primera vez, sigue el asistente de 5 pasos; en el **Paso 5** pulsa **«Establecer como Launcher»** (usa `RoleManager` en Android 10+ y los ajustes de inicio en Android 8–9).
2. También puedes cambiarlo en cualquier momento desde **Ayuda > Configuración (Modo Cuidador) > Fijar como Launcher inicial** o desde los ajustes de Android (*Aplicaciones predeterminadas > Aplicación de inicio*).
