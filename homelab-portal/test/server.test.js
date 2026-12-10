const test = require('node:test');
const assert = require('node:assert/strict');
const crypto = require('node:crypto');
const fs = require('node:fs');
const os = require('node:os');
const path = require('node:path');
const { PortalStore } = require('../src/store');
const { createApp } = require('../src/server');
const { buildAppConfig, buildMiDiaConfig, importPhoneJson } = require('../src/configBuilder');

const STRONG_API_KEY = crypto.randomBytes(16).toString('hex');
const STRONG_ADMIN_PASS = crypto.randomBytes(16).toString('hex');
const STRONG_WAHA_KEY = crypto.randomBytes(16).toString('hex');

test('PortalStore incrementa revisión al guardar config y bloquea grupos por defecto', () => {
  const tmpDir = fs.mkdtempSync(path.join(os.tmpdir(), 'senior-portal-test-'));
  const store = new PortalStore(tmpDir);

  const r1 = store.saveConfig('mi-dia', { seniorName: 'Mamá' }, true);
  assert.equal(r1.revision, 1);
  const r2 = store.saveConfig('mi-dia', { seniorName: 'Mamá', city: 'Madrid' }, true);
  assert.equal(r2.revision, 2);

  const groupSaved = store.recordWhatsAppMessage({
    chatId: '12345@g.us',
    chatName: 'Familia Grupo',
    isGroup: true,
    messageId: 'm1',
    text: 'Hola grupo'
  });
  assert.equal(groupSaved, null);

  const dmSaved = store.recordWhatsAppMessage({
    chatId: '34600111222@c.us',
    chatName: 'Alberto',
    isGroup: false,
    messageId: 'm2',
    text: 'Hola mamá'
  });
  assert.ok(dmSaved);
  assert.equal(store.listAllowedChats().length, 1);
});

test('3.1a/b: rechaza arranque con claves cortas o placeholder', () => {
  const tmpDir = fs.mkdtempSync(path.join(os.tmpdir(), 'senior-portal-weak-'));
  assert.throws(() =>
    createApp({ dataDir: tmpDir, apiKey: 'corta', adminPassword: STRONG_ADMIN_PASS })
  );
  assert.throws(() =>
    createApp({
      dataDir: tmpDir,
      apiKey: 'cambia-esta-clave-larga-1234567890',
      adminPassword: STRONG_ADMIN_PASS
    })
  );
});

test('3.1a: bloquea falsificación de X-Authentik-Username si ALLOWED_USERS vacío o IP no confiable', async () => {
  const tmpDir = fs.mkdtempSync(path.join(os.tmpdir(), 'senior-portal-spoof-'));

  // Caso 1: AUTHENTIK_ALLOWED_USERS vacío -> siempre 401
  const { app: appEmpty } = createApp({
    dataDir: tmpDir,
    apiKey: STRONG_API_KEY,
    adminPassword: STRONG_ADMIN_PASS,
    trustAuthentikHeaders: true,
    authentikAllowedUsers: '',
    trustedProxyIps: '127.0.0.1,::1'
  });
  const srv1 = appEmpty.listen(0);
  try {
    const res = await fetch(`http://127.0.0.1:${srv1.address().port}/admin/api/whoami`, {
      headers: { 'X-Authentik-Username': 'atacante' }
    });
    assert.equal(res.status, 401);
  } finally {
    srv1.close();
  }

  // Caso 2: IP del proxy no coincide -> 401 aunque el usuario esté en ALLOWED_USERS
  const { app: appUntrustedIp } = createApp({
    dataDir: tmpDir,
    apiKey: STRONG_API_KEY,
    adminPassword: STRONG_ADMIN_PASS,
    trustAuthentikHeaders: true,
    authentikAllowedUsers: 'javi',
    trustedProxyIps: '10.99.99.99'
  });
  const srv2 = appUntrustedIp.listen(0);
  try {
    const res = await fetch(`http://127.0.0.1:${srv2.address().port}/admin/api/whoami`, {
      headers: { 'X-Authentik-Username': 'javi' }
    });
    assert.equal(res.status, 401);
  } finally {
    srv2.close();
  }

  // Caso 3: Proxy confiable + usuario permitido -> 200
  const { app: appTrusted } = createApp({
    dataDir: tmpDir,
    apiKey: STRONG_API_KEY,
    adminPassword: STRONG_ADMIN_PASS,
    trustAuthentikHeaders: true,
    authentikAllowedUsers: 'javi',
    trustedProxyIps: '127.0.0.1,::1'
  });
  const srv3 = appTrusted.listen(0);
  try {
    const res = await fetch(`http://127.0.0.1:${srv3.address().port}/admin/api/whoami`, {
      headers: { 'X-Authentik-Username': 'javi' }
    });
    assert.equal(res.status, 200);
    const body = await res.json();
    assert.equal(body.user, 'javi');
    assert.equal(body.via, 'authentik');
  } finally {
    srv3.close();
  }
});

