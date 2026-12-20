# GSO Figurinhas com Som

Aplicativo Android nativo de Gabriel Santos Oficial.

## Base inicial
- Kotlin + Jetpack Compose.
- Importação de imagens e conversão para WebP.
- Importação inicial de arquivos de áudio OPUS/M4A.
- ContentProvider seguindo o contrato oficial do WhatsApp, incluindo a coluna opcional `sticker_sound_file_name`.
- Validação de 3 a 30 figurinhas antes da solicitação de importação.
- GitHub Actions para compilar e publicar o APK como artefato.

## Estado honesto dos recursos
Esta é a primeira base de desenvolvimento, não uma versão final. Ainda faltam associar cada áudio à figurinha correspondente, validar duração/tamanho/codec, normalizar dimensões e tamanho dos WebP, criar ícone de bandeja adequado, edição/recorte e testes reais em aparelho com WhatsApp compatível. Não anunciar o recurso sonoro como concluído até esses testes.

## Build
O workflow **Build GSO Figurinhas APK** executa a cada push na branch `main`. Baixe o artefato `GSO-Figurinhas-APK` na execução concluída do GitHub Actions.

## Identidade
- Application ID: `com.gabrielsantos.gsofigurinhas`
- Pacote inicial: `gso_meu_pacote`
- Publicador: Gabriel Santos Oficial
