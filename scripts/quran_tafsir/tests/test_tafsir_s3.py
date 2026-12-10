import argparse
import datetime
import hashlib
import io
import json
import os
import tempfile
import unittest
import urllib.error
from contextlib import redirect_stdout
from pathlib import Path
from unittest import mock

from scripts import quran_assets as assets


class Response(io.BytesIO):
    status = 200


class TafsirS3Test(unittest.TestCase):
    account = '00112233445566778899aabbccddeeff'
    access = 'a' * 32
    secret = 'f' * 64
    bucket = 'tunisian-quran-assets'

    def setUp(self):
        temporary = tempfile.TemporaryDirectory()
        self.addCleanup(temporary.cleanup)
        root = Path(temporary.name)
        self.build = root / 'archives'
        self.build.mkdir()
        self.enterContext(mock.patch.multiple(assets, REPO=root, BUILD=self.build, LAYOUT_JSON=root / 'packs.json'))
        self.enterContext(mock.patch.dict(os.environ, {
            'CLOUDFLARE_ACCOUNT_ID': self.account, 'CLOUDFLARE_API_TOKEN': '',
            'R2_ACCESS_KEY_ID': self.access, 'R2_SECRET_ACCESS_KEY': self.secret,
        }, clear=True))
        source = root / 'ashur.db'
        source.write_bytes(b'approved archive fixture')
        self.pin = hashlib.sha256(source.read_bytes()).hexdigest()
        member = 'quran/tafsir/ashur.db'
        scratch = root / 'pack.zip'
        digest = assets.build_archive([(member, source)], scratch)
        self.key = f'v1/packs/quran_tafsir_ashur-{digest[:12]}.zip'
        self.zip = self.build / Path(self.key).name
        scratch.replace(self.zip)
        stage = root / 'scripts/quran-data/tafsir-stage.json'
        stage.parent.mkdir(parents=True)
        stage.write_text(json.dumps({'version': 1, 'books': ['ashur'], 'files': {f'downloads/{member}': self.pin}}))
        self.pack = {
            'name': 'quran_tafsir_ashur', 'kind': 'tafsir', 'delivery': 'cdn', 'cdnPublished': False,
            'bytes': source.stat().st_size, 'files': [{'path': member, 'bytes': source.stat().st_size, 'sha256': self.pin}],
            'archive': {'key': self.key, 'bytes': self.zip.stat().st_size, 'sha256': digest},
        }
        self.other = {'kind': 'audio', 'name': 'unrelated', 'cdnPublished': False}
        assets.write_layout({'version': 1, 'cdn': 'https://worker.test/', 'packs': [self.other, self.pack]})

    def test_canonical_put_signature_matches_independent_reference(self):
        # Reference computed separately with Node's crypto.createHmac (AWS4 date/auto/s3 key derivation).
        host = f'{self.account}.r2.cloudflarestorage.com'
        uri = f'/test-bucket/v1/packs/quran_tafsir_ashur-{self.pin[:12]}.zip'
        now = datetime.datetime(2026, 11, 27, 12, 0, tzinfo=datetime.timezone.utc)
        raw = assets.tafsir_s3_headers(host, uri, self.access, self.secret, self.pin, now)
        headers = {key.lower(): value for key, value in raw.items()}
        self.assertEqual(self.pin, headers['x-amz-content-sha256'])
        self.assertEqual('*', headers['if-none-match'])
        self.assertEqual('20261127T120000Z', headers['x-amz-date'])
        self.assertEqual(
            'AWS4-HMAC-SHA256 Credential=' + self.access + '/20261127/auto/s3/aws4_request, '
            'SignedHeaders=content-type;host;if-none-match;x-amz-content-sha256;x-amz-date, '
            'Signature=43fc543a1d0f6611ba2c30b68275cb5d2fa8eb833deb645cbae24bdc91caca88',
            headers['authorization'],
        )
        self.assertNotIn(self.secret, str(raw))

    def test_permission_failure_excludes_response_body_and_credentials(self):
        def denied(request, timeout):
            headers = {name.lower(): value for name, value in request.header_items()}
            self.assertEqual(self.zip.read_bytes(), request.data.read())
            self.assertEqual(self.pack['archive']['sha256'], headers['x-amz-content-sha256'])
            self.assertEqual('PUT', request.get_method())
            self.assertNotIn(self.secret, str(headers))
            error_body = ('<Error><Message>' + self.secret + self.access + '</Message></Error>').encode()
            raise urllib.error.HTTPError(request.full_url, 403, 'Forbidden', {}, io.BytesIO(error_body))

        with mock.patch.object(assets, 'tafsir_urlopen', denied), self.assertRaises(assets.LayoutError) as error:
            assets.upload_tafsir_s3(self.account, self.access, self.secret, self.bucket, self.key,
                                    self.zip, self.pack['archive']['sha256'])
        self.assertIn('403', str(error.exception))
        self.assertNotIn(self.secret, str(error.exception))
        self.assertNotIn(self.access, str(error.exception))

    def test_other_buckets_keys_and_changed_local_bytes_are_refused_before_s3(self):
        expected = self.pack['archive']['sha256']
        with mock.patch.object(assets, 'tafsir_urlopen') as transport:
            for bucket, key in [
                ('other-bucket', self.key),
                (self.bucket, self.key.replace('quran_tafsir_ashur', 'quran_audio_hosary')),
            ]:
                with self.subTest(bucket=bucket, key=key), self.assertRaises(assets.LayoutError):
                    assets.upload_tafsir_s3(self.account, self.access, self.secret, bucket, key, self.zip, expected)
            self.zip.write_bytes(b'different edition')
            with self.assertRaises(assets.LayoutError):
                assets.upload_tafsir_s3(self.account, self.access, self.secret, self.bucket, self.key, self.zip, expected)
            transport.assert_not_called()

    def test_concurrent_upload_is_verified_via_worker_before_activating_book(self):
        self.check_race(self.zip.read_bytes(), valid=True)

    def test_concurrent_upload_with_unapproved_bytes_leaves_book_unpublished(self):
        self.check_race(b'x' * self.zip.stat().st_size, valid=False)

    def check_race(self, winner, valid):
        methods = []
        output = io.StringIO()

        def response(request, timeout):
            method = request.get_method()
            methods.append(method)
            if method == 'PUT':
                self.assertEqual(f'https://{self.account}.r2.cloudflarestorage.com/{self.bucket}/{self.key}', request.full_url)
                self.assertEqual('*', request.get_header('If-none-match'))
                self.assertTrue(request.get_header('Authorization').startswith('AWS4-HMAC-SHA256 '))
                raise urllib.error.HTTPError(request.full_url, 412, 'Precondition failed', {}, io.BytesIO())
            self.assertEqual('https://worker.test/' + self.key, request.full_url)
            self.assertIsNone(request.get_header('Authorization'))
            if len(methods) == 1:
                raise urllib.error.HTTPError(request.full_url, 404, 'Missing', {}, io.BytesIO())
            return Response(winner)

        args = argparse.Namespace(bucket=self.bucket, force=False, tafsir_only=True)
        with mock.patch.object(assets, 'tafsir_urlopen', response), redirect_stdout(output):
            if valid:
                assets.command_publish(args)
            else:
                with self.assertRaisesRegex(assets.LayoutError, 'differ from the approved archive'):
                    assets.command_publish(args)
        self.assertEqual(['GET', 'PUT', 'GET'], methods)
        packs = assets.read_layout()['packs']
        self.assertEqual(self.other, packs[0])
        self.assertEqual(valid, packs[1]['cdnPublished'])
        self.assertNotIn(self.secret, output.getvalue())
        self.assertNotIn(self.access, output.getvalue())


if __name__ == '__main__':
    unittest.main()
