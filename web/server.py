"""Servidor do Idiomas na web: entrega o site e guarda o progresso compartilhado com o app Android.

Só biblioteca padrão. Dois grupos de rotas:
  /api/...  usado pelo site. Não confere login: quem confere é o proxy na frente (Authentik).
  /app/...  usado pelo app Android, com o código de pareamento em "X-Idiomas-Code"
               (o "Authorization" fica livre para o login do proxy da frente).

O servidor não entende o progresso. Ele guarda um documento JSON com um número de revisão e só aceita
uma gravação feita em cima da revisão atual; quem junta as mudanças dos dois lados é cada cliente.
"""
import gzip
import hmac
import json
import os
import re
import secrets
import tempfile
import threading
import uuid
from datetime import date
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path

MAX_BODY = 8 * 1024 * 1024
KEEP_ACKS = 200
KEEP_BACKUPS = 30
TYPES = {
    ".html": "text/html; charset=utf-8", ".js": "text/javascript; charset=utf-8", ".css": "text/css; charset=utf-8",
    ".json": "application/json; charset=utf-8", ".svg": "image/svg+xml", ".ttf": "font/ttf", ".png": "image/png",
}
CSP = "default-src 'self'; style-src 'self' 'unsafe-inline'; img-src 'self' data:; frame-ancestors 'self'; base-uri 'none'"


class Conflict(Exception):
    pass


class Store:
    """O progresso em disco: state.json, uma cópia por dia em backups/ e o código de pareamento em token."""

    def __init__(self, folder):
        self.dir = Path(folder)
        self.dir.mkdir(parents=True, exist_ok=True)
        self.lock = threading.Lock()
        self.path = self.dir / "state.json"
        if self.path.exists():
            # Um arquivo ilegível tem que parar o servidor: começar vazio apagaria o progresso dos dois lados.
            self.state = json.loads(self.path.read_text("utf-8"))
        else:
            self.state = {"store": uuid.uuid4().hex, "rev": 0, "acks": [], "doc": None}
            self._write(self.path, json.dumps(self.state))
        self.token_path = self.dir / "token"
        if not self.token_path.exists():
            self.rotate()
        self.token = self.token_path.read_text("utf-8").strip()

    def _write(self, path, text):
        fd, tmp = tempfile.mkstemp(dir=self.dir)
        with os.fdopen(fd, "w", encoding="utf-8") as f:
            f.write(text)
            f.flush()
            os.fsync(f.fileno())
        os.replace(tmp, path)

    def get(self):
        with self.lock:
            return dict(self.state)

    def put(self, base_rev, write_id, doc):
        with self.lock:
            if write_id in self.state["acks"]:
                return dict(self.state)
            if base_rev != self.state["rev"]:
                raise Conflict
            self._backup()
            new = {
                "store": self.state["store"], "rev": base_rev + 1,
                "acks": (self.state["acks"] + [write_id])[-KEEP_ACKS:], "doc": doc,
            }
            self._write(self.path, json.dumps(new, ensure_ascii=False))
            self.state = new
            return dict(new)

    def _backup(self):
        """Antes da primeira gravação do dia, guarda como estava."""
        if self.state["doc"] is None:
            return
        folder = self.dir / "backups"
        folder.mkdir(exist_ok=True)
        today = folder / f"{date.today().isoformat()}.json"
        if today.exists():
            return
        self._write(today, json.dumps(self.state["doc"], ensure_ascii=False))
        for old in sorted(folder.glob("*.json"))[:-KEEP_BACKUPS]:
            old.unlink()

    def rotate(self):
        token = secrets.token_urlsafe(24)
        self._write(self.token_path, token)
        self.token = token
        return token


def load_content(folder):
    """As lições e os baralhos do app, num arquivo só."""
    folder = Path(folder)
    read = lambda p: json.loads(p.read_text("utf-8"))
    return {
        "weeks": [read(p) for p in sorted(folder.glob("*week*.json"))],
        "decks": [read(p) for p in sorted((folder / "decks").glob("*.json"))],
    }


def load_static(site, fonts):
    files = {}
    for root, prefix in ((Path(site), "/"), (Path(fonts), "/fonts/")):
        for p in root.rglob("*"):
            if p.is_file() and p.suffix in TYPES:
                files[prefix + p.relative_to(root).as_posix()] = (TYPES[p.suffix], p.read_bytes())
    files["/"] = files["/index.html"]
    return files


