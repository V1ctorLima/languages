# Idiomas na web

As lições e os cartões do app, no navegador, com o mesmo progresso. Um contêiner só: um servidor em Python
(sem dependências) entrega o site e guarda o progresso num arquivo.

O que fica só no app: conversa com o Claude, gravação da voz e nota de pronúncia, lembretes e envio ao Google Drive.
A voz do site é a do navegador.

## Como sincroniza

O servidor guarda um documento JSON com um número de revisão. O app e o site estudam sem rede e, ao sincronizar,
juntam as mudanças: contadores somam, mapas ficam com quem mudou, cartões ficam com o estado mais revisado.
A regra está em `site/js/merge.js` e em `app/.../data/ProgressMerge.kt`, e as duas passam pelos casos de
`tests/merge-cases.json`. O mesmo vale para a agenda dos cartões (`tests/srs-cases.json`).

O servidor não confere o login do site: ele confia no proxy da frente e, por isso, só deve ouvir em `127.0.0.1`.
Em `/app/` ele também exige o código que o site mostra em Configurações › App Android.

## Instalar

```sh
docker-compose -f web/docker-compose.yml up -d --build
```

Ouve em `127.0.0.1:8095`. O volume `idiomas-dados` tem `state.json`, o código (`token`) e uma cópia por dia dos
últimos 30 dias de uso em `backups/`. Vale incluir no backup do NAS.

No Caddy, dentro do endereço do Kiez, antes da rota geral. O servidor já entende o prefixo `/estudar`, então não o
retire. Tudo fica atrás do Authentik:

```caddyfile
@estudar path /estudar /estudar/*
handle @estudar {
	forward_auth <authentik> {
		# as mesmas linhas usadas no Kiez
	}
	reverse_proxy 127.0.0.1:8095
}
```

Se o `forward_auth` copia o cabeçalho `X-Authentik-Username`, ponha `IDIOMAS_AUTH_HEADER=X-Authentik-Username` no
`.env`: assim o site recusa um pedido que chegar sem passar pelo login.

Para conferir: sem login, `/estudar/`, `/estudar/api/state` e `/estudar/app/state` desviam para o Authentik.

### O app atrás do Authentik

O app não passa pela tela de login. Ele manda o usuário e uma **senha de app** em `Authorization: Basic`, e o código
de pareamento em `X-Idiomas-Code`. Do lado do Authentik:

1. No provedor de proxy, "Intercept header authentication" fica ligado (é o padrão).
2. Crie a senha de app nas configurações do seu usuário, em Credentials › Tokens and App passwords › New App Password.
   A senha normal não serve. Escolha a validade em "Expires on": quando ela vence, o app volta a pedir uma nova.

Para conferir: `curl -u usuario:senha-de-app https://…/estudar/app/state` responde 401 com `{"erro": …}`, que é o site
pedindo o código. Se desviar ou responder 401 sem esse texto, quem barrou foi o Authentik.

## Rodar no computador

```sh
python3 web/server.py                          # http://localhost:8080
python3 -m unittest web/tests/test_server.py
node --test web/tests/core.test.js
node web/tests/smoke.js http://localhost:8080/  # navegador de verdade; precisa de dados vazios
```
