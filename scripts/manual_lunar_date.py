#!/usr/bin/env python3
"""Prepare one reviewed change to Tunisia's published Ramadan and Eid dates."""

import argparse
import dataclasses
import datetime as dt
import json
from pathlib import Path
import re
import tempfile
import unicodedata
from urllib.request import Request, urlopen

import detect_tunisian_lunar_dates as detector
from lunar_revision import next_revision
from lunar_source_pages import credited_origin
from lunar_withdrawal import check_withdrawal, project_review_number
from detect_tunisian_lunar_dates import (
    EVENTS, JSON_DATE_RE, official_dates_path, validate_neighboring_records, validate_override_record,
)
from prepare_islamic_date_pr import EVENT_TIMESTAMPS, timestamp


def evidence_url(value: str) -> str:
    # Angle brackets delimit the review's Markdown autolinks.
    if (not detector.is_publisher_url(value)
            or any(c in "<>" or unicodedata.category(c).startswith("C") for c in value)):
        raise ValueError("Use a direct HTTPS link from a recognized Tunisian publisher.")
    return value


def review_text(value: str | None, label: str) -> str:
    """One bounded verbatim passage or reason, rendered as plain text in the review."""
    # Keep paragraph and wire-credit boundaries when the detector checks the original wording.
    text = "\n".join(" ".join(line.split()) for line in (value or "").splitlines() if line.strip())
    if not text or len(text) > 1500 or any(c != "\n" and unicodedata.category(c) == "Cc" for c in text):
        raise ValueError(f"Enter a {label} of 1 to 1500 characters.")
    return text


def github_json(url: str):
    request = Request(url, headers={
        "Accept": "application/vnd.github+json",
        "User-Agent": ("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 "
                       "(KHTML, like Gecko) Chrome/156.0.0.0 Safari/537.36"),
    })
    with urlopen(request, timeout=10) as response:
        raw = response.read(1_000_001)
    if len(raw) > 1_000_000:
        raise ValueError("The previous review is too large to read.")
    return json.loads(raw)


def project_review(
    url: str, number: int, event: detector.TargetEvent, year: int, date: str,
) -> detector.ArticleCandidate:
    api = f"https://api.github.com/repos/kitkat3rd/TunisianPrayerTimes/pulls/{number}"
    review = github_json(api)
    if (not isinstance(review, dict) or not review.get("merged_at") or review.get("number") != number
            or not isinstance(review.get("title"), str) or not isinstance(review.get("body") or "", str)):
        raise ValueError("Link to the merged pull request that introduced the date.")
    # The merged code change is independent of the editable PR title and description.
    paths = {f"data/official-islamic-dates/{year}.json", f"docs/ramadan-override-{year}.json"}
    change = re.compile(rf'^\+[^\n]*"{event.override_field}"\s*:\s*"{re.escape(date)}"', re.M)
    for page in range(1, 31):  # The pull-request-files endpoint exposes at most 3,000 files.
        files = github_json(f"{api}/files?per_page=100&page={page}")
        if not isinstance(files, list):
            break
        matching = next((f["filename"] for f in files if f.get("filename") in paths
                         and change.search(f.get("patch") or "")), None)
        if matching:
            summary = f"The merged change to {matching} set {event.key} for {year} to {date}."
            return detector.ArticleCandidate(
                id="", source_name="Previous project review", source_domain="github.com", source_tier="project",
                provider="project_review", title=review["title"], url=url, published=None, snippet=summary,
                source_text=review["title"] + "\n" + (review["body"] or "") + "\n" + summary,
            )
        if len(files) < 100:
            break
    raise ValueError("The linked review does not show a merged change setting this event to the published date.")


def read_source(
    args: argparse.Namespace, event: detector.TargetEvent, year: int, date: str, url: str, excerpt: str | None,
) -> tuple[detector.ArticleCandidate, str | None]:
    review_number = project_review_number(url)
    if review_number:
        if args.withdrawal_basis != "entry-error":
            raise ValueError("A previous project review can support withdrawal of a publication error.")
    else:
        evidence_url(url)
    attested = args.evidence_mode != "read-links"
    if attested or (args.operation == "withdraw" and not review_number) or excerpt:
        excerpt = review_text(excerpt, "verbatim excerpt from each original source")
    if attested:
        source = (detector.Source("Previous project review", "github.com", "project") if review_number
                  else detector.classify_source(url, ""))
        broadcast = args.evidence_mode == "mufti-broadcast"
        if broadcast and source.domain not in detector.BROADCAST_DOMAINS:
            raise ValueError("Use a recording hosted by Tunisian national television or national radio.")
        provider = "manual_mufti_broadcast" if broadcast else "manual_transcript"
        candidate = detector.ArticleCandidate(
            id="", source_name=source.name, source_domain=source.domain, source_tier=source.tier,
            provider="manual_project_review" if review_number else provider, title="", url=url, published=None,
            snippet="", source_text=excerpt, origin_domain=credited_origin(excerpt), statement_date=args.statement_date,
        )
        return candidate, excerpt

    try:
        article = (project_review(url, review_number, event, year, date) if review_number
                   else detector.publisher_article(url))
    except OSError as error:
        raise ValueError("Could not retrieve the source. Retry or supply an excerpt that you checked.") from error
    if article is None:
        raise ValueError("Could not read the original report. Check the URL or supply a reviewed excerpt.")
    if not review_number:
        evidence_url(article.url)
    if excerpt and " ".join(excerpt.split()) not in " ".join(article.source_text.split()):
        raise ValueError("The supplied excerpt does not match the retrieved source.")
    return article, excerpt or (article.snippet if review_number else None)


