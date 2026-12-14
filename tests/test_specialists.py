import unittest

from specialists import SPECIALISTS
from knowledge import parse_search_results, reconstruct_abstract, openalex_record_to_knowledge


class SpecialistCatalogTests(unittest.TestCase):
    def test_four_thousand_nine_hundred_eighty_unique_specialists(self):
        self.assertEqual(len(SPECIALISTS), 4981)
        ids = [item["id"] for item in SPECIALISTS]
        self.assertEqual(len(ids), len(set(ids)))

    def test_trading_volume_profile_specialist_is_registered(self):
        matches = [item for item in SPECIALISTS if item["id"] == "v11_trading_volume_profile_specialist"]
        self.assertEqual(len(matches), 1)
        specialist = matches[0]
        self.assertEqual(specialist["domain"], "Trading and Market Microstructure")
        self.assertEqual(specialist["generation"], 11)
        self.assertIn("high-volume nodes", specialist["description"])
        self.assertIn("invalidation levels", specialist["description"])
        self.assertIn("never fabricates live prices", specialist["description"])

    def test_second_generation_contains_one_thousand_profiles(self):
        second = [item for item in SPECIALISTS if item.get("generation") == 2]
        self.assertEqual(len(second), 1000)
        self.assertEqual(len({item["id"] for item in second}), 1000)

    def test_second_generation_uses_new_domains(self):
        second_domains = {item["domain"] for item in SPECIALISTS if item.get("generation") == 2}
        self.assertEqual(len(second_domains), 50)

    def test_generation_four_has_six_hundred_profiles_in_thirty_domains(self):
        generation = [item for item in SPECIALISTS if item["id"].startswith("v4_")]
        self.assertEqual(len(generation), 600)
        self.assertEqual(len({item["domain"] for item in generation}), 30)
        self.assertEqual(len({item["id"] for item in generation}), 600)

    def test_generation_five_has_four_hundred_profiles_in_twenty_domains(self):
        generation = [item for item in SPECIALISTS if item["id"].startswith("v5_")]
        self.assertEqual(len(generation), 400)
        self.assertEqual(len({item["domain"] for item in generation}), 20)
        self.assertEqual(len({item["id"] for item in generation}), 400)

    def test_generation_six_has_two_hundred_profiles_in_ten_domains(self):
        generation = [item for item in SPECIALISTS if item.get("generation") == 6]
        self.assertEqual(len(generation), 200)
        self.assertEqual(len({item["domain"] for item in generation}), 10)
        self.assertEqual(len({item["id"] for item in generation}), 200)

    def test_generation_seven_has_two_hundred_profiles_in_ten_domains(self):
        generation = [item for item in SPECIALISTS if item.get("generation") == 7]
        self.assertEqual(len(generation), 200)
        self.assertEqual(len({item["domain"] for item in generation}), 10)
        self.assertEqual(len({item["id"] for item in generation}), 200)

    def test_generation_eight_has_two_hundred_profiles_in_ten_domains(self):
        generation = [item for item in SPECIALISTS if item.get("generation") == 8]
        self.assertEqual(len(generation), 200)
        self.assertEqual(len({item["domain"] for item in generation}), 10)
        self.assertEqual(len({item["id"] for item in generation}), 200)

    def test_generation_nine_has_two_hundred_profiles_in_ten_domains(self):
        generation = [item for item in SPECIALISTS if item.get("generation") == 9]
        self.assertEqual(len(generation), 200)
        self.assertEqual(len({item["domain"] for item in generation}), 10)
        self.assertEqual(len({item["id"] for item in generation}), 200)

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


class OpenKnowledgeTests(unittest.TestCase):
    def test_reconstructs_inverted_abstract_index(self):
        index = {"world": [1], "Hello": [0], "again": [2]}
        self.assertEqual(reconstruct_abstract(index), "Hello world again")

    def test_accepts_cc_by_and_keeps_attribution(self):
        work = {
            "title": "Open research",
            "publication_year": 2025,
            "doi": "https://doi.org/10.1234/example",
            "authorships": [{"author": {"display_name": "A. Researcher"}}],
            "primary_location": {
                "license": "cc-by",
                "landing_page_url": "https://example.org/paper",
                "source": {"display_name": "Open Journal"}
            },
            "abstract_inverted_index": {"Useful": [0], "finding.": [1]}
        }
        item = openalex_record_to_knowledge(work)
        self.assertIsNotNone(item)
        self.assertIn("A. Researcher", item["source"])
        self.assertIn("CC-BY", item["source"])
        self.assertIn("Useful finding.", item["snippet"])

    def test_rejects_non_cc_by_content(self):
        work = {"title": "Restricted", "primary_location": {"license": "cc-by-nc", "landing_page_url": "https://example.org"}}
        self.assertIsNone(openalex_record_to_knowledge(work))

    def test_generation_ten_has_one_thousand_profiles_in_fifty_domains(self):
        generation = [item for item in SPECIALISTS if item.get("generation") == 10]
        self.assertEqual(len(generation), 1000)
        self.assertEqual(len({item["domain"] for item in generation}), 50)
        self.assertEqual(len({item["id"] for item in generation}), 1000)


if __name__ == "__main__":
    unittest.main()
