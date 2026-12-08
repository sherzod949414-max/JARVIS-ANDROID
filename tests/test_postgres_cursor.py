import unittest

from main import PostgresCursor


class FakeCursor:
    def __init__(self, rows):
        self.rows = iter(rows)

    def fetchone(self):
        return next(self.rows, None)


class PostgresCursorIterationTests(unittest.TestCase):
    def test_cursor_is_iterable_until_exhausted(self):
        rows = [{"module_id": "memory"}, {"module_id": "search"}]
        cursor = PostgresCursor(FakeCursor(rows))

        self.assertEqual(list(cursor), rows)
        self.assertEqual(list(cursor), [])

    def test_empty_cursor_iterates_to_empty_list(self):
        cursor = PostgresCursor(FakeCursor([]))
        self.assertEqual(list(cursor), [])


if __name__ == "__main__":
    unittest.main()
