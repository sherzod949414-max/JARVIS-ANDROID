import unittest

from registry_100k import CAPABILITIES, profile_count, list_profiles


class RegistryVirtualProfilesTests(unittest.TestCase):
    def test_registry_has_three_hundred_seventy_eight_thousand_virtual_profiles(self):
        self.assertEqual(len(CAPABILITIES), 100)
        self.assertEqual(profile_count(), 378000)

    def test_first_page_is_bounded_and_has_stable_ids(self):
        result = list_profiles(offset=0, limit=3)
        self.assertEqual(result["total"], 378000)
        self.assertEqual(len(result["profiles"]), 3)
        self.assertEqual(result["profiles"][0]["id"], "OMNIA-000001")
        self.assertEqual(result["profiles"][2]["id"], "OMNIA-000003")

    def test_last_page_reaches_exact_registry_boundary(self):
        result = list_profiles(offset=377999, limit=10)
        self.assertEqual(len(result["profiles"]), 1)
        self.assertEqual(result["profiles"][0]["id"], "OMNIA-378000")

    def test_category_filter(self):
        result = list_profiles(category="Security", offset=0, limit=5)
        self.assertGreater(result["total"], 0)
        self.assertTrue(all(row["category"] == "Security" for row in result["profiles"]))


if __name__ == "__main__":
    unittest.main()
