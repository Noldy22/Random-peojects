/* Core UI: data indexes, shared components, router. Views register themselves with App.route(). */
(function () {
  var A = window.App = {};
  A.DRUGS = window.PR_DRUGS || [];
  A.DIS = window.PR_DISEASES || [];
  A.NEM = window.PR_NEMLIT || [];
  A.NOTES = window.PR_NOTES || [];
  A.META = window.PR_META || { counts: {} };
  A.EX = window.PR_EXTRAS || { law: [], cases: [], facts: [] };
  A.drugById = {}; A.disById = {}; A.noteById = {};
  A.DRUGS.forEach(function (d) { A.drugById[d.id] = d; });
  A.DIS.forEach(function (d) { A.disById[d.id] = d; });
  A.NOTES.forEach(function (n) { A.noteById[n.id] = n; });

  var esc = A.esc = MD.esc;
  A.$ = function (sel, root) { return (root || document).querySelector(sel); };
  A.S = function () { return Store.s; };
  A.view = function () { return document.getElementById("view"); };
  A.ic = Icon.svg;
  A.native = !!(window.AndroidApp);

  A.toast = function (msg) {
    var t = A.$("#toast"); t.textContent = msg; t.classList.add("show");
    clearTimeout(A.toast._t); A.toast._t = setTimeout(function () { t.classList.remove("show"); }, 1900);
  };
  A.setTitle = function (t, back) {
    A.$("#title").textContent = t;
    A.$("#backBtn").hidden = !back;
    A.$("#brandDot").hidden = !!back;
  };
  A.groupBy = function (list, fn) {
    var g = {}, order = [];
    list.forEach(function (x) { var k = fn(x); if (!g[k]) { g[k] = []; order.push(k); } g[k].push(x); });
    return order.sort().map(function (k) { return [k, g[k]]; });
  };
  A.ul = function (items) {
    if (!items || !items.length) return "";
    var html = "", open = false;
    items.forEach(function (it) {
      if (typeof it === "string" && it.indexOf("## ") === 0) {
        if (open) { html += "</ul>"; open = false; }
        html += "<h4>" + MD.inline(it.slice(3)) + "</h4>";
      } else {
        if (!open) { html += "<ul>"; open = true; }
        html += "<li>" + MD.inline(String(it)) + "</li>";
      }
    });
    return html + (open ? "</ul>" : "");
  };
  A.md = function (s) { return s ? MD.render(s) : ""; };
  // Collapsible section card. opts: {icon, cls, open, id}
  A.sec = function (title, body, opts) {
    opts = opts || {};
    if (!body) return "";
    return "<details class='sec " + (opts.cls || "") + "'" + (opts.open ? " open" : "") + (opts.id ? " id='" + opts.id + "'" : "") +
      "><summary><span class='sic'>" + A.ic(opts.icon || "info", 18) + "</span><span>" + title + "</span>" +
      A.ic("chevron", 18, "chev2") + "</summary><div class='body md'>" + body + "</div></details>";
  };
  A.levelOf = function (d) { var m = /^([ABCDS])\b/.exec(d.nemlit || ""); return m ? m[1] : ""; };
  A.srcBadge = function (z) {
    return z.source === "notes7"
      ? "<span class='badge ok'>" + A.ic("checkCircle", 12) + " STG 7th Ed. 2026 · your notes</span>"
      : "<span class='badge warn'>" + A.ic("alert", 12) + " 2021-based · verify vs 7th Ed.</span>";
  };
  A.key = function (type, id) { return type + ":" + id; };
  A.highlight = function (text, q) {
    if (!q) return esc(text);
    var i = text.toLowerCase().indexOf(q.toLowerCase());
    if (i < 0) return esc(text);
    return esc(text.slice(0, i)) + "<mark>" + esc(text.slice(i, i + q.length)) + "</mark>" + esc(text.slice(i + q.length));
  };
  A.matches = function (hay, q) { return hay.toLowerCase().indexOf(q.toLowerCase()) >= 0; };
  A.diseaseHay = function (z) { return [z.name, z.category, z.aka.join(" "), z.stg || ""].join(" "); };
  A.drugHay = function (d) { return [d.name, d.class, d.group, (d.uses || []).join(" ")].join(" "); };
  A.hue = function (cat) { return Icon.cat(cat)[1]; };
  A.initials = function (name) {
    var w = name.replace(/\(.*?\)/g, "").replace(/[^A-Za-z0-9 ]/g, " ").split(/\s+/).filter(Boolean);
    return ((w[0] || "?")[0] + (w[1] ? w[1][0] : (w[0] || "?")[1] || "")).toUpperCase();
  };
  A.avatar = function (name, cat, useIcon) {
    var c = Icon.cat(cat);
    return "<span class='avatar' style='--h:" + c[1] + "'>" + (useIcon ? A.ic(c[0], 20) : esc(A.initials(name))) + "</span>";
  };
  A.liDisease = function (z, q) {
    var st = A.S().studied[A.key("disease", z.id)] ? "<span class='tick'>" + A.ic("checkCircle", 18) + "</span>" : "";
    return "<li><a href='#/disease/" + z.id + "'>" + A.avatar(z.name, z.category, true) + "<div class='t'><b>" + A.highlight(z.name, q) +
      "</b><small>" + esc(z.category) + (z.stg ? " · " + esc(z.stg) : "") + "</small></div>" + st + A.ic("chevron", 16, "chev") + "</a></li>";
  };
  A.liDrug = function (d, q) {
    var st = A.S().studied[A.key("drug", d.id)] ? "<span class='tick'>" + A.ic("checkCircle", 18) + "</span>" : "";
    var lv = A.levelOf(d);
    return "<li><a href='#/drug/" + d.id + "'>" + A.avatar(Quiz.shortName(d), d.group) + "<div class='t'><b>" + A.highlight(Quiz.shortName(d), q) +
      "</b><small>" + esc(d.class) + "</small></div>" + (lv ? "<span class='badge lvl'>" + lv + "</span>" : "") + st + "</a></li>";
  };
  A.tile = function (href, icon, hue, title, sub) {
    return "<a class='tile' href='" + href + "'><span class='bubble' style='--h:" + hue + "'>" + A.ic(icon, 21) + "</span><b>" + title + "</b>" +
      (sub ? "<small>" + sub + "</small>" : "") + "</a>";
  };
  A.secTitle = function (t, link, linkText) {
    return "<div class='sec-title'><h3>" + t + "</h3>" + (link ? "<a href='" + link + "'>" + (linkText || "See all") + "</a>" : "") + "</div>";
  };
  A.empty = function (icon, text) { return "<div class='empty'>" + A.ic(icon, 40) + "<div>" + text + "</div></div>"; };

  // Multiple-choice question renderer. onAnswer(ok, picked) is called once.
  A.mcq = function (box, q, onAnswer, opts) {
    opts = opts || {};
    var letters = "ABCDEF";
    box.innerHTML = "<div class='quiz-q'>" + esc(q.q) + "</div>" + q.opts.map(function (o, k) {
      return "<button class='opt' data-k='" + k + "'><span class='letter'>" + letters[k] + "</span><span>" + esc(o) + "</span></button>";
    }).join("") + "<div class='after'></div>";
    var done = false;
    box.querySelectorAll(".opt").forEach(function (b) {
      b.addEventListener("click", function () {
        if (done) return; done = true;
        var picked = q.opts[+b.dataset.k], ok = picked === q.a;
        box.querySelectorAll(".opt").forEach(function (x) {
          var t = q.opts[+x.dataset.k];
          if (t === q.a) x.classList.add("right"); else if (x === b) x.classList.add("wrong");
        });
        var after = box.querySelector(".after");
        after.innerHTML = "<div class='explain'>" + (ok ? "<b>Correct.</b> " : "<b>Answer:</b> " + esc(q.a) + ". ") + esc(q.why || "") + "</div>";
        onAnswer(ok, picked, after);
      });
    });
  };

  // ---------- topic page actions ----------
  A.actbar = function (type, id) {
    var k = A.key(type, id), s = A.S();
    return "<div class='actbar'>" +
      "<button class='act" + (s.studied[k] ? " on" : "") + "' data-act='studied'>" + A.ic("checkCircle", 20) + "<span>" + (s.studied[k] ? "Studied" : "Mark done") + "</span></button>" +
      "<button class='act" + (s.bookmarks[k] ? " on" : "") + "' data-act='bookmark'>" + A.ic("bookmark", 20) + "<span>" + (s.bookmarks[k] ? "Saved" : "Save") + "</span></button>" +
      "<a class='act primary' href='#/quizrun/" + type + "/" + id + "'>" + A.ic("quiz", 20) + "<span>Quiz me</span></a>" +
      "<a class='act' href='#/flashrun/" + type + "/" + id + "'>" + A.ic("cards", 20) + "<span>Cards</span></a>" +
      "<button class='act' data-act='share'>" + A.ic("share", 20) + "<span>Share</span></button></div>";
  };
  A.noteBox = function (type, id) {
    var k = A.key(type, id);
    return A.sec("My notes", "<textarea class='in' id='mynote' placeholder='Your own notes, mnemonics, lecturer tips…'>" +
      esc(A.S().notes[k] || "") + "</textarea><p class='small muted'>Saved automatically on this phone.</p>", { icon: "edit", open: !!A.S().notes[k] });
  };
  A.wireTopic = function (type, id, shareText) {
    var k = A.key(type, id), view = A.view();
    view.addEventListener("click", function (e) {
      var b = e.target.closest("[data-act]"); if (!b) return;
      var a = b.dataset.act;
      if (a === "studied" || a === "bookmark") {
        var on = Store.toggle(a === "studied" ? "studied" : "bookmarks", k);
        b.classList.toggle("on", on);
        b.querySelector("span").textContent = a === "studied" ? (on ? "Studied" : "Mark done") : (on ? "Saved" : "Save");
        Store.markDay();
        A.toast(a === "studied" ? (on ? "Marked as studied" : "Unmarked") : (on ? "Saved to bookmarks" : "Removed from bookmarks"));
      } else if (a === "share") {
        if (window.AndroidApp && AndroidApp.share) AndroidApp.share(shareText);
        else if (navigator.share) navigator.share({ text: shareText });
        else A.toast("Sharing works in the Android app");
      } else if (a === "jump") {
        var t = document.getElementById(b.dataset.to);
        if (t) { t.open = true; t.scrollIntoView({ behavior: "smooth", block: "start" }); }
      }
    });
    var ta = A.$("#mynote");
    if (ta) ta.addEventListener("input", function () {
      if (this.value.trim()) A.S().notes[k] = this.value; else delete A.S().notes[k];
      Store.save();
    });
    Store.touch(k);
  };

  // ---------- router ----------
  var routes = [];
  A.route = function (re, fn, tab) { routes.push([re, fn, tab]); };
  A.go = function (h) { location.hash = h; };

  function render() {
    var h = location.hash.replace(/^#/, "") || "/";
    if (A.cleanup) { try { A.cleanup(); } catch (e) { /* ignore */ } A.cleanup = null; }
    var old = A.view(), fresh = old.cloneNode(false);
    old.parentNode.replaceChild(fresh, old);
    for (var i = 0; i < routes.length; i++) {
      var m = routes[i][0].exec(h);
      if (m) {
        document.querySelectorAll(".tabbar a").forEach(function (a) { a.classList.toggle("active", a.dataset.tab === routes[i][2]); });
        try { routes[i][1].apply(null, m.slice(1)); }
        catch (e) { fresh.innerHTML = A.empty("alert", "Something went wrong: " + esc(String(e))); if (window.console) console.error(e); }
        window.scrollTo(0, 0);
        return;
      }
    }
    A.setTitle("Not found", true);
    fresh.innerHTML = A.empty("search", "That page does not exist.");
  }

  A.applySettings = function () {
    var st = A.S().settings;
    var dark = st.theme === "dark" || (st.theme === "auto" && window.matchMedia && matchMedia("(prefers-color-scheme: dark)").matches);
    document.documentElement.dataset.theme = dark ? "dark" : "light";
    document.documentElement.style.setProperty("--fs", st.fs + "px");
  };

  // Android back: navigate inside the app first.
  window.appHandleBack = function () {
    var h = location.hash.replace(/^#/, "");
    if (h && h !== "/") { history.back(); return true; }
    return false;
  };
  // Called by the native side when the app is opened from a notification.
  window.appOpenRoute = function (r) { location.hash = "#" + r; };

  A.start = function () {
    // icons into static chrome
    A.$("#backBtn").innerHTML = A.ic("back", 24);
    A.$("#searchBtn").innerHTML = A.ic("search", 22);
    A.$("#brandDot").innerHTML = A.ic("pill", 18);
    var tabs = { home: "home", diseases: "disease", drugs: "pill", quiz: "quiz", more: "menu" };
    document.querySelectorAll(".tabbar a").forEach(function (a) {
      a.querySelector(".pillbg").innerHTML = A.ic(tabs[a.dataset.tab], 22);
    });
    A.$("#backBtn").addEventListener("click", function () { history.length > 1 ? history.back() : A.go("#/"); });
    A.$("#searchBtn").addEventListener("click", function () { A.go("#/search/"); });
    window.addEventListener("scroll", function () { A.$(".topbar").classList.toggle("scrolled", window.scrollY > 4); }, { passive: true });
    window.addEventListener("hashchange", render);
    if (window.matchMedia) matchMedia("(prefers-color-scheme: dark)").addListener(A.applySettings);
    A.applySettings();
    render();
  };
})();
