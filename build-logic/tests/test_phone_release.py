"""Exercise release.sh against a temporary Git repository and a local-only origin."""
import os
from pathlib import Path
import shutil
import subprocess
import tempfile
import unittest


RELEASE_SCRIPT = Path(__file__).resolve().parents[2] / "release.sh"
BASH = (Path(shutil.which("git")).resolve().parents[1] / "bin/bash.exe"
        if os.name == "nt" else "bash")


class PhoneReleaseTests(unittest.TestCase):
    def setUp(self):
        temporary = tempfile.TemporaryDirectory()
        self.addCleanup(temporary.cleanup)
        self.repo = Path(temporary.name) / "working"
        self.repo.mkdir()
        self.git("init", "-b", "main")
        self.git("config", "user.email", "test@example.invalid")
        self.git("config", "user.name", "Release test")
        self.git("config", "core.autocrlf", "false")
        origin = Path(temporary.name) / "origin.git"
        self.git("init", "--bare", str(origin))
        self.git("remote", "add", "origin", str(origin))
        shutil.copyfile(RELEASE_SCRIPT, self.repo / "release.sh")
        self.write(".gitignore", "android-app/app/build/\n")
        self.gradle = "android-app/app/build.gradle.kts"
        self.versions = 'versionCode = 1\nversionName = "1.0"\n'
        self.write(self.gradle, self.versions)
        driver = self.write("android-app/gradlew", "#!/usr/bin/env bash\n"
                            "mkdir -p app/build/outputs/bundle/release\n"
                            "touch app/build/outputs/bundle/release/app-release.aab\n")
        driver.chmod(0o755)
        self.git("add", ".")
        self.git("commit", "-m", "baseline")
        self.git("tag", "v1.0")

    def git(self, *args):
        subprocess.run(["git", *args], cwd=self.repo, capture_output=True, check=True)

    def write(self, path, contents):
        target = self.repo / path
        target.parent.mkdir(parents=True, exist_ok=True)
        target.write_text(contents, encoding="utf-8", newline="\n")
        return target

    def check_bundle(self, expected):
        result = subprocess.run([str(BASH), "release.sh", "Test"], cwd=self.repo,
                                stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True,
                                encoding="utf-8", errors="replace")
        self.assertEqual(result.returncode, 0, result.stdout)
        artifact = self.repo / "android-app/app/build/outputs/bundle/release/app-release.aab"
        self.assertEqual(artifact.exists(), expected, result.stdout)

    def test_an_untracked_year_builds_the_phone_bundle(self):
        self.write("data/official-islamic-dates/1448.json", "{}\n")
        self.check_bundle(True)

    def test_an_intervening_tv_tag_cannot_hide_a_shared_code_change(self):
        self.write("multiplatform/shared/src/main/Calendar.kt", "class Calendar\n")
        self.git("add", ".")
        self.git("commit", "-m", "shared calendar")
        self.git("tag", "tv-v2.0")
        self.check_bundle(True)

    def test_a_build_plugin_change_builds_the_phone_bundle(self):
        self.write("build-logic/settings.gradle.kts", "// new plugin input\n")
        self.git("add", "build-logic")
        self.check_bundle(True)

    def test_a_new_date_verification_key_builds_the_phone_bundle(self):
        self.write("config/islamic-dates-public.pem", "fixture\n")
        self.check_bundle(True)

    def test_app_build_configuration_builds_the_phone_bundle(self):
        self.write(self.gradle, self.versions + "minSdk = 26\n")
        self.check_bundle(True)

    def test_a_manual_version_bump_and_unrelated_tv_change_skip_the_bundle(self):
        self.write(self.gradle, 'versionCode = 7\nversionName = "1.7"\n')
        self.write("tv-app/README.md", "TV only\n")
        self.check_bundle(False)


if __name__ == "__main__":
    unittest.main()
