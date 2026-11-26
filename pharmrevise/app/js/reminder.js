/* Daily reminder notifications — talks to the Android bridge (AndroidApp.*). No-op in a browser. */
(function () {
  var N = window.AndroidApp;

  function text() {
    var t = Course.today(), st = Course.state(), all = Course.lessons();
    var L = t.doneToday ? all[Math.min(st.next, all.length - 1)] : t.lesson;
    var streak = Store.streak();
    return {
      title: "Your daily lesson is ready 📚",
      body: "Day " + (L.n + 1) + ": " + L.title + (streak ? " · 🔥 " + streak + "-day streak — keep it going!" : " · Start your streak today!")
    };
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
    } else {
      N.cancelReminder();
    }
  }

  function test() { if (N && N.testNotification) { var t = text(); N.testNotification(t.title, t.body); } }

  // Keep the scheduled notification's text in step with the learner's progress.
  function refreshText() {
    if (!N || !N.updateReminderText) return;
    var t = text();
    try { N.updateReminderText(t.title, t.body); } catch (e) { /* bridge unavailable */ }
  }

  window.Reminder = { text: text, status: status, set: set, test: test, refreshText: refreshText };
})();
