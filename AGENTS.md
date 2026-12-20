# AGENTS.md — regras inegociáveis deste aplicativo

Você está editando o app **Gabriel Santos Oficial | Figurinhas Com
Som**, que já funciona e sobe figurinhas com som para o WhatsApp.
Edite EXATAMENTE este projeto e devolva ele inteiro, só com o que
foi pedido. Não recrie o app do zero, não troque Java por
Kotlin/Flutter/React Native, não remova o suporte a som.

## Núcleo WhatsApp — NUNCA trocar

- `applicationId`: `com.gabrielsantosooficial.figurinhas`
- Authority do provider: `com.gabrielsantosooficial.figurinhas.stickercontentprovider`
  (via placeholder `contentProviderAuthority` no `app/build.gradle`)
- Identifiers de pacote: oficial `gso1`, pessoal animado
  `gabriel_oficial_animado`, pessoal estático `gabriel_oficial_parado`
- Nome fixo do pacote pessoal:
  `Gabriel Santos Oficial | Figurinhas com Som. @gabriel_santosooficial`
  (usuário nunca cria nome de pacote)
- Intent oficial `com.whatsapp.intent.action.ENABLE_STICKER_PACK`
  com os extras `sticker_pack_id`, `sticker_pack_authority`,
  `sticker_pack_name` (ver `AddStickerPackActivity.java`)
- `StickerContentProvider`: rotas e colunas exatas do contrato
  oficial, incluindo a coluna `sticker_sound_file_name`; só servir
  arquivos da allowlist
- Som vai em arquivo separado (`.opus` Ogg Opus ou `.m4a` AAC sem
  edit list) ligado pelo campo `sound_file` ao lado de `image_file`
  no `contents.json` — nunca embutido no WebP, nunca compartilhar
  `.webp` solto, nunca API não-oficial
- `noCompress` para `webp`, `opus`, `m4a`, `wav` no
  `app/build.gradle` (compressão quebra o `openFd` do provider)
- Assets oficiais em `app/src/main/assets/gso1/` byte a byte, sem
  recompressão; `tray.png` 96x96

## Validadores e mux — não enfraquecer

- `SoundValidator`: páginas Ogg inteiras (sequência, serial, CRC,
  BOS/EOS), OpusHead/OpusTags, granule de cada página batendo com
  as amostras (pre-skip NÃO pode ser somado de novo), duração
  ≤ 10 s e ≤ animação + 500 ms; M4A sem edit list (`edts` = recusa
  do WhatsApp: "sticker sound rejected")
- `OggOpusMuxer` / `Mp4AudioMuxer`: mux manual, sem `MediaMuxer`
  (ele gera timestamps/edit list que o WhatsApp recusa)
- `AnimatedWebPWriter`: RIFF/VP8X/ANIM/ANMF com canal alfa
  (flags `0x12`, chunks `ALPH` preservados) — WhatsApp exige fundo
  transparente; sem alfa o pacote é recusado
- `StickerPackValidator` + `PackStore`: nenhum pacote é exposto ao
  WhatsApp com arquivo duvidoso; som inválido é reparado ou
  quarentenado, nunca exposto. Pacote: 3 a 30 figurinhas, um tipo
  só (animado OU estático, nunca misturar), WebP 512x512,
  animado ≤ 500 KB e ≤ 10 s, som ≤ 256 KB e ≤ 10 s,
  `avoid_cache=true` e `image_data_version` sempre crescente

## Regras do produto

- Zero emoji como ícone na interface (só ícones vetoriais)
- Zero popup nativo do Android (`AlertDialog`/`Toast`): tudo em
  cartões/folhas próprios (`Sheets.java`)
- Abertura animada com foto + som, à prova de falha: qualquer erro
  cai na tela principal, o app nunca fecha ao abrir
- Permissão de notificação só é pedida no ADM, nunca na abertura
- Senha do ADM guardada só como hash com sal em `AppState.java`;
  nunca escrever a senha em código, documento ou commit
- Chave de assinatura nunca vai no repositório (secret do Actions)
- Uma figurinha só já sobe: pacote pessoal nasce semeado com as 6
  oficiais

## Como entregar uma edição

1. Suba o `versionCode`/`versionName` em `app/build.gradle`.
2. Compile `./gradlew assembleDebug` e confirme que gerou o APK.
3. Assine com a MESMA chave das versões publicadas (secret
   `DEBUG_KEYSTORE_BASE64` no Actions) para instalar por cima.
4. Teste em aparelho real: abrir o app, criar figurinha de vídeo
   com som, adicionar ao WhatsApp, tocar e ouvir o som nela.
5. Se o WhatsApp recusar, guarde o `validation_error` exato —
   motivos conhecidos e testes em `docs/resposta-revisao-externa.txt`.

## Arquivos binários em `.b64` (branch `muse-v11-funcional`)

Esta branch é o app Java **funcional** (v11) que sobe figurinhas com som no
WhatsApp. A `main` antiga (Kotlin) não sobe figurinhas — não use ela como base.

Os arquivos binários (png, webp, opus, wav, jar) estão codificados como texto
com extensão `.b64` no mesmo caminho (ex.: `01_coringa.webp.b64`), porque o
envio foi feito em texto. Antes de compilar ou editar, restaure tudo:

```bash
bash scripts/restaurar-binarios.sh   # Windows: scripts\restaurar-binarios.bat
```

O script decodifica cada `.b64` de volta ao arquivo original e confere o
SHA-256 contra `BINARIOS-SHA256.txt` — os assets oficiais ficam byte a byte
iguais. **Nunca edite um `.b64` na mão.** Para trocar um binário, substitua o
arquivo restaurado e gere o `.b64` de novo (`base64 -w 76 arquivo > arquivo.b64`).
O GitHub Actions já roda a restauração antes de compilar.

Arquivos antigos da versão Kotlin que restarem nesta branch (ex.: `.kt`,
`build.gradle.kts`, `settings.gradle.kts`) devem ser ignorados/removidos —
o projeto válido é o Java com `build.gradle`/`settings.gradle`.
