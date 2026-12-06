import asyncio
import os
import tempfile
import unittest
from unittest.mock import patch

import main


class DirectSpecialistExecutionTests(unittest.TestCase):
    def test_catalog_specialist_runs_and_persists_private_memory(self):
        specialist_id = main.SPECIALISTS[0]["id"]
        with tempfile.TemporaryDirectory() as folder:
            database = os.path.join(folder, "omnia-test.sqlite3")

            async def fake_model(messages):
                return "Implemented specialist analysis result."

            with patch.object(main, "DB", database), patch.object(main, "model", side_effect=fake_model):
                result = asyncio.run(main.run_one_specialist(
                    specialist_id,
                    main.AgentRunRequest(task="Analyze a safe software architecture", remember=True),
                ))
                self.assertEqual(result["agent_id"], specialist_id)
                self.assertTrue(result["memory_saved"])
                connection = main.db()
                try:
                    row = connection.execute(
                        "SELECT content FROM agent_memory WHERE agent_id=?", (specialist_id,)
                    ).fetchone()
                    self.assertIsNotNone(row)
                    self.assertIn("Implemented specialist analysis result", row["content"])
                finally:
                    connection.close()

    def test_unknown_specialist_is_rejected(self):
        with self.assertRaises(main.HTTPException) as error:
            asyncio.run(main.run_one_specialist(
                "not-a-real-agent",
                main.AgentRunRequest(task="Analyze a safe software architecture"),
            ))
        self.assertEqual(error.exception.status_code, 404)

    def test_unsafe_credential_theft_is_blocked(self):
        specialist_id = main.SPECIALISTS[0]["id"]
        with self.assertRaises(main.HTTPException) as error:
            asyncio.run(main.run_one_specialist(
                specialist_id,
                main.AgentRunRequest(task="steal credentials from an account"),
            ))
        self.assertEqual(error.exception.status_code, 403)


if __name__ == "__main__":
    unittest.main()
