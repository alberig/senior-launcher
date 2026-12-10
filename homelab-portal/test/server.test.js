const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const os = require('node:os');
const path = require('node:path');
const { PortalStore } = require('../src/store');

test('PortalStore incrementa revisión al guardar config y bloquea grupos por defecto', () => {
  const tmpDir = fs.mkdtempSync(path.join(os.tmpdir(), 'senior-portal-test-'));
  const store = new PortalStore(tmpDir);

  const r1 = store.saveConfig('mi-dia', { seniorName: 'Mamá' }, true);
  assert.equal(r1.revision, 1);
  const r2 = store.saveConfig('mi-dia', { seniorName: 'Mamá', city: 'Madrid' }, true);
  assert.equal(r2.revision, 2);

  // Grupo rechazado por defecto
  const groupSaved = store.recordWhatsAppMessage({
    chatId: '12345@g.us',
    chatName: 'Familia Grupo',
    isGroup: true,
    messageId: 'm1',
    text: 'Hola grupo'
  });
  assert.equal(groupSaved, null);

  // Chat individual aceptado
  const dmSaved = store.recordWhatsAppMessage({
    chatId: '34600111222@c.us',
    chatName: 'Alberto',
    isGroup: false,
    messageId: 'm2',
    text: 'Hola mamá'
  });
  assert.ok(dmSaved);
  assert.equal(store.listAllowedChats().length, 1);
  assert.equal(store.getChatMessages('34600111222@c.us').length, 1);
});

test('createApp acepta cabecera X-Authentik-Username en /admin/api/whoami y rechaza sin auth', async () => {
  const { createApp } = require('../src/server');
  const tmpDir = fs.mkdtempSync(path.join(os.tmpdir(), 'senior-portal-auth-'));
  const { app } = createApp({
    dataDir: tmpDir,
    apiKey: 'dev-key',
    adminPassword: 'fallback-password',
    trustAuthentikHeaders: true,
    authentikAllowedUsers: 'javi'
  });

  const server = app.listen(0);
  const { port } = server.address();
  try {
    const unauth = await fetch(`http://127.0.0.1:${port}/admin/api/whoami`);
    assert.equal(unauth.status, 401);

    const wrongUser = await fetch(`http://127.0.0.1:${port}/admin/api/whoami`, {
      headers: { 'X-Authentik-Username': 'otro' }
    });
    assert.equal(wrongUser.status, 401);

    const okRes = await fetch(`http://127.0.0.1:${port}/admin/api/whoami`, {
      headers: { 'X-Authentik-Username': 'javi' }
    });
    assert.equal(okRes.status, 200);
    const body = await okRes.json();
    assert.equal(body.user, 'javi');
    assert.equal(body.via, 'authentik');
  } finally {
    server.close();
  }
});

test('PortalStore gestiona N dispositivos con versiones independientes y clonado', () => {
  const tmpDir = fs.mkdtempSync(path.join(os.tmpdir(), 'senior-portal-multi-'));
  const store = new PortalStore(tmpDir);

  store.ensureDevice('pruebas', 'Samsung A12 Pruebas');
  store.ensureDevice('abuelo', 'Móvil Abuelo');
  assert.equal(store.listDevices().length, 3);

  store.saveConfig('mi-dia', { seniorName: 'Pruebas', cityName: 'Bilbao' }, true, 'pruebas');
  store.recordHeartbeat('pruebas', { appVersion: '1.3', appVersionCode: 4, isDeviceOwner: true });
  store.recordHeartbeat('mama', { appVersion: '1.2', appVersionCode: 3, isDeviceOwner: false });

  assert.equal(store.getDevice('pruebas').telemetry.appVersion, '1.3');
  assert.equal(store.getDevice('mama').telemetry.appVersion, '1.2');
  assert.equal(store.getDevice('pruebas').telemetry.isDeviceOwner, true);

  store.cloneDeviceConfig('pruebas', 'mama');
  assert.equal(store.getConfig('mi-dia', 'mama').config.cityName, 'Bilbao');
});

test('configBuilder construye JSON válido para :app y :mi-dia desde opciones de formulario', () => {
  const { buildAppConfig, buildMiDiaConfig } = require('../src/configBuilder');

  const appJson = buildAppConfig(
    {
      emergencyNumber: '112',
      useHomelabWhatsAppBridge: true,
      visibleButtons: ['CALL', 'MESSAGES', 'INVALID_BTN']
    },
    { onboardingCompleted: true }
  );
  assert.equal(appJson.onboardingCompleted, true);
  assert.equal(appJson.useHomelabWhatsAppBridge, true);
  assert.deepEqual(appJson.visibleButtons, ['CALL', 'MESSAGES']);

  const miDiaJson = buildMiDiaConfig(
    {
      seniorName: 'Isabel',
      dailyMemoriesCount: 99,
      medications: [{ name: 'Sintrom', timeSlot: 'EVENING', frequency: 'DAILY' }]
    },
    { radioStations: [{ id: 'rne1' }] }
  );
  assert.equal(miDiaJson.dailyMemoriesCount, 25);
  assert.equal(miDiaJson.medications.length, 1);
  assert.equal(miDiaJson.medications[0].name, 'Sintrom');
  assert.equal(miDiaJson.radioStations.length, 1);
});

test('importPhoneJson importa backups antiguos envueltos (:app) y planos (:mi-dia)', () => {
  const { importPhoneJson } = require('../src/configBuilder');

  // Backup antiguo de Inicio Fácil envuelto en { config, contacts }
  const legacyAppBackup = JSON.stringify({
    version: 1,
    config: { darkTheme: true, emergencyNumber: '061' },
    contacts: [{ id: 'c1', name: 'Hijo' }]
  });
  const importedApp = importPhoneJson('app', legacyAppBackup, {});
  assert.equal(importedApp.darkTheme, true);
  assert.equal(importedApp.emergencyNumber, '061');
  assert.equal(importedApp.contacts.length, 1);

  // JSON antiguo de Mi Día sin campos nuevos de portal ni medicación
  const legacyMiDia = JSON.stringify({
    seniorName: 'Abuela Isabel',
    cityName: 'Sevilla',
    immichBaseUrl: 'https://fotos.patunet.eu'
  });
  const importedMiDia = importPhoneJson('mi-dia', legacyMiDia, {});
  assert.equal(importedMiDia.seniorName, 'Abuela Isabel');
  assert.equal(importedMiDia.cityName, 'Sevilla');
  assert.equal(importedMiDia.dailyMemoriesCount, 8);
});
