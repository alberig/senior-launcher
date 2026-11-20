# Inicio Fácil — Launcher Android para Personas Mayores

Launcher (pantalla de inicio) para Android desarrollado con **Kotlin + Jetpack Compose (Material 3)** y arquitectura **MVVM**, diseñado específicamente para personas mayores con poca experiencia tecnológica.

## Características principales

- **Simplicidad extrema:** Una única pantalla principal sin scroll ni gestos ocultos, con botones muy grandes (`>= 72dp`), tipografía mínima de `22sp` y alto contraste WCAG AAA.
- **Cabecera clara:** Reloj gigante, fecha completa en español y estado de batería destacado con porcentaje y aviso visual cuando baja del 20%.
- **6 accesos principales:** Llamar (contactos favoritos), WhatsApp, Cámara, Fotos, Instagram y Mis Apps (solo las permitidas por el cuidador).
- **Contactos favoritos y WhatsApp:** Confirmación antes de llamar, opción de videollamada por WhatsApp (con alternativa automática a chat `wa.me` si el intent directo falla).
- **Emergencia SOS:** Botón rojo fijo con cuenta atrás cancelable de 5 segundos, llamada automática de emergencia y envío de SMS con enlace de ubicación GPS (con timeout de 10s y envío sin coordenadas si no hay GPS).
- **Modo Cuidador protegido por PIN:** Acceso secundario desde *Ayuda > Configuración (Modo Cuidador)* con PIN de 4 dígitos almacenado mediante **PBKDF2-HMAC-SHA256 con sal** y bloqueo temporal de 30s tras 3 intentos fallidos.
- **Asistente inicial (Onboarding):** Guía de 5 pasos en el primer arranque.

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
