/* Line icons (24×24, stroke-based) drawn for the app. Icon.svg(name, size) returns markup. */
(function () {
  var P = {
    home: "M3 10.5 12 3l9 7.5V20a1 1 0 0 1-1 1h-5v-6H9v6H4a1 1 0 0 1-1-1z",
    disease: "M6 3v6a4 4 0 0 0 8 0V3M6 3H4m2 0h2m6 0h-2m2 0h2M10 13v3a5 5 0 0 0 10 0v-2m0 0a2 2 0 1 0 0-4 2 2 0 0 0 0 4z",
    pill: "M10.5 3.5a5 5 0 0 1 7 7l-7 7a5 5 0 0 1-7-7zM7 10l7 7",
    quiz: "M9 9a3 3 0 1 1 4.5 2.6c-.9.5-1.5 1.3-1.5 2.4M12 18h.01M12 22a10 10 0 1 0 0-20 10 10 0 0 0 0 20z",
    menu: "M4 6h16M4 12h16M4 18h16",
    search: "M11 19a8 8 0 1 0 0-16 8 8 0 0 0 0 16zM21 21l-4.3-4.3",
    back: "M15 18l-6-6 6-6",
    chevron: "M9 18l6-6-6-6",
    bookmark: "M6 3h12a1 1 0 0 1 1 1v17l-7-4-7 4V4a1 1 0 0 1 1-1z",
    check: "M20 6 9 17l-5-5",
    checkCircle: "M22 11.1V12a10 10 0 1 1-5.9-9.1M22 4 12 14l-3-3",
    bell: "M18 8a6 6 0 1 0-12 0c0 7-3 9-3 9h18s-3-2-3-9M13.7 21a2 2 0 0 1-3.4 0",
    calendar: "M4 5h16a1 1 0 0 1 1 1v14a1 1 0 0 1-1 1H4a1 1 0 0 1-1-1V6a1 1 0 0 1 1-1zM16 3v4M8 3v4M3 10h18",
    calc: "M6 2h12a2 2 0 0 1 2 2v16a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2zM8 6h8M8 11h.01M12 11h.01M16 11h.01M8 15h.01M12 15h.01M16 15h.01M8 19h.01M12 19h.01M16 19h.01",
    book: "M4 19.5A2.5 2.5 0 0 1 6.5 17H20V3H6.5A2.5 2.5 0 0 0 4 5.5zM4 19.5A2.5 2.5 0 0 0 6.5 22H20v-5",
    law: "M12 3v18M7 21h10M5 7h14M5 7l-3 7a3 3 0 0 0 6 0zM19 7l-3 7a3 3 0 0 0 6 0zM12 3l-1 2h2z",
    case: "M9 4h6a1 1 0 0 1 1 1v1h2a1 1 0 0 1 1 1v13a1 1 0 0 1-1 1H6a1 1 0 0 1-1-1V7a1 1 0 0 1 1-1h2V5a1 1 0 0 1 1-1zM9 12h6M9 16h4",
    timer: "M12 22a8 8 0 1 0 0-16 8 8 0 0 0 0 16zM12 10v4l2 2M9 2h6",
    flame: "M12 22c4 0 7-2.7 7-7 0-3-2-5.5-3.5-7-.3 2-1.5 3-2.5 3 .5-3-1-6-4-8 0 3-1.5 5-3 6.5C4.7 11 4 12.8 4 15c0 4.3 3.4 7 8 7z",
    star: "M12 2l3.1 6.3 6.9 1-5 4.9 1.2 6.8L12 17.8 5.8 21l1.2-6.8-5-4.9 6.9-1z",
    share: "M18 8a3 3 0 1 0 0-6 3 3 0 0 0 0 6zM6 15a3 3 0 1 0 0-6 3 3 0 0 0 0 6zM18 22a3 3 0 1 0 0-6 3 3 0 0 0 0 6zM8.6 13.5l6.8 4M15.4 6.5l-6.8 4",
    notes: "M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8zM14 2v6h6M8 13h8M8 17h8M8 9h2",
    alert: "M10.3 3.9 1.8 18a2 2 0 0 0 1.7 3h17a2 2 0 0 0 1.7-3L13.7 3.9a2 2 0 0 0-3.4 0zM12 9v4M12 17h.01",
    info: "M12 22a10 10 0 1 0 0-20 10 10 0 0 0 0 20zM12 16v-4M12 8h.01",
    settings: "M12 15a3 3 0 1 0 0-6 3 3 0 0 0 0 6zM19.4 15a1.7 1.7 0 0 0 .3 1.8l.1.1a2 2 0 1 1-2.8 2.8l-.1-.1a1.7 1.7 0 0 0-1.8-.3 1.7 1.7 0 0 0-1 1.5V21a2 2 0 0 1-4 0v-.1a1.7 1.7 0 0 0-1.1-1.5 1.7 1.7 0 0 0-1.8.3l-.1.1a2 2 0 1 1-2.8-2.8l.1-.1a1.7 1.7 0 0 0 .3-1.8 1.7 1.7 0 0 0-1.5-1H3a2 2 0 0 1 0-4h.1a1.7 1.7 0 0 0 1.5-1.1 1.7 1.7 0 0 0-.3-1.8l-.1-.1a2 2 0 1 1 2.8-2.8l.1.1a1.7 1.7 0 0 0 1.8.3H9a1.7 1.7 0 0 0 1-1.5V3a2 2 0 0 1 4 0v.1a1.7 1.7 0 0 0 1 1.5 1.7 1.7 0 0 0 1.8-.3l.1-.1a2 2 0 1 1 2.8 2.8l-.1.1a1.7 1.7 0 0 0-.3 1.8V9a1.7 1.7 0 0 0 1.5 1H21a2 2 0 0 1 0 4h-.1a1.7 1.7 0 0 0-1.5 1z",
    cards: "M7 3h10a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2zM2 7v12M22 7v12",
    swap: "M16 3l4 4-4 4M20 7H8M8 21l-4-4 4-4M4 17h12",
    list: "M8 6h13M8 12h13M8 18h13M3 6h.01M3 12h.01M3 18h.01",
    flask: "M9 3h6M10 3v6L4.5 18.5A2 2 0 0 0 6.2 21.5h11.6a2 2 0 0 0 1.7-3L14 9V3M7.5 15h9",
    chart: "M3 3v18h18M7 15l4-4 3 3 5-6",
    sparkle: "M12 3l1.8 5.2L19 10l-5.2 1.8L12 17l-1.8-5.2L5 10l5.2-1.8zM19 17l.8 2.2L22 20l-2.2.8L19 23l-.8-2.2L16 20l2.2-.8z",
    target: "M12 22a10 10 0 1 0 0-20 10 10 0 0 0 0 20zM12 18a6 6 0 1 0 0-12 6 6 0 0 0 0 12zM12 14a2 2 0 1 0 0-4 2 2 0 0 0 0 4z",
    lock: "M5 11h14a1 1 0 0 1 1 1v8a1 1 0 0 1-1 1H5a1 1 0 0 1-1-1v-8a1 1 0 0 1 1-1zM8 11V7a4 4 0 0 1 8 0v4",
    play: "M6 4l14 8-14 8z",
    flag: "M4 22V4M4 4h13l-2 4 2 4H4",
    x: "M18 6 6 18M6 6l12 12",
    edit: "M12 20h9M16.5 3.5a2.1 2.1 0 0 1 3 3L7 19l-4 1 1-4z",
    heart: "M20.8 4.6a5.5 5.5 0 0 0-7.8 0L12 5.7l-1-1.1a5.5 5.5 0 0 0-7.8 7.8l1 1.1L12 21l7.8-7.5 1-1.1a5.5 5.5 0 0 0 0-7.8z",
    eye: "M1 12s4-8 11-8 11 8 11 8-4 8-11 8S1 12 1 12zM12 15a3 3 0 1 0 0-6 3 3 0 0 0 0 6z",
    baby: "M12 12a4 4 0 1 0 0-8 4 4 0 0 0 0 8zM6 21v-1a6 6 0 0 1 12 0v1M10 8h.01M14 8h.01",
    bug: "M8 2l2 2M16 2l-2 2M9 7a3 3 0 0 1 6 0M12 20a6 6 0 0 1-6-6v-3a6 6 0 0 1 12 0v3a6 6 0 0 1-6 6zM12 11v9M6 13H2M22 13h-4M6 9 3 7M18 9l3-2M6 17l-3 2M18 17l3 2",
    lungs: "M12 3v8M12 11c-1 1-2 1.5-3 1.5M12 11c1 1 2 1.5 3 1.5M8.5 7C6 7 3 11 3 17c0 2 1 3 3 3 3 0 4-2 4-5V9a2 2 0 0 0-1.5-2zM15.5 7C18 7 21 11 21 17c0 2-1 3-3 3-3 0-4-2-4-5V9a2 2 0 0 1 1.5-2z",
    brain: "M9.5 2A2.5 2.5 0 0 0 7 4.5v.1A3 3 0 0 0 4.5 9a3 3 0 0 0 .5 5.5A3 3 0 0 0 9 19.5a2.5 2.5 0 0 0 3 0V4a2 2 0 0 0-2.5-2zM14.5 2A2.5 2.5 0 0 1 17 4.5v.1A3 3 0 0 1 19.5 9a3 3 0 0 1-.5 5.5A3 3 0 0 1 15 19.5a2.5 2.5 0 0 1-3 0",
    drop: "M12 2.7s-7 7.6-7 12.3a7 7 0 0 0 14 0c0-4.7-7-12.3-7-12.3z",
    bone: "M17 10c.7-.7 1.7-.7 2.5 0a2 2 0 0 0 2-3 2 2 0 0 0-3-2c.7-.8.7-1.8 0-2.5a2 2 0 0 0-3.5 1.5L7 13a2 2 0 0 0-1.5 3.5c.7.7 1.7.7 2.5 0a2 2 0 0 0 2 3 2 2 0 0 0 3 2c-.7.8-.7 1.8 0 2.5"
  };

  function svg(name, size, extra) {
    var d = P[name] || P.info;
    size = size || 22;
    return "<svg class='ico" + (extra ? " " + extra : "") + "' width='" + size + "' height='" + size + "' viewBox='0 0 24 24' fill='none' " +
      "stroke='currentColor' stroke-width='1.9' stroke-linecap='round' stroke-linejoin='round' aria-hidden='true'><path d='" + d + "'/></svg>";
  }

  // Category → icon + hue, used for avatars and accents across the app.
  var CAT = {
    "Cardiovascular": ["heart", 352], "Respiratory": ["lungs", 200], "Gastrointestinal": ["drop", 28],
    "Endocrine": ["flask", 265], "Musculoskeletal": ["bone", 32], "Renal & Urology": ["drop", 210],
    "Haematology": ["drop", 0], "Oncology": ["target", 290], "Toxicology & Poisoning": ["alert", 18],
    "Infectious Diseases": ["bug", 150], "Neurology": ["brain", 250], "Mental Health": ["brain", 275],
    "Obstetrics & Gynaecology": ["baby", 330], "Paediatrics": ["baby", 190], "Sexual & Reproductive Health": ["heart", 320],
    "Dermatology": ["sparkle", 40], "ENT": ["info", 180], "Eye": ["eye", 205], "Emergency": ["alert", 5],
    "Pain & Palliative Care": ["heart", 300], "Nutrition": ["sparkle", 95], "Dental & Oral": ["info", 170],
    "Anaesthesia": ["drop", 230],
    // drug groups
    "Analgesic": ["pill", 300], "Anti-infective": ["bug", 150], "Antimalarial": ["bug", 120], "Antiretroviral": ["bug", 175],
    "Anti-TB": ["lungs", 160], "CNS": ["brain", 250], "Psychiatric": ["brain", 275], "Obstetric": ["baby", 330],
    "Allergy": ["sparkle", 45], "Antidote": ["alert", 18], "Urology": ["drop", 210]
  };
  function cat(name) { return CAT[name] || ["pill", 168]; }

  window.Icon = { svg: svg, cat: cat };
})();
