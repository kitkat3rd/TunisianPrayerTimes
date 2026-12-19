"""Check the cited basis for withdrawing a published Tunisian calendar date."""
import datetime as dt
import re

import detect_tunisian_lunar_dates as detector


def project_review_number(url: str) -> int | None:
    match = re.fullmatch(r"https://github\.com/kitkat3rd/TunisianPrayerTimes/pull/([1-9]\d{0,9})/?", url, re.I)
    return int(match[1]) if match else None


_HIJRI = re.compile(r"(?<!\d)(1[3-5]\d{2}|1600)(?!\d)")
_EVENT = {
    "ramadan_start": r"ramadan_start|ramadan start|هلال(?: شهر)? رمضان|croissant.{0,16}ramadan",
    "eid_fitr": r"eid_fitr|eid al[- ]fitr|هلال(?: شهر)? شوال|croissant.{0,16}(?:chaw|shaw)",
    "eid_adha": r"eid_adha|eid al[- ]adha|هلال(?: شهر)? ذ[وي] الحجة|croissant.{0,24}(?:hijj|hidj)",
}
# Count a completed withdrawal of the announcement or its date. Cancelling the prayer,
# retracting a rumour, and predicting a withdrawal are different statements.
_AR_OBJECT = r"(?:بلاغ(?:ها|ه|نا)?|بيان(?:ها|ه|نا)?|قرار(?:ها|ه|نا)?|البلاغ|البيان|القرار|موعد|تحديد موعد)"
_AR_ACT = (r"(?:(?:قد )?(?:سحب(?:ت)?|الغ[يت]|تراجع(?:ت)? عن)|تم (?:سحب|الغاء)"
           r"|(?:اعلن(?:ت)?|يعلن|تعلن)(?: عن)? (?:سحب|الغاء|التراجع عن))")
_FR_NOUN = r"(?:precedent[e]? |ancien[ne]* )?(?:communique|decision|annonce|date)"
_FR_OBJECT = rf"(?:(?:sa|son|leur|le|la|notre) |l'){_FR_NOUN}"
_FR_ACT = (rf"(?:a (?:officiellement )?(?:retire|annule|revoque) {_FR_OBJECT}"
           rf"|(?:annonce|a annonce) (?:le retrait|l'annulation) (?:de {_FR_OBJECT}|du {_FR_NOUN}))")
