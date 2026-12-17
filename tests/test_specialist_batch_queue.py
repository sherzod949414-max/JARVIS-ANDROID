import unittest

from pydantic import ValidationError
from main import SpecialistBatchPrepare, SpecialistBatchStart


class SpecialistBatchQueueTests(unittest.TestCase):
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
