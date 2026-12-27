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
Em `/app/` quem confere é ele, com o código que o site mostra em Ajustes › App Android.

## Instalar

```sh
docker-compose -f web/docker-compose.yml up -d --build
```

Ouve em `127.0.0.1:8095`. O volume `idiomas-dados` tem `state.json`, o código (`token`) e uma cópia por dia dos
últimos 30 dias de uso em `backups/`. Vale incluir no backup do NAS.

No Caddy, dentro do endereço do Kiez, antes da rota geral. O servidor já entende o prefixo `/estudar`, então não o
retire. `/estudar/app/` fica **fora** do Authentik, porque o app Android não passa pela tela de login:

```caddyfile
@estudar path /estudar /estudar/*
handle @estudar {
	@site not path /estudar/app/*
	forward_auth @site <authentik> {
		# as mesmas linhas usadas no Kiez
	}
	reverse_proxy 127.0.0.1:8095
}
```

Se o `forward_auth` copia o cabeçalho `X-Authentik-Username`, ponha `IDIOMAS_AUTH_HEADER=X-Authentik-Username` no
`.env`: assim o site recusa um pedido que chegar sem passar pelo login.

Para conferir: sem login, `/estudar/` desvia para o Authentik, `/estudar/api/state` também, e `/estudar/app/state`
responde 401.

## Rodar no computador

```sh
python3 web/server.py                          # http://localhost:8080
python3 -m unittest web/tests/test_server.py
node --test web/tests/core.test.js
node web/tests/smoke.js http://localhost:8080/  # navegador de verdade; precisa de dados vazios
```