def make_handler(store, files, auth_header="", base=""):
    class Handler(BaseHTTPRequestHandler):
        protocol_version = "HTTP/1.1"
        server_version = "idiomas"
        sys_version = ""
        timeout = 60

        def log_message(self, fmt, *args):
            print(self.command, re.sub(r"[?].*", "", self.path), *args[1:], flush=True)

        def route(self):
            """O caminho pedido, sem a busca e sem o prefixo do endereço público (/estudar)."""
            path = self.path.split("?")[0]
            return path[len(base):] if base and path.startswith(base + "/") else path

        def send(self, code, body, ctype="application/json; charset=utf-8", cache="no-store"):
            if not isinstance(body, bytes):
                body = json.dumps(body, ensure_ascii=False).encode()
            zipped = len(body) > 1000 and "gzip" in self.headers.get("Accept-Encoding", "")
            if zipped:
                body = gzip.compress(body, 5)
            self.send_response(code)
            self.send_header("Content-Type", ctype)
            self.send_header("Content-Length", str(len(body)))
            self.send_header("Cache-Control", cache)
            self.send_header("X-Content-Type-Options", "nosniff")
            self.send_header("Referrer-Policy", "no-referrer")
            if ctype.startswith("text/html"):
                self.send_header("Content-Security-Policy", CSP)
            if zipped:
                self.send_header("Content-Encoding", "gzip")
            self.end_headers()
            if self.command != "HEAD":
                self.wfile.write(body)

        def fail(self, code, text):
            # O corpo do pedido pode não ter sido lido: não reaproveita a conexão.
            self.close_connection = True
            self.send(code, {"erro": text})

        def allowed(self, path):
            """Confere o acesso de cada grupo de rotas. Responde e devolve False se não puder."""
            if path.startswith("/app/"):
                given = self.headers.get("X-Idiomas-Code", "")
                if hmac.compare_digest(given.encode(), store.token.encode()):
                    return True
                self.fail(401, "Código de pareamento inválido.")
                return False
            if auth_header and not self.headers.get(auth_header):
                self.fail(403, "Sem login.")
                return False
            return True

        def do_GET(self):
            path = self.route()
            if base and path == base:
                self.send_response(308)
                self.send_header("Location", base + "/")
                self.send_header("Content-Length", "0")
                return self.end_headers()
            if path == "/health":
                return self.send(200, {"ok": True})
            if not self.allowed(path):
                return
            if path in ("/api/state", "/app/state"):
                return self.send(200, store.get())
            if path == "/api/pairing":
                return self.send(200, {"token": store.token})
            if path in files:
                ctype, body = files[path]
                cache = "private, max-age=604800" if path.startswith("/fonts/") else "no-cache"
                return self.send(200, body, ctype, cache)
            self.fail(404, "Não encontrado.")

        do_HEAD = do_GET

        def body(self):
            # Exigir JSON impede que outro site grave aqui com um formulário usando o seu login.
            if self.headers.get_content_type() != "application/json":
                self.fail(415, "Envie JSON.")
                return None
            try:
                size = int(self.headers.get("Content-Length", ""))
            except ValueError:
                size = -1
            if not 0 <= size <= MAX_BODY:
                self.fail(413, "Tamanho inválido.")
                return None
            try:
                data = json.loads(self.rfile.read(size))
            except ValueError:
                data = None
            if not isinstance(data, dict):
                self.fail(400, "JSON inválido.")
                return None
            return data

        def do_PUT(self):
            path = self.route()
            if not self.allowed(path):
                return
            if path not in ("/api/state", "/app/state"):
                return self.fail(404, "Não encontrado.")
            data = self.body()
            if data is None:
                return
            rev, write_id, doc = data.get("rev"), data.get("id"), data.get("doc")
            if type(rev) is not int or not isinstance(write_id, str) or not 8 <= len(write_id) <= 64 or not isinstance(doc, dict):
                return self.fail(400, "Faltam campos.")
            try:
                self.send(200, {k: v for k, v in store.put(rev, write_id, doc).items() if k != "doc"})
            except Conflict:
                self.fail(409, "O progresso mudou do outro lado.")

        def do_POST(self):
            path = self.route()
            if not self.allowed(path):
                return
            if path != "/api/pairing":
                return self.fail(404, "Não encontrado.")
            if self.body() is not None:
                self.send(200, {"token": store.rotate()})

    return Handler


def make_server(port, data, site, content, fonts, auth_header="", host="0.0.0.0", base=""):
    files = load_static(site, fonts)
    files["/content.json"] = (TYPES[".json"], json.dumps(load_content(content), ensure_ascii=False).encode())
    server = ThreadingHTTPServer((host, port), make_handler(Store(data), files, auth_header, base.rstrip("/")))
    server.daemon_threads = True
    return server


if __name__ == "__main__":
    here = Path(__file__).resolve().parent
    env = os.environ.get
    server = make_server(
        int(env("PORT", "8080")), env("DATA_DIR", here / "data"), here / "site",
        env("CONTENT_DIR", here.parent / "content"), env("FONTS_DIR", here.parent / "app/src/main/res/font"),
        env("AUTH_HEADER", ""), base=env("BASE_PATH", ""),
    )
    print("Idiomas no ar na porta", server.server_port, flush=True)
    server.serve_forever()
