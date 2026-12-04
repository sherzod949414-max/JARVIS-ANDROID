import unittest

from specialists import SPECIALISTS
from knowledge import parse_search_results


class SpecialistCatalogTests(unittest.TestCase):
    def test_exactly_one_thousand_unique_specialists(self):
        self.assertEqual(len(SPECIALISTS), 1000)
        ids = [item["id"] for item in SPECIALISTS]
        self.assertEqual(len(ids), len(set(ids)))

    def test_each_specialist_has_required_profile_fields(self):
        required = {"id", "name", "domain", "category", "role", "description"}
        for item in SPECIALISTS:
            self.assertTrue(required.issubset(item.keys()))
            self.assertTrue(item["description"])


class SearchParserTests(unittest.TestCase):
    def test_extracts_title_url_and_snippet(self):
        sample = '''
        <div class="result">
          <div class="result__body">
            <a class="result__a" href="https://example.org/guide">Official guide</a>
            <a class="result__snippet">Trusted technical documentation</a>
          </div>
        </div>'''
        result = parse_search_results(sample, 5)
        self.assertEqual(len(result), 1)
        self.assertEqual(result[0]["title"], "Official guide")
        self.assertEqual(result[0]["url"], "https://example.org/guide")
        self.assertIn("documentation", result[0]["snippet"])


if __name__ == "__main__":
    unittest.main()
