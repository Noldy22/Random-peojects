/* Study views: quiz, flashcards, mock exam, calculations, cases, law, daily course, reminders. */
(function () {
  var A = App, esc = A.esc, ic = A.ic;

  function labelFor(type, id) {
    if (type === "disease") return A.disById[id].name;
    if (type === "drug") return Quiz.shortName(A.drugById[id]);
    if (type === "category" || type === "group") return id;
    return { law: "Pharmacy law", bank: "Exam-style MCQs", weak: "Weak topics", all: "Mixed quiz" }[type] || "Quiz";
  }
  function topicLink(t) {
    return A.disById[t] ? "#/disease/" + t : A.drugById[t] ? "#/drug/" + t : t === "law" ? "#/law" : "";
  }
  function topicGroup(t) {
    if (A.disById[t]) return A.disById[t].category;
    if (A.drugById[t]) return "Drugs: " + A.drugById[t].group;
    return t === "law" ? "Pharmacy law" : "Other";
  }

  // ---------- quiz ----------
  function quizMenu() {
    A.setTitle("Quiz", false);
    var s = A.S().quiz;
    var cats = A.groupBy(A.DIS, function (z) { return z.category; }).map(function (g) { return g[0]; });
    var groups = A.groupBy(A.DRUGS, function (d) { return d.group; }).map(function (g) { return g[0]; });
    A.view().innerHTML =
      "<div class='card'><div class='stats'><div class='stat'><b>" + s.answered + "</b><span class='small muted'>answered</span></div>" +
      "<div class='stat'><b>" + (s.answered ? Math.round(100 * s.correct / s.answered) : 0) + "%</b><span class='small muted'>correct</span></div>" +
      "<div class='stat'><b>" + Store.streak() + "</b><span class='small muted'>day streak</span></div></div></div>" +
      "<a class='btn primary block lg' href='#/quizrun/all/x'>" + ic("play", 18) + " Quick mixed quiz · 10 questions</a>" +
      "<div class='grid' style='margin-top:12px'>" +
      A.tile("#/exam", "timer", 20, "Mock exam", "Timed, licensing-style") +
      A.tile("#/quizrun/bank/x", "notes", 210, "Exam MCQs", A.META.counts.mcqs + " hand-written") +
      A.tile("#/cases", "case", 330, "Clinical cases", "Step-by-step scenarios") +
      A.tile("#/calc", "calc", 40, "Calculations", "Doses, dilutions, rates") +
      A.tile("#/quizrun/weak/x", "target", 0, "Weak topics", "Below 70% correct") +
      A.tile("#/flash", "cards", 265, "Flashcards", "Spaced repetition") +
      "</div>" +
      A.secTitle("By disease category") + "<div class='chips wrap'>" +
      cats.map(function (c) { return "<a class='chip' href='#/quizrun/category/" + encodeURIComponent(c) + "'>" + esc(c) + "</a>"; }).join("") + "</div>" +
      A.secTitle("By drug group") + "<div class='chips wrap'>" +
      groups.map(function (c) { return "<a class='chip' href='#/quizrun/group/" + encodeURIComponent(c) + "'>" + esc(c) + "</a>"; }).join("") + "</div>" +
      A.secTitle("Pharmacy law") + "<div class='chips wrap'><a class='chip link' href='#/quizrun/law/x'>Law quiz</a><a class='chip link' href='#/flashrun/law/x'>Law flashcards</a></div>";
  }

  function quizRun(type, id) {
    id = decodeURIComponent(id || "");
    var label = labelFor(type, id);
    A.setTitle(label, true);
    var qs = Quiz.build({ type: type, id: id }, 10);
    if (!qs.length) { A.view().innerHTML = A.empty("quiz", "No questions for this selection yet. Try a mixed quiz."); return; }
    var i = 0, score = 0, wrong = [];
    function show() {
      if (i >= qs.length) return finish();
      var q = qs[i];
      A.view().innerHTML = "<div class='q-head'><span class='small muted'>" + (i + 1) + "/" + qs.length + "</span><div class='progress'><i style='width:" +
        Math.round(100 * i / qs.length) + "%'></i></div><span class='badge'>" + score + " ✓</span></div><div class='card' id='qbox'></div>";
      A.mcq(A.$("#qbox"), q, function (ok, picked, after) {
        if (ok) score++; else wrong.push(q);
        Store.recordAnswer(q.topic, ok); Store.save();
        var link = topicLink(q.topic);
        after.insertAdjacentHTML("beforeend", "<div class='actions'>" + (link ? "<a class='btn' href='" + link + "'>Revise topic</a>" : "") +
          "<button class='btn primary' id='next' style='flex:1'>" + (i + 1 < qs.length ? "Next" : "See results") + " " + ic("chevron", 16) + "</button></div>");
        A.$("#next").addEventListener("click", function () { i++; show(); });
      });
    }
    function finish() {
      var pct = Math.round(100 * score / qs.length);
      A.S().quiz.history = [{ t: Date.now(), label: label, score: score, n: qs.length }].concat(A.S().quiz.history).slice(0, 30);
      Store.save();
      A.view().innerHTML = "<div class='card center'><div class='small muted'>" + esc(label) + "</div><div class='scorebig'>" + score + "/" + qs.length + "</div><h2>" +
        (pct >= 80 ? "Excellent! 🎉" : pct >= 50 ? "Good effort 👍" : "Keep revising 📚") + "</h2><div class='progress'><i style='width:" + pct + "%'></i></div></div>" +
        (wrong.length ? A.secTitle("Review your mistakes") + wrong.map(function (q) {
          return "<div class='card'><b>" + esc(q.q) + "</b><div class='explain'><b>Answer:</b> " + esc(q.a) + (q.why ? "<br>" + esc(q.why) : "") + "</div></div>";
        }).join("") : "") +
        "<div class='actions'><a class='btn primary' style='flex:1' href='#/quizrun/" + type + "/" + encodeURIComponent(id || "x") + "?r=" + Date.now() + "'>Another set</a><a class='btn' href='#/quiz'>Quiz menu</a></div>";
    }
    show();
  }

  // ---------- flashcards ----------
  function flashMenu() {
    A.setTitle("Flashcards", true);
    var all = Quiz.cards(), dueN = Quiz.due(all).length, seen = Object.keys(A.S().cards).length;
    A.view().innerHTML = "<div class='card'><div class='stats'><div class='stat'><b>" + all.length + "</b><span class='small muted'>cards</span></div>" +
      "<div class='stat'><b>" + seen + "</b><span class='small muted'>learning</span></div><div class='stat'><b>" + dueN + "</b><span class='small muted'>due now</span></div></div></div>" +
      "<p class='small muted'>Cards you know return after 1, 3, 7, 16 then 35 days; cards you miss come back today.</p>" +
      "<a class='btn primary block lg' href='#/flashrun/all/x'>" + ic("play", 18) + " Study due cards</a>" +
      "<div class='grid' style='margin-top:12px'>" + A.tile("#/flashrun/drugs/x", "pill", 300, "Drug cards", "MOA, counselling, DDIs") +
      A.tile("#/flashrun/diseases/x", "disease", 168, "Disease cards", "Danger signs, advice") + A.tile("#/flashrun/law/x", "law", 250, "Law cards", A.EX.law.length + " cards") + "</div>";
  }

  function flashRun(type, id) {
    var scope = type === "all" ? null : { type: type, id: id };
    A.setTitle("Flashcards", true);
    var deck = (type === "disease" || type === "drug" || type === "law") ? Quiz.cards(scope) : Quiz.due(Quiz.cards(scope));
    if (type === "law") deck = Quiz.shuffle(deck);
    deck = deck.slice(0, 30);
    var i = 0, known = 0;
    if (!deck.length) { A.view().innerHTML = A.empty("checkCircle", "No cards due right now. Come back later, or open a topic and tap Cards."); return; }
    function show() {
      if (i >= deck.length) {
        A.view().innerHTML = "<div class='card center'><h2>Session complete</h2><div class='scorebig'>" + known + "/" + deck.length + "</div><p class='muted'>cards known</p>" +
          "<a class='btn primary' href='#/flash'>Back to flashcards</a></div>";
        return;
      }
      var c = deck[i];
      A.view().innerHTML = "<div class='q-head'><span class='small muted'>" + (i + 1) + "/" + deck.length + "</span><div class='progress'><i style='width:" + Math.round(100 * i / deck.length) + "%'></i></div></div>" +
        "<div class='card flash' id='fc'><div class='front'>" + esc(c.front) + "</div><div class='small faint' id='hint' style='margin-top:10px'>Tap to reveal</div>" +
        "<div class='back md' id='back' hidden>" + A.ul(c.back) + "</div></div>" +
        "<div class='actions' id='gr' hidden><button class='btn lg' style='flex:1' data-g='0'>" + ic("x", 18) + " Again</button><button class='btn primary lg' style='flex:1' data-g='1'>" + ic("check", 18) + " I knew it</button></div>";
      A.$("#fc").addEventListener("click", function () { A.$("#back").hidden = false; A.$("#hint").hidden = true; A.$("#gr").hidden = false; });
      A.$("#gr").addEventListener("click", function (e) {
        var b = e.target.closest("[data-g]"); if (!b) return;
        var ok = b.dataset.g === "1"; if (ok) known++;
        Quiz.grade(c, ok); i++; show();
      });
    }
    show();
  }

  // ---------- mock exam ----------
  function examSetup() {
    A.setTitle("Mock exam", true);
    A.view().innerHTML = "<div class='card'><span class='bubble' style='--h:20'>" + ic("timer", 22) + "</span><h2 style='margin-top:10px'>Timed mock exam</h2>" +
      "<p class='muted small'>Licensing-exam style: answers are hidden until you submit. You can flag questions and jump between them. About 72 seconds per question.</p>" +
      "<label class='f'>Number of questions</label><div class='chips' id='nq'>" + [20, 50, 100].map(function (n, k) { return "<button class='chip" + (k === 0 ? " on" : "") + "' data-n='" + n + "'>" + n + "</button>"; }).join("") + "</div>" +
      "<label class='f'>Content</label><div class='chips' id='sc'><button class='chip on' data-s='all'>Mixed (all topics)</button><button class='chip' data-s='bank'>MCQ bank only</button><button class='chip' data-s='law'>Law only</button></div>" +
      "<button class='btn primary block lg' id='go' style='margin-top:14px'>" + ic("play", 18) + " Start exam</button></div>";
    var n = 20, sc = "all";
    A.$("#nq").addEventListener("click", function (e) { var b = e.target.closest(".chip"); if (!b) return; n = +b.dataset.n; [].forEach.call(this.children, function (c) { c.classList.toggle("on", c === b); }); });
    A.$("#sc").addEventListener("click", function (e) { var b = e.target.closest(".chip"); if (!b) return; sc = b.dataset.s; [].forEach.call(this.children, function (c) { c.classList.toggle("on", c === b); }); });
    A.$("#go").addEventListener("click", function () { A.go("#/examrun/" + sc + "/" + n); });
  }

  function buildExam(sc, n) {
    var qs = [];
    if (sc === "law") qs = Quiz.build({ type: "law" }, n);
    else if (sc === "bank") qs = Quiz.build({ type: "bank" }, n);
    else {
      var seen = {};
      Quiz.build({ type: "bank" }, Math.round(n * 0.5)).concat(Quiz.build({ type: "all" }, n), Quiz.build({ type: "all" }, n)).forEach(function (q) {
        if (!seen[q.q] && qs.length < n) { seen[q.q] = 1; qs.push(q); }
      });
    }
    return Quiz.shuffle(qs).slice(0, n);
  }

  function examRun(sc, n) {
    n = +n || 20;
    var qs = buildExam(sc, n);
    if (!qs.length) { A.view().innerHTML = A.empty("quiz", "Not enough questions."); return; }
    n = qs.length;
    var ans = {}, flags = {}, cur = 0, start = Date.now(), limit = Math.round(n * 72) * 1000, submitted = false;
    A.setTitle("Mock exam", true);
    function left() { return Math.max(0, limit - (Date.now() - start)); }
    function fmt(ms) { var s = Math.ceil(ms / 1000); return Math.floor(s / 60) + ":" + String(s % 60).padStart(2, "0"); }
    function draw() {
      var q = qs[cur], letters = "ABCDEF";
      A.view().innerHTML = "<div class='q-head'><span class='timer' id='tm'>" + ic("timer", 16) + " " + fmt(left()) + "</span><span class='spacer'></span>" +
        "<span class='small muted'>" + Object.keys(ans).length + "/" + n + " answered</span></div>" +
        "<div class='card'><div class='small muted'>Question " + (cur + 1) + " of " + n + "</div><div class='quiz-q'>" + esc(q.q) + "</div>" +
        q.opts.map(function (o, k) { return "<button class='opt" + (ans[cur] === o ? " sel" : "") + "' data-k='" + k + "'><span class='letter'>" + letters[k] + "</span><span>" + esc(o) + "</span></button>"; }).join("") +
        "<div class='actions'><button class='btn' id='prev'" + (cur === 0 ? " disabled" : "") + ">" + ic("back", 16) + "</button>" +
        "<button class='btn" + (flags[cur] ? " primary" : "") + "' id='flag'>" + ic("flag", 16) + (flags[cur] ? " Flagged" : " Flag") + "</button>" +
        "<button class='btn primary' id='nxt' style='flex:1'>" + (cur + 1 < n ? "Next " + ic("chevron", 16) : "Review & submit") + "</button></div></div>" +
        "<div class='card'><div class='row'><b class='spacer'>Questions</b><button class='btn' id='sub'>Submit exam</button></div><div class='qgrid' style='margin-top:10px'>" +
        qs.map(function (x, k) { return "<button data-j='" + k + "' class='" + (ans[k] ? "ans " : "") + (flags[k] ? "flag " : "") + (k === cur ? "cur" : "") + "'>" + (k + 1) + "</button>"; }).join("") + "</div></div>";
      A.view().querySelectorAll(".opt").forEach(function (b) { b.addEventListener("click", function () { ans[cur] = q.opts[+b.dataset.k]; draw(); }); });
      A.$("#prev").addEventListener("click", function () { cur--; draw(); });
      A.$("#nxt").addEventListener("click", function () { if (cur + 1 < n) { cur++; draw(); } else confirmSubmit(); });
      A.$("#flag").addEventListener("click", function () { flags[cur] = !flags[cur]; draw(); });
      A.$("#sub").addEventListener("click", confirmSubmit);
      A.view().querySelectorAll(".qgrid button").forEach(function (b) { b.addEventListener("click", function () { cur = +b.dataset.j; draw(); }); });
    }
    function confirmSubmit() {
      var un = n - Object.keys(ans).length;
      if (un && !confirm(un + " question(s) unanswered. Submit anyway?")) return;
      submit();
    }
    function submit() {
      if (submitted) return; submitted = true;
      clearInterval(timer);
      var score = 0, by = {};
      qs.forEach(function (q, k) {
        var ok = ans[k] === q.a; if (ok) score++;
        var g = topicGroup(q.topic); by[g] = by[g] || [0, 0]; by[g][1]++; if (ok) by[g][0]++;
        if (ans[k]) Store.recordAnswer(q.topic, ok);
      });
      var used = Date.now() - start, pct = Math.round(100 * score / n);
      A.S().quiz.history = [{ t: Date.now(), label: "Mock exam (" + n + ")", score: score, n: n }].concat(A.S().quiz.history).slice(0, 30);
      Store.save();
      A.view().innerHTML = "<div class='card center'><div class='small muted'>Mock exam result</div><div class='scorebig'>" + pct + "%</div><div>" + score + " of " + n + " correct · time " + fmt(used) + "</div>" +
        "<h2 style='margin-top:8px'>" + (pct >= 70 ? "Pass-level performance 🎉" : pct >= 50 ? "Borderline — keep going" : "More revision needed") + "</h2></div>" +
        "<div class='card'><h2>By topic area</h2>" + Object.keys(by).sort(function (a, b) { return by[a][0] / by[a][1] - by[b][0] / by[b][1]; }).map(function (g) {
          var p = Math.round(100 * by[g][0] / by[g][1]);
          return "<div class='row small' style='margin-top:8px'><span class='spacer'>" + esc(g) + "</span><span class='muted'>" + by[g][0] + "/" + by[g][1] + "</span></div><div class='progress'><i style='width:" + p + "%'></i></div>";
        }).join("") + "</div>" +
        "<div class='card'><h2>Answer sheet</h2><div class='qgrid'>" + qs.map(function (q, k) { return "<button data-r='" + k + "' class='" + (ans[k] === q.a ? "r" : "w") + "'>" + (k + 1) + "</button>"; }).join("") + "</div></div>" +
        A.secTitle("Review") + qs.map(function (q, k) {
          var ok = ans[k] === q.a, link = topicLink(q.topic);
          return "<div class='card' id='rv" + k + "'><div class='small muted'>Q" + (k + 1) + " · " + (ok ? "<span style='color:var(--ok)'>correct</span>" : "<span style='color:var(--danger)'>" + (ans[k] ? "wrong" : "not answered") + "</span>") + "</div><b>" + esc(q.q) + "</b>" +
            (!ok && ans[k] ? "<div class='small' style='margin-top:6px'>Your answer: " + esc(ans[k]) + "</div>" : "") +
            "<div class='explain'><b>Answer:</b> " + esc(q.a) + (q.why ? "<br>" + esc(q.why) : "") + (link ? "<br><a href='" + link + "'>Revise topic →</a>" : "") + "</div></div>";
        }).join("") + "<a class='btn primary block' href='#/exam'>New mock exam</a>";
      A.view().querySelectorAll("[data-r]").forEach(function (b) { b.addEventListener("click", function () { document.getElementById("rv" + b.dataset.r).scrollIntoView({ behavior: "smooth" }); }); });
    }
    var timer = setInterval(function () {
      var t = A.$("#tm");
      if (left() <= 0) { submit(); return; }
      if (t) { t.lastChild.textContent = " " + fmt(left()); t.classList.toggle("low", left() < 60000); }
    }, 1000);
    A.cleanup = function () { clearInterval(timer); };
    draw();
  }

  // ---------- calculations ----------
  function rnd(a, b, step) { step = step || 1; return a + step * Math.floor(Math.random() * ((b - a) / step + 1)); }
  function r(x, d) { var p = Math.pow(10, d === undefined ? 1 : d); return Math.round(x * p) / p; }
  function opts(ans, unit, factors) {
    var seen = {}, out = [];
    function add(v) { var k = r(v, 2); if (!(k in seen) && k > 0) { seen[k] = 1; out.push(k + " " + unit); } }
    add(ans);
    (factors || [10, 0.1, 2, 0.5, 1.5, 0.75]).forEach(function (f) { if (out.length < 4) add(ans * f); });
    var answer = out[0];
    return { a: answer, opts: Quiz.shuffle(out) };
  }
  var CALCS = [
    function () {
      var drugs = [["paracetamol", 15, 120, "syrup 120 mg/5 mL"], ["amoxicillin", 40, 250, "suspension 250 mg/5 mL"], ["ibuprofen", 10, 100, "suspension 100 mg/5 mL"]];
      var d = drugs[rnd(0, 2)], w = rnd(6, 24), mg = w * d[1], ml = mg / d[2] * 5, o = opts(r(ml), "mL", [2, 0.5, 1 / 5 * 5 * 1.6, 0.2, 10]);
      return { q: "A child weighs " + w + " kg. Prescribed " + d[0] + " " + d[1] + " mg/kg per dose using " + d[3] + ". What volume is given per dose?", a: o.a, opts: o.opts,
        why: "Dose = " + w + " × " + d[1] + " = " + mg + " mg. Volume = " + mg + " ÷ " + d[2] + " × 5 = " + r(ml) + " mL." };
    },
    function () {
      var pc = [0.9, 5, 10, 20, 50][rnd(0, 4)], v = [100, 250, 500, 1000][rnd(0, 3)], g = pc * v / 100, o = opts(r(g, 2), "g");
      return { q: "How many grams of solute are in " + v + " mL of a " + pc + "% w/v solution?", a: o.a, opts: o.opts,
        why: pc + "% w/v = " + pc + " g per 100 mL. " + pc + " × " + v + "/100 = " + r(g, 2) + " g." };
    },
    function () {
      var n = [1000, 10000, 5000, 200000][rnd(0, 3)], mgml = 1000 / n, o = opts(r(mgml, 3), "mg/mL", [10, 0.1, 100, 0.01]);
      return { q: "Express adrenaline/drug strength 1:" + n.toLocaleString() + " (w/v) in mg per mL.", a: o.a, opts: o.opts,
        why: "1:" + n + " = 1 g in " + n + " mL = 1000 mg ÷ " + n + " mL = " + r(mgml, 3) + " mg/mL." };
    },
    function () {
      var c1 = [50, 20, 10][rnd(0, 2)], c2 = [5, 2, 1][rnd(0, 2)], v2 = [100, 200, 500][rnd(0, 2)], v1 = c2 * v2 / c1, o = opts(r(v1, 1), "mL");
      return { q: "How much " + c1 + "% stock solution is needed to prepare " + v2 + " mL of a " + c2 + "% solution?", a: o.a, opts: o.opts,
        why: "C1V1 = C2V2 → V1 = " + c2 + " × " + v2 + " ÷ " + c1 + " = " + r(v1, 1) + " mL, made up to " + v2 + " mL." };
    },
    function () {
      var v = [500, 1000][rnd(0, 1)], t = [4, 6, 8, 12][rnd(0, 3)], df = [20, 15, 60][rnd(0, 2)], dpm = v * df / (t * 60), o = opts(Math.round(dpm), "drops/min", [2, 0.5, 3, 1.25]);
      return { q: "Give " + v + " mL of normal saline over " + t + " hours with a " + df + " drops/mL giving set. What is the drip rate?", a: o.a, opts: o.opts,
        why: "Rate = volume × drop factor ÷ minutes = " + v + " × " + df + " ÷ " + t * 60 + " ≈ " + Math.round(dpm) + " drops/min." };
    },
    function () {
      var w = rnd(50, 90, 5), dose = [0.05, 0.1, 0.2][rnd(0, 2)], mg = [4, 8][rnd(0, 1)], vol = [50, 100][rnd(0, 1)];
      var conc = mg * 1000 / vol, mlh = dose * w * 60 / conc, o = opts(r(mlh, 1), "mL/hour");
      return { q: "Noradrenaline " + mg + " mg is diluted in " + vol + " mL. Give " + dose + " mcg/kg/min to a " + w + " kg patient. Infusion rate?", a: o.a, opts: o.opts,
        why: "Concentration = " + mg + " mg ÷ " + vol + " mL = " + conc + " mcg/mL. Dose/h = " + dose + " × " + w + " × 60 = " + r(dose * w * 60, 1) + " mcg/h → ÷ " + conc + " = " + r(mlh, 1) + " mL/h." };
    },
    function () {
      var hi = [50, 20][rnd(0, 1)], lo = [5, 0][rnd(0, 1)], want = hi === 50 ? [10, 20][rnd(0, 1)] : 10, v = [500, 1000][rnd(0, 1)];
      var pHi = want - lo, pLo = hi - want, vHi = v * pHi / (pHi + pLo), o = opts(r(vHi, 1), "mL");
      return { q: "Using alligation, how much " + hi + "% dextrose is mixed with " + (lo ? lo + "% dextrose" : "water") + " to make " + v + " mL of " + want + "%?", a: o.a, opts: o.opts,
        why: "Parts of " + hi + "% = " + want + " − " + lo + " = " + pHi + "; parts of " + lo + "% = " + hi + " − " + want + " = " + pLo + ". Volume = " + v + " × " + pHi + "/" + (pHi + pLo) + " = " + r(vHi, 1) + " mL." };
    },
    function () {
      var bsa = r(1.4 + Math.random() * 0.6, 2), dose = [40, 75, 100, 175][rnd(0, 3)], mg = bsa * dose, o = opts(Math.round(mg), "mg");
      return { q: "A patient's BSA is " + bsa + " m². The regimen is " + dose + " mg/m². What dose is given?", a: o.a, opts: o.opts,
        why: dose + " × " + bsa + " = " + Math.round(mg) + " mg." };
    },
    function () {
      var tabs = [1, 2][rnd(0, 1)], freq = [2, 3, 4][rnd(0, 2)], days = [5, 7, 10, 14][rnd(0, 3)], n = tabs * freq * days, o = opts(n, "tablets", [2, 0.5, 1.5, 0.75]);
      return { q: "Prescription: " + tabs + " tablet(s) " + ["", "", "twice", "three times", "four times"][freq] + " daily for " + days + " days. How many tablets do you dispense?", a: o.a, opts: o.opts,
        why: tabs + " × " + freq + " × " + days + " = " + n + " tablets." };
    },
    function () {
      var w = rnd(40, 80, 5), tbsa = rnd(15, 45, 5), tot = 4 * w * tbsa, o = opts(tot / 2, "mL", [2, 0.5, 0.25, 1.5]);
      return { q: "Parkland formula: " + w + " kg adult with " + tbsa + "% TBSA burns. Ringer's lactate needed in the first 8 hours?", a: o.a, opts: o.opts,
        why: "4 × " + w + " × " + tbsa + " = " + tot + " mL in 24 h; half (" + tot / 2 + " mL) in the first 8 h from the time of burn." };
    },
    function () {
      var need = [120, 195][rnd(0, 1)], tabs = need / 65, o = opts(r(tabs, 0), "tablets/day", [2, 0.5, 3]);
      return { q: "Ferrous sulfate 200 mg contains 65 mg elemental iron. How many tablets give about " + need + " mg elemental iron daily?", a: o.a, opts: o.opts,
        why: need + " ÷ 65 ≈ " + r(tabs, 0) + " tablets per day." };
    },
    function () {
      var age = rnd(30, 80, 5), w = rnd(50, 85, 5), cr = rnd(80, 300, 20), crcl = (140 - age) * w * 1.23 / cr, o = opts(Math.round(crcl), "mL/min", [2, 0.5, 1.5, 0.7]);
      return { q: "Cockcroft–Gault: man, " + age + " years, " + w + " kg, creatinine " + cr + " µmol/L. Estimated CrCl?", a: o.a, opts: o.opts,
        why: "(140 − " + age + ") × " + w + " × 1.23 ÷ " + cr + " ≈ " + Math.round(crcl) + " mL/min." };
    }
  ];

  function calc() {
    A.setTitle("Calculations practice", true);
    var n = 0, score = 0;
    function next() {
      var q = CALCS[rnd(0, CALCS.length - 1)]();
      q.topic = "calc";
      A.view().innerHTML = "<div class='q-head'><span class='badge'>" + ic("calc", 12) + " Paper 1 style</span><span class='spacer'></span><span class='small muted'>Score " + score + "/" + n + "</span></div>" +
        "<div class='card' id='qbox'></div><p class='small muted center'>Endless practice — new numbers every time. Work it out on paper first.</p>";
      A.mcq(A.$("#qbox"), q, function (ok, picked, after) {
        n++; if (ok) score++;
        after.insertAdjacentHTML("beforeend", "<button class='btn primary block' id='nx' style='margin-top:10px'>Next problem " + ic("chevron", 16) + "</button>");
        A.$("#nx").addEventListener("click", next);
      });
    }
    next();
  }

  // ---------- cases ----------
  function cases() {
    A.setTitle("Clinical cases", true);
    var done = A.S().casesDone || {};
    A.view().innerHTML = "<p class='small muted'>Real-life style patient scenarios — answer step by step like you would at the counter or on the ward.</p><div class='list-card'><ul class='list'>" +
      A.EX.cases.map(function (c) {
        var z = A.disById[c.topic] || A.drugById[c.topic], cat = z ? (z.category || z.group) : "";
        return "<li><a href='#/case/" + c.id + "'>" + A.avatar(c.title, cat, true) + "<div class='t'><b>" + esc(c.title) + "</b><small>" + esc(z ? (z.name || Quiz.shortName(z)) : "") + " · " + c.steps.length + " questions</small></div>" +
          (done[c.id] ? "<span class='badge ok'>" + done[c.id] + "</span>" : ic("chevron", 16, "chev")) + "</a></li>";
      }).join("") + "</ul></div>";
  }
  function runCase(c, box, onDone) {
    var i = 0, score = 0;
    function step() {
      if (i >= c.steps.length) return onDone(score);
      var st = c.steps[i], q = { q: st.q, a: st.a, opts: Quiz.shuffle([st.a].concat(st.w)), why: st.why, topic: c.topic };
      box.innerHTML = "<div class='card' style='background:var(--info-soft)'><div class='small muted'>" + ic("case", 14) + " Patient</div><div style='margin-top:6px'>" + esc(c.scenario) + "</div></div>" +
        "<div class='q-head'><span class='small muted'>Step " + (i + 1) + "/" + c.steps.length + "</span><div class='progress'><i style='width:" + Math.round(100 * i / c.steps.length) + "%'></i></div></div><div class='card' id='cq'></div>";
      A.mcq(A.$("#cq", box), q, function (ok, p, after) {
        if (ok) score++;
        Store.recordAnswer(c.topic, ok); Store.save();
        after.insertAdjacentHTML("beforeend", "<button class='btn primary block' id='cn' style='margin-top:10px'>" + (i + 1 < c.steps.length ? "Next step" : "Finish case") + " " + ic("chevron", 16) + "</button>");
        A.$("#cn", box).addEventListener("click", function () { i++; step(); });
      });
    }
    step();
  }
  function caseView(id) {
    var c = Course.caseById(id);
    if (!c) return A.go("#/cases");
    A.setTitle(c.title, true);
    var box = A.view();
    runCase(c, box, function (score) {
      var s = A.S(); s.casesDone = s.casesDone || {}; s.casesDone[c.id] = score + "/" + c.steps.length; Store.save();
      box.innerHTML = "<div class='card center'><div class='small muted'>" + esc(c.title) + "</div><div class='scorebig'>" + score + "/" + c.steps.length + "</div><p class='muted'>steps correct</p></div>" +
        "<div class='actions'><a class='btn primary' style='flex:1' href='#/" + (A.disById[c.topic] ? "disease/" : "drug/") + c.topic + "'>Revise the topic</a><a class='btn' href='#/cases'>All cases</a></div>";
    });
  }

  // ---------- law hub ----------
  function law() {
    A.setTitle("Pharmacy law", true);
    var lawNotes = A.NOTES.filter(function (n) { return n.group.indexOf("Law") >= 0; });
    A.view().innerHTML = "<div class='topic-head' style='--h:250'><span class='avatar' style='--h:250'>" + ic("law", 22) + "</span><h2>Forensic pharmacy & law</h2><div class='sub'>Pharmacy Act Cap. 311, TMDA Act Cap. 219, regulations 2019–2020 — from your PP 420 notes</div></div>" +
      "<div class='grid' style='margin-top:12px'>" + A.tile("#/flashrun/law/x", "cards", 250, "Law flashcards", A.EX.law.length + " key facts") +
      A.tile("#/quizrun/law/x", "quiz", 210, "Law quiz", "10 questions") + A.tile("#/examrun/law/20", "timer", 20, "Law mock exam", "20 timed questions") +
      A.tile("#/notes", "notes", 200, "All notes", lawNotes.length + " law documents") + "</div>" +
      A.secTitle("Your law notes") + "<div class='list-card'><ul class='list'>" + lawNotes.map(function (n) {
        return "<li><a href='#/note/" + n.id + "'><span class='avatar' style='--h:250'>" + ic("notes", 18) + "</span><div class='t'><b>" + esc(n.title.replace("Forensic Pharmacy ", "")) + "</b></div>" + ic("chevron", 16, "chev") + "</a></li>";
      }).join("") + "</ul></div>" +
      A.secTitle("Quick reference") + A.EX.law.map(function (c) { return A.sec(esc(c.front), A.ul(c.back), { icon: "law" }); }).join("");
  }

  // ---------- daily course ----------
  function lessonContent(L) {
    var z, d;
    if (L.type === "meet" || L.type === "treat" || L.type === "counsel") {
      z = A.disById[L.id];
      var n7 = z.source === "notes7";
      if (L.type === "meet") {
        return "<div class='md'>" + (n7 ? A.md(z.intro) : "<p>" + MD.inline(z.summary || "") + "</p>") + "</div>" +
          A.sec("Key features", n7 ? (z.signsMd ? "<h4>Signs</h4>" + A.md(z.signsMd) : "") + (z.symptomsMd ? "<h4>Symptoms</h4>" + A.md(z.symptomsMd) : "") : A.ul(z.features), { icon: "eye", open: true }) +
          A.sec("Causes & risk factors", n7 ? A.md(z.etiologyMd) + A.md(z.riskMd) : A.ul(z.causes) + A.ul(z.risk), { icon: "bug" }) +
          A.sec("Investigations", A.ul(z.investigations), { icon: "search" });
      }
      if (L.type === "treat") {
        return A.sec("Non-drug management", n7 ? A.md(z.nonpharmMd) : A.ul(z.nonpharm), { icon: "heart", open: true }) +
          A.sec("Drug treatment", n7 ? A.md(z.pharmMd) : A.ul(z.treatment), { icon: "pill", open: true }) +
          A.sec("Special groups", A.ul(z.special), { icon: "baby" });
      }
      return A.sec("Pharmacist advice to the patient", A.ul(z.advice), { icon: "info", cls: "advice", open: true }) +
        A.sec("Danger signs & referral", A.ul(z.danger), { icon: "alert", cls: "alert", open: true }) +
        A.sec("Exam pearls", A.ul(z.pearls), { icon: "star", cls: "pearl", open: true }) +
        A.sec("What changed from 2021", z.changes ? A.md(z.changes) : "", { icon: "swap", cls: "changes" });
    }
    if (L.type === "drug") {
      d = A.drugById[L.id];
      var ddi = (d.ddi || []).filter(function (x) { return x.with; }).slice(0, 4).map(function (x) {
        return "<div class='ddi'><b>" + esc(x.with) + "</b>" + esc(x.effect) + (x.action ? "<div class='act2'><b>What to do:</b> " + esc(x.action) + "</div>" : "") + "</div>";
      }).join("");
      var food = (d.food || []).filter(function (x) { return x.with; }).slice(0, 3).map(function (x) {
        return "<div class='ddi food'><b>" + esc(x.with) + "</b>" + esc(x.effect) + (x.action ? "<div class='act2'><b>What to do:</b> " + esc(x.action) + "</div>" : "") + "</div>";
      }).join("");
      return "<div class='card'><dl class='kv'><dt>Class</dt><dd>" + esc(d.class) + "</dd><dt>NEMLIT</dt><dd>" + esc(d.nemlit || "—") + "</dd></dl></div>" +
        A.sec("How it works", "<p>" + MD.inline(d.moa || "") + "</p>", { icon: "flask", open: true }) +
        A.sec("Used for", A.ul(d.uses), { icon: "target", open: true }) +
        A.sec("Key doses", A.ul(d.dose), { icon: "calc" }) +
        A.sec("Main side effects", A.ul((d.se || []).slice(0, 5)), { icon: "alert" }) +
        A.sec("Interactions to remember", ddi + food, { icon: "swap", cls: "alert", open: true }) +
        A.sec("Tell the patient", A.ul(d.advice), { icon: "info", cls: "advice", open: true }) +
        A.sec("Exam pearls", A.ul(d.pearls), { icon: "star", cls: "pearl" });
    }
    if (L.type === "law") {
      return L.cards.map(function (c) { return A.sec(esc(c.front), A.ul(c.back), { icon: "law", open: true }); }).join("");
    }
    return "";
  }
  function lessonLink(L) {
    if (L.type === "drug") return "#/drug/" + L.id;
    if (L.type === "law") return "#/law";
    if (L.type === "case") return "#/cases";
    return "#/disease/" + L.id;
  }

  function lesson(n) {
    n = +n;
    var all = Course.lessons(), L = all[n];
    if (!L) return A.go("#/course");
    A.setTitle("Day " + (n + 1), true);
    if (!Course.isUnlocked(n)) {
      A.view().innerHTML = A.empty("lock", "This lesson unlocks after you finish the earlier ones.") + "<a class='btn primary block' href='#/lesson/" + Course.state().next + "'>Go to my next lesson</a>";
      return;
    }
    var box = A.view();
    function header(stepIdx) {
      return "<div class='lesson-steps'>" + [0, 1, 2].map(function (k) { return "<i class='" + (k <= stepIdx ? "on" : "") + "'></i>"; }).join("") + "</div>" +
        "<span class='badge'>" + ic("calendar", 12) + " Day " + (n + 1) + " · " + L.kind + "</span><h2 style='font-size:1.3rem;margin:8px 0 12px'>" + esc(L.title) + "</h2>";
    }
    function finish(extra) {
      var wasDone = !!Course.state().done[n];
      Course.complete(n);
      Reminder.refreshText();
      var fact = Course.factOfDay(), nextL = all[n + 1];
      box.innerHTML = header(2) + "<div class='card center'><div style='font-size:2.6rem'>🎉</div><h2>" + (wasDone ? "Lesson reviewed" : "Lesson complete!") + "</h2>" +
        (extra || "") + "<div class='row' style='justify-content:center;margin-top:6px'><span class='badge warn'>" + ic("flame", 14) + " " + Store.streak() + "-day streak</span>" +
        "<span class='badge ok'>" + Course.state().next + "/" + all.length + " lessons</span></div></div>" +
        (fact ? "<div class='fact'><div class='kicker'>" + ic("sparkle", 14) + " Did you know?</div><p>" + esc(fact.text) + "</p></div>" : "") +
        (nextL ? "<div class='card'><div class='small muted'>Up next · Day " + (n + 2) + "</div><b>" + esc(nextL.title) + "</b><div class='actions'><a class='btn primary' style='flex:1' href='#/lesson/" + (n + 1) +
          "'>Learn one more</a><a class='btn' href='#/'>Done for today</a></div></div>" : "<div class='card center'><b>You have completed the whole course!</b></div>") +
        "<a class='btn block ghost' href='" + lessonLink(L) + "'>Open the full topic page</a>";
    }
    function check() {
      var qs = L.type === "law" ? Quiz.build({ type: "law" }, 3) : Quiz.build({ type: L.type === "drug" ? "drug" : "disease", id: L.id }, 3);
      qs = qs.slice(0, 3);
      if (!qs.length) return finish();
      var i = 0, score = 0;
      (function step() {
        if (i >= qs.length) return finish("<p class='muted'>Quick check: " + score + "/" + qs.length + " correct</p>");
        box.innerHTML = header(1) + "<div class='small muted'>Quick check · " + (i + 1) + "/" + qs.length + "</div><div class='card' id='lq'></div>";
        A.mcq(A.$("#lq"), qs[i], function (ok, p, after) {
          if (ok) score++;
          Store.recordAnswer(qs[i].topic, ok); Store.save();
          after.insertAdjacentHTML("beforeend", "<button class='btn primary block' id='ln' style='margin-top:10px'>Continue " + ic("chevron", 16) + "</button>");
          A.$("#ln").addEventListener("click", function () { i++; step(); });
        });
      })();
    }
    if (L.type === "case") {
      var c = Course.caseById(L.id);
      box.innerHTML = header(0) + "<div id='cbox'></div>";
      runCase(c, A.$("#cbox"), function (score) { finish("<p class='muted'>Case score: " + score + "/" + c.steps.length + "</p>"); });
      return;
    }
    box.innerHTML = header(0) + "<div class='lesson-body'>" + lessonContent(L) + "</div>" +
      "<button class='btn primary block lg' id='toCheck' style='margin-top:14px'>I've read it — quick check " + ic("chevron", 16) + "</button>";
    A.$("#toCheck").addEventListener("click", function () { window.scrollTo(0, 0); check(); });
  }

  function course() {
    A.setTitle("Daily course", true);
    var all = Course.lessons(), st = Course.state(), showAll = course.all;
    var from = showAll ? 0 : Math.max(0, st.next - 3), to = showAll ? all.length : Math.min(all.length, st.next + 25);
    var t = Course.today();
    A.view().innerHTML = "<div class='card'><div class='row'><span class='bubble' style='--h:168'>" + ic("calendar", 21) + "</span><div class='spacer'><b>" + st.next + " of " + all.length + " lessons done</b>" +
      "<div class='small muted'>One short lesson a day covers every disease, drug, law topic and case — about " + Math.round(all.length / 30) + " months at one a day.</div></div></div>" +
      "<div class='progress' style='margin-top:12px'><i style='width:" + Math.round(100 * st.next / all.length) + "%'></i></div>" +
      "<a class='btn primary block' style='margin-top:12px' href='#/lesson/" + t.lesson.n + "'>" + (t.doneToday ? "Review today's lesson" : "Start today's lesson") + "</a></div>" +
      "<div class='list-card'>" + all.slice(from, to).map(function (L) {
        var done = !!st.done[L.n], today = L.n === st.next, locked = !Course.isUnlocked(L.n);
        return "<a class='course-step" + (done ? " done" : "") + (today ? " today" : "") + (locked ? " locked" : "") + "' href='#/lesson/" + L.n + "' style='color:var(--text)'>" +
          "<span class='num'>" + (done ? ic("check", 16) : locked ? ic("lock", 14) : L.n + 1) + "</span><div class='t' style='flex:1;min-width:0'><b style='display:block;font-size:.93rem'>" + esc(L.title) +
          "</b><small class='muted'>Day " + (L.n + 1) + " · " + L.kind + (done ? " · completed " + st.done[L.n] : "") + "</small></div></a>";
      }).join("") + "</div>" +
      (showAll ? "" : "<button class='btn block' id='all'>Show the whole course (" + all.length + " lessons)</button>");
    var b = A.$("#all");
    if (b) b.addEventListener("click", function () { course.all = true; course(); });
  }

  // ---------- reminders ----------
  function reminders() {
    A.setTitle("Reminders", true);
    var st = Reminder.status();
    var time = String(st.h).padStart(2, "0") + ":" + String(st.m).padStart(2, "0");
    A.view().innerHTML = "<div class='card'><div class='row'><span class='bubble' style='--h:40'>" + ic("bell", 21) + "</span><div class='spacer'><b>Daily lesson reminder</b>" +
      "<div class='small muted'>A notification each day with your next lesson and streak. Tap it to open the lesson.</div></div>" +
      "<label class='switch'><input type='checkbox' id='en'" + (st.enabled ? " checked" : "") + (A.native ? "" : " disabled") + "><span></span></label></div>" +
      "<label class='f'>Reminder time</label><input class='in' type='time' id='tm' value='" + time + "'" + (A.native ? "" : " disabled") + ">" +
      (A.native ? "<div class='actions'><button class='btn' id='test'>" + ic("bell", 16) + " Send a test notification</button></div>" +
        (st.permission === "denied" ? "<div class='disclaimer'>" + ic("alert", 18) + "<span>Notifications are blocked for this app. Allow them in Android Settings → Apps → PharmRevise TZ → Notifications.</span></div>" : "")
        : "<div class='disclaimer'>" + ic("info", 18) + "<span>Reminders work in the installed Android app.</span></div>") +
      "</div><div class='card'><h2>Preview</h2><div class='row'><span class='avatar' style='--h:168'>" + ic("pill", 18) + "</span><div><b>" + esc(Reminder.text().title) + "</b><div class='small muted'>" + esc(Reminder.text().body) + "</div></div></div></div>";
    if (!A.native) return;
    function save() {
      var v = A.$("#tm").value.split(":"), on = A.$("#en").checked;
      Reminder.set(on, +v[0], +v[1]);
      A.toast(on ? "Reminder set for " + A.$("#tm").value : "Reminder turned off");
    }
    A.$("#en").addEventListener("change", save);
    A.$("#tm").addEventListener("change", function () { if (A.$("#en").checked) save(); });
    A.$("#test").addEventListener("click", function () { Reminder.test(); A.toast("Test notification sent"); });
  }

  A.route(/^\/quiz$/, quizMenu, "quiz");
  A.route(/^\/quizrun\/(\w+)\/([^?]*)/, quizRun, "quiz");
  A.route(/^\/flash$/, flashMenu, "quiz");
  A.route(/^\/flashrun\/(\w+)\/([\w-]*)$/, flashRun, "quiz");
  A.route(/^\/exam$/, examSetup, "quiz");
  A.route(/^\/examrun\/(\w+)\/(\d+)/, examRun, "quiz");
  A.route(/^\/calc$/, calc, "quiz");
  A.route(/^\/cases$/, cases, "quiz");
  A.route(/^\/case\/([\w-]+)$/, caseView, "quiz");
  A.route(/^\/law$/, law, "more");
  A.route(/^\/course$/, course, "home");
  A.route(/^\/lesson\/(\d+)$/, lesson, "home");
  A.route(/^\/daily$/, function () { A.go("#/lesson/" + Course.today().lesson.n); }, "home");
  A.route(/^\/reminders$/, reminders, "more");
})();