def review_evidence(
    args: argparse.Namespace, event: detector.TargetEvent, year: int, event_date: str,
) -> list[str]:
    mode = args.evidence_mode
    attested = mode != "read-links"
    if mode == "mufti-broadcast" and args.second_source:
        raise ValueError("Use one link to the recording of the Mufti’s own statement.")
    if not args.second_source and args.second_quote:
        raise ValueError("A second excerpt needs a second source URL.")
    if args.statement_date:
        if not attested or not JSON_DATE_RE.fullmatch(args.statement_date):
            raise ValueError("Use YYYY-MM-DD for the original date in Tunis in a reviewed excerpt or broadcast.")
        dt.date.fromisoformat(args.statement_date)
    elif attested:
        raise ValueError("Enter the original date in Tunis for the statement, recording or review.")

    withdrawal = args.operation == "withdraw"
    if withdrawal and not args.withdrawal_basis:
        raise ValueError("Specify entry-error or mufti-retraction for the withdrawal.")
    if not withdrawal and (args.withdrawal_basis or args.reason):
        raise ValueError("The withdrawal reason and basis apply only to withdraw.")
    reason = review_text(args.reason, "withdrawal reason") if withdrawal else None
    sources = [(args.source, args.quote)]
    if args.second_source:
        sources.append((args.second_source, args.second_quote))
    candidates = []
    passages = {}
    for index, (url, excerpt) in enumerate(sources, 1):
        candidate, passage = read_source(args, event, year, event_date, url, excerpt)
        if any(item.url == candidate.url for item in candidates):
            raise ValueError("The second source must be a different report.")
        candidates.append(dataclasses.replace(candidate, id=f"s{index}"))
        if passage:
            passages[candidate.url] = passage

    lines = ["### Evidence", ""]
    if attested:
        lines += [f"The submitter checked the original source and transcribed its wording. "
                  f"The original date in Tunis is {args.statement_date}.", ""]
        if mode == "mufti-broadcast":
            lines += ["The submitter identifies the speaker in this recording as Tunisia’s Mufti.", ""]
        if len(candidates) > 1:
            lines += ["The submitter checked the reporting credits on both originals.", ""]
    else:
        lines += ["The workflow retrieved the original sources.", ""]

    if withdrawal:
        excerpts = [dataclasses.replace(c, source_text=passages.get(c.url, c.source_text)) for c in candidates]
        check_withdrawal(args.withdrawal_basis, event, year, dt.date.fromisoformat(event_date), excerpts,
                         allow_attested=attested)
        meaning = ("The submitter reports an error in our published entry." if args.withdrawal_basis == "entry-error"
                   else "The sources report that the Mufti retracted the previously published decision.")
        lines += [meaning, "", *("    " + line for line in reason.splitlines()), ""]
    else:
        assessment = detector.assess_announcements(event, year, candidates, allow_attested=attested)
        if not assessment["accepted"]:
            raise ValueError(assessment["rejection_reason"] or "The evidence does not establish a decision.")
        if assessment["selected_date"] != event_date:
            raise ValueError(f"The evidence gives {assessment['selected_date']} for {event.label}. "
                             f"The proposed event date is {event_date}.")
        supported = {item["url"]: " ".join(item["quote"].split()) for item in assessment["evidence"]}
        candidates = [c for c in candidates if c.url in supported]
        if not attested:
            passages = supported
    for candidate in candidates:
        lines += [f"{candidate.source_name} · <{candidate.url}>", ""]
        quote = passages.get(candidate.url)
        if quote:
            lines.extend("    " + line for line in quote.splitlines())
            lines.append("")
    return lines


def write_record(path: Path, record: dict) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    output = tempfile.NamedTemporaryFile(mode="w", encoding="utf-8", newline="\n", dir=path.parent, delete=False)
    temp = Path(output.name)
    try:
        with output:
            json.dump(record, output, ensure_ascii=False, indent=2)
            output.write("\n")
        temp.replace(path)
    finally:
        temp.unlink(missing_ok=True)


