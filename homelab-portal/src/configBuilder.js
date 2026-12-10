const ALL_HOME_BUTTONS = ['CALL', 'MESSAGES', 'CAMERA', 'PHOTOS', 'INSTAGRAM', 'APPS'];

function toBool(val, fallback) {
  if (typeof val === 'boolean') return val;
  if (val === 'true') return true;
  if (val === 'false') return false;
  return fallback;
}

function toInt(val, fallback, min, max) {
  const n = Number(val);
  if (!Number.isFinite(n)) return fallback;
  return Math.max(min, Math.min(max, Math.round(n)));
}

function toFloat(val, fallback) {
  const n = Number(val);
  return Number.isFinite(n) ? n : fallback;
}

function toStr(val, fallback = '') {
  return typeof val === 'string' ? val.trim() : fallback;
}

function toPhone(val, fallback = '') {
  const s = typeof val === 'string' ? val.trim() : '';
  if (!s) return fallback;
  const cleaned = s.replace(/[^0-9+ ]/g, '').trim();
  return /^\+?[0-9 ]{3,20}$/.test(cleaned) ? cleaned : fallback;
}

/**
 * Construye el JSON de LauncherConfig (:app) en el backend a partir de las opciones
 * seleccionadas en el formulario del Portal del Cuidador, preservando campos previos.
 * Regla de seguridad (3.2): emergencyNumber nunca se deja vacío ni con formato inválido;
 * además, si cambia emergencyNumber en remoto se marca pendingLocalSosConfirmation para
 * que el teléfono exija confirmación local en Modo Cuidador.
 */
function buildAppConfig(options = {}, existing = {}) {
  const base = existing && typeof existing === 'object' ? { ...existing } : {};
  const visibleButtons = Array.isArray(options.visibleButtons)
    ? options.visibleButtons.filter((b) => ALL_HOME_BUTTONS.includes(b))
    : Array.isArray(base.visibleButtons)
      ? base.visibleButtons
      : [...ALL_HOME_BUTTONS];

  const currentEmergency = toPhone(base.emergencyNumber, '112') || '112';
  const requestedEmergency = toPhone(options.emergencyNumber, currentEmergency) || currentEmergency;

  return {
    ...base,
    darkTheme: toBool(options.darkTheme, Boolean(base.darkTheme)),
    // Protección 3.2: no sobrescribir emergencyNumber remotamente sin confirmación local en el móvil
    emergencyNumber: currentEmergency,
    pendingEmergencyNumber: requestedEmergency !== currentEmergency ? requestedEmergency : undefined,
    visibleButtons: visibleButtons.length > 0 ? visibleButtons : ['CALL'],
    simpleWhatsAppEnabled: toBool(options.simpleWhatsAppEnabled, base.simpleWhatsAppEnabled ?? true),
    allowGroupReplyByVoice: toBool(options.allowGroupReplyByVoice, Boolean(base.allowGroupReplyByVoice)),
    customInCallUiEnabled: toBool(options.customInCallUiEnabled, base.customInCallUiEnabled ?? true),
    caregiverSmsReportEnabled: toBool(options.caregiverSmsReportEnabled, base.caregiverSmsReportEnabled ?? true),
    caregiverSmsTargetPhone: toPhone(options.caregiverSmsTargetPhone, base.caregiverSmsTargetPhone || ''),
    useHomelabWhatsAppBridge: toBool(options.useHomelabWhatsAppBridge, Boolean(base.useHomelabWhatsAppBridge)),
    contacts: Array.isArray(options.contacts)
      ? options.contacts
          .filter((c) => c && toStr(c.name) && toPhone(c.phoneNumber))
          .map((c, idx) => ({
            id: toStr(c.id, `contact_${idx + 1}`),
            name: toStr(c.name),
            phoneNumber: toPhone(c.phoneNumber),
            isFavorite: true,
            isEmergencyContact: Boolean(c.isEmergencyContact)
          }))
      : (Array.isArray(base.contacts) ? base.contacts : [])
  };
}

/**
 * Construye el JSON de MiDiaConfig (:mi-dia) en el backend a partir de las opciones
 * seleccionadas en el formulario del Portal del Cuidador, preservando campos previos.
 */
