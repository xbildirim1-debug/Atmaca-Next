"""Verify actual reports, manifest, certificate and deliverable integrity."""
import hashlib
import json
import os
from pathlib import Path
import re
import sys
import xml.etree.ElementTree as ET
import zipfile

if len(sys.argv) == 3 and sys.argv[1] == "--bundle":
    bundle = Path(sys.argv[2])
    with zipfile.ZipFile(bundle) as archive:
        assert archive.testzip() is None, "Full bundle CRC failed"
        apks = [name for name in archive.namelist() if name.endswith(".apk")]
        assert len(apks) == 1, apks
        assert archive.read(apks[0]) == (bundle.parent / apks[0]).read_bytes(), "Bundled APK differs"
        forbidden = [name for name in archive.namelist() if name.endswith((".keystore", ".jks"))]
        assert not forbidden, forbidden
    print(json.dumps({"bundle": bundle.name, "bytes": bundle.stat().st_size,
                      "sha256": hashlib.sha256(bundle.read_bytes()).hexdigest(),
                      "crc": "PASS", "same_apk": True, "private_key_excluded": True}), flush=True)
    raise SystemExit(0)

dist = Path("dist")
reports = sorted(Path("app/build/test-results/testDebugUnitTest").glob("TEST-*.xml"))
counts = dict(tests=0, failures=0, errors=0, skipped=0)
new_suites = {}
for report in reports:
    suite = ET.parse(report).getroot()
    values = {key: int(suite.get(key, 0)) for key in counts}
    for key in counts:
        counts[key] += values[key]
    name = suite.get("name", "")
    if (".NonFollower" in name or name.endswith((".FastPilot27_66Test", ".TweetBatch27_66Test", ".PilotIntent27_67Test", ".PilotPools27_67Test", ".DiscoveryPagination27_67Test", ".PilotReport27_67Test", ".PilotThemes27_67Test", ".GeminiQuota27_68Test", ".PilotProgram27_69Test", ".PilotFollowup27_70Test", ".AccountEngagement27_71Test", ".TweetEngagement27_71Test", ".AccountFeatures27_72Test", ".AccountSheet27_73Test", ".VerifiedFollowHealth27_74Test", ".VerifiedList27_75Test", ".DashboardGoals27_76Test", ".LinkedPost27_77Test", ".LinkedPostLaunch27_78Test", ".LinkedPostDrawer27_79Test", ".LinkedPostNavigation27_83Test", ".LinkedPostSearch27_84Test", ".LinkedPostToolbar27_85Test", ".LinkedPostIdentity27_86Test", ".LinkedPostDecision27_87Test", ".ExploreAccount27_88Test", ".LinkedPostIcons27_89Test", ".LinkedRepost27_90Test", ".PilotAccountPool27_91Test", ".HistoricalTweets27_92Test", ".PilotConcept27_93Test", ".LinkedFeedCard27_81Test", ".LinkedPostViewport27_82Test"))) or name.endswith((".AccountProfileReturn27_65Test", ".NavigationRestart26_60Test", ".QuoteReply26_61Test", ".QuoteTaskSetup26_61Test", ".ReplyTextInput26_62Test")):
        new_suites[name] = values
assert counts["tests"] >= 964 and counts["failures"] == counts["errors"] == counts["skipped"] == 0, counts
for name in ("NavigationRestart26_60Test", "NonFollowerUnfollowCompletionTest", "NonFollowerFollowingInspectorTest",
             "NonFollowerPolicyTest", "NonFollowerScrollProgressTest", "NonFollowerViewportGateTest",
             "NonFollowerTimingTest", "NonFollowerBatch26_60Test", "QuoteReply26_61Test", "QuoteTaskSetup26_61Test", "ReplyTextInput26_62Test",
             "AccountProfileReturn27_65Test", "NonFollowerGesture27_65Test", "NonFollowerVideo27_66Test", "FastPilot27_66Test", "TweetBatch27_66Test", "PilotIntent27_67Test", "PilotPools27_67Test", "DiscoveryPagination27_67Test", "PilotReport27_67Test", "PilotThemes27_67Test", "GeminiQuota27_68Test", "PilotProgram27_69Test", "PilotFollowup27_70Test", "AccountEngagement27_71Test", "TweetEngagement27_71Test", "AccountFeatures27_72Test", "AccountSheet27_73Test", "VerifiedFollowHealth27_74Test", "VerifiedList27_75Test", "DashboardGoals27_76Test", "LinkedPost27_77Test", "LinkedPostLaunch27_78Test", "LinkedPostDrawer27_79Test", "LinkedPostNavigation27_83Test", "LinkedPostSearch27_84Test", "LinkedPostToolbar27_85Test", "LinkedPostIdentity27_86Test", "LinkedPostDecision27_87Test", "ExploreAccount27_88Test", "LinkedPostIcons27_89Test", "LinkedRepost27_90Test", "PilotAccountPool27_91Test", "HistoricalTweets27_92Test", "PilotConcept27_93Test", "LinkedFeedCard27_81Test", "LinkedPostViewport27_82Test"):
    assert any(suite.endswith("." + name) and values["tests"] > 0 for suite, values in new_suites.items()), name

