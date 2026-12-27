import json
import sys
import tempfile
import threading
import unittest
import urllib.error
import urllib.request
from pathlib import Path

WEB = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(WEB))
import server as srv  # noqa: E402


class ServerTest(unittest.TestCase):
    auth = ""

    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.start()

    def start(self):
        self.s = srv.make_server(0, self.tmp.name, WEB / "site", WEB.parent / "content",
                                 WEB.parent / "app/src/main/res/font", self.auth, "127.0.0.1", "/estudar")
        threading.Thread(target=self.s.serve_forever, daemon=True).start()

    def stop(self):
        self.s.shutdown()
        self.s.server_close()

    def tearDown(self):
        self.stop()
        self.tmp.cleanup()

    def call(self, method, path, body=None, headers=None):
        req = urllib.request.Request(f"http://127.0.0.1:{self.s.server_port}{path}", method=method,
                                     data=None if body is None else json.dumps(body).encode(),
                                     headers={"Content-Type": "application/json", **(headers or {})})
        try:
            with urllib.request.urlopen(req) as r:
                return r.status, r.read()
        except urllib.error.HTTPError as e:
            return e.code, e.read()

    def test_site_and_content(self):
        self.assertEqual(self.call("GET", "/")[0], 200)
        content = json.loads(self.call("GET", "/content.json")[1])
        self.assertIn("de", {w["language"] for w in content["weeks"]})
        self.assertTrue(content["decks"])
        self.assertEqual(self.call("GET", "/fonts/inter.ttf")[0], 200)
        for path in ("/estudar", "/estudar/", "/estudar/js/app.js", "/estudar/api/state"):
            self.assertEqual(self.call("GET", path)[0], 200, path)
        self.assertEqual(self.call("GET", "/estudar/app/state")[0], 401)
        for bad in ("/estudarx", "/estudar/estudar/api/state", "/estudar/app/../api/pairing", "/../server.py", "/data/token", "/state.json", "/app/../api/pairing"):
            self.assertIn(self.call("GET", bad)[0], (401, 404), bad)

    def test_write_conflict_and_repeat(self):
        put = lambda rev, i, n: self.call("PUT", "/api/state", {"rev": rev, "id": i, "doc": {"n": n}})
        self.assertEqual(put(0, "write-one", 1)[0], 200)
        # A mesma gravação repetida (resposta perdida no caminho) não conta de novo.
        code, body = put(0, "write-one", 1)
        self.assertEqual((code, json.loads(body)["rev"]), (200, 1))
        self.assertEqual(put(0, "write-two", 2)[0], 409)
        self.assertEqual(put(1, "write-two", 2)[0], 200)
        self.stop()
        self.start()
        state = json.loads(self.call("GET", "/api/state")[1])
        self.assertEqual((state["rev"], state["doc"]), (2, {"n": 2}))
        self.assertEqual(len(list(Path(self.tmp.name, "backups").glob("*.json"))), 1)

    def test_app_needs_token_and_rotation_revokes(self):
        self.assertEqual(self.call("GET", "/app/state")[0], 401)
        token = json.loads(self.call("GET", "/api/pairing")[1])["token"]
        head = {"Authorization": f"Bearer {token}"}
        self.assertEqual(self.call("GET", "/app/state", headers=head)[0], 200)
        self.assertEqual(self.call("GET", "/app/pairing", headers=head)[0], 404)
        self.assertEqual(self.call("POST", "/api/pairing", {})[0], 200)
        self.assertEqual(self.call("GET", "/app/state", headers=head)[0], 401)

    def test_rejects_bad_writes(self):
        self.assertEqual(self.call("PUT", "/api/state", {"rev": 0, "id": "write-one"})[0], 400)
        self.assertEqual(self.call("PUT", "/api/state", {"rev": 0, "id": "write-one", "doc": {}}, {"Content-Type": "text/plain"})[0], 415)


class LoginHeaderTest(ServerTest):
    """Com AUTH_HEADER, o site só responde a pedidos que passaram pelo proxy de login."""
    auth = "X-Authentik-Username"

    def call(self, method, path, body=None, headers=None):
        extra = {} if path.startswith(("/app/", "/estudar/app/")) else {self.auth: "victor"}
        return super().call(method, path, body, {**extra, **(headers or {})})

    def test_without_header(self):
        for path in ("/", "/estudar/", "/estudar/api/state", "/api/state", "/api/pairing", "/content.json"):
            self.assertEqual(super().call("GET", path)[0], 403, path)
        self.assertEqual(super().call("GET", "/health")[0], 200)


if __name__ == "__main__":
    unittest.main()