_AR_AUTH = r"(?:مفتي الجمهورية(?: التونسية)?|(?:دار|ديوان) الافتاء(?: التونسي(?:ة)?)?)"
_FR_AUTH = r"(?:(?:grand )?m(?:u|ou)fti(?: de (?:la republique|tunisie)| tunisien)?(?: tunisienne)?|(?:dar|diwan)[ -](?:al[ -])?ifta)"
_REPORTED = re.compile(
    rf"{_AR_AUTH}[:：،]? (?:انه |انها )?{_AR_ACT} {_AR_OBJECT}|"
    rf"(?:سحب(?:ت)?|الغ[يت]|تراجع(?:ت)?) (?:سماحة )?{_AR_AUTH} (?:عن )?{_AR_OBJECT}|"
    rf"{_FR_AUTH}\s*,?\s*{_FR_ACT}"
)
_FIRST_PERSON = re.compile(
    rf"(?:نسحب|نلغي|نتراجع عن|نعلن (?:سحب|الغاء|التراجع عن)) {_AR_OBJECT}|"
    rf"(?:nous (?:retirons|annulons)|je (?:retire|revoque)|j'annule) {_FR_OBJECT}"
)
# The withdrawn text must have set the date itself. A message about travel, holiday
# greetings or the prayer hour on the same civil day cannot withdraw the calendar date.
_DATE_LINK = re.compile(
    r"(?:(?:سبق ان |السابق |الرسمي )?(?:(?:الذي|التي) )?(?:حدد|يحدد|حددت|تحدد|المحدد|المحددة|بتحديد|القاضي بتحديد)"
    r"(?: (?:الاعلان عن|تاريخ|يوم|تحديد|موعد|لموعد|لتاريخ|ليوم))*|"
    r"(?:(?:السابق |الرسمي )?(?:بشان|حول|بخصوص|المتعلق ب|المتعلقة ب)) ?(?:تاريخ|موعد)|"
    r"(?:(?:precedent[e]?|officiel(?:le)?) )?(?:(?:qui )?(?:fixant|fixait|fixe|annoncant|annoncait|indiquant|precisant)"
    r"(?: (?:la date|le jour|le debut))?|(?:(?:relati(?:f|ve) a|sur|concernant|au sujet de) )?(?:la date|le jour)))"
    r"(?: (?:de|du|de l'|de la|pour|pour l'|le|la|l'|de ce|de cet))?(?: l')?"
)
_UNCERTAIN = re.compile(
    r"(?:اشاعة|شايعة|شائعة|ينفي|نفي|زعم|يكذب|هل|لو|لم يسحب|لم يتراجع|لن يسحب|لن يتراجع)|"
    r"\b(?:rumeur|dementi?|faux|fausse|aurait|pourrait|devrait|possible|suppose|si)\b"
)
_OTHER_SUBJECT = re.compile(r"(?:صلاة|خطبة|احتفال|توقيت الصلاة)|\b(?:priere|sermon|ceremonie|horaire)s?\b")
_LUNAR_FORECAST = re.compile(
    r"(?:حسابات|معطيات|توقعات) فلكية|حسب الحسابات الفلكية|امكانية (?:الرؤية|الروية|رؤية|روية) الهلال|"
    r"(?:يمكن|تتعذر|تستحيل) (?:رؤية|روية|رصد) (?:ال)?هلال|(?:تحري|تحري رؤية) هلال|"
    r"(?:calculs?|previsions?|donnees) astronomiques?|(?:visibilite|observation) du croissant|"
    r"(?:croissant|هلال).{0,60}(?:serait visible|pourrait etre visible|يمكن رصده|قد يظهر)|"
    r"(?:موعد|غرة|بداية|تاريخ).{0,40}(?:المنتظر|المتوقع)|"
    r"(?:date|premier jour).{0,40}(?:probable|prevu|attendu|estime)"
)


def event_start(text: str, event: detector.TargetEvent) -> int | None:
    matches = [detector._EVENT_NAMES[event.key].search(text), re.search(_EVENT[event.key], text)]
    if event.key == "eid_adha":
        matches.append(detector._DHUL_HIJJA.search(text))
    return min((match.start() for match in matches if match), default=None)


def relevant_date(text: str, event: detector.TargetEvent, year: int, old_date: dt.date,
                  candidate: detector.ArticleCandidate, *, exact: bool) -> bool:
    hijri_years = {int(y) for y in _HIJRI.findall(text)}
    if hijri_years - {year}:
        return False
    reference = detector.evidence_iso_date(candidate.statement_date) or detector.evidence_iso_date(candidate.published)
    has_date, written = detector.written_date(text, reference)
    if has_date:
        if written is None:
            return False
        expected = [old_date]
        if event.key == "eid_adha" and not detector._EVENT_NAMES[event.key].search(text):
            expected.append(old_date - dt.timedelta(days=9))
        return any(abs((written - day).days) <= (0 if exact else 4) for day in expected)
    return bool(hijri_years) or (not exact and bool(re.search(rf"(?<!\d){old_date.year}(?!\d)", text)))


def previous_review_matches(candidate: detector.ArticleCandidate, event: detector.TargetEvent, year: int,
                            old_date: dt.date, allow_attested: bool) -> bool:
    if not project_review_number(candidate.url) or (candidate.provider == "manual_project_review" and not allow_attested):
        return False
    body = detector.normalize_evidence_text(candidate.source_text)
    text = detector.normalize_evidence_text(candidate.title) + " " + body
    return (event_start(text, event) is not None and set(_HIJRI.findall(text)) == {str(year)}
            and bool(re.search(rf"(?<![0-9]){old_date.isoformat()}(?![0-9])", body)))


