/**
 * Backend Pixel Saga: cloud save dan papan skor.
 * Pasang di Apps Script yang terikat ke sebuah Google Sheet (Extensions > Apps Script).
 * Langkah lengkap ada di SETUP_CLOUD.md.
 */

// Isi dengan OAuth client ID tipe Web yang sama dengan PS_WEB_CLIENT_ID di build.
var CLIENT_ID = 'ISI_WEB_CLIENT_ID.apps.googleusercontent.com';
var SHEET_NAME = 'saves';
// Kolom: A sub, B nama, C skor, D level, E boss, F diperbarui, G data
var MAX_DATA = 45000; // batas aman satu sel Sheets

function doPost(e) {
  try {
    var req = JSON.parse(e.postData.contents);
    switch (req.action) {
      case 'top':
        return json({ ok: true, rows: topRows() });
      case 'load':
        return json(loadSave(verify(req.idToken)));
      case 'save':
        return json(writeSave(verify(req.idToken), req));
      default:
        return json({ ok: false, error: 'aksi tidak dikenal' });
    }
  } catch (err) {
    return json({ ok: false, error: String(err) });
  }
}

function json(obj) {
  return ContentService.createTextOutput(JSON.stringify(obj)).setMimeType(ContentService.MimeType.JSON);
}

/** Verifikasi ID token lewat endpoint tokeninfo Google dan cek audience. */
function verify(idToken) {
  if (!idToken) throw 'token kosong';
  var res = UrlFetchApp.fetch(
    'https://oauth2.googleapis.com/tokeninfo?id_token=' + encodeURIComponent(idToken),
    { muteHttpExceptions: true }
  );
  if (res.getResponseCode() !== 200) throw 'token ditolak';
  var t = JSON.parse(res.getContentText());
  if (t.aud !== CLIENT_ID) throw 'audience salah';
  return { sub: t.sub, name: t.name || t.email || 'Pemain' };
}

function sheet() {
  var ss = SpreadsheetApp.getActiveSpreadsheet();
  var sh = ss.getSheetByName(SHEET_NAME);
  if (!sh) {
    sh = ss.insertSheet(SHEET_NAME);
    sh.appendRow(['sub', 'nama', 'skor', 'level', 'boss', 'diperbarui', 'data']);
  }
  return sh;
}

function findRow(sh, sub) {
  var last = sh.getLastRow();
  if (last < 2) return -1;
  var subs = sh.getRange(2, 1, last - 1, 1).getValues();
  for (var i = 0; i < subs.length; i++) {
    if (subs[i][0] === sub) return i + 2;
  }
  return -1;
}

function loadSave(user) {
  var sh = sheet();
  var row = findRow(sh, user.sub);
  if (row < 0) return { ok: true, data: '', score: 0 };
  var vals = sh.getRange(row, 1, 1, 7).getValues()[0];
  return { ok: true, data: vals[6], score: vals[2] };
}

/** Skor dihitung ulang di server dari isi save, bukan dipercaya dari klien. */
function computeStats(data) {
  var pack = JSON.parse(data);
  var st = JSON.parse(pack.state);
  var bosses = bitCount(st.bosses || 0);
  var level = st.level || 1;
  var score = level * 100 + bosses * 1000 + (st.main || 0) * 50;
  return { level: level, bosses: bosses, score: score };
}

function bitCount(n) {
  var c = 0;
  while (n) { c += n & 1; n >>= 1; }
  return c;
}

function writeSave(user, req) {
  var data = String(req.data || '');
  if (!data || data.length > MAX_DATA) throw 'data tidak valid';
  var stats = computeStats(data);
  var name = String(req.name || user.name).substring(0, 16);

  var lock = LockService.getScriptLock();
  lock.waitLock(10000);
  try {
    var sh = sheet();
    var row = findRow(sh, user.sub);
    var values = [[user.sub, name, stats.score, stats.level, stats.bosses, new Date(), data]];
    if (row < 0) sh.appendRow(values[0]);
    else sh.getRange(row, 1, 1, 7).setValues(values);
  } finally {
    lock.releaseLock();
  }
  return { ok: true, score: stats.score };
}

function topRows() {
  var sh = sheet();
  var last = sh.getLastRow();
  if (last < 2) return [];
  var vals = sh.getRange(2, 2, last - 1, 4).getValues(); // nama, skor, level, boss
  var rows = vals.map(function (v) {
    return { name: v[0], score: v[1], level: v[2], bosses: v[3] };
  });
  rows.sort(function (a, b) { return b.score - a.score; });
  return rows.slice(0, 20);
}
