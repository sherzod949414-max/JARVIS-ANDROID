import asyncio
import unittest
from unittest.mock import patch

import main


class ProviderFallbackTests(unittest.TestCase):
    def test_model_falls_back_to_next_provider(self):
        providers = [
            {"name": "first", "base_url": "https://one.invalid/v1", "model": "m1", "api_key": "secret"},
            {"name": "second", "base_url": "https://two.invalid/v1", "model": "m2", "api_key": "secret"},
        ]

        async def fake_call(messages, provider):
            if provider["name"] == "first":
                raise RuntimeError("temporary outage")
            return "recovered answer"

        with patch.object(main, "provider_configs", return_value=providers), patch.object(main, "call_provider", side_effect=fake_call):
            self.assertEqual(asyncio.run(main.model([{"role": "user", "content": "hello"}])), "recovered answer")

    def test_model_reports_failure_when_all_providers_fail(self):
        providers = [
            {"name": "first", "base_url": "https://one.invalid/v1", "model": "m1", "api_key": "secret"},
            {"name": "second", "base_url": "https://two.invalid/v1", "model": "m2", "api_key": "secret"},
        ]

        async def fake_call(messages, provider):
            raise RuntimeError("offline")

        with patch.object(main, "provider_configs", return_value=providers), patch.object(main, "call_provider", side_effect=fake_call):
            with self.assertRaises(main.HTTPException) as error:
                asyncio.run(main.model([{"role": "user", "content": "hello"}]))
            self.assertEqual(error.exception.status_code, 502)
            self.assertIn("AI provider temporarily unavailable", error.exception.detail)


if __name__ == "__main__":
    unittest.main()