def cited_a_forecast(candidate: detector.ArticleCandidate, event: detector.TargetEvent, year: int,
                     old_date: dt.date) -> bool:
    # The prediction and its subject must be in the same assertion. A calendar
    # estimate in a separate paragraph does not turn an unrelated report into evidence.
    for sentence in re.split(r"(?<=[.!?؟؛;])\s+|[\r\n]+", candidate.source_text):
        text = detector.normalize_evidence_text(sentence)
        if (event_start(text, event) is not None and _LUNAR_FORECAST.search(text)
                and not detector._FOREIGN.search(text) and not detector._ATTRIBUTION.search(text)
                and not _OTHER_SUBJECT.search(text) and relevant_date(text, event, year, old_date, candidate, exact=False)):
            return True
    return False


def retraction_evidence(candidate: detector.ArticleCandidate, event: detector.TargetEvent,
                        year: int, old_date: dt.date) -> bool:
    original = detector.is_mufti_office_domain(candidate.source_domain) or candidate.provider == "manual_mufti_broadcast"
    for sentence in re.split(r"(?<=[.!?؟؛;])\s+|[\r\n]+", candidate.source_text):
        text = detector.normalize_evidence_text(sentence)
        if (text.endswith(("?", "؟")) or detector._FORECAST.search(text) or detector._FOREIGN.search(text)
                or detector._FOREIGN_OFFICE.search(text) or _UNCERTAIN.search(text) or _OTHER_SUBJECT.search(text)):
            continue
        act = _REPORTED.search(text)
        if act is None and original:
            act = _FIRST_PERSON.search(text)
        if act is None or (not original and not detector._NATIONAL.search(text)):
            continue
        # The event and old date belong to the retracted declaration, after the withdrawal verb.
        target = text[act.end():].strip()
        name_start = event_start(target, event)
        if name_start is None:
            continue
        connector = target[:name_start].strip(" :،,")
        directly_withdraws_date = act.group().endswith((" date", " موعد")) and connector in {"", "de", "de l'", "du", "ل"}
        if ((directly_withdraws_date or _DATE_LINK.fullmatch(connector))
                and relevant_date(target, event, year, old_date, candidate, exact=True)):
            return True
    return False


def check_withdrawal(basis: str, event: detector.TargetEvent, year: int, old_date: dt.date,
                     candidates: list[detector.ArticleCandidate], *, allow_attested: bool) -> None:
    if basis == "entry-error":
        project_providers = {"project_review", "manual_project_review"}
        reviews = [item for item in candidates if item.provider in project_providers]
        reports = [item for item in candidates if item.provider not in project_providers]
        if (not candidates or not all(previous_review_matches(item, event, year, old_date, allow_attested) for item in reviews)
                or not all(detector.eligible_original(item, allow_attested) for item in reports)):
            raise ValueError("The cited material must identify the original publication of this event and year.")
        if not reports:
            return
        if any(retraction_evidence(item, event, year, old_date) for item in reports):
            check_withdrawal("mufti-retraction", event, year, old_date, reports, allow_attested=allow_attested)
            return
        decision = detector.assess_announcements(event, year, reports, allow_attested=allow_attested)
        if not decision["conflict"]:
            if decision["accepted"] and decision["selected_date"] != old_date.isoformat():
                if all(detector.grounded_candidate_evidence(event, year, item) or cited_a_forecast(item, event, year, old_date)
                       for item in reports):
                    return
            if not decision["evidence"] and all(cited_a_forecast(item, event, year, old_date) for item in reports):
                return
        raise ValueError("To remove a mistaken entry, cite its original project review, the lunar forecast "
                         "used as an announcement, or sufficient original evidence of a different decision.")
    if basis != "mufti-retraction":
        raise ValueError("Select entry-error or mufti-retraction as the reason for withdrawal.")
    if (not candidates or not all(detector.eligible_original(item, allow_attested)
                                  and retraction_evidence(item, event, year, old_date) for item in candidates)
            or not detector.sufficient_sources(candidates, allow_attested=allow_attested)):
        raise ValueError("The evidence must explicitly attribute withdrawal of the previously announced date "
                         "to Tunisia's Mufti and meet the usual source requirements.")
