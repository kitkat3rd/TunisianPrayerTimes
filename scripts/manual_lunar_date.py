#!/usr/bin/env python3
"""Prepare one reviewed change to Tunisia's published Ramadan and Eid dates."""

import argparse
import datetime as dt
import json
from pathlib import Path
import re
import tempfile
import unicodedata
from urllib.parse import urlsplit

from detect_tunisian_lunar_dates import (
    EVENTS, JSON_DATE_RE, official_dates_path, validate_neighboring_records, validate_override_record,
)
from prepare_islamic_date_pr import EVENT_TIMESTAMPS, timestamp


def evidence_url(value: str) -> str:
    # Angle brackets delimit the Markdown autolink. Reject delimiters and invisible controls.
    if any(c.isspace() or c in "<>\\" or unicodedata.category(c).startswith("C") for c in value):
        raise ValueError("A source URL contains a space, control character or invalid delimiter.")
    url = urlsplit(value)
    if url.scheme != "https" or not url.hostname or url.username is not None or url.password is not None:
        raise ValueError("Each source must be an HTTPS URL with a hostname and without credentials.")
    if url.port == 0:  # Accessing port also validates its syntax and range.
        raise ValueError("The source URL has an invalid port.")
    if ":" not in url.hostname:  # urlsplit validates bracketed IPv6 addresses.
        hostname = url.hostname.rstrip(".").encode("idna").decode("ascii")
        if not all(re.fullmatch(r"(?!-)[a-zA-Z0-9-]{1,63}(?<!-)", part) for part in hostname.split(".")):
            raise ValueError("The source URL has an invalid hostname.")
    return value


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
    sources = [evidence_url(args.source)]
    if args.second_source:
        sources.append(evidence_url(args.second_source))
        if sources[0] == sources[1]:
            raise ValueError("The second source must be a different URL.")

    month_start = args.event == "dhul_hijja_start"
    event = EVENTS["eid_adha" if month_start else args.event]
    date = None
    if args.date:
        if not JSON_DATE_RE.fullmatch(args.date):
            raise ValueError("Enter the Gregorian date as YYYY-MM-DD.")
        day = dt.date.fromisoformat(args.date)
        date = (day + dt.timedelta(days=9) if month_start else day).isoformat()
        validate_override_record({"hijriYear": year, event.override_field: date}, year)
    elif args.operation != "withdraw":
        raise ValueError("An announcement or correction requires --date.")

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
    if args.operation == "withdraw" and before and date and before != date:
        raise ValueError("The supplied withdrawal date differs from the published date.")
    after = None if args.operation == "withdraw" else date
    changed = before != after
    if changed:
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
    if month_start and date:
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
    lines += ["### Evidence", "", "Check that the sources report the Tunisian Mufti’s decision for this event and year. "
              "Accept a direct statement, an explicit report by the Tunisian state news agency (TAP), "
              "or two independent Tunisian reports of the same decision.", "", *(f"- <{url}>" for url in sources)]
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
    parser.add_argument("--date", help="Gregorian event date. On withdrawal, checks the current value.")
    parser.add_argument("--source", required=True)
    parser.add_argument("--second-source")
    parser.add_argument("--body-file", type=Path, required=True)
    try:
        prepare(parser.parse_args())
    except (OSError, OverflowError, ValueError) as error:
        parser.exit(1, f"{error}\n")


if __name__ == "__main__":
    main()
