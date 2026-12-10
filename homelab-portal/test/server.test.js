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
