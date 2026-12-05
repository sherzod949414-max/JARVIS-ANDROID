import unittest

from specialists import SPECIALISTS
from knowledge_specialists import KNOWLEDGE_SPECIALISTS
from main import app


class KnowledgeSpecialistTests(unittest.TestCase):
    def test_all_forty_knowledge_specialists_are_registered(self):
        self.assertEqual(len(KNOWLEDGE_SPECIALISTS), 40)
        ids = {item["id"] for item in KNOWLEDGE_SPECIALISTS}
        catalog_ids = {item["id"] for item in SPECIALISTS}
        self.assertEqual(len(ids), 40)
        self.assertTrue(ids.issubset(catalog_ids))

    def test_profiles_have_required_fields_and_clear_roles(self):
        required = {"id", "name", "domain", "category", "role", "description"}
        for item in KNOWLEDGE_SPECIALISTS:
            self.assertTrue(required.issubset(item))
            self.assertTrue(item["knowledge_specialist"])
            self.assertIn("source-attributed", item["description"])

    def test_batch_research_api_is_registered(self):
        paths = {route.path for route in app.routes}
        self.assertIn("/knowledge/specialists", paths)
        self.assertIn("/knowledge/research/batch", paths)


if __name__ == "__main__":
    unittest.main()


class FrontierSpecialistTests(unittest.TestCase):
    def test_forty_frontier_profiles_are_registered(self):
        from frontier_specialists import FRONTIER_SPECIALISTS
        self.assertEqual(len(FRONTIER_SPECIALISTS), 40)
        ids = {item["id"] for item in FRONTIER_SPECIALISTS}
        self.assertEqual(len(ids), 40)
        self.assertTrue(ids.issubset({item["id"] for item in SPECIALISTS}))

    def test_frontier_profiles_have_generation_and_safety_boundaries(self):
        from frontier_specialists import FRONTIER_SPECIALISTS
        for item in FRONTIER_SPECIALISTS:
            self.assertEqual(item["generation"], 4)
            self.assertTrue(item["frontier_specialist"])
            self.assertTrue(item["description"])