test('3.1b + webhook + rate limit: rechaza ?apiKey=, protege /webhook/waha y limita intentos fallidos', async () => {
  const tmpDir = fs.mkdtempSync(path.join(os.tmpdir(), 'senior-portal-sec-'));
  const { app } = createApp({
    dataDir: tmpDir,
    apiKey: STRONG_API_KEY,
    adminPassword: STRONG_ADMIN_PASS,
    wahaApiKey: STRONG_WAHA_KEY,
    rateLimitMax: 3
  });
  const srv = app.listen(0);
  const base = `http://127.0.0.1:${srv.address().port}`;
  try {
    // Query string ?apiKey= debe ser rechazado (401)
    const qRes = await fetch(`${base}/api/v1/config/app?apiKey=${STRONG_API_KEY}`);
    assert.equal(qRes.status, 401);

    // Cabecera X-API-Key válida -> 200
    const okRes = await fetch(`${base}/api/v1/config/app`, {
      headers: { 'X-API-Key': STRONG_API_KEY }
    });
    assert.equal(okRes.status, 200);

    // Webhook sin secreto -> 401
    const whUnauth = await fetch(`${base}/webhook/waha`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ event: 'message', payload: {} })
    });
    assert.equal(whUnauth.status, 401);

    // Rate limit tras 3 fallos acumulados -> 429
    await fetch(`${base}/admin/api/whoami`, { headers: { 'X-Admin-Password': 'mal' } });
    await fetch(`${base}/admin/api/whoami`, { headers: { 'X-Admin-Password': 'mal' } });
    const rl = await fetch(`${base}/admin/api/whoami`, { headers: { 'X-Admin-Password': 'mal' } });
    assert.equal(rl.status, 429);
  } finally {
    srv.close();
  }
});

test('Backup automático y restauración de versiones en PortalStore', () => {
  const tmpDir = fs.mkdtempSync(path.join(os.tmpdir(), 'senior-portal-backup-'));
  const store = new PortalStore(tmpDir);
  store.saveConfig('app', { darkTheme: false, simpleWhatsAppEnabled: true }, true, 'mama');
  const backups1 = store.listBackups('mama');
  assert.ok(backups1.length >= 1);
  const firstBackupId = backups1[0].id;

  // Sobrescribimos con otra configuración
  store.saveConfig('app', { darkTheme: true, simpleWhatsAppEnabled: false }, true, 'mama');
  assert.equal(store.getConfig('app', 'mama').config.darkTheme, true);

  // Restauramos el primer backup
  const restored = store.restoreBackup('mama', firstBackupId);
  assert.ok(restored);
  assert.equal(store.getConfig('app', 'mama').config.darkTheme, false);
  assert.equal(store.getConfig('app', 'mama').config.simpleWhatsAppEnabled, true);
});

