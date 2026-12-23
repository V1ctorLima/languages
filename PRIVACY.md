# Idiomas: política de privacidade e termos de uso

Idiomas é um app pessoal de estudo de inglês e alemão para Android, feito para um único usuário. Não há servidor, conta ou anúncio.

## Dados que ficam no aparelho
O progresso, as respostas, os cartões e as configurações ficam apenas no armazenamento do app, no próprio celular. A chave da API da Anthropic, se for informada, é guardada cifrada pelo Android Keystore. Ela nunca é incluída em backups nem enviada a terceiros, exceto à própria Anthropic nas conversas de prática.

## Google Drive
Se você conectar o Google Drive, o app pede apenas o escopo `https://www.googleapis.com/auth/drive.file`. Com ele, o app só consegue ver e alterar os arquivos que ele mesmo criou. Ele não lê, não lista e não altera nenhum outro arquivo do seu Drive.

O app cria um único arquivo, `idiomas.json`, com um resumo diário do estudo: minutos, sequência, folgas e lições por idioma. Esse arquivo fica no seu Drive, sob seu controle. O app não guarda tokens de acesso. A cada envio, pede ao Google Play Services um acesso temporário.

Os dados do Google são usados só para gravar esse arquivo. Eles não são vendidos, compartilhados, usados para publicidade nem para treinar modelos. O uso de informações recebidas das APIs do Google segue a [Política de dados do usuário dos serviços de API do Google](https://developers.google.com/terms/api-services-user-data-policy), incluindo os requisitos de Uso Limitado.

Você pode revogar o acesso a qualquer momento em https://myaccount.google.com/connections ou desconectar o Drive nas Configurações do app.

## Termos
O app é oferecido como está, sem garantias, para uso pessoal.

## Contato
Abra uma issue em https://github.com/V1ctorLima/languages/issues.
