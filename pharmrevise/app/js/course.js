/* Daily lesson course: an ordered curriculum of short lessons that covers every disease, drug,
   law card and clinical case, one new lesson per day (more if the learner wants). */
(function () {
  var DIS = window.PR_DISEASES || [], DRUGS = window.PR_DRUGS || [], EX = window.PR_EXTRAS || { law: [], cases: [], facts: [] };
  var disById = {}, drugById = {};
  DIS.forEach(function (d) { disById[d.id] = d; });
  DRUGS.forEach(function (d) { drugById[d.id] = d; });

  // High-yield conditions first (common in Tanzanian practice and exams), the rest by category.
  var PRIORITY = [
    "malaria-uncomplicated", "hypertension", "diabetes", "hiv", "tuberculosis", "pneumonia", "childhood-diarrhoea", "uti",
    "asthma", "anaemia", "malaria-severe", "pregnancy-hypertension", "pph", "antenatal-care", "sickle-cell",
    "sti-urethral-vaginal", "peptic-ulcer", "heart-failure", "epilepsy", "sepsis", "anaphylaxis", "neonatal-sepsis",
    "sam", "typhoid", "depression", "meningitis", "skin-infections", "genital-ulcer-syphilis", "poisoning",
    "stroke", "ckd", "contraception", "schizophrenia", "copd", "liver-disease", "gout"
  ];

  var lessons = null;

  function build() {
    if (lessons) return lessons;
    var order = PRIORITY.filter(function (id) { return disById[id]; });
    var rest = DIS.filter(function (z) { return order.indexOf(z.id) < 0; })
      .sort(function (a, b) { return (a.category + a.name).localeCompare(b.category + b.name); })
      .map(function (z) { return z.id; });
    order = order.concat(rest);

    var caseFor = {};
    (EX.cases || []).forEach(function (c) { (caseFor[c.topic] = caseFor[c.topic] || []).push(c); });
    var law = (EX.law || []).slice(), seen = {}, out = [];

    function addLaw() {
      if (!law.length) return;
      out.push({ type: "law", cards: law.splice(0, 3) });
    }
    function addDrug(id) {
      if (seen[id] || !drugById[id]) return;
      seen[id] = 1;
      out.push({ type: "drug", id: id });
    }

    order.forEach(function (zid) {
      out.push({ type: "meet", id: zid });
      out.push({ type: "treat", id: zid });
      out.push({ type: "counsel", id: zid });
      var drugs = (disById[zid].drugs || []).filter(function (d) { return !seen[d]; }).slice(0, 3);
      drugs.forEach(addDrug);
      (caseFor[zid] || []).forEach(function (c) { out.push({ type: "case", id: c.id }); });
      if (out.length % 9 < 4) addLaw(); // roughly one law lesson every couple of topics
    });
    DRUGS.forEach(function (d, i) { addDrug(d.id); if (i % 6 === 5) addLaw(); });
    while (law.length) addLaw();

    out.forEach(function (l, i) { l.n = i; l.title = title(l); l.kind = kind(l); });
    lessons = out;
    return out;
  }

  function title(l) {
    if (l.type === "meet") return "Meet the condition: " + disById[l.id].name;
    if (l.type === "treat") return "How to treat: " + disById[l.id].name;
    if (l.type === "counsel") return "Counsel & refer: " + disById[l.id].name;
    if (l.type === "drug") return "Drug spotlight: " + Quiz.shortName(drugById[l.id]);
    if (l.type === "case") return "Clinical case: " + caseById(l.id).title;
    return "Pharmacy law: " + l.cards.map(function (c) { return c.front.split(/[—?(]/)[0].trim(); }).join(" · ");
  }
  function kind(l) {
    return { meet: "Disease", treat: "Treatment", counsel: "Counselling", drug: "Drug", "case": "Case", law: "Law" }[l.type];
  }
  function caseById(id) { return (EX.cases || []).filter(function (c) { return c.id === id; })[0]; }

  // ---- progress ----
  function state() {
    var s = Store.s;
    if (!s.course) s.course = { next: 0, last: "", done: {} };
    return s.course;
  }
  function today() {
    var st = state(), all = build();
    var doneToday = st.last === Store.today();
    var idx = doneToday ? Math.max(0, st.next - 1) : Math.min(st.next, all.length - 1);
    return { lesson: all[idx], doneToday: doneToday, total: all.length, next: st.next };
  }
  function complete(n) {
    var st = state();
    st.done[n] = Store.today();
    if (n >= st.next) st.next = n + 1;
    st.last = Store.today();
    Store.markDay();
    Store.save();
  }
  function isUnlocked(n) {
    var st = state();
    return n <= st.next; // the next lesson is always available ("learn one more")
  }

  function factOfDay() {
    var f = EX.facts || [];
    if (!f.length) return null;
    return f[Math.floor(Date.now() / 86400000) % f.length];
  }

  window.Course = { lessons: build, today: today, complete: complete, isUnlocked: isUnlocked, state: state, caseById: caseById, factOfDay: factOfDay };
})();