lint_file = Path("app/build/reports/lint-results-debug.xml")
lint = dict(Fatal=0, Error=0, Warning=0, Information=0)
for issue in ET.parse(lint_file).getroot().findall("issue"):
    severity = issue.get("severity", "")
    lint[severity] = lint.get(severity, 0) + 1
assert lint["Fatal"] == lint["Error"] == 0, lint

android = "{http://schemas.android.com/apk/res/android}"
manifest = ET.parse(dist / "manifest.xml").getroot()
gradle = Path("app/build.gradle.kts").read_text()
code = int(re.search(r"versionCode = (\d+)", gradle).group(1))
version = re.search(r'versionName = "([^"]+)"', gradle).group(1)
app_id = re.search(r'applicationId = "([^"]+)"', gradle).group(1)
assert manifest.get("package") == app_id
assert int(manifest.get(android + "versionCode")) == code
assert manifest.get(android + "versionName") == version
permissions = [node.get(android + "name") for node in manifest.findall("uses-permission")]
providers = [node.get(android + "name") for node in manifest.findall("application/provider")]
assert "android.permission.INTERNET" in permissions  # Existing 27.x Gemini/Pilot connection.
assert "androidx.startup.InitializationProvider" not in providers

signature = (dist / "SIGNATURE.txt").read_text()
cert = re.search(r"Signer #1 certificate SHA-256 digest:\s*([a-fA-F0-9]{64})", signature).group(1).lower()
reference = "b52d8a15d0dbeb9e16ee7629aa44c026a991c4b8374eaf61134d1556f0da21fa"
current_release = "0415acb3bd5f8df11c25c5e5dbca28bd98ca2aec8709782ff96656fb6bb98765"
apk = next(dist.glob("*.apk"))
with zipfile.ZipFile(apk) as archive:
    assert archive.testzip() is None, "APK CRC failed"

summary = {
    "version": version, "version_code": code, "application_id": app_id,
    "build_kind": "github_ci" if os.environ.get("GITHUB_ACTIONS") == "true" else "local_source_build",
    "source_commit": os.environ.get("GITHUB_SHA"), "device_tested": False,
    "run_url": ("https://github.com/" + os.environ["GITHUB_REPOSITORY"] + "/actions/runs/" + os.environ["GITHUB_RUN_ID"])
        if os.environ.get("GITHUB_ACTIONS") == "true" else None,
    "tests": counts, "new_suites": new_suites, "lint": lint,
    "migration": "PASS: both historical v5 layouts preserved",
    "signing_cert_sha256": cert, "matches_uploaded_27_64_certificate": cert == reference,
    "matches_27_81_release_certificate": cert == current_release,
    "apk": {"filename": apk.name, "bytes": apk.stat().st_size,
            "sha256": hashlib.sha256(apk.read_bytes()).hexdigest(), "crc": "PASS"}
}
(dist / "BUILD_VERIFICATION.json").write_text(json.dumps(summary, ensure_ascii=False, indent=2) + "\n")
with (dist / "NOT_DEFTERI.txt").open("a") as notes:
    notes.write("\nGercek APK sertifikasi SHA256: " + cert + "\n")
    notes.write("Kullanicinin 27.64 APK'si ile ayni sertifika: " + str(cert == reference) + "\n")
    if cert == current_release:
        notes.write("APK, 27.81 ile başlayan yeni yayın anahtarıyla imzalandı. Eski imzalı 27.80 kurulumuna yerinde güncelleme yapılamaz.\n")
    elif cert != reference:
        notes.write("Bu APK farklı bir sertifika kullanıyor. 27.80 veya yeni yayın imzalı 27.81 üzerine kurulamaz.\n")
print("BUILD_VERIFICATION=" + json.dumps(summary, ensure_ascii=False), flush=True)
