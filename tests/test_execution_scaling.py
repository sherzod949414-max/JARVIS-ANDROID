import unittest

from pydantic import ValidationError
from main import ExecuteRequest, OrchestrateRequest


class SpecialistTeamScalingTests(unittest.TestCase):
    def test_execute_defaults_to_six_specialists(self):
        request = ExecuteRequest(task="Build and test the OMNIA runtime")
        self.assertEqual(request.max_specialists, 6)

    def test_execute_accepts_twelve_specialists(self):
        request = ExecuteRequest(task="Build and test the OMNIA runtime", max_specialists=12)
        self.assertEqual(request.max_specialists, 12)

    def test_execute_rejects_more_than_twelve_specialists(self):
        with self.assertRaises(ValidationError):
            ExecuteRequest(task="Build and test the OMNIA runtime", max_specialists=13)

    def test_manual_orchestration_accepts_twelve_distinct_specialists(self):
        request = OrchestrateRequest(
            task="Review the complete OMNIA ecosystem",
            specialist_ids=[f"specialist_{index}" for index in range(12)],
        )
        self.assertEqual(len(request.specialist_ids), 12)

    def test_manual_orchestration_rejects_more_than_twelve_specialists(self):
        with self.assertRaises(ValidationError):
            OrchestrateRequest(
                task="Review the complete OMNIA ecosystem",
                specialist_ids=[f"specialist_{index}" for index in range(13)],
            )


if __name__ == "__main__":
    unittest.main()
