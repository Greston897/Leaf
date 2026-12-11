import tempfile
import unittest
from pathlib import Path

from scripts.compare_mspt import compare, read_recording, summarize


class CompareMsptTest(unittest.TestCase):
    def test_summary_and_relative_change(self):
        base = summarize([1.0, 2.0, 3.0, 4.0], 2)
        candidate = summarize([0.5, 1.0, 1.5, 2.0], 2)
        self.assertEqual(base["samples"], 4)
        self.assertEqual(base["windows"], 2)
        self.assertEqual(base["mean_ms"], 2.5)
        self.assertEqual(base["median_ms"], 2.5)
        self.assertAlmostEqual(base["p95_ms"], 3.85)
        self.assertAlmostEqual(base["p99_ms"], 3.97)
        self.assertEqual(base["max_ms"], 4.0)
        self.assertAlmostEqual(compare(base, candidate)["mean_change_percent"], -50.0)

    def test_read_and_discard_warmup(self):
        with tempfile.TemporaryDirectory() as folder:
            path = Path(folder) / "ticks.csv"
            path.write_text("window,tick_ns\n0,2000000\n1,500000\n1,1500000\n", encoding="utf-8")
            self.assertEqual(read_recording(path, 1), ([0.5, 1.5], 1))
            with self.assertRaises(ValueError):
                read_recording(path, 2)
            with self.assertRaises(ValueError):
                read_recording(path, -1)

    def test_rejects_malformed_and_invalid_samples(self):
        with tempfile.TemporaryDirectory() as folder:
            path = Path(folder) / "ticks.csv"
            for content in (
                "x,y\n1,2\n",
                "window,tick_ns\n-1,2\n",
                "window,tick_ns\n1,0\n",
                "window,tick_ns\n1,-5\n",
                "window,tick_ns\n1,NaN\n",
                "window,tick_ns\n1,1.5\n",
                "window,tick_ns\n1,9223372036854775808\n",
            ):
                with self.subTest(content=content):
                    path.write_text(content, encoding="utf-8")
                    with self.assertRaises(ValueError):
                        read_recording(path, 0)


if __name__ == "__main__":
    unittest.main()
