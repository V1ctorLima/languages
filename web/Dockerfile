# Contexto: a raiz do repositório, porque as lições e as fontes são as mesmas do app.
FROM python:3.13-alpine
RUN adduser -D -u 10001 idiomas && mkdir /data && chown idiomas /data
WORKDIR /srv/web
COPY web/server.py .
COPY web/site site
COPY content /srv/content
COPY app/src/main/res/font /srv/fonts
ENV DATA_DIR=/data CONTENT_DIR=/srv/content FONTS_DIR=/srv/fonts PYTHONDONTWRITEBYTECODE=1
USER idiomas
VOLUME /data
EXPOSE 8080
CMD ["python3", "server.py"]
