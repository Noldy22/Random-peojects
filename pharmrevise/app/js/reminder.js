/* Daily reminder notifications — talks to the Android bridge (AndroidApp.*). No-op in a browser. */
(function () {
  var N = window.AndroidApp;

  // Today's wow (if not opened yet today) and the one the next new day will show.
  function bodyFor(w) { return (w.title || "Did you know?") + " — tap to find out more."; }
  function text() {
    var d = Store.s.daily || {}, viewed = d.viewed && d.viewed[Store.today()];
    var w = viewed ? Daily.peekNext() : Daily.today();
    return { title: "🤯 Wow of the day", body: bodyFor(w) };
  }

  function status() {
    var def = { enabled: false, h: 19, m: 0, permission: "unknown" };
    if (!N || !N.reminderStatus) return Object.assign(def, (Store.s.settings.reminder || {}));
    try { return Object.assign(def, JSON.parse(N.reminderStatus())); } catch (e) { return def; }
  }

  function set(on, h, m) {
    Store.s.settings.reminder = { enabled: on, h: h, m: m };
    Store.save();
    if (!N) return;
    if (on) {
      if (N.requestNotificationPermission) N.requestNotificationPermission();
      var t = text();
      N.setReminder(h, m, t.title, t.body);
      refreshText();
    } else {
      N.cancelReminder();
    }
  }

  function test() { if (N && N.testNotification) { var t = text(); N.testNotification(t.title, t.body); } }

  // The native side shows "today" text if it fires on the day it was saved, otherwise "next".
  function refreshText() {
    if (!N) return;
    try {
      var d = Store.s.daily || {}, viewed = d.viewed && d.viewed[Store.today()];
      var todayBody = viewed ? bodyFor(Daily.peekNext()) : bodyFor(Daily.today());
      var nextBody = bodyFor(Daily.peekNext());
      if (N.updateReminderTexts) N.updateReminderTexts("🤯 Wow of the day", todayBody, nextBody, Store.today());
      else if (N.updateReminderText) N.updateReminderText("🤯 Wow of the day", todayBody);
    } catch (e) { /* bridge unavailable */ }
  }

  window.Reminder = { text: text, status: status, set: set, test: test, refreshText: refreshText };
})();