function buildMiDiaConfig(options = {}, existing = {}) {
  const base = existing && typeof existing === 'object' ? { ...existing } : {};

  const medications = Array.isArray(options.medications)
    ? options.medications
        .filter((m) => m && String(m.name || '').trim())
        .map((m, idx) => ({
          id: toStr(m.id, `med_${idx + 1}`),
          name: toStr(m.name),
          instructions: toStr(m.instructions, ''),
          timeSlot: ['MORNING', 'EVENING'].includes(m.timeSlot) ? m.timeSlot : 'MORNING',
          frequency: ['DAILY', 'WEEKLY', 'BIWEEKLY'].includes(m.frequency) ? m.frequency : 'DAILY',
          dayOfWeek: toInt(m.dayOfWeek, 1, 1, 7),
          startEpochDay: toInt(m.startEpochDay, 0, 0, 999999)
        }))
    : base.medications;

  const birthdays = Array.isArray(options.birthdays)
    ? options.birthdays
        .filter((b) => b && String(b.name || '').trim())
        .map((b, idx) => ({
          id: toStr(b.id, `bday_${idx + 1}`),
          name: toStr(b.name),
          relation: toStr(b.relation, ''),
          day: toInt(b.day, 1, 1, 31),
          month: toInt(b.month, 1, 1, 12),
          birthYear: b.birthYear ? toInt(b.birthYear, 1980, 1900, 2100) : null
        }))
    : base.birthdays;

  const result = {
    ...base,
    seniorName: toStr(options.seniorName, base.seniorName || 'Isabel') || 'Isabel',
    darkTheme: toBool(options.darkTheme, Boolean(base.darkTheme)),
    caregiverPin: toStr(options.caregiverPin, base.caregiverPin || '1234') || '1234',
    cityName: toStr(options.cityName, base.cityName || 'Madrid') || 'Madrid',
    latitude: toFloat(options.latitude, base.latitude ?? 40.4168),
    longitude: toFloat(options.longitude, base.longitude ?? -3.7038),
    immichBaseUrl: toStr(options.immichBaseUrl, base.immichBaseUrl || ''),
    immichApiKey: toStr(options.immichApiKey, base.immichApiKey || ''),
    immichTags: toStr(options.immichTags, base.immichTags || 'mama, recuerdos'),
    immichAlbumId: toStr(options.immichAlbumId, base.immichAlbumId || ''),
    dailyMemoriesCount: toInt(options.dailyMemoriesCount, base.dailyMemoriesCount ?? 8, 3, 25),
    grandchildName: toStr(options.grandchildName, base.grandchildName || 'Bruno') || 'Bruno',
    brunoSyncBaseUrl: toStr(options.brunoSyncBaseUrl, base.brunoSyncBaseUrl || 'https://bruno.patunet.eu'),
    brunoSyncApiKey: toStr(options.brunoSyncApiKey, base.brunoSyncApiKey || ''),
    grandchildIcsUrl: toStr(options.grandchildIcsUrl, base.grandchildIcsUrl || ''),
    grandchildLocalCalendarName: toStr(options.grandchildLocalCalendarName, base.grandchildLocalCalendarName || ''),
    momHomeKeywords: toStr(options.momHomeKeywords, base.momHomeKeywords || 'mamá, mama, casa, conmigo, abuela'),
    dadHomeKeywords: toStr(options.dadHomeKeywords, base.dadHomeKeywords || 'papá, papa, padre'),
    momLabel: toStr(options.momLabel, base.momLabel || 'en tu casa (con Mamá)'),
    dadLabel: toStr(options.dadLabel, base.dadLabel || 'en casa de su Papá'),
    newsRssUrl: toStr(options.newsRssUrl, base.newsRssUrl || 'https://www.20minutos.es/rss/'),
    maxHeadlines: toInt(options.maxHeadlines, base.maxHeadlines ?? 5, 1, 15),
    telegramBotToken: toStr(options.telegramBotToken, base.telegramBotToken || ''),
    telegramChatId: toStr(options.telegramChatId, base.telegramChatId || ''),
    caregiverDisplayName: toStr(options.caregiverDisplayName, base.caregiverDisplayName || 'Tu familia'),
    autoPhotoFrameOnCharge: toBool(options.autoPhotoFrameOnCharge, base.autoPhotoFrameOnCharge ?? true),
    photoFrameIntervalSeconds: toInt(options.photoFrameIntervalSeconds, base.photoFrameIntervalSeconds ?? 15, 5, 120)
  };

  if (medications !== undefined) result.medications = medications;
  if (birthdays !== undefined) result.birthdays = birthdays;

  return result;
}

/**
 * Importa un JSON exportado desde el teléfono (incluso de versiones anteriores).
 * Acepta tanto objetos planos (MiDiaConfig / LauncherConfig) como backups envueltos
 * ({ config: {...}, contacts: [...], allowedApps: [...] } de BackupRepository).
 */
function importPhoneJson(target, rawInput, existing = {}) {
  let parsed = rawInput;
  if (typeof rawInput === 'string') {
    parsed = JSON.parse(rawInput);
  }
  if (!parsed || typeof parsed !== 'object' || Array.isArray(parsed)) {
    throw new Error('El JSON importado debe ser un objeto válido.');
  }

  // Si es un backup de Inicio Fácil con envoltura { config, contacts, allowedApps, ... }
  const unwrapped =
    parsed.config && typeof parsed.config === 'object' && !Array.isArray(parsed.config)
      ? { ...parsed, ...parsed.config }
      : parsed;

  if (target === 'app') {
    const mergedBase = { ...(existing || {}), ...unwrapped };
    return buildAppConfig(unwrapped, mergedBase);
  }
  const mergedBase = { ...(existing || {}), ...unwrapped };
  return buildMiDiaConfig(unwrapped, mergedBase);
}

module.exports = { buildAppConfig, buildMiDiaConfig, importPhoneJson, ALL_HOME_BUTTONS };
