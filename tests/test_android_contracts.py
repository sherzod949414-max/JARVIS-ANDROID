import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]


class AndroidIntegrationContractTests(unittest.TestCase):
    def test_wake_service_is_declared_as_microphone_foreground_service(self):
        manifest = (ROOT / "app/src/main/AndroidManifest.xml").read_text(encoding="utf-8")
        source = (ROOT / "app/src/main/java/com/jarvis/assistant/OmniaWakeService.kt").read_text(encoding="utf-8")
        self.assertIn("FOREGROUND_SERVICE_MICROPHONE", manifest)
        self.assertIn('android:foregroundServiceType="microphone"', manifest)
        self.assertIn("startForeground(", source)
        self.assertIn('indexOf("omnia")', source)
        self.assertIn("uz-UZ", source)

    def test_wake_service_requires_explicit_activity_toggle(self):
        activity = (ROOT / "app/src/main/java/com/jarvis/assistant/OmniaActivity.kt").read_text(encoding="utf-8")
        self.assertIn('actionButton(actions, "FON OVOZI", ::toggleWakeWord)', activity)
        self.assertIn("checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)", activity)
        self.assertIn("startForegroundService(intent)", activity)
        self.assertIn("stopService(intent)", activity)

    def test_chat_retries_transient_network_and_provider_errors(self):
        activity = (ROOT / "app/src/main/java/com/jarvis/assistant/OmniaActivity.kt").read_text(encoding="utf-8")
        self.assertIn("for (attempt in 0..2)", activity)
        self.assertIn("listOf(429, 502, 503, 504)", activity)
        self.assertIn('setRequestProperty("Connection", "close")', activity)

    def test_native_calendar_and_share_integrations_are_confirmation_gated(self):
        activity = (ROOT / "app/src/main/java/com/jarvis/assistant/OmniaActivity.kt").read_text(encoding="utf-8")
        self.assertIn("CalendarContract.Events.CONTENT_URI", activity)
        self.assertIn("Intent.createChooser(share", activity)
        self.assertIn("Intent.ACTION_SENDTO", activity)


if __name__ == "__main__":
    unittest.main()
