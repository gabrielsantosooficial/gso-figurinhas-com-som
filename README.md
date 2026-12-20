# Gabriel Santos Oficial | Figurinhas Com Som

Aplicativo Android nativo (Java) de figurinhas com som para WhatsApp.
Cria figurinha animada com som a partir de vídeo, foto estática, pacote
oficial com 6 figurinhas com som, central de votação, área ADM,
notificação nativa com som personalizado e atualização dentro do app.

**Este é o aplicativo que funciona de verdade** — as figurinhas sobem
para o WhatsApp pelo mecanismo oficial de pacotes
(`ENABLE_STICKER_PACK` + `StickerContentProvider`). Antes de editar,
leia `AGENTS.md` e `INSTRUCOES-CHATGPT.md`: lá estão as regras que
NUNCA podem ser quebradas.

## Como compilar

Requisitos: JDK 17, Android SDK (compileSdk 30). No Android Studio,
abra esta pasta e rode o módulo `app`. Pela linha de comando:

```bash
./gradlew assembleDebug
# APK em app/build/outputs/apk/debug/app-debug.apk
```

No GitHub, o workflow `.github/workflows/build.yml` compila o APK
debug a cada push e deixa o arquivo como artefato para baixar.

## Assinatura (importante!)

O APK publicado é assinado com uma chave debug guardada FORA deste
repositório. Para uma versão nova **instalar por cima** da atual sem
desinstalar (e sem perder as figurinhas criadas), ela precisa ser
assinada com **a mesma chave**. Nunca coloque a chave neste
repositório: no GitHub Actions ela entra como secret
`DEBUG_KEYSTORE_BASE64` (veja o workflow). Sem a mesma chave, o
Android recusa instalar por cima e o usuário perde os dados do app
ao desinstalar.

## Estrutura

- `app/src/main/java/com/gabrielsantosooficial/figurinhas/` — código
  Java. Núcleo WhatsApp: `StickerContentProvider`, `PackStore`,
  `MediaConverter`, `AnimatedWebPWriter`, `OggOpusMuxer`,
  `Mp4AudioMuxer`, `SoundValidator`, `StickerPackValidator`.
- `app/src/main/assets/` — `contents.json` + pacote oficial `gso1`
  (6 pares `.webp` + `.opus` e `tray.png`). Não recomprimir.
- `docs/` — documentação técnica, especificação completa e o passo
  a passo de notificações (OneSignal/Firebase).

## Atualização dentro do app

O app já sabe se atualizar sozinho: ele consulta um manifesto JSON
num link fixo e, se houver versão nova, mostra o cartão "Nova
atualização disponível — clique aqui para atualizar", baixa o APK
com progresso e abre o instalador do Android. O link do manifesto é
configurado na tela ADM do app.

Com este repositório no GitHub, o caminho recomendado é publicar cada
versão em **GitHub Releases** com dois arquivos: `versao.json` e o
APK. O manifesto segue este formato:

```json
{"versionCode":12,"versionName":"12.0","apkUrl":"https://github.com/SEU-USUARIO/SEU-REPO/releases/download/v12/app.apk","notes":"o que mudou","sha256":"..."}
```

E o link colado no ADM é a URL do `versao.json` do release mais
recente (ou um link fixo `releases/latest/download/versao.json`).

Observação honesta: o Android sempre baixa o pacote novo — o que o
app faz é automatizar tudo dentro dele, sem o usuário caçar APK por
fora. Atualização 100% silenciosa, sem nenhuma tela, só existe via
Play Store.

## Licença

Baseado no projeto de exemplo oficial WhatsApp/stickers (licença
BSD, veja `docs/README-upstream-whatsapp-stickers.md`).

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
