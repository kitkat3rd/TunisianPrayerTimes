import argparse
import hashlib
import io
import json
import os
import tempfile
import unittest
import urllib.error
import urllib.request
from contextlib import redirect_stdout
from pathlib import Path
from unittest import mock

from scripts import quran_assets as assets


class Response(io.BytesIO):
    status = 200


class TafsirCloudflarePublishTest(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        root = Path(temp.name)
        build = root / 'archives'
        build.mkdir()
        self.layout_path = root / 'packs.json'
        self.enterContext(mock.patch.multiple(assets, REPO=root, BUILD=build, LAYOUT_JSON=self.layout_path))
        self.enterContext(mock.patch.dict(os.environ, CLOUDFLARE_ACCOUNT_ID='test', CLOUDFLARE_API_TOKEN='test'))
        self.remote = {}
        self.requests = []
        self.bodies = {}
        self.keys = []
        self.break_upload = None
        self.args = argparse.Namespace(bucket='test', force=False, tafsir_only=True)
        self.other = {'name': 'unrelated', 'kind': 'audio', 'cdnPublished': False}
        layout = {'version': 1, 'cdn': 'https://worker.test/', 'packs': [self.other]}
        pins = {}
        for book in assets.TAFSIR_BOOKS:
            payload = ('fixture: ' + book).encode()
            database = root / (book + '.db')
            database.write_bytes(payload)
            pin = hashlib.sha256(payload).hexdigest()
            member = f'quran/tafsir/{book}.db'
            pins[f'downloads/{member}'] = pin
            scratch = root / 'pack.zip'
            digest = assets.build_archive([(member, database)], scratch)
            name = assets.TAFSIR_PREFIX + book
            key = f'v1/packs/{name}-{digest[:12]}.zip'
            archive = build / Path(key).name
            scratch.replace(archive)
            self.keys.append(key)
            self.bodies[key] = archive.read_bytes()
            layout['packs'].append({
                'name': name, 'kind': 'tafsir', 'delivery': 'cdn', 'cdnPublished': False, 'bytes': len(payload),
                'files': [{'path': member, 'bytes': len(payload), 'sha256': pin}],
                'archive': {'bytes': archive.stat().st_size, 'sha256': digest, 'key': key},
            })
        stage = root / 'scripts/quran-data/tafsir-stage.json'
        stage.parent.mkdir(parents=True)
        stage.write_text(json.dumps({'version': 1, 'books': list(assets.TAFSIR_BOOKS), 'files': pins}))
        assets.write_layout(layout)

    def request(self, request, timeout):
        key = 'v1/packs/' + request.full_url.split('/v1/packs/', 1)[1]
        method = request.get_method()
        self.assertIn(key, self.keys)
        self.requests.append((method, key))
        if method == 'PUT':
            self.assertEqual('*', request.get_header('If-none-match'))
            self.assertNotIn(key, self.remote)
            self.remote[key] = b'corrupt' if self.break_upload == key else request.data.read()
            return Response(b'{"success":true}')
        self.assertEqual('GET', method)
        if key not in self.remote:
            raise urllib.error.HTTPError(request.full_url, 404, 'missing', {}, io.BytesIO())
        return Response(self.remote[key])

    def publish(self):
        with mock.patch.object(assets, 'tafsir_urlopen', self.request), redirect_stdout(io.StringIO()):
            assets.command_publish(self.args)

    def flags(self):
        packs = assets.read_layout()['packs']
        self.assertEqual(self.other, packs[0])
        return [p['cdnPublished'] for p in packs[1:]]

    def test_only_missing_approved_books_are_uploaded_and_each_served_zip_is_verified(self):
        self.remote[self.keys[0]] = self.bodies[self.keys[0]]
        self.publish()
        self.assertEqual(self.keys[1:], [k for method, k in self.requests if method == 'PUT'])
        self.assertEqual(self.bodies, self.remote)
        self.assertEqual([True] * len(self.keys), self.flags())
        self.requests.clear()
        with mock.patch.dict(os.environ, {'CLOUDFLARE_API_TOKEN': ''}):
            self.publish()
        self.assertEqual([('GET', k) for k in self.keys], self.requests)

    def test_force_cannot_overwrite_different_bytes_at_an_existing_immutable_key(self):
        key = self.keys[0]
        self.remote[key] = b'x' * len(self.bodies[key])
        self.args.force = True
        with self.assertRaisesRegex(assets.LayoutError, 'differ from the approved archive'):
            self.publish()
        self.assertEqual([('GET', key)], self.requests)
        self.assertFalse(any(self.flags()))

    def test_partial_publication_marks_only_individually_verified_files(self):
        self.break_upload = self.keys[1]
        with self.assertRaisesRegex(assets.LayoutError, 'differ from the approved archive'):
            self.publish()
        self.assertEqual([True] + [False] * (len(self.keys) - 1), self.flags())
        self.assertEqual(['GET', 'PUT', 'GET', 'GET', 'PUT', 'GET'], [m for m, _ in self.requests])

    def test_preflight_checks_every_local_file_before_any_request(self):
        (assets.BUILD / Path(self.keys[-1]).name).write_bytes(b'changed')
        with self.assertRaises(assets.LayoutError):
            self.publish()
        self.assertEqual([], self.requests)

    def test_verified_old_edition_cannot_activate_a_new_catalog_entry(self):
        layout = assets.read_layout()
        old = layout['packs'][1]
        updated = assets.read_layout()
        updated['packs'][1]['archive']['key'] = 'v1/packs/another-edition.zip'
        assets.write_layout(updated)
        with self.assertRaisesRegex(assets.LayoutError, 'layout changed'):
            assets.mark_published(layout['cdn'], old)
        self.assertFalse(any(self.flags()))

    def test_tafsir_requests_go_direct_without_following_redirects(self):
        opener = mock.Mock()
        with mock.patch('urllib.request.build_opener', return_value=opener) as build:
            req = urllib.request.Request('https://worker.test/v1/packs/example.zip')
            assets.tafsir_urlopen(req, 18)
        self.assertEqual(('worker.test', None), (req.host, req._tunnel_host))
        self.assertEqual(assets.USER_AGENT, req.get_header('User-agent'))
        self.assertTrue(any(isinstance(handler, assets.NoPublishRedirect) for handler in build.call_args.args))
        opener.open.assert_called_once_with(req, timeout=18)

    def test_tafsir_requests_refuse_plain_http(self):
        with mock.patch('urllib.request.build_opener') as build, self.assertRaises(assets.LayoutError):
            assets.tafsir_urlopen(urllib.request.Request('http://worker.test/v1/packs/example.zip'), 18)
        build.assert_not_called()


if __name__ == '__main__':
    unittest.main()
