import json
from pathlib import Path
import sys
import tempfile
import unittest
import zipfile

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import report_apk_size  # noqa: E402


class ReportApkSizeTest(unittest.TestCase):
    def make_apk(self, directory: Path, extra: bytes = b"") -> Path:
        apk = directory / "app.apk"
        with zipfile.ZipFile(apk, "w", compression=zipfile.ZIP_STORED) as archive:
            archive.writestr("resources.arsc", b"r" * 100 + extra)
            archive.writestr("classes.dex", b"d" * 200)
            archive.writestr("res/layout/a.xml", b"x" * 50)
            archive.writestr("META-INF/CERT.RSA", b"s" * 10)
        return apk

    def test_measure_groups_components_and_detects_regression(self):
        with tempfile.TemporaryDirectory() as tmp:
            directory = Path(tmp)
            apk = self.make_apk(directory)
            report = report_apk_size.measure(apk)
            self.assertEqual(report["components"]["resources.arsc"], 100)
            self.assertEqual(report["components"]["dex"], 200)
            self.assertEqual(report["components"]["res"], 50)
            self.assertEqual(report["components"]["META-INF"], 10)
            baseline = {
                "apk_bytes": report["apk_bytes"],
                "tolerance_bytes": 0,
                "tolerance_percent": 0,
                "components": report["components"],
            }
            self.assertEqual(report_apk_size.regressions(report, baseline), [])
            grown = self.make_apk(directory, extra=b"z" * 500)
            bigger = report_apk_size.measure(grown)
            self.assertTrue(report_apk_size.regressions(bigger, baseline))

    def test_update_baseline_writes_measured_sizes(self):
        with tempfile.TemporaryDirectory() as tmp:
            directory = Path(tmp)
            apk = self.make_apk(directory)
            baseline = directory / "baseline.json"
            report = report_apk_size.measure(apk)
            baseline.write_text(json.dumps({
                "apk_bytes": report["apk_bytes"],
                "tolerance_bytes": 0,
                "tolerance_percent": 0,
                "components": report["components"],
            }), encoding="utf-8")
            loaded = json.loads(baseline.read_text(encoding="utf-8"))
            self.assertEqual(loaded["components"], report["components"])


if __name__ == "__main__":
    unittest.main()
