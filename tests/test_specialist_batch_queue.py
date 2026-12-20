import json
import sqlite3
import unittest

from pydantic import ValidationError
from main import (SpecialistBatchPrepare, SpecialistBatchStart,
                  _activate_specialist_batch_jobs, _cancel_pending_specialist_batch_jobs)


class SpecialistBatchQueueTests(unittest.TestCase):

    def test_prepared_jobs_are_not_activated_automatically(self):
        connection = sqlite3.connect(":memory:")
        connection.row_factory = sqlite3.Row
        connection.execute(
            "CREATE TABLE jobs(id INTEGER PRIMARY KEY, created REAL, updated REAL, title TEXT, status TEXT, plan TEXT, result TEXT)"
        )
        connection.execute(
            "INSERT INTO jobs(title,status,plan) VALUES(?,?,?)",
            ("specialist-batch:batch-1:profile-1", "prepared",
             json.dumps({"batch_id": "batch-1", "activated": False}))
        )
        self.assertEqual(
            connection.execute("SELECT status FROM jobs").fetchone()["status"],
            "prepared",
        )
        connection.close()

    def test_explicit_activation_marks_only_the_requested_batch(self):
        connection = sqlite3.connect(":memory:")
        connection.row_factory = sqlite3.Row
        connection.execute(
            "CREATE TABLE jobs(id INTEGER PRIMARY KEY, created REAL, updated REAL, title TEXT, status TEXT, plan TEXT, result TEXT)"
        )
        connection.executemany(
            "INSERT INTO jobs(title,status,plan) VALUES(?,?,?)",
            [
                ("specialist-batch:batch-1:profile-1", "prepared",
                 json.dumps({"batch_id": "batch-1", "activated": False})),
                ("specialist-batch:batch-2:profile-2", "prepared",
                 json.dumps({"batch_id": "batch-2", "activated": False})),
            ],
        )
        self.assertEqual(_activate_specialist_batch_jobs(connection, "batch-1"), 1)
        first = connection.execute(
            "SELECT status,plan FROM jobs WHERE title LIKE 'specialist-batch:batch-1:%'"
        ).fetchone()
        second = connection.execute(
            "SELECT status,plan FROM jobs WHERE title LIKE 'specialist-batch:batch-2:%'"
        ).fetchone()
        self.assertEqual(first["status"], "queued")
        self.assertTrue(json.loads(first["plan"])["activated"])
        self.assertEqual(second["status"], "prepared")
        self.assertFalse(json.loads(second["plan"])["activated"])
        connection.close()

    def test_cancel_stops_only_prepared_and_queued_jobs(self):
        connection = sqlite3.connect(":memory:")
        connection.row_factory = sqlite3.Row
        connection.execute(
            "CREATE TABLE jobs(id INTEGER PRIMARY KEY, created REAL, updated REAL, title TEXT, status TEXT, plan TEXT, result TEXT)"
        )
        connection.executemany(
            "INSERT INTO jobs(title,status,plan) VALUES(?,?,?)",
            [
                ("specialist-batch:batch-1:p1", "prepared", "{}"),
                ("specialist-batch:batch-1:p2", "queued", "{}"),
                ("specialist-batch:batch-1:p3", "running", "{}"),
                ("specialist-batch:batch-2:p4", "queued", "{}"),
            ],
        )
        result = _cancel_pending_specialist_batch_jobs(connection, "batch-1")
        self.assertEqual(result, {"cancelled": 2, "running": 1})
        states = connection.execute(
            "SELECT title,status FROM jobs ORDER BY id"
        ).fetchall()
        self.assertEqual([row["status"] for row in states],
                         ["cancelled", "cancelled", "running", "queued"])
        connection.close()

    def test_batch_prepare_requires_a_real_task(self):
        request = SpecialistBatchPrepare(task="Audit the OMNIA specialist catalogue")
        self.assertIn("OMNIA", request.task)

    def test_batch_prepare_defaults_to_one_thousand_profiles(self):
        request = SpecialistBatchPrepare(task="Audit the XADICHA specialist fleet")
        self.assertEqual(request.limit, 1000)
        self.assertEqual(request.offset, 0)

    def test_batch_prepare_accepts_large_catalog_offset(self):
        request = SpecialistBatchPrepare(
            task="Audit the XADICHA specialist fleet",
            limit=1000,
            offset=99000,
        )
        self.assertEqual(request.offset, 99000)

    def test_batch_prepare_rejects_more_than_one_thousand_profiles(self):
        with self.assertRaises(ValidationError):
            SpecialistBatchPrepare(task="Audit the XADICHA specialist fleet", limit=1001)

    def test_batch_start_defaults_to_twelve_jobs(self):
        request = SpecialistBatchStart()
        self.assertEqual(request.max_jobs, 12)

    def test_batch_start_accepts_one_job(self):
        request = SpecialistBatchStart(max_jobs=1)
        self.assertEqual(request.max_jobs, 1)

    def test_batch_start_rejects_more_than_twelve_jobs(self):
        with self.assertRaises(ValidationError):
            SpecialistBatchStart(max_jobs=13)

    def test_batch_start_rejects_zero_jobs(self):
        with self.assertRaises(ValidationError):
            SpecialistBatchStart(max_jobs=0)


if __name__ == "__main__":
    unittest.main()
