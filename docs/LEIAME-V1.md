# Gabriel Santos Oficial | Figurinhas Com Som — código-fonte da v1

Versão que funcionou no aparelho do Gabriel ao adicionar o pacote ao WhatsApp
(APK `gabriel-santos-figurinhas-com-som.apk`, versionCode 1, versionName 1.0, 19/12/2026).

## Proveniência (transparência)

Não existia um ZIP/git congelado da v1: o projeto foi editado no lugar para as v2/v3/v4.
Este pacote foi remontado só com material comprovadamente da v1, e **compilado para provar**:

- 17 dos 19 arquivos Java estavam **intactos no disco** desde a v1 (mtime 19/12 23:09) e entraram como estão.
- `StickerContentProvider.java` e `StickerPackLoader.java` tinham sido alterados na v2; entraram na forma
  original de onde vieram (projeto oficial WhatsApp/stickers, que já trazia suporte a som) com o package
  renomeado — exatamente como os outros 17 estavam. O `classes.dex` do APK v1 confirma: só essas 19
  classes, sem nenhuma classe das v2/v3/v4.
- `assets/gso1/*` intactos; `assets/contents.json` extraído **byte a byte do APK v1**.
- `AndroidManifest.xml`, `app/build.gradle` (versionCode 1) e `res/values/styles.xml` restaurados à forma
  da v1 e conferidos contra o manifesto compilado dentro do APK v1 (EntryActivity como LAUNCHER,
  nenhuma permissão, provider com `com.whatsapp.sticker.READ`).
- Prova: este fonte foi compilado (`assembleDebug`) e o APK gerado tem package/versionCode/versionName
  idênticos e **todos os assets com hash SHA-256 idêntico** aos do APK v1 original.

## Como o WhatsApp identifica os pacotes

Três identificadores, todos precisam bater:

1. **Package do app**: `com.gabrielsantosooficial.figurinhas` (`applicationId` em `app/build.gradle`).
2. **Authority do ContentProvider**: `com.gabrielsantosooficial.figurinhas.stickercontentprovider`
   (gerada no Gradle como `applicationId + ".stickercontentprovider"`, injetada no manifest e no
   `BuildConfig.CONTENT_PROVIDER_AUTHORITY`). Precisa começar com o package.
3. **Identifier do pacote**: `gso1` — é o campo `identifier` no `contents.json` **e** o nome da pasta em
   `app/src/main/assets/gso1/`. É ele que vai no extra `sticker_pack_id` da intent
   `com.whatsapp.intent.action.ENABLE_STICKER_PACK`, junto com `sticker_pack_authority` e
   `sticker_pack_name`. O WhatsApp então consulta o provider:
   `content://<authority>/metadata/gso1`, `.../stickers/gso1` e
   `.../stickers_asset/gso1/<arquivo>` para cada figurinha, tray e som.
   `image_data_version` ("1") diz ao WhatsApp se o conteúdo mudou: alterou qualquer arquivo, incremente.

## Como os áudios são associados às figurinhas

O som **não** está embutido no WebP. A associação é por nome de arquivo, em três lugares:

1. `assets/contents.json`: cada figurinha tem `"image_file": "01_coringa.webp"` e o campo opcional
   `"sound_file": "01_coringa.opus"`, com os dois arquivos na mesma pasta do pacote (`assets/gso1/`).
2. `ContentFileParser` lê `sound_file` para `Sticker.soundFileName`;
   `StickerContentProvider` devolve esse nome na coluna `sticker_sound_file_name` do cursor de
   figurinhas e serve o arquivo pela rota `stickers_asset/gso1/01_coringa.opus` (MIME `audio/ogg`).
3. `StickerPackValidator` valida o som antes: `.opus` (Opus em Ogg) ou `.m4a` (AAC, sem edit list),
   ≤ 256 KB, ≤ 10 s. Se um som falhar, o WhatsApp (≥ 2.26.48.10) rejeita o pacote inteiro.

Detalhe crítico de build: `aaptOptions { noCompress "webp", "opus", "m4a" }` em `app/build.gradle`.
Sem isso os arquivos são comprimidos dentro do APK, o `openFd()` do provider falha e nada importa.

## Compilar

Pré-requisitos: JDK 17 e Android SDK (platform 30). Crie `local.properties` com
`sdk.dir=/caminho/do/android-sdk` (veja `local.properties.example`) e rode:

```bash
./gradlew assembleDebug
# APK: app/build/outputs/apk/debug/app-debug.apk
```

Observação: o `build.gradle` da raiz referencia um repositório Maven local
(`file:///home/hatch/workspace/android-toolchain/local-maven`) usado no ambiente onde a v1 foi
compilada offline. Numa máquina com internet, essa linha pode ser removida — `google()` e
`mavenCentral()` bastam. O APK é debug-signed; para publicar, configure uma keystore de release.
