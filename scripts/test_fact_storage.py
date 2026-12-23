"""Exercise the Java store's SQL on a temporary in-memory host SQLite database."""
from pathlib import Path
import re
import sqlite3
import unittest


class FactStorage(unittest.TestCase):
    def setUp(self):
        self.db = sqlite3.connect(":memory:")
        self.addCleanup(self.db.close)
        directory = Path(__file__).resolve().parents[1] / "app/src/main/java/com/apogee/dashboard/data"
        source = (directory / "FactStore.java").read_text(encoding="utf8")
        self.sql = re.findall(r'db.execSQL\("([^"]+)"', source)
        self.db.execute("CREATE TABLE history(id TEXT PRIMARY KEY)")
        self.db.execute("INSERT INTO history VALUES('0')")
        for _ in range(2):
            for query in self.sql:
                if query.startswith("CREATE TABLE"):
                    self.db.execute(query)
        self.assertEqual(5, sum(q.startswith("CREATE") for q in self.sql))

    def trim(self):
        for query in self.sql:
            if query.startswith("DELETE") and "?" not in query:
                self.db.execute(query)

    def count(self, table):
        return self.db.execute("SELECT count(*) FROM " + table).fetchone()[0]

    def populate(self, n):
        for i in range(n):
            for kind in ("payload", "stage"):
                self.db.execute("INSERT INTO fact_section(launch,kind,fetched) VALUES(?,?,?)", (str(i), kind, i))
            self.db.execute("INSERT INTO stage(launch,id,booster) VALUES(?,'1',?)", (str(i), str(i)))
            self.db.execute("INSERT INTO booster(id,fetched) VALUES(?,?)", (str(i), i))
            self.db.execute("INSERT INTO payload(launch,id) VALUES(?,'1')", (str(i),))

    def test_history_keeps_stage_until_last_parent_evicted(self):
        self.populate(25)
        self.trim()
        self.assertEqual(20, self.count("payload"))
        self.assertEqual(21, self.count("stage"))
        self.db.execute("DELETE FROM history")
        self.trim()
        self.assertEqual(20, self.count("stage"))
        self.assertEqual(20, self.count("booster"))

    def test_bounded_no_dangling_references(self):
        self.populate(120)
        self.db.execute("INSERT OR IGNORE INTO history SELECT launch FROM stage")
        self.db.execute("INSERT INTO milestone(id,time,precision) SELECT id,fetched,'EXACT' FROM booster")
        self.trim()
        self.assertEqual(100, self.count("booster"))
        self.assertEqual(100, self.count("stage"))
        self.assertEqual(50, self.count("milestone"))
        self.assertEqual(70, self.db.execute("SELECT min(time) FROM milestone").fetchone()[0])

    def test_duplicate_rolls_back_whole_transaction(self):
        self.populate(1)
        self.db.commit()
        with self.assertRaises(sqlite3.IntegrityError), self.db:
            self.db.execute("DELETE FROM stage")
            self.db.execute("INSERT INTO payload(launch,id) VALUES('0','1')")
        self.assertEqual(1, self.count("stage"))
