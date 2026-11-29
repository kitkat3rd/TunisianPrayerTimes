"""Revision and compatibility rules for a reviewed annual date record."""
import datetime as dt
import json
import re

DATE_FIELDS = ("ramadanStart", "eidFitrDate", "eidAdhaDate")
EVENT_TIMESTAMPS = dict(zip(DATE_FIELDS, ("ramadanStartUpdated", "eidFitrUpdated", "eidAdhaUpdated")))
MAX_REVISION = 2**31 - 1
MAX_RECORD_BYTES = 8192  # Shared Android downloader and bundled record parser.
SOURCE_FIELDS = {"hijriYear", "revision", *DATE_FIELDS, "lastUpdated", *EVENT_TIMESTAMPS.values()}
UTC_TIMESTAMP = re.compile(r"(\d{4}-\d\d-\d\dT\d\d:\d\d:\d\d)(?:\.(\d{1,9}))?Z")


def read_json(data: bytes) -> dict:
    if len(data) > MAX_RECORD_BYTES:
        raise ValueError("Year record exceeds the device size limit.")

    def unique_fields(pairs):
        fields = {}
        for name, value in pairs:
            if name in fields:
                raise ValueError(f"Duplicate JSON field {name}")
            fields[name] = value
        return fields

    value = json.loads(data.decode("utf-8"), object_pairs_hook=unique_fields)
    if not isinstance(value, dict):
        raise ValueError("Expected a JSON object.")
    return value


def revision(record: dict) -> int:
    value = record.get("revision", 1)  # The initial legacy record predates revision numbers.
    if type(value) is not int or not 1 <= value <= MAX_REVISION:
        raise ValueError("The annual revision must be a positive 32-bit integer.")
    return value


def next_revision(previous: dict | None) -> int:
    if previous is None:
        return 1
    result = revision(previous) + 1
    if result > MAX_REVISION:
        raise ValueError("Annual revision limit reached.")
    return result


def utc_stamp(value):
    if value is None:
        return None
    match = UTC_TIMESTAMP.fullmatch(value) if isinstance(value, str) else None
    if not match:
        raise ValueError("Use a UTC ISO timestamp ending in Z, or null.")
    # Preserve nanosecond ordering exactly as the apps' java.time.Instant comparison does.
    second = dt.datetime.strptime(match[1], "%Y-%m-%dT%H:%M:%S")
    return second, int((match[2] or "").ljust(9, "0"))


def check_metadata(record: dict) -> None:
    unknown = set(record) - SOURCE_FIELDS
    if unknown:
        raise ValueError("Unsupported fields in the app's bundled year file: " + ", ".join(sorted(unknown)))
    for key in ("lastUpdated", *EVENT_TIMESTAMPS.values()):
        utc_stamp(record.get(key))


def event_stamp(record: dict, field: str):
    fallback = record.get("lastUpdated") if record.get(field) is not None else None
    return utc_stamp(record.get(EVENT_TIMESTAMPS[field], fallback))


def check_transition(previous: dict | None, current: dict | None) -> None:
    if current is None:
        raise ValueError("Withdraw a published date in a higher revision instead of deleting the year.")
    if "revision" not in current:
        raise ValueError("The reviewed year file must have an explicit revision.")
    check_metadata(current)
    new = revision(current)
    if previous is None:
        return
    old = revision(previous)
    changed = [key for key in DATE_FIELDS if previous.get(key) != current.get(key)]
    if new < old or (changed and new == old):
        raise ValueError(f"The year record rolls back or changes date content at revision {new} (previous {old}).")
    for field in DATE_FIELDS:
        before, after = event_stamp(previous, field), event_stamp(current, field)
        if field in changed and (after is None or (before is not None and after <= before)):
            raise ValueError(f"The change to {field} requires a newer event timestamp.")
        if before is not None and (after is None or after < before):
            raise ValueError(f"The event timestamp for {field} regressed.")