def prepare(args: argparse.Namespace) -> None:
    if not re.fullmatch(r"[0-9]{4}", args.year):
        raise ValueError("Enter a four-digit Hijri year.")
    year = int(args.year)

    month_start = args.event == "dhul_hijja_start"
    event = EVENTS["eid_adha" if month_start else args.event]
    if not JSON_DATE_RE.fullmatch(args.date):
        raise ValueError("Enter the Gregorian date as YYYY-MM-DD.")
    day = dt.date.fromisoformat(args.date)
    date = (day + dt.timedelta(days=9) if month_start else day).isoformat()
    validate_override_record({"hijriYear": year, event.override_field: date}, year)

    root = args.repo_root.resolve()
    path = official_dates_path(root, year)
    if args.body_file.resolve().is_relative_to(path.parent.resolve()):
        raise ValueError("Write the review body outside the official-date directory.")
    record = (json.loads(path.read_text(encoding="utf-8")) if path.exists()
              else {"hijriYear": year, **dict.fromkeys(EVENT_TIMESTAMPS)})
    validate_override_record(record, year)
    field = event.override_field
    before = record.get(field)
    if args.operation == "announce" and before and before != date:
        raise ValueError(f"{event.label} already has a date. Use correct to change it.")
    if args.operation == "correct" and before is None:
        raise ValueError(f"There is no existing date for {event.label} to correct.")
    if args.operation == "withdraw" and before and before != date:
        raise ValueError("The supplied withdrawal date differs from the published date.")
    after = None if args.operation == "withdraw" else date
    changed = before != after
    evidence = review_evidence(args, event, year, date)
    if changed:
        record["revision"] = next_revision(record if path.exists() else None)
        # Give legacy dates their original provenance before updating the document timestamp.
        for key, updated_key in EVENT_TIMESTAMPS.items():
            record.setdefault(updated_key, record.get("lastUpdated") if record.get(key) else None)
        now = dt.datetime.now(dt.timezone.utc)
        for key in ("lastUpdated", EVENT_TIMESTAMPS[field]):
            previous = timestamp(record.get(key))
            if previous is not None and previous >= now:
                raise ValueError("The published update time is ahead of the publishing clock.")
        updated = now.isoformat(timespec="microseconds").replace("+00:00", "Z")
        record.update({field: after, EVENT_TIMESTAMPS[field]: updated, "lastUpdated": updated})
    validate_neighboring_records(root, record, year)

    lines = [f"## {args.operation.capitalize()} {event.label} for Hijri year {year}", ""]
    if month_start:
        lines += [f"The entered date for 1 Dhul Hijja is {args.date}. The corresponding Eid al-Adha date is {date}, nine days later.", ""]
    lines += [
        "| Published date | Proposed date |",
        "| --- | --- |",
        f"| {before or 'No published date'} | {after or 'No published date'} |",
        "",
    ]
    if not changed:
        lines += ["The published record already matches this request.", ""]
    if args.operation == "withdraw":
        lines += ["Devices that cached the previous date may keep it after this withdrawal.", ""]
    lines += evidence
    args.body_file.parent.mkdir(parents=True, exist_ok=True)
    args.body_file.write_text("\n".join(lines) + "\n", encoding="utf-8", newline="\n")
    if changed:
        write_record(path, record)


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--repo-root", type=Path, default=Path.cwd())
    parser.add_argument("--event", choices=[*EVENTS, "dhul_hijja_start"], required=True)
    parser.add_argument("--year", required=True)
    parser.add_argument("--operation", choices=["announce", "correct", "withdraw"], required=True)
    parser.add_argument("--date", required=True, help="Gregorian event date. On withdrawal, checks the current value.")
    parser.add_argument("--source", required=True)
    parser.add_argument("--second-source")
    parser.add_argument("--evidence-mode", choices=("read-links", "reviewed-excerpts", "mufti-broadcast"),
                        default="read-links")
    parser.add_argument("--statement-date", help="Original statement date in Tunis for manually reviewed evidence.")
    parser.add_argument("--quote", help="Verbatim passage, including its attribution and any wire-service credit.")
    parser.add_argument("--second-quote")
    parser.add_argument("--withdrawal-basis", choices=("entry-error", "mufti-retraction"))
    parser.add_argument("--reason", help="Why the previously published date should be withdrawn.")
    parser.add_argument("--body-file", type=Path, required=True)
    try:
        prepare(parser.parse_args())
    except (OSError, OverflowError, ValueError) as error:
        parser.exit(1, f"{error}\n")


if __name__ == "__main__":
    main()
