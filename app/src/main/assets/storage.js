// H.J.S storage helper: IndexedDB for save states + battery SRAM.
// Falls back to localStorage when IndexedDB is unavailable (very old WebView).
window.HJSStore = (function () {
  var DB_NAME = "hjs-nes-db";
  var DB_VERSION = 1;
  var STORE = "saves";
  var dbPromise = null;

  function openDb() {
    if (!window.indexedDB) return Promise.reject(new Error("no-indexeddb"));
    if (!dbPromise) {
      dbPromise = new Promise(function (resolve, reject) {
        var req = indexedDB.open(DB_NAME, DB_VERSION);
        req.onupgradeneeded = function () {
          var db = req.result;
          if (!db.objectStoreNames.contains(STORE)) db.createObjectStore(STORE);
        };
        req.onsuccess = function () { resolve(req.result); };
        req.onerror = function () { reject(req.error); };
      });
    }
    return dbPromise;
  }

  function tx(mode) {
    return openDb().then(function (db) {
      return db.transaction(STORE, mode).objectStore(STORE);
    });
  }

  function reqToPromise(req) {
    return new Promise(function (resolve, reject) {
      req.onsuccess = function () { resolve(req.result); };
      req.onerror = function () { reject(req.error); };
    });
  }

  // keys: "state:<romKey>", "sram:<romKey>", "meta:<romKey>"
  function get(key) {
    return tx("readonly").then(function (store) {
      return reqToPromise(store.get(key));
    }).catch(function () {
      try {
        var v = localStorage.getItem("hjs:" + key);
        return v ? JSON.parse(v) : undefined;
      } catch (e) { return undefined; }
    });
  }

  function set(key, value) {
    return tx("readwrite").then(function (store) {
      return reqToPromise(store.put(value, key));
    }).catch(function () {
      try { localStorage.setItem("hjs:" + key, JSON.stringify(value)); } catch (e) {}
    });
  }

  function del(key) {
    return tx("readwrite").then(function (store) {
      return reqToPromise(store.delete(key));
    }).catch(function () {
      try { localStorage.removeItem("hjs:" + key); } catch (e) {}
    });
  }

  function allKeys() {
    return tx("readonly").then(function (store) {
      return reqToPromise(store.getAllKeys());
    }).catch(function () {
      var keys = [];
      try {
        for (var i = 0; i < localStorage.length; i++) {
          var k = localStorage.key(i);
          if (k && k.indexOf("hjs:") === 0) keys.push(k.slice(4));
        }
      } catch (e) {}
      return keys;
    });
  }

  return { get: get, set: set, del: del, allKeys: allKeys };
})();