test('3.2: configBuilder protege emergencyNumber frente a sobrescritura remota directa', () => {
  const appJson = buildAppConfig(
    { emergencyNumber: '666000111', visibleButtons: ['CALL', 'MESSAGES', 'INVALID'] },
    { emergencyNumber: '112', onboardingCompleted: true }
  );
  assert.equal(appJson.emergencyNumber, '112');
  assert.equal(appJson.pendingEmergencyNumber, '666000111');
  assert.deepEqual(appJson.visibleButtons, ['CALL', 'MESSAGES']);

  const miDiaJson = buildMiDiaConfig(
    { seniorName: 'Isabel', dailyMemoriesCount: 99 },
    { radioStations: [{ id: 'rne1' }] }
  );
  assert.equal(miDiaJson.dailyMemoriesCount, 25);

  const imported = importPhoneJson('app', JSON.stringify({ config: { darkTheme: true }, contacts: [{ id: '1' }] }), {});
  assert.equal(imported.darkTheme, true);
  assert.equal(imported.contacts.length, 1);
});

test('API Key generada/rotada por dispositivo y telemetría de batería/red en heartbeat', async () => {
  const tmpDir = fs.mkdtempSync(path.join(os.tmpdir(), 'senior-portal-devkey-'));
  const { app, store } = createApp({
    dataDir: tmpDir,
    apiKey: STRONG_API_KEY,
    adminPassword: STRONG_ADMIN_PASS
  });
  const keyPruebas = store.rotateDeviceApiKey('pruebas');
  assert.equal(keyPruebas.length, 40);

  const srv = app.listen(0);
  const base = `http://127.0.0.1:${srv.address().port}`;
  try {
    // La clave de 'pruebas' autentica a 'pruebas' y envía batería/red
    const okRes = await fetch(`${base}/api/v1/device/heartbeat`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        'X-API-Key': keyPruebas,
        'X-Device-Id': 'pruebas'
      },
      body: JSON.stringify({
        appVersion: '1.3',
        batteryPercent: 84,
        isCharging: true,
        networkType: 'Wi-Fi',
        deviceModel: 'SM-A125F',
        androidVersion: 'Android 12',
        isDeviceOwner: false
      })
    });
    assert.equal(okRes.status, 200);
    const tel = store.getDevice('pruebas').telemetry;
    assert.equal(tel.batteryPercent, 84);
    assert.equal(tel.isCharging, true);
    assert.equal(tel.networkType, 'Wi-Fi');
    assert.equal(tel.deviceModel, 'SM-A125F');

    // La clave de 'pruebas' NO sirve para 'mama'
    const wrongDev = await fetch(`${base}/api/v1/config/app`, {
      headers: { 'X-API-Key': keyPruebas, 'X-Device-Id': 'mama' }
    });
    assert.equal(wrongDev.status, 401);
  } finally {
    srv.close();
  }
});

test('Backup automático y restauración de versiones en PortalStore', () => {
  const tmpDir = fs.mkdtempSync(path.join(os.tmpdir(), 'senior-portal-backup-'));
  const store = new PortalStore(tmpDir);
  store.saveConfig('app', { darkTheme: false, simpleWhatsAppEnabled: true }, true, 'mama');
  const backups1 = store.listBackups('mama');
  assert.ok(backups1.length >= 1);
  const firstBackupId = backups1[0].id;

  // Sobrescribimos con otra configuración
  store.saveConfig('app', { darkTheme: true, simpleWhatsAppEnabled: false }, true, 'mama');
  assert.equal(store.getConfig('app', 'mama').config.darkTheme, true);

  // Restauramos el primer backup
  const restored = store.restoreBackup('mama', firstBackupId);
  assert.ok(restored);
  assert.equal(store.getConfig('app', 'mama').config.darkTheme, false);
  assert.equal(store.getConfig('app', 'mama').config.simpleWhatsAppEnabled, true);
});
