import hashlib
import io
import pathlib
import re
import struct
import subprocess
import sys
import tempfile
import unittest
import zipfile


SCRIPT = pathlib.Path(__file__).with_name("check-apk-certificate")
RELEASE = b"release certificate"
OTHER = b"debug certificate"
V2 = 0x7109871A
V3 = 0xF05368C0


def prefixed(*items):
    return b"".join(struct.pack("<I", len(item)) + item for item in items)


def scheme_block(certificate):
    signed_data = prefixed(prefixed(b"digest"), prefixed(certificate))
    return prefixed(prefixed(prefixed(signed_data, b"signatures", b"public key")))


def apk(schemes):
    archive = io.BytesIO()
    with zipfile.ZipFile(archive, "w") as zip_file:
        zip_file.writestr("AndroidManifest.xml", b"manifest")
    data = archive.getvalue()
    eocd = data.rfind(b"PK\x05\x06")
    central_directory = struct.unpack_from("<I", data, eocd + 16)[0]
    if not schemes:
        return data
    pairs = b"".join(
        struct.pack("<QI", 4 + len(value), pair_id) + value for pair_id, value in schemes.items()
    )
    size = struct.pack("<Q", len(pairs) + 24)
    block = size + pairs + size + b"APK Sig Block 42"
    eocd += len(block)
    data = data[:central_directory] + block + data[central_directory:]
    return data[:eocd + 16] + struct.pack("<I", central_directory + len(block)) + data[eocd + 20:]


class CheckApkCertificateTest(unittest.TestCase):
    def check(self, schemes, expected_code, expected_output):
        with tempfile.TemporaryDirectory() as directory:
            script = pathlib.Path(directory) / "check-apk-certificate"
            pinned = hashlib.sha256(RELEASE).hexdigest()
            script.write_text(
                re.sub(r'(RELEASE_CERTIFICATE_SHA256 = )"[0-9a-f]{64}"', f'\\1"{pinned}"',
                       SCRIPT.read_text(encoding="utf-8"), count=1),
                encoding="utf-8",
            )
            path = pathlib.Path(directory) / "app.apk"
            path.write_bytes(apk(schemes))
            result = subprocess.run([sys.executable, str(script), str(path)], capture_output=True, text=True)
            self.assertEqual(expected_code, result.returncode, result.stdout + result.stderr)
            self.assertIn(expected_output, result.stdout + result.stderr)

    def test_release_v2(self):
        self.check({V2: scheme_block(RELEASE)}, 0, "is signed with the release certificate")

    def test_release_v2_and_v3(self):
        self.check({V2: scheme_block(RELEASE), V3: scheme_block(RELEASE)}, 0, "is signed with the release certificate")

    def test_other_key(self):
        self.check({V2: scheme_block(OTHER)}, 1, hashlib.sha256(OTHER).hexdigest())

    def test_mixed_keys(self):
        self.check({V2: scheme_block(RELEASE), V3: scheme_block(OTHER)}, 1, "is not signed with the release certificate")

    def test_unsigned(self):
        self.check({}, 1, "no APK signing block")

    def test_pinned_certificate_is_a_sha256(self):
        self.assertRegex(SCRIPT.read_text(encoding="utf-8"), r'RELEASE_CERTIFICATE_SHA256 = "[0-9a-f]{64}"')


if __name__ == "__main__":
    unittest.main()
