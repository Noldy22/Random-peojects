/* Main views: home, lists, disease/drug pages, search, notes, NEMLIT, bookmarks, progress, settings. */
(function () {
  var A = App, esc = A.esc, ic = A.ic;

  // ---------- home ----------
  function greeting() {
    var h = new Date().getHours();
    return h < 12 ? "Habari za asubuhi" : h < 16 ? "Habari za mchana" : "Habari za jioni";
  }
  function ring(pct) {
    var r = 26, c = 2 * Math.PI * r, off = c * (1 - pct / 100);
    return "<svg class='ring' width='68' height='68' viewBox='0 0 68 68'><circle cx='34' cy='34' r='" + r + "' fill='none' stroke='rgba(255,255,255,.22)' stroke-width='7'/>" +
      "<circle cx='34' cy='34' r='" + r + "' fill='none' stroke='#f5a524' stroke-width='7' stroke-linecap='round' stroke-dasharray='" + c.toFixed(1) +
      "' stroke-dashoffset='" + off.toFixed(1) + "' transform='rotate(-90 34 34)'/><text x='34' y='39' text-anchor='middle'>" + pct + "%</text></svg>";
  }

  function home() {
    A.setTitle("PharmRevise TZ", false);
    var s = A.S(), total = A.DIS.length + A.DRUGS.length;
    var studied = Object.keys(s.studied).length, pct = Math.round(100 * studied / total);
    var acc = s.quiz.answered ? Math.round(100 * s.quiz.correct / s.quiz.answered) + "%" : "—";
    var t = Course.today(), L = t.lesson, fact = Course.factOfDay();
    var dueCount = Quiz.due(Quiz.cards()).filter(function (c) { return s.cards[c.id]; }).length;
    var exam = s.settings.examDate ? Math.ceil((new Date(s.settings.examDate) - new Date(Store.today())) / 86400000) : null;
    var recent = s.recent.slice(0, 4).map(function (k) {
      var p = k.split(":"), o = p[0] === "drug" ? A.drugById[p[1]] : A.disById[p[1]];
      return o ? (p[0] === "drug" ? A.liDrug(o) : A.liDisease(o)) : "";
    }).join("");

    A.view().innerHTML =
      "<div class='hero'>" + ring(pct) + "<div class='greet'>" + greeting() + " 👋</div><h2>Let's learn something<br>new today</h2>" +
      "<div class='stats-row'><div class='chipstat'><b>" + ic("flame", 16) + " " + Store.streak() + "</b><span>day streak</span></div>" +
      "<div class='chipstat'><b>" + studied + "</b><span>topics studied</span></div>" +
      "<div class='chipstat'><b>" + acc + "</b><span>quiz accuracy</span></div></div></div>" +
      "<div class='search-box'>" + ic("search", 18) + "<input class='search' id='homeSearch' placeholder='Search diseases, drugs, NEMLIT, notes…' enterkeyhint='search'></div>" +
      A.secTitle("Today's lesson", "#/course", "Course map") +
      "<a class='lesson-card" + (t.doneToday ? " done" : "") + "' href='#/lesson/" + L.n + "'><span class='kicker'>" + ic("calendar", 14) + " Day " + (L.n + 1) +
      " of " + t.total + " · " + L.kind + "</span><h3>" + esc(L.title) + "</h3><div class='small muted' style='max-width:80%'>" +
      (t.doneToday ? "Done for today — great work! Tap to review or learn one more." : "About 3–5 minutes · short lesson + 3 quick questions") +
      "</div><span class='go'>" + ic(t.doneToday ? "check" : "play", 20) + "</span></a>" +
      (fact ? "<div class='fact' style='margin-top:12px'><div class='kicker'>" + ic("sparkle", 14) + " Did you know?</div><p>" + esc(fact.text) + "</p>" +
        (fact.topic && (A.drugById[fact.topic] || A.disById[fact.topic]) ? "<a class='small' href='#/" + (A.drugById[fact.topic] ? "drug/" : "disease/") + fact.topic + "'>Learn more →</a>" : "") + "</div>" : "") +
      (exam !== null && exam >= 0 ? "<div class='card countdown'>" + "<span class='bubble' style='--h:20'>" + ic("timer", 21) + "</span><div><b>" + exam + "</b> day(s) to your exam<div class='small muted'>" +
        esc(s.settings.examName || "Exam") + " · keep your streak going</div></div><span class='spacer'></span><a class='btn' href='#/exam'>Mock exam</a></div>" : "") +
      A.secTitle("Study tools") +
      "<div class='grid three'>" +
      A.tile("#/diseases", "disease", 168, "Diseases", A.DIS.length + " topics") +
      A.tile("#/drugs", "pill", 300, "Drugs", A.DRUGS.length + " monographs") +
      A.tile("#/quiz", "quiz", 210, "Quiz", "Practice") +
      A.tile("#/exam", "timer", 20, "Mock exam", "Timed") +
      A.tile("#/flash", "cards", 265, "Flashcards", dueCount ? dueCount + " due" : "Spaced") +
      A.tile("#/cases", "case", 330, "Cases", A.EX.cases.length + " scenarios") +
      A.tile("#/calc", "calc", 40, "Calculations", "Practice") +
      A.tile("#/law", "law", 250, "Pharmacy law", A.EX.law.length + " cards") +
      A.tile("#/interactions", "alert", 5, "Interactions", "Checker") +
      "</div>" +
      (recent ? A.secTitle("Continue where you left off") + "<div class='list-card'><ul class='list'>" + recent + "</ul></div>" : "") +
      "<div class='disclaimer'>" + ic("info", 18) + "<span>Study aid. Green badges = built from your 7th Edition (2026) notes; amber = 2021-based, verify against the 7th Edition.</span></div>";
    A.$("#homeSearch").addEventListener("keydown", function (e) {
      if (e.key === "Enter") A.go("#/search/" + encodeURIComponent(this.value));
    });
  }

  // ---------- lists ----------
  var listState = { dq: "", dcat: "", gq: "", ggroup: "" };

  function listView(opts) {
    var cats = A.groupBy(opts.items, opts.groupOf).map(function (g) { return g[0]; });
    A.view().innerHTML = "<div class='search-box'>" + ic("search", 18) + "<input class='search' id='q' placeholder='" + opts.placeholder + "' value='" + esc(listState[opts.qKey]) + "'></div>" +
      "<div class='chips' id='cats'><button class='chip" + (listState[opts.cKey] ? "" : " on") + "' data-c=''>All</button>" +
      cats.map(function (c) { return "<button class='chip" + (listState[opts.cKey] === c ? " on" : "") + "' data-c='" + esc(c) + "'>" + esc(c) + "</button>"; }).join("") +
      "</div><div id='res'></div>";
    function draw() {
      var q = listState[opts.qKey].trim();
      var list = opts.items.filter(function (x) { return (!listState[opts.cKey] || opts.groupOf(x) === listState[opts.cKey]) && (!q || A.matches(opts.hay(x), q)); });
      A.$("#res").innerHTML = list.length ? A.groupBy(list, opts.groupOf).map(function (g) {
        return "<div class='group-h'>" + esc(g[0]) + " · " + g[1].length + "</div><div class='list-card'><ul class='list'>" +
          g[1].sort(function (a, b) { return a.name.localeCompare(b.name); }).map(function (x) { return opts.li(x, q); }).join("") + "</ul></div>";
      }).join("") : A.empty("search", "No match.");
    }
    A.$("#q").addEventListener("input", function () { listState[opts.qKey] = this.value; draw(); });
    A.$("#cats").addEventListener("click", function (e) {
      var b = e.target.closest(".chip"); if (!b) return;
      listState[opts.cKey] = b.dataset.c;
      [].forEach.call(this.children, function (c) { c.classList.toggle("on", c === b); });
      draw();
    });
    draw();
  }
  function diseases() {
    A.setTitle("Diseases", false);
    listView({ items: A.DIS, groupOf: function (z) { return z.category; }, hay: A.diseaseHay, li: A.liDisease, qKey: "dq", cKey: "dcat", placeholder: "Search conditions, synonyms, Swahili…" });
  }
  function drugs() {
    A.setTitle("Drugs", false);
    listView({ items: A.DRUGS, groupOf: function (d) { return d.group; }, hay: A.drugHay, li: A.liDrug, qKey: "gq", cKey: "ggroup", placeholder: "Search drug name, class or use…" });
  }

  // ---------- disease page ----------
  function disease(id) {
    var z = A.disById[id];
    if (!z) return A.go("#/diseases");
    A.setTitle(z.name, true);
    var notes7 = z.source === "notes7", hue = A.hue(z.category);
    var drugChips = (z.drugs || []).map(function (did) {
      var d = A.drugById[did];
      return "<a class='chip link' href='#/drug/" + did + "'>" + esc(Quiz.shortName(d)) + (A.levelOf(d) ? " · " + A.levelOf(d) : "") + "</a>";
    }).join("");
    var feat = notes7
      ? (z.signsMd ? "<h4>Signs</h4>" + A.md(z.signsMd) : "") + (z.symptomsMd ? "<h4>Symptoms</h4>" + A.md(z.symptomsMd) : "")
      : A.ul(z.features);
    var shareText = z.name + "\n\nPharmacist advice:\n- " + (z.advice || []).join("\n- ") + "\n\n— PharmRevise TZ";
    var jumps = [["s-over", "Overview"], ["s-feat", "Features"], ["s-tx", "Treatment"], ["s-adv", "Advice"], ["s-danger", "Danger signs"], ["s-pearl", "Pearls"]];
    A.view().innerHTML =
      "<div class='topic-head' style='--h:" + hue + "'><div class='row'>" + A.avatar(z.name, z.category, true) + "<div class='row wrap' style='gap:6px'>" + A.srcBadge(z) + "</div></div>" +
      "<h2>" + esc(z.name) + "</h2><div class='sub'>" + esc(z.category) + (z.stg ? " · " + esc(z.stg) : "") + "</div>" +
      (z.aka.length ? "<div class='sub small' style='margin-top:4px'>Also: " + esc(z.aka.slice(0, 6).join(", ")) + "</div>" : "") + "</div>" +
      A.actbar("disease", id) +
      "<div class='jump'><div class='chips'>" + jumps.map(function (j) { return "<button class='chip' data-act='jump' data-to='" + j[0] + "'>" + j[1] + "</button>"; }).join("") + "</div></div>" +
      A.sec("Overview", notes7 ? A.md(z.intro) : (z.summary ? "<p>" + MD.inline(z.summary) + "</p>" : ""), { icon: "book", open: true, id: "s-over" }) +
      A.sec("Causes & etiology", notes7 ? A.md(z.etiologyMd) : A.ul(z.causes), { icon: "bug" }) +
      A.sec("Risk factors", notes7 ? A.md(z.riskMd) : A.ul(z.risk), { icon: "alert" }) +
      A.sec("Pathophysiology", notes7 ? A.md(z.pathoMd) : "", { icon: "flask" }) +
      A.sec("Clinical features", feat, { icon: "eye", open: true, id: "s-feat" }) +
      A.sec("Investigations & diagnosis", A.ul(z.investigations) + (z.diagnosis ? "<p><b>Diagnosis:</b> " + MD.inline(z.diagnosis) + "</p>" : ""), { icon: "search" }) +
      A.sec("Non-drug management", notes7 ? A.md(z.nonpharmMd) : A.ul(z.nonpharm), { icon: "heart" }) +
      A.sec("Drug treatment" + (notes7 ? " · STG 7th Ed." : ""), notes7 ? A.md(z.pharmMd) : A.ul(z.treatment), { icon: "pill", open: true, id: "s-tx" }) +
      A.sec("Special groups", A.ul(z.special), { icon: "baby" }) +
      A.sec("Complications", A.ul(z.complications), { icon: "chart" }) +
      A.sec("Danger signs & referral", A.ul(z.danger), { icon: "alert", cls: "alert", open: true, id: "s-danger" }) +
      A.sec("Pharmacist advice to the patient", A.ul(z.advice), { icon: "info", cls: "advice", open: true, id: "s-adv" }) +
      A.sec("Exam pearls", A.ul(z.pearls), { icon: "star", cls: "pearl", open: true, id: "s-pearl" }) +
      A.sec("What changed from the 2021 edition", z.changes ? A.md(z.changes) : "", { icon: "swap", cls: "changes" }) +
      (drugChips ? A.secTitle("Medicines for this condition") + "<div class='pill-row'>" + drugChips + "</div>" : "") +
      A.noteBox("disease", id) +
      (z.notesFile ? "<a class='btn block' href='#/note/" + z.notesFile + "'>" + ic("notes", 18) + " Open the full class note</a>" : "");
    A.wireTopic("disease", id, shareText);
  }

  // ---------- drug page ----------
  function ddiHtml(list, food) {
    if (!list || !list.length) return "";
    return list.map(function (x) {
      if (x.note) return "<p class='muted'>" + esc(x.note) + "</p>";
      return "<div class='ddi" + (food ? " food" : "") + "'><b>" + esc(x.with) + "</b>" + esc(x.effect) +
        (x.action ? "<div class='act2'><b>What to do:</b> " + esc(x.action) + "</div>" : "") + "</div>";
    }).join("");
  }
  function drug(id) {
    var d = A.drugById[id];
    if (!d) return A.go("#/drugs");
    A.setTitle(Quiz.shortName(d), true);
    var lv = A.levelOf(d), hue = A.hue(d.group);
    var dis = (d.diseases || []).map(function (zid) { return "<a class='chip link' href='#/disease/" + zid + "'>" + esc(A.disById[zid].name) + "</a>"; }).join("");
    var kv = "<dl class='kv'><dt>Class</dt><dd>" + esc(d.class) + "</dd><dt>NEMLIT 2021</dt><dd>" + esc(d.nemlit || "—") + "</dd>" +
      "<dt>Forms</dt><dd>" + esc(d.forms || "—") + "</dd>" + (d.storage ? "<dt>Storage</dt><dd>" + esc(d.storage) + "</dd>" : "") + "</dl>";
    var special = "<dl class='kv'>" + (d.preg ? "<dt>Pregnancy</dt><dd>" + esc(d.preg) + "</dd>" : "") + (d.lact ? "<dt>Breastfeeding</dt><dd>" + esc(d.lact) + "</dd>" : "") +
      (d.renal ? "<dt>Kidney</dt><dd>" + esc(d.renal) + "</dd>" : "") + (d.hepatic ? "<dt>Liver</dt><dd>" + esc(d.hepatic) + "</dd>" : "") + "</dl>";
    var shareText = Quiz.shortName(d) + " — patient advice:\n- " + (d.advice || []).join("\n- ") + "\n\n— PharmRevise TZ";
    var jumps = [["s-moa", "Mechanism"], ["s-dose", "Dosing"], ["s-ddi", "Interactions"], ["s-food", "Food"], ["s-adv", "Counselling"], ["s-pearl", "Pearls"]];
    A.view().innerHTML =
      "<div class='topic-head' style='--h:" + hue + "'><div class='row'>" + A.avatar(Quiz.shortName(d), d.group) + "<div class='row wrap' style='gap:6px'><span class='badge'>" + esc(d.group) + "</span>" +
      (lv ? "<span class='badge lvl'>NEMLIT level " + lv + "</span>" : "") + "</div></div>" +
      "<h2>" + esc(d.name) + "</h2><div class='sub'>" + esc(d.class) + "</div></div>" +
      A.actbar("drug", id) +
      "<div class='jump'><div class='chips'>" + jumps.map(function (j) { return "<button class='chip' data-act='jump' data-to='" + j[0] + "'>" + j[1] + "</button>"; }).join("") + "</div></div>" +
      "<div class='card'>" + kv + "</div>" +
      A.sec("Mechanism of action", "<p>" + MD.inline(d.moa || "") + "</p>", { icon: "flask", open: true, id: "s-moa" }) +
      A.sec("Indications", A.ul(d.uses), { icon: "target", open: true }) +
      A.sec("Dosing", A.ul(d.dose), { icon: "calc", open: true, id: "s-dose" }) +
      A.sec("Contraindications", A.ul(d.ci), { icon: "x" }) +
      A.sec("Side effects", A.ul(d.se), { icon: "alert" }) +
      A.sec("Drug–drug interactions", ddiHtml(d.ddi), { icon: "swap", cls: "alert", open: true, id: "s-ddi" }) +
      A.sec("Food & alcohol", ddiHtml(d.food, true), { icon: "drop", id: "s-food" }) +
      A.sec("Pregnancy, breastfeeding, kidney & liver", special, { icon: "baby" }) +
      A.sec("Monitoring", A.ul(d.monitor), { icon: "chart" }) +
      A.sec("Patient counselling", A.ul(d.advice), { icon: "info", cls: "advice", open: true, id: "s-adv" }) +
      A.sec("Exam pearls", A.ul(d.pearls), { icon: "star", cls: "pearl", open: true, id: "s-pearl" }) +
      (dis ? A.secTitle("Used in") + "<div class='pill-row'>" + dis + "</div>" : "") +
      A.noteBox("drug", id) +
      "<a class='btn block' href='#/interactions/" + id + "'>" + ic("alert", 18) + " Check interactions with other drugs</a>";
    A.wireTopic("drug", id, shareText);
  }

  // ---------- search ----------
  function search(q) {
    q = decodeURIComponent(q || "");
    A.setTitle("Search", true);
    A.view().innerHTML = "<div class='search-box'>" + ic("search", 18) + "<input class='search' id='sq' placeholder='Search everything…' value='" + esc(q) + "'></div><div id='res'></div>";
    var input = A.$("#sq");
    function draw() {
      var v = input.value.trim();
      if (v.length < 2) { A.$("#res").innerHTML = A.empty("search", "Type at least 2 letters."); return; }
      function nameFirst(nameOf) { return function (a, b) { return (A.matches(nameOf(b), v) ? 1 : 0) - (A.matches(nameOf(a), v) ? 1 : 0); }; }
      var dz = A.DIS.filter(function (z) { return A.matches(A.diseaseHay(z), v); }).sort(nameFirst(function (z) { return z.name + " " + z.aka.join(" "); }));
      var dr = A.DRUGS.filter(function (d) { return A.matches(A.drugHay(d), v); }).sort(nameFirst(function (d) { return d.name; }));
      var nm = A.NEM.filter(function (n) { return A.matches(n.name, v); }).slice(0, 15);
      var nt = A.NOTES.filter(function (n) { return A.matches(n.md, v); }).map(function (n) {
        var i = n.md.toLowerCase().indexOf(v.toLowerCase());
        return { n: n, snip: n.md.slice(Math.max(0, i - 60), i + 80).replace(/[#*|>\\]/g, " ") };
      });
      var html = "";
      if (dz.length) html += "<div class='group-h'>Diseases · " + dz.length + "</div><div class='list-card'><ul class='list'>" + dz.map(function (z) { return A.liDisease(z, v); }).join("") + "</ul></div>";
      if (dr.length) html += "<div class='group-h'>Drugs · " + dr.length + "</div><div class='list-card'><ul class='list'>" + dr.map(function (d) { return A.liDrug(d, v); }).join("") + "</ul></div>";
      if (nm.length) html += "<div class='group-h'>NEMLIT 2021</div><div class='list-card'><ul class='list'>" + nm.map(function (n) {
        return "<li><div class='item'><div class='t'><b>" + A.highlight(n.name, v) + "</b><small>" + esc(n.forms) + "</small></div><span class='badge lvl'>" + n.level + "</span></div></li>";
      }).join("") + "</ul></div>";
      if (nt.length) html += "<div class='group-h'>In your notes · " + nt.length + "</div><div class='list-card'><ul class='list'>" + nt.map(function (x) {
        return "<li><a href='#/note/" + x.n.id + "/" + encodeURIComponent(v) + "'><span class='avatar' style='--h:200'>" + ic("notes", 18) + "</span><div class='t'><b>" + esc(x.n.title) +
          "</b><small style='white-space:normal'>…" + A.highlight(x.snip, v) + "…</small></div></a></li>";
      }).join("") + "</ul></div>";
      A.$("#res").innerHTML = html || A.empty("search", "Nothing found for “" + esc(v) + "”.");
    }
    input.addEventListener("input", function () { clearTimeout(draw._t); draw._t = setTimeout(draw, 200); });
    draw();
    if (!q) input.focus();
  }

  // ---------- notes ----------
  function notes() {
    A.setTitle("My class notes", true);
    A.view().innerHTML = "<p class='small muted'>Your Google Drive study notes, available offline.</p>" +
      A.groupBy(A.NOTES, function (n) { return n.group; }).map(function (g) {
        return "<div class='group-h'>" + esc(g[0]) + "</div><div class='list-card'><ul class='list'>" + g[1].map(function (n) {
          return "<li><a href='#/note/" + n.id + "'><span class='avatar' style='--h:" + (g[0].indexOf("Law") >= 0 ? 250 : 168) + "'>" + ic("notes", 18) + "</span><div class='t'><b>" + esc(n.title) +
            "</b><small>" + Math.max(1, Math.round(n.md.length / 1500)) + " min read</small></div>" + ic("chevron", 16, "chev") + "</a></li>";
        }).join("") + "</ul></div>";
      }).join("");
  }
  function note(id, q) {
    var n = A.noteById[id];
    if (!n) return A.go("#/notes");
    A.setTitle(n.title, true);
    A.view().innerHTML = "<div class='search-box'>" + ic("search", 18) + "<input class='search' id='fq' placeholder='Find in this note…' value='" + esc(q || "") + "'></div><div class='card md' id='nb'>" + MD.render(n.md) + "</div>";
    var nb = A.$("#nb"), base = nb.innerHTML;
    function find() {
      var v = A.$("#fq").value.trim();
      nb.innerHTML = base;
      if (v.length < 3) return;
      var re = new RegExp("(" + v.replace(/[.*+?^${}()|[\]\\]/g, "\\$&") + ")(?![^<]*>)", "gi");
      nb.innerHTML = base.replace(re, "<mark>$1</mark>");
      var m = nb.querySelector("mark"); if (m) m.scrollIntoView({ block: "center" });
    }
    A.$("#fq").addEventListener("change", find);
    if (q) find();
  }

  // ---------- NEMLIT ----------
  var nemState = { q: "", lvl: "" };
  function nemlit() {
    A.setTitle("NEMLIT 2021", true);
    A.view().innerHTML = "<div class='search-box'>" + ic("search", 18) + "<input class='search' id='q' placeholder='Search medicine or dosage form…' value='" + esc(nemState.q) + "'></div>" +
      "<div class='chips' id='lv'>" + ["", "A", "B", "C", "D", "S"].map(function (l) {
        return "<button class='chip" + (nemState.lvl === l ? " on" : "") + "' data-l='" + l + "'>" + (l ? "Level " + l : "All levels") + "</button>";
      }).join("") + "</div>" +
      "<div class='disclaimer'>" + ic("info", 18) + "<span>A dispensary · B health centre · C district · D regional · S specialist. Prescribers: ACO A; CO A–B; AMO A–C; MO A–D; specialist all. Read automatically from the 2021 PDF — a few rows may be merged.</span></div><div id='res'></div>";
    function draw() {
      var q = nemState.q.trim();
      var list = A.NEM.filter(function (n) { return (!nemState.lvl || n.level === nemState.lvl) && (!q || A.matches(n.name + " " + n.forms + " " + n.section, q)); });
      var shown = list.slice(0, 300);
      A.$("#res").innerHTML = (list.length ? A.groupBy(shown, function (n) { return n.section || "Other"; }).map(function (g) {
        return "<div class='group-h'>" + esc(g[0]) + "</div><div class='list-card'><ul class='list'>" + g[1].map(function (n) {
          return "<li><div class='item'><div class='t'><b>" + A.highlight(n.name, q) + "</b><small style='white-space:normal'>" + esc(n.forms) + "</small></div><span class='badge lvl'>" + n.level + "</span></div></li>";
        }).join("") + "</ul></div>";
      }).join("") : A.empty("search", "No match.")) + (list.length > 300 ? "<p class='small muted center'>Showing 300 of " + list.length + " — refine your search.</p>" : "");
    }
    A.$("#q").addEventListener("input", function () { nemState.q = this.value; draw(); });
    A.$("#lv").addEventListener("click", function (e) {
      var b = e.target.closest(".chip"); if (!b) return; nemState.lvl = b.dataset.l;
      [].forEach.call(this.children, function (c) { c.classList.toggle("on", c === b); }); draw();
    });
    draw();
  }

  // ---------- bookmarks / progress ----------
  function bookmarks() {
    A.setTitle("Bookmarks & my notes", true);
    var s = A.S();
    function items(map) {
      return Object.keys(map).sort(function (a, b) { return (map[b] > map[a]) ? 1 : -1; }).map(function (k) {
        var p = k.split(":"), o = p[0] === "drug" ? A.drugById[p[1]] : A.disById[p[1]];
        return o ? (p[0] === "drug" ? A.liDrug(o) : A.liDisease(o)) : "";
      }).join("");
    }
    var b = items(s.bookmarks), n = items(s.notes);
    A.view().innerHTML = A.secTitle("Saved topics") + (b ? "<div class='list-card'><ul class='list'>" + b + "</ul></div>" : A.empty("bookmark", "Tap Save on any disease or drug.")) +
      A.secTitle("Topics with my notes") + (n ? "<div class='list-card'><ul class='list'>" + n + "</ul></div>" : A.empty("edit", "Add personal notes at the bottom of any topic."));
  }

  function progress() {
    A.setTitle("My progress", true);
    var s = A.S(), bt = s.quiz.byTopic, cs = Course.state(), total = Course.lessons().length;
    var studiedD = A.DIS.filter(function (z) { return s.studied[A.key("disease", z.id)]; }).length;
    var studiedG = A.DRUGS.filter(function (d) { return s.studied[A.key("drug", d.id)]; }).length;
    var cats = A.groupBy(A.DIS, function (z) { return z.category; }).map(function (g) {
      var n = g[1].filter(function (z) { return s.studied[A.key("disease", z.id)]; }).length;
      return "<div class='row small' style='margin-top:8px'><span class='spacer'>" + esc(g[0]) + "</span><span class='muted'>" + n + "/" + g[1].length + "</span></div><div class='progress'><i style='width:" + Math.round(100 * n / g[1].length) + "%'></i></div>";
    }).join("");
    var weak = Object.keys(bt).filter(function (k) { return bt[k].a >= 2; }).sort(function (a, b) { return bt[a].c / bt[a].a - bt[b].c / bt[b].a; }).slice(0, 8).map(function (k) {
      var o = A.disById[k] || A.drugById[k], nm = o ? (o.class ? Quiz.shortName(o) : o.name) : (k === "law" ? "Pharmacy law" : k);
      var href = A.disById[k] ? "#/disease/" + k : A.drugById[k] ? "#/drug/" + k : "#/law";
      return "<li><a href='" + href + "'><div class='t'><b>" + esc(nm) + "</b><small>" + bt[k].c + "/" + bt[k].a + " correct</small></div><span class='badge warn'>" + Math.round(100 * bt[k].c / bt[k].a) + "%</span></a></li>";
    }).join("");
    var hist = s.quiz.history.slice(0, 10).map(function (h) {
      return "<li><div class='item'><div class='t'><b>" + esc(h.label) + "</b><small>" + new Date(h.t).toLocaleDateString() + "</small></div><span class='badge'>" + h.score + "/" + h.n + "</span></div></li>";
    }).join("");
    A.view().innerHTML = "<div class='card'><div class='stats'><div class='stat'><b>" + cs.next + "</b><span class='small muted'>lessons of " + total + "</span></div>" +
      "<div class='stat'><b>" + studiedD + "</b><span class='small muted'>diseases studied</span></div>" +
      "<div class='stat'><b>" + studiedG + "</b><span class='small muted'>drugs studied</span></div></div>" +
      "<div class='progress' style='margin-top:10px'><i style='width:" + Math.round(100 * cs.next / total) + "%'></i></div><div class='small muted center'>Daily course " + Math.round(100 * cs.next / total) + "% complete · " + Store.streak() + "-day streak</div></div>" +
      "<div class='card'><h2>Diseases studied by category</h2>" + cats + "</div>" +
      "<div class='card'><h2>Weakest quiz topics</h2>" + (weak ? "<ul class='list'>" + weak + "</ul><a class='btn primary block' href='#/quizrun/weak/x'>Practise weak topics</a>" : "<p class='muted'>Answer some quizzes to see this.</p>") + "</div>" +
      (hist ? "<div class='card'><h2>Recent quizzes & exams</h2><ul class='list'>" + hist + "</ul></div>" : "");
  }

  // ---------- more / settings / about ----------
  function more() {
    A.setTitle("More", false);
    var rows = [
      ["#/course", "calendar", 168, "Daily course", "Your step-by-step learning path"],
      ["#/reminders", "bell", 40, "Reminders", "Daily notification for your lesson"],
      ["#/notes", "notes", 200, "My class notes", "Offline copies of your Drive notes"],
      ["#/nemlit", "list", 210, "NEMLIT 2021 browser", "Medicines, forms and levels of use"],
      ["#/law", "law", 250, "Pharmacy law", "Flashcards, quiz and notes"],
      ["#/cases", "case", 330, "Clinical cases", "Patient scenarios"],
      ["#/calc", "calc", 40, "Calculations practice", "Doses, dilutions, rates"],
      ["#/tools", "flask", 120, "Dose calculators", "Paediatric, ALu, artesunate, TB, CrCl…"],
      ["#/interactions", "alert", 5, "Interaction checker", "Drug–drug and food"],
      ["#/bookmarks", "bookmark", 300, "Bookmarks & my notes", "Saved topics"],
      ["#/progress", "chart", 150, "My progress", "Course, studied topics, quiz performance"],
      ["#/settings", "settings", 220, "Settings", "Theme, text size, exam date, backup"],
      ["#/about", "info", 190, "About & sources", "Editions, disclaimer"]
    ];
    A.view().innerHTML = "<div class='list-card' style='margin-top:8px'><ul class='list'>" + rows.map(function (r) {
      return "<li><a href='" + r[0] + "'><span class='avatar' style='--h:" + r[2] + "'>" + ic(r[1], 19) + "</span><div class='t'><b>" + r[3] + "</b><small>" + r[4] + "</small></div>" + ic("chevron", 16, "chev") + "</a></li>";
    }).join("") + "</ul></div>";
  }

  function settings() {
    A.setTitle("Settings", true);
    var st = A.S().settings;
    A.view().innerHTML = "<div class='card'><h2>Appearance</h2><label class='f'>Theme</label><select class='in' id='th'>" +
      [["auto", "Follow phone"], ["light", "Light"], ["dark", "Dark"]].map(function (o) { return "<option value='" + o[0] + "'" + (st.theme === o[0] ? " selected" : "") + ">" + o[1] + "</option>"; }).join("") +
      "</select><label class='f'>Text size: <span id='fsv'>" + st.fs + "</span>px</label><input type='range' min='14' max='22' value='" + st.fs + "' id='fs' style='width:100%;accent-color:var(--brand)'></div>" +
      "<div class='card'><h2>Exam countdown</h2><label class='f'>Exam name</label><input class='in' id='en' placeholder='e.g. Pharmacy Council licensing exam' value='" + esc(st.examName || "") + "'>" +
      "<label class='f'>Exam date</label><input class='in' id='ed' type='date' value='" + esc(st.examDate || "") + "'></div>" +
      "<div class='card'><h2>Backup</h2><p class='small muted'>Copy your progress, bookmarks and notes to keep them safe or move to a new phone.</p>" +
      "<div class='actions'><button class='btn' id='exp'>Copy backup text</button><button class='btn' id='imp'>Restore from text</button></div>" +
      "<textarea class='in' id='bk' placeholder='Backup text appears here / paste backup to restore' hidden></textarea></div>" +
      "<div class='card'><h2>Reset</h2><button class='btn danger' id='rst'>Erase all progress on this phone</button></div>";
    A.$("#th").addEventListener("change", function () { st.theme = this.value; Store.save(); A.applySettings(); });
    A.$("#fs").addEventListener("input", function () { st.fs = +this.value; A.$("#fsv").textContent = st.fs; Store.save(); A.applySettings(); });
    A.$("#en").addEventListener("input", function () { st.examName = this.value; Store.save(); });
    A.$("#ed").addEventListener("change", function () { st.examDate = this.value; Store.save(); A.toast("Exam date saved"); });
    A.$("#exp").addEventListener("click", function () {
      var t = A.$("#bk"); t.hidden = false; t.value = Store.exportJson(); t.select();
      try { document.execCommand("copy"); A.toast("Backup copied"); } catch (e) { A.toast("Select and copy the text"); }
    });
    A.$("#imp").addEventListener("click", function () {
      var t = A.$("#bk");
      if (t.hidden || !t.value.trim()) { t.hidden = false; t.value = ""; t.focus(); A.toast("Paste your backup, then tap Restore again"); return; }
      try { Store.importJson(t.value); A.toast("Restored"); A.applySettings(); } catch (e) { A.toast("That backup text is not valid"); }
    });
    A.$("#rst").addEventListener("click", function () { if (confirm("Erase all progress, bookmarks and notes?")) { Store.reset(); A.applySettings(); A.toast("Reset done"); } });
  }

  function about() {
    A.setTitle("About & sources", true);
    var c = A.META.counts;
    A.view().innerHTML = "<div class='card md'><h2>PharmRevise TZ v1.1</h2><p>An offline revision companion for pharmacy in Tanzania: revise by disease or by drug, learn a little every day, test yourself, and keep your class notes in your pocket.</p>" +
      "<h3>Content</h3><ul><li>" + c.diseases + " disease topics and " + c.drugs + " drug monographs</li><li>" + Course.lessons().length + " daily lessons and " + c.facts + " “Did you know?” facts</li><li>" + c.mcqs + " exam-style MCQs, " + c.cases + " clinical cases, " + c.law + " law flashcards, plus auto-generated questions</li><li>" + c.nemlit + " NEMLIT 2021 entries and " + c.notes + " class-note documents</li></ul>" +
      "<h3>Sources & editions</h3><ul>" +
      "<li><b>STG/NEMLIT 7th Edition (2026)</b> — green-badge topics come from your class notes, written from the 7th Edition, including “what changed from 2021”.</li>" +
      "<li><b>STG/NEMLIT 6th Edition (2021)</b> — supplied the NEMLIT list and Chapter 1. Amber-badge topics follow the 2021 STG, WHO/IMCI and national programme guidelines — verify against the 7th Edition.</li>" +
      "<li>Drug monographs follow standard references and STG dosing where available. Law content comes from your Forensic Pharmacy notes.</li></ul>" +
      "<blockquote>Study aid, not a clinical reference. Always confirm with the current STG/NEMLIT, product information and your facilitators.</blockquote>" +
      "<p class='small'>Data built " + esc(A.META.built || "") + ".</p></div>";
  }

  // ---------- tools & interactions ----------
  function interactions(pre) {
    A.setTitle("Interaction checker", true);
    A.view().innerHTML = "<div id='ix'></div>";
    Tools.checker(A.$("#ix"));
    if (pre && A.drugById[pre]) {
      var ev = document.createElement("div"); ev.dataset.add = pre; A.$("#ix").appendChild(ev); ev.click(); ev.remove();
    }
  }
  function tools() {
    A.setTitle("Dose calculators", true);
    A.view().innerHTML = "<div class='list-card' style='margin-top:8px'><ul class='list'>" + Tools.list.map(function (t, i) {
      return "<li><a href='#/tool/" + t.id + "'><span class='avatar' style='--h:" + (i * 37 % 360) + "'>" + t.icon + "</span><div class='t'><b>" + esc(t.title) + "</b></div>" + ic("chevron", 16, "chev") + "</a></li>";
    }).join("") + "</ul></div><div class='disclaimer'>" + ic("info", 18) + "<span>Calculators are for learning. Always double-check doses against the STG/NEMLIT and the product leaflet.</span></div>";
  }
  function tool(id) {
    var t = Tools.list.filter(function (x) { return x.id === id; })[0];
    if (!t) return A.go("#/tools");
    A.setTitle(t.title, true);
    A.view().innerHTML = "<div class='card'>" + t.html + "</div>";
    A.view().querySelectorAll("input,select").forEach(function (el) { el.addEventListener("input", t.calc); el.addEventListener("change", t.calc); });
  }

  A.route(/^\/?$/, home, "home");
  A.route(/^\/diseases$/, diseases, "diseases");
  A.route(/^\/disease\/([\w-]+)$/, disease, "diseases");
  A.route(/^\/drugs$/, drugs, "drugs");
  A.route(/^\/drug\/([\w-]+)$/, drug, "drugs");
  A.route(/^\/search\/?(.*)$/, search, "home");
  A.route(/^\/notes$/, notes, "more");
  A.route(/^\/note\/([\w-]+)\/?(.*)$/, function (id, q) { note(id, decodeURIComponent(q || "")); }, "more");
  A.route(/^\/nemlit$/, nemlit, "more");
  A.route(/^\/bookmarks$/, bookmarks, "more");
  A.route(/^\/progress$/, progress, "more");
  A.route(/^\/more$/, more, "more");
  A.route(/^\/settings$/, settings, "more");
  A.route(/^\/about$/, about, "more");
  A.route(/^\/interactions\/?([\w-]*)$/, interactions, "more");
  A.route(/^\/tools$/, tools, "more");
  A.route(/^\/tool\/([\w-]+)$/, tool, "more");
})();
