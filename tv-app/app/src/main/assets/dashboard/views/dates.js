/*
 * Mosque TV dashboard: the start of Ramadan and the two Eids of this Hijri year. Automatic by default
 * (the official announcement when received, else the estimate); a mosque that follows its
 * own sighting sets them by hand.
 */
(function () {
  "use strict";

  var SOURCES = { MANUAL: "يدوي", OFFICIAL: "رسمي", ESTIMATE: "بانتظار الإعلان الرسمي" };
  var ISO = /^\d{4}-\d{2}-\d{2}$/;
  var KEYS = ["ramadanStart", "eidFitr", "eidAdha"];

  /**
   * One event: its card, whether the admin changed it since it was drawn, and a reader giving null
   * (automatic), the manual date, or an error.
   */
  function eventCard(ctx, event) {
    var el = ctx.el;
    // "الاثنين 8 فيفري 2027", with the months as Tunisia names them.
    var longDate = ctx.longDate;
    var manual = event.source === "MANUAL";
    var id = "dates-" + event.id;
    var auto = el("input", { type: "checkbox", id: id + "-auto", checked: !manual });
    var date = el("input", {
      type: "date", id: id, class: "ltr tabular", value: event.date || event.automatic || "",
      disabled: !manual, attrs: { min: event.min || false, max: event.max || false }
    });
    var badge = el("span", { class: "badge" });
    var national = event.announcedDate || (event.automaticSource === "OFFICIAL" || event.source === "OFFICIAL" ? event.automatic : null);
    var automaticSource = event.automaticSource || (national ? "OFFICIAL" : (manual ? null : event.source));
    var automaticDate = longDate(event.automatic || event.date);
    if (automaticSource === "ESTIMATE" && event.candidateFirst && event.candidateLast && event.candidateFirst !== event.candidateLast) {
      automaticDate = longDate(event.candidateFirst) + " أو " + longDate(event.candidateLast);
    }
    var automaticText = el("p", { text: automaticDate });
    var consequence = el("p", { class: "caution" });
    var manualFields = el("div", {},
      el("label", { text: "تاريخ المسجد", attrs: { for: id } }), date, consequence);

    function showChoice() {
      date.disabled = auto.checked;
      manualFields.hidden = auto.checked;
      automaticText.hidden = !auto.checked;
      badge.className = "badge" + (auto.checked ? "" : " current");
      badge.textContent = auto.checked ? (SOURCES[automaticSource] || "تلقائي") : SOURCES.MANUAL;
      consequence.textContent = national && national !== date.value
        ? "المعلن رسميًا " + longDate(national)
        : "يبقى تاريخ المسجد معتمدًا بعد الإعلان الرسمي.";
    }
    auto.addEventListener("change", function (change) {
      if (!auto.checked && !date.value) date.value = event.automatic || event.date || "";
      showChoice();
      // Restoring a kept edit must not open the keyboard.
      if (!auto.checked && change.isTrusted) date.focus();
    });
    date.addEventListener("input", showChoice);
    showChoice();

    var node = el("section", { class: "card " + (manual ? "level-WARNING" : "level-INFO") },
      el("div", { class: "head" }, el("h2", { text: event.name || event.id }), badge),
      automaticText,
      el("label", { class: "check", attrs: { for: auto.id } }, auto, "استخدام التاريخ التلقائي"),
      manualFields);

    // As drawn from the TV: an event left alone is not sent, so a date set meanwhile (on the remote,
    // from a USB key or another phone) is not reverted.
    var start = { auto: auto.checked, date: date.value };
    function changed() {
      return auto.checked !== start.auto || (!auto.checked && date.value !== start.date);
    }

    function read() {
      if (auto.checked) return { value: null };
      var value = date.value;
      var name = event.name || event.id;
      if (!ISO.test(value)) return { error: name + ": اختر تاريخًا أو اجعله تلقائيًا" };
      if (event.min && value < event.min) return { error: name + ": التاريخ لا يسبق " + event.min };
      if (event.max && value > event.max) return { error: name + ": التاريخ لا يتجاوز " + event.max };
      return { value: value };
    }

    return { event: event, node: node, changed: changed, read: read };
  }

  function render(root, ctx) {
    var el = ctx.el;
    var data = ctx.state.islamicDates;
    // Only the three keys the settings file knows, so the form never sends a field the TV refuses.
    var events = data && Array.isArray(data.events)
      ? data.events.filter(function (event) { return event && KEYS.indexOf(event.id) >= 0; })
      : [];
    if (!data || !data.hijriYear || !events.length) {
      root.appendChild(el("div", { class: "card level-INFO", text: "لا تتوفّر تواريخ رمضان والعيد على التلفاز الآن." }));
      return;
    }

    root.appendChild(el("h2", { class: "page", text: "السنة " + data.hijriYear + " هـ" }));
    var cards = events.map(function (event) { return eventCard(ctx, event); });
    cards.forEach(function (card) { root.appendChild(card.node); });

    var saveButton = el("button", { type: "button", class: "primary", text: "معاينة وحفظ" });
    saveButton.addEventListener("click", function () {
      var errors = [];
      var dates = {};
      cards.forEach(function (card) {
        if (!card.changed()) return;
        var result = card.read();
        if (result.error) errors.push(result.error);
        else dates[card.event.id] = result.value;
      });
      if (errors.length) {
        ctx.toast(errors.join(" · "), "error");
        return;
      }
      if (!Object.keys(dates).length) {
        ctx.toast("لا تغيير");
        return;
      }
      var years = {};
      years[String(data.hijriYear)] = dates;
      saveButton.disabled = true;
      ctx.submit({ islamicDates: years }).then(function () {
        saveButton.disabled = false;
      }, function (error) {
        saveButton.disabled = false;
        ctx.toast(error.message, "error");
      });
    });
    root.appendChild(el("div", { class: "actions" }, saveButton));
  }

  Dashboard.registerView({ id: "dates", title: "رمضان والعيد", form: true, render: render });
})();
