"""Imita o Authentik na frente do site, para os testes: login_proxy.py PORTA PORTA_DO_SITE USUARIO:SENHA

Sem "Authorization" desvia para o login, com um inválido responde 401 e com o certo repassa o pedido ao site.
"""
import base64
import sys
from http.client import HTTPConnection
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

port, target, login = int(sys.argv[1]), int(sys.argv[2]), sys.argv[3]
expected = "Basic " + base64.b64encode(login.encode()).decode()


class Proxy(BaseHTTPRequestHandler):
    def reply(self, status, body=b"", **headers):
        self.send_response(status)
        for name, value in {**headers, "Content-Length": len(body)}.items():
            self.send_header(name.replace("_", "-"), str(value))
        self.end_headers()
        self.wfile.write(body)

    def handle_any(self):
        body = self.rfile.read(int(self.headers.get("Content-Length", 0)))
        given = self.headers.get("Authorization")
        if given is None:
            return self.reply(302, Location="/outpost.goauthentik.io/start")
        if given != expected:
            return self.reply(401, b"unauthorized")
        site = HTTPConnection("127.0.0.1", target)
        headers = {k: v for k, v in self.headers.items() if k.lower() not in ("host", "connection", "accept-encoding")}
        site.request(self.command, self.path, body, headers)
        answer = site.getresponse()
        self.reply(answer.status, answer.read(), Content_Type=answer.headers["Content-Type"])

    do_GET = do_PUT = handle_any

    def log_message(self, *args):
        pass


ThreadingHTTPServer(("127.0.0.1", port), Proxy).serve_forever()
