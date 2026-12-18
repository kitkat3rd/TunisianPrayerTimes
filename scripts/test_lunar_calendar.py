import csv
import datetime as dt
from pathlib import Path
import shutil
import subprocess
import tempfile
import unittest

import lunar_calendar as calendar


class LunarCalendarTest(unittest.TestCase):
    def test_announcement_windows_match_the_devices(self):
        fixture = Path(__file__).resolve().parents[1] / "test-data/islamic-calendar/announcement-windows.tsv"
        with fixture.open(encoding="utf-8", newline="") as source:
            for row in csv.DictReader(source, delimiter="\t"):
                with self.subTest(row=row):
                    record = {key: row[key] or None for key in ("ramadanStart", "eidFitrDate", "eidAdhaDate")}
                    args = (int(row["year"]), row["event"], record)
                    actual = (calendar.expected_date(*args), *calendar.candidate_dates(*args),
                              *calendar.event_window(*args))
                    fields = ("expected", "firstCandidate", "lastCandidate", "firstWatch", "lastWatch")
                    self.assertEqual(tuple(dt.date.fromisoformat(row[field]) for field in fields), actual)

    def test_supported_calendar_begins_and_ends_at_midnight(self):
        first = dt.date(1882, 11, 12)
        self.assertEqual(1300, calendar.hijri_year_on(first))
        with self.assertRaises(ValueError):
            calendar.hijri_year_on(first - dt.timedelta(days=1))
        last = dt.date(2174, 11, 25)
        self.assertEqual(1600, calendar.hijri_year_on(last))
        self.assertEqual(last, calendar.baseline_date(1600, 12, 30))
        with self.assertRaises(ValueError):
            calendar.hijri_year_on(last + dt.timedelta(days=1))
        self.assertEqual(1447, calendar.hijri_year_on(dt.date(2026, 6, 15)))
        self.assertEqual(1448, calendar.hijri_year_on(dt.date(2026, 6, 16)))

    def test_baseline_dates_use_the_actual_length_of_each_month(self):
        self.assertEqual(dt.date(2027, 3, 8), calendar.baseline_date(1448, 9, 29))
        self.assertEqual(dt.date(2027, 3, 9), calendar.baseline_date(1448, 10, 1))
        for year, month, day in ((1448, 9, 30), (1448, 0, 1), (1448, 13, 1), (1448, 12, 0), (1601, 1, 1)):
            with self.subTest(year=year, month=month, day=day), self.assertRaises(ValueError):
                calendar.baseline_date(year, month, day)

    def test_wrong_year_or_impossible_month_spacing_cannot_produce_a_watch(self):
        for record in ({"hijriYear": 1447}, {"ramadanStart": "2027-02-09", "eidFitrDate": "2027-03-09"}):
            with self.subTest(record=record), self.assertRaises(ValueError):
                calendar.event_window(1448, "eid_fitr", record)

    @unittest.skipUnless(shutil.which("java"), "Checking the generated table requires a JDK")
    def test_published_table_matches_java_time(self):
        generator = Path(__file__).with_name("GenerateUmmAlQura.java")
        with tempfile.TemporaryDirectory() as tmp:
            output = Path(tmp) / "umm-al-qura.tsv"
            subprocess.run(["java", str(generator), str(output)], check=True, capture_output=True, text=True)
            self.assertEqual(calendar.TABLE.read_text(encoding="utf-8"), output.read_text(encoding="utf-8"))
