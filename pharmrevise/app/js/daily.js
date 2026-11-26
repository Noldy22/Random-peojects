/* "Wow of the day": one surprising item per day, in a random order with no repeats until all
   have been seen. Days the app isn't opened simply use nothing up. */
(function () {
  var EX = window.PR_EXTRAS || { law: [], cases: [], facts: [] };
  var items = EX.facts || [], byId = {};
  items.forEach(function (f) { byId[f.id] = f; });

  function shuffle(a) {
    a = a.slice();
    for (var i = a.length - 1; i > 0; i--) { var j = Math.floor(Math.random() * (i + 1)); var t = a[i]; a[i] = a[j]; a[j] = t; }
    return a;
  }

  function state() {
    var s = Store.s;
    if (!s.daily || !s.daily.order) s.daily = { order: [], pos: 0, days: {}, log: [], viewed: {} };
    var d = s.daily;
    // keep the order in step with the item list (new items are appended at random positions)
    var known = {};
    d.order = d.order.filter(function (id) { if (byId[id]) { known[id] = 1; return true; } return false; });
    var fresh = shuffle(items.map(function (f) { return f.id; }).filter(function (id) { return !known[id]; }));
    fresh.forEach(function (id) { d.order.splice(d.pos + Math.floor(Math.random() * (d.order.length - d.pos + 1)), 0, id); });
    return d;
  }

  function nextId(d) {
    if (d.pos >= d.order.length) { d.order = shuffle(d.order); d.pos = 0; }
    return d.order[d.pos++];
  }

  function assign(d, id) {
    var day = Store.today();
    d.days[day] = id;
    d.log = [{ d: day, id: id }].concat(d.log.filter(function (x) { return x.id !== id; })).slice(0, 200);
    Store.save();
  }

  /** Today's item (picked on first call of the day). */
  function today() {
    var d = state(), id = d.days[Store.today()];
    if (!id || !byId[id]) { id = nextId(d); assign(d, id); }
    return byId[id];
  }

  /** Swap today's item for a new one ("Show me another"). */
  function another() {
    var d = state(), id = nextId(d);
    assign(d, id);
    return byId[id];
  }

  /** The item the next new day will show, without using it up. */
  function peekNext() {
    var d = state();
    return byId[d.order[d.pos < d.order.length ? d.pos : 0]];
  }

  function markViewed() { var d = state(); d.viewed[Store.today()] = true; Store.save(); }
  function seenCount() { return state().log.length; }
  function history() { return state().log.map(function (x) { return { day: x.d, item: byId[x.id] }; }).filter(function (x) { return x.item; }); }

  function link(f) {
    var A = window.App;
    if (!f || !f.topic) return "";
    if (f.topic === "law") return "#/law";
    if (A && A.drugById[f.topic]) return "#/drug/" + f.topic;
    if (A && A.disById[f.topic]) return "#/disease/" + f.topic;
    return "";
  }

  function caseById(id) { return (EX.cases || []).filter(function (c) { return c.id === id; })[0]; }

  window.Daily = { today: today, another: another, peekNext: peekNext, item: function (id) { return byId[id]; }, total: items.length,
    seenCount: seenCount, history: history, link: link, markViewed: markViewed, caseById: caseById };
})();
