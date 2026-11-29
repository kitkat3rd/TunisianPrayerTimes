"""Umm al-Qura estimates and announcement windows used by the Tunisian date publisher.

The table comes from java.time.HijrahChronology, the apps' calendar baseline.
Regenerate it from the repository root with java scripts/GenerateUmmAlQura.java.
"""

from bisect import bisect_right
import csv
import datetime as dt
from functools import cache
from pathlib import Path

TABLE = Path(__file__).with_name("data") / "umm-al-qura.tsv"
# These entries identify the first day of the month. Eid al-Adha is nine days later.
_EVENTS = {
    "ramadan_start": ("ramadanStart", 9, 0),
    "eid_fitr": ("eidFitrDate", 10, 0),
    "eid_adha": ("eidAdhaDate", 12, 9),
}


@cache
def _calendar_years():
    with TABLE.open(encoding="utf-8", newline="") as table:
        rows = csv.reader(table, delimiter="\t")
        next(rows)
        return {
            int(year): (dt.date.fromisoformat(start), tuple(map(int, lengths)))
            for year, start, *lengths in rows
        }


def baseline_date(hijri_year: int, month: int, day: int) -> dt.date:
    years = _calendar_years()
    if hijri_year not in years:
        raise ValueError(f"Unsupported Umm al-Qura year: {hijri_year}")
    start, lengths = years[hijri_year]
    if not 1 <= month <= 12 or not 1 <= day <= lengths[month - 1]:
        raise ValueError(f"Invalid Umm al-Qura date: {hijri_year}/{month}/{day}")
    return start + dt.timedelta(days=sum(lengths[:month - 1]) + day - 1)


@cache
def _year_boundaries() -> tuple[dt.date, ...]:
    years = _calendar_years()
    last_start, lengths = years[max(years)]
    return tuple(start for start, _ in years.values()) + (last_start + dt.timedelta(days=sum(lengths)),)


def hijri_year_on(today: dt.date) -> int:
    boundaries = _year_boundaries()
    if not boundaries[0] <= today < boundaries[-1]:
        raise ValueError(f"Date outside the Umm al-Qura table: {today}")
    return min(_calendar_years()) + bisect_right(boundaries, today) - 1


def _event_dates(hijri_year: int, event_key: str, record: dict | None) -> tuple[dt.date, dt.date, dt.date]:
    record = record or {}
    if record.get("hijriYear", hijri_year) != hijri_year:
        raise ValueError(f"The record does not belong to Hijri year {hijri_year}")
    _, month, offset = _EVENTS[event_key]
    start = baseline_date(hijri_year, month, 1)
    earliest, latest = dt.date.min, dt.date.max
    for field, anchor_month, anchor_offset in _EVENTS.values():
        if record.get(field) is None:
            continue
        anchor = dt.date.fromisoformat(record[field]) - dt.timedelta(days=anchor_offset)
        months = month - anchor_month
        # Between two confirmed month starts, every full month has 29 or 30 days.
        short, long = sorted((29 * months, 30 * months))
        earliest = max(earliest, anchor + dt.timedelta(days=short))
        latest = min(latest, anchor + dt.timedelta(days=long))
    if earliest > latest:
        raise ValueError(f"Incompatible published month starts for {hijri_year}")
    estimated = min(max(start, earliest), latest)
    if event_key == "eid_fitr" and record.get("ramadanStart") is not None:
        first, last = earliest, latest
    else:
        first, last = estimated, min(estimated + dt.timedelta(days=1), latest)
    shift = dt.timedelta(days=offset)
    return estimated + shift, first + shift, last + shift


def expected_date(hijri_year: int, event_key: str, record: dict | None = None) -> dt.date:
    """Return the published event date or the closest feasible date to Umm al-Qura."""
    return _event_dates(hijri_year, event_key, record)[0]


def candidate_dates(hijri_year: int, event_key: str, record: dict | None = None) -> tuple[dt.date, dt.date]:
    """Inclusive planning range. Both endpoints coincide for an announced event."""
    _, first, last = _event_dates(hijri_year, event_key, record)
    return first, last


def event_window(hijri_year: int, event_key: str, record: dict | None = None) -> tuple[dt.date, dt.date]:
    """Watch from three days before the possible month start through one day after the event."""
    first, last = candidate_dates(hijri_year, event_key, record)
    _, _, event_offset = _EVENTS[event_key]
    return first - dt.timedelta(days=event_offset + 3), last + dt.timedelta(days=1)
