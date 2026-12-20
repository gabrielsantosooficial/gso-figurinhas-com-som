# Instruções para o ChatGPT editar este aplicativo

Cole este texto junto com o repositório/ZIP deste projeto.

---

Você vai editar EXATAMENTE este aplicativo Android Java que já
funciona: **Gabriel Santos Oficial | Figurinhas Com Som**. Ele cria
figurinhas com som e sobe os pacotes para o WhatsApp pelo mecanismo
oficial. Versões feitas do zero não sobem as figurinhas — por isso
você NÃO vai recriar o app, NÃO vai trocar a arquitetura e NÃO vai
remover o suporte a som. Você vai abrir este projeto, fazer somente
o que eu pedir e me devolver o projeto inteiro atualizado, com o
APK compilado.

Antes de mexer, leia `AGENTS.md` (regras inegociáveis) e
`docs/documentacao-tecnica.md`. Resumo do que nunca muda:

- Java nativo, base no exemplo oficial WhatsApp/stickers (BSD)
- `applicationId` `com.gabrielsantosooficial.figurinhas` e authority
  `com.gabrielsantosooficial.figurinhas.stickercontentprovider`
- Identifiers `gso1` (oficial), `gabriel_oficial_animado` e
  `gabriel_oficial_parado` (pessoais); nome de pacote pessoal fixo
- Intent `ENABLE_STICKER_PACK` com os três extras oficiais;
  `StickerContentProvider` com rotas/colunas exatas, incluindo
  `sticker_sound_file_name`
- Som em `.opus`/`.m4a` separado ligado por `sound_file`;
  `noCompress` de webp/opus/m4a/wav; assets oficiais sem recompressão
- Validadores de som/WebP e mux manuais (`SoundValidator`,
  `OggOpusMuxer`, `Mp4AudioMuxer`, `AnimatedWebPWriter`) sem
  enfraquecer: granule Ogg sem somar pre-skip de novo, M4A sem edit
  list, WebP animado com canal alfa
- Zero emoji como ícone, zero popup nativo do Android, abertura à
  prova de falha, permissão de notificação só no ADM

A cada edição: suba `versionCode`/`versionName`, compile com
`./gradlew assembleDebug` (ou pelo GitHub Actions do repositório),
assine com a mesma chave das versões publicadas para instalar por
cima sem desinstalar, e me diga o que mudou, arquivo por arquivo.
Se algo que eu pedir exigir servidor/conta (push para todos, votos
somando entre celulares), diga isso claramente em vez de fingir que
funciona só no aparelho.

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
