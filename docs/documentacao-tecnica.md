# Documentação técnica — App de figurinhas com som Gabriel Santos Oficial

> Escopo honesto: a versão **comprovada no aparelho do Gabriel** ("Gosteiiii funcionouuuu", 19/12/2026 23:46) é a **v1**
> (`gabriel-santos-figurinhas-com-som.apk`, versionCode 1, versionName 1.0, 8.149.028 bytes).
> As v2/v3 adicionaram editor, pacotes pessoais e administração; a v3 deu erro ao salvar no WhatsApp e **não** é a referência.
> Este documento descreve o núcleo da v1 que funcionou e, separado, o que as versões seguintes tentaram.
> Tudo abaixo foi conferido nos arquivos reais do projeto `workspace/gabriel-santos-figurinhas-app/` e dentro do APK v1.

## 1. Tecnologia

- **Java nativo Android** (não Kotlin, não Flutter, não React Native), Java 8 (`sourceCompatibility 1.8`).
- Base: projeto de exemplo oficial **WhatsApp/stickers** (Android), licenciado BSD, adaptado:
  package renomeado para `com.gabrielsantosooficial.figurinhas`, pacote de figurinhas próprio e suporte a som.
- Build: **Gradle 8.7 + Android Gradle Plugin 8.5.2 + JDK 17**, `compileSdkVersion 30`, `minSdkVersion 15`, `targetSdkVersion 30`.
- Bibliotecas: AndroidX AppCompat 1.3.1, Material 1.4.0, RecyclerView 1.2.1, ConstraintLayout 2.1.0 e
  **Fresco 2.5.0** (`fresco`, `webpsupport`, `animated-webp`, `animated-base`) para exibir WebP animado nas telas do app.
- Assinatura: APK de teste **debug-signed**. Para Play Store é preciso keystore de release + conta de desenvolvedor.

## 2. Integração com o WhatsApp (o mecanismo inteiro)

Não há API de rede, servidor nem biblioteca não-oficial. São só **duas peças** do Android:

1. **Intent de importação** — o app pede ao WhatsApp para importar o pacote:
```java
Intent intent = new Intent();
intent.setAction("com.whatsapp.intent.action.ENABLE_STICKER_PACK");
intent.putExtra("sticker_pack_id", identifier);          // ex.: "gso1"
intent.putExtra("sticker_pack_authority", BuildConfig.CONTENT_PROVIDER_AUTHORITY);
intent.putExtra("sticker_pack_name", stickerPackName);
startActivityForResult(intent, 200); // via chooser, p/ WhatsApp e WhatsApp Business
```
   O WhatsApp mostra a tela de confirmação ao usuário. Se recusar por validação, volta
   `RESULT_CANCELED` com extra `validation_error` (só exibido em build DEBUG — é o primeiro lugar para olhar quando "dá erro ao salvar").

2. **ContentProvider** — o WhatsApp lê metadados e arquivos do nosso app (seção 3).
   Quem copia e guarda as figurinhas é o WhatsApp; nosso app só precisa continuar instalado para atualizações.

Verificação opcional de "já adicionado": `WhitelistCheck.isWhitelisted(context, identifier)` consulta
`content://com.whatsapp.provider.sticker_whitelist_check/is_whitelisted?authority=...&identifier=...`
(e o equivalente `com.whatsapp.w4b...` para o Business), coluna `result` 0/1. Por isso o manifest declara
`<queries>` com `com.whatsapp` e `com.whatsapp.w4b` (visibilidade de pacotes no Android 11+).

## 3. StickerContentProvider

Classe `StickerContentProvider extends ContentProvider`, exportada no manifest com
`android:readPermission="com.whatsapp.sticker.READ"` — só o WhatsApp consegue ler.

- **Authority**: `com.gabrielsantosooficial.figurinhas.stickercontentprovider`
  (gerada em `app/build.gradle`: `applicationId + ".stickercontentprovider"`, injetada no manifest via
  `manifestPlaceholders` e no código via `BuildConfig.CONTENT_PROVIDER_AUTHORITY`).
  Regra dura: a authority **tem** que começar com o package do app; o `onCreate()` lança exceção se não começar.
- **Rotas (UriMatcher)** — não mudar as strings, são o contrato com o WhatsApp:

| URI | Código | O que devolve |
|---|---|---|
| `content://<authority>/metadata` | 1 | Cursor com todos os pacotes |
| `content://<authority>/metadata/{identifier}` | 2 | Cursor com um pacote |
| `content://<authority>/stickers/{identifier}` | 3 | Cursor com as figurinhas do pacote |
| `content://<authority>/stickers_asset/{identifier}/{arquivo}` | 4 | Bytes do arquivo (WebP, tray PNG ou som) via `openAssetFile()` |

- **Colunas do cursor de metadados**: `sticker_pack_identifier`, `sticker_pack_name`, `sticker_pack_publisher`,
  `sticker_pack_icon`, `android_play_store_link`, `ios_app_download_link`, `sticker_pack_publisher_email`,
  `sticker_pack_publisher_website`, `sticker_pack_privacy_policy_website`,
  `sticker_pack_license_agreement_website`, `image_data_version`, `whatsapp_will_not_cache_stickers` (0/1),
  `animated_sticker_pack` (0/1).
- **Colunas do cursor de figurinhas**: `sticker_file_name`, `sticker_emoji` (emojis separados por vírgula),
  `sticker_accessibility_text` e **`sticker_sound_file_name`** (a coluna do som; `null`/vazio = sem som;
  WhatsApp antigo ignora a coluna).
- `getType()` devolve `image/webp`, `image/png` para o tray e `audio/ogg` (`.opus`) / `audio/mp4` (`.m4a`) para o som.
- `insert/update/delete` lançam `UnsupportedOperationException` — provider é somente leitura.
- Na v1, `openAssetFile()` servia apenas arquivos de `assets/{identifier}/{arquivo}` com
  `AssetManager.openFd(...)`. Nas v2/v3 passou a servir também pacotes dinâmicos de `filesDir`
  (ver seção 8) — foi essa camada extra que quebrou na v3, não o contrato acima.

## 4. Arquivos, classes e métodos essenciais (v1)

```
gabriel-santos-figurinhas-app/
├── build.gradle                  # AGP 8.5.2, repositórios (google, mavenCentral, local-maven offline)
├── settings.gradle               # include ':app'
├── gradle.properties             # AndroidX, Jetifier, BuildConfig
├── gradle/wrapper/               # Gradle 8.7
└── app/
    ├── build.gradle              # applicationId, SDKs, noCompress, authority, dependências
    └── src/main/
        ├── AndroidManifest.xml
        ├── assets/
        │   ├── contents.json     # catálogo dos pacotes (a fonte da verdade)
        │   └── gso1/             # pasta = identifier do pacote
        │       ├── tray.png
        │       ├── 01_coringa.webp / 01_coringa.opus
        │       └── ... (6 pares)
        ├── java/com/gabrielsantosooficial/figurinhas/
        │   ├── StickerContentProvider.java  # contrato com o WhatsApp (seção 3)
        │   ├── ContentFileParser.java       # lê contents.json (JsonReader), incl. sound_file
        │   ├── StickerPack.java / Sticker.java  # modelos (Sticker.soundFileName, hasSound())
        │   ├── StickerPackLoader.java       # monta URIs e lê assets via ContentResolver
        │   ├── StickerPackValidator.java    # valida tudo antes de oferecer ao WhatsApp
        │   ├── AddStickerPackActivity.java  # dispara a intent ENABLE_STICKER_PACK
        │   ├── WhitelistCheck.java          # já foi adicionado?
        │   ├── EntryActivity.java           # tela inicial (LAUNCHER na v1)
        │   ├── StickerPackListActivity / Details / Info + adapters
        │   └── StickerApplication.java      # inicializa o Fresco
        └── res/                  # layouts, strings, ícones do launcher (foto do Gabriel)
```

Métodos que importam: `StickerContentProvider.onCreate/query/openAssetFile/getType`,
`ContentFileParser.parseStickerPacks(InputStream)`, `StickerPackValidator.verifyStickerPackValidity(...)`,
`AddStickerPackActivity.createIntentToAddStickerPack(...)`, `WhitelistCheck.isWhitelisted(...)`.

## 5. Organização: pacotes, identificadores, ícones

- Cada pacote = **uma pasta em `assets/` cujo nome é o `identifier`** + uma entrada em `contents.json`.
- Pacote real que funcionou: identifier **`gso1`**, nome na v1 **"Gabriel Santos Oficial"**
  (nas v2/v3 o nome virou "Gabriel Santos Oficial | Figurinhas com Som. @gabriel_santosooficial" e
  `image_data_version` subiu para "2"/"4" — mudança de nome exige subir a versão, senão o WhatsApp usa cache).
- `tray.png`: ícone do pacote na bandeja do WhatsApp, **96×96 px, 8.756 bytes** no pacote real.
- Ordem das figurinhas = ordem no JSON. Emojis (1 a 3 por figurinha) alimentam a busca do WhatsApp.
- `image_data_version`: **toda** alteração de figurinha, som ou tray exige incrementar essa string,
  senão o WhatsApp considera o pacote igual e não atualiza. `avoid_cache: false` no pacote real.

`contents.json` real da v1 (extraído do APK):

```json
{
  "android_play_store_link": "",
  "ios_app_store_link": "",
  "sticker_packs": [
    {
      "identifier": "gso1",
      "name": "Gabriel Santos Oficial",
      "publisher": "Gabriel Santos Oficial",
      "tray_image_file": "tray.png",
      "image_data_version": "1",
      "avoid_cache": false,
      "publisher_email": "",
      "publisher_website": "https://gabrielsantosooficial.blogspot.com",
      "privacy_policy_website": "",
      "license_agreement_website": "",
      "animated_sticker_pack": true,
      "stickers": [
        { "image_file": "01_coringa.webp",  "emojis": ["🃏","😂","🔊"],
          "accessibility_text": "Coringa rindo, figurinha animada com som.",
          "sound_file": "01_coringa.opus" },
        { "image_file": "02_acordar.webp",  "emojis": ["🌅","❤️","😴"],
          "accessibility_text": "Eu quero acordar do seu lado.",
          "sound_file": "02_acordar.opus" },
        { "image_file": "03_acordar2.webp", "emojis": ["💕","🌞","🔊"],
          "accessibility_text": "Eu quero acordar do seu lado, versão figurinha.",
          "sound_file": "03_acordar2.opus" },
        { "image_file": "04_cebola.webp",   "emojis": ["🧅","😭","🤔"],
          "accessibility_text": "Curiosidade: por que a cebola faz chorar.",
          "sound_file": "04_cebola.opus" },
        { "image_file": "05_bocejo.webp",   "emojis": ["🥱","😴","🤔"],
          "accessibility_text": "Curiosidade: por que bocejamos.",
          "sound_file": "05_bocejo.opus" },
        { "image_file": "06_soluco.webp",   "emojis": ["😮","🤔","🔊"],
          "accessibility_text": "Curiosidade: por que temos soluço.",
          "sound_file": "06_soluco.opus" }
      ]
    }
  ]
}
```

## 6. Formatos, dimensões e limites (validados em StickerPackValidator)

| Item | Regra |
|---|---|
| Figurinha | WebP **exatamente 512×512**; estática ≤ 100 KB; animada ≤ 500 KB |
| Pacote | 3 a 30 figurinhas; **nunca misturar estática com animada**; 1 a 10 pacotes por app |
| Animação | duração total ≤ 10 s; cada frame ≥ 8 ms |
| Tray | PNG 96×96 recomendado (aceito 24–512 px), ≤ 50 KB |
| Som | `.opus` (Opus em Ogg) ou `.m4a` (AAC em MP4); ≤ 256 KB; ≤ 10 s; nome ≤ 128 chars, sem `/` nem `..` |
| Textos | nome/publisher/identifier ≤ 128 chars; acessibilidade ≤ 125 (estática) / 255 (animada) |
| Emojis | 1 a 3 por figurinha |

Arquivos reais do pacote `gso1` (conferidos): WebPs 512×512 animados de 260.274 a 485.522 bytes
(30–75 frames, primeiros ~5 s de cada vídeo); sons `.opus` mono 48 kHz de 18.850 a 22.149 bytes, 4,6–5,0 s.
**Atenção:** se qualquer som falhar na validação, o WhatsApp (≥ 2.26.48.10) **rejeita o pacote inteiro**;
versões antigas ignoram o som e importam sem ele.

## 7. Como o som foi implementado

O som **não vai embutido no WebP**. É um arquivo separado, ligado por nome:

1. `contents.json`: campo opcional `"sound_file": "01_coringa.opus"` ao lado de `image_file`,
   arquivo na mesma pasta do pacote.
2. `ContentFileParser` lê `sound_file` → `Sticker.soundFileName`.
3. `StickerContentProvider` expõe a coluna `sticker_sound_file_name` no cursor de figurinhas e serve o
   arquivo pela mesma rota `stickers_asset/gso1/01_coringa.opus`, com MIME `audio/ogg`.
4. `StickerPackValidator.validateStickerSound()` confere extensão, tamanho, container real
   (Ogg/Opus ou MP4), duração (granule position do Ogg menos pre-skip do OpusHead) e, para `.m4a`,
   ausência de edit list (`moov/trak/edts`).
5. `app/build.gradle`: `aaptOptions { noCompress "webp", "opus", "m4a" }` — **essencial**: se o AAPT
   comprimir esses arquivos dentro do APK, o `openFd()` do provider falha e o WhatsApp não lê nada.

Geração dos arquivos (pipeline usado, ffmpeg, primeiros 5 s do vídeo):

```bash
# imagem animada: quadrado 512, reduzindo fps/qualidade até caber em 500 KB
ffmpeg -y -i entrada.mp4 -t 5 \
  -vf "fps=15,scale=512:512:force_original_aspect_ratio=increase,crop=512:512" \
  -c:v libwebp -loop 0 -q:v 70 saida.webp
# escada de fallback usada: (15fps,q70) (12,q60) (10,q50) (8,q40) (6,q30)

# som: mono, loudness normalizado, SEM buracos de timestamp
ffmpeg -y -i entrada.mp4 -t 5 -vn -ac 1 \
  -af "loudnorm,aresample=48000:async=1:first_pts=0" \
  -c:a libopus -b:a 32k -map_metadata -1 saida.opus
# alternativa m4a: -c:a aac -b:a 64k -use_editlist 0  (edit list = rejeição no Android)
```

Requisito no aparelho: **WhatsApp Android ≥ 2.26.48.10** para o som tocar ao tocar na figurinha.

## 8. Gerar, salvar, editar, excluir, enviar

- **v1 (comprovada):** figurinhas são **fixas dentro do APK** (`assets/`). Não há criação/edição no aparelho:
  para mudar o pacote, troca-se os arquivos + `contents.json`, sobe `image_data_version`, recompila e
  reinstala; o usuário toca "Adicionar ao WhatsApp" de novo e o WhatsApp atualiza. Excluir = remover do
  JSON/pasta e recompilar (no WhatsApp do usuário, ele remove o pacote manualmente).
- **v2/v3 (não comprovadas; v3 com erro ao salvar):** tentaram criação no aparelho —
  `CreatorActivity` (foto→WebP estático; vídeo→WebP animado montado com `AnimatedWebPWriter`
  escrevendo chunks VP8X/ANIM/ANMF; som `.opus` recodificado ou `.m4a` copiado; arrastar/pinça, trecho ≤ 10 s),
  `PackStore` gravando pacotes pessoais em `filesDir/userpacks/{identifier}/` com `pack.json` próprio
  (identificadores `gabriel_oficial_animado`/`gabriel_oficial_parado`, semeados com cópias das oficiais
  para já nascerem com ≥ 3 figurinhas), catálogo baixado em `filesDir/catalogpacks/` e `AdminActivity`
  (senha só como hash SHA-256 com salt no código; listar/apagar/exportar .zip de publicação).
  O provider passou a resolver `stickers_asset/*/*` primeiro nos assets e depois nos diretórios dinâmicos,
  com lista branca de nomes de arquivo. **Antes de reaproveitar essa camada, reproduzir o erro da v3 e ler o
  `validation_error`** — a causa não foi diagnosticada; o caminho seguro de referência continua sendo o da v1.
- **Enviar ao WhatsApp** é sempre a intent da seção 2; não existe envio direto de figurinha avulsa
  por esse mecanismo — só pacote inteiro, com confirmação do usuário na tela do WhatsApp.

## 9. AndroidManifest (v1, conferido no APK)

Sem **nenhuma permissão** na v1. Essencial:

```xml
<manifest xmlns:android="http://schemas.android.com/apk/res/android">
    <queries>
        <package android:name="com.whatsapp" />
        <package android:name="com.whatsapp.w4b" />
    </queries>
    <application
        android:name=".StickerApplication"
        android:allowBackup="false"
        android:icon="@mipmap/ic_launcher"
        android:label="@string/app_name"
        android:theme="@style/AppTheme">
        <activity android:name=".EntryActivity">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity>
        <activity android:name=".StickerPackListActivity" />
        <activity android:name=".StickerPackDetailsActivity" ... />
        <activity android:name=".StickerPackInfoActivity" ... />
        <provider
            android:name=".StickerContentProvider"
            android:authorities="${contentProviderAuthority}"
            android:enabled="true"
            android:exported="true"
            android:readPermission="com.whatsapp.sticker.READ" />
    </application>
</manifest>
```

Nas v2/v3 entraram `INTERNET` + `RECORD_AUDIO` (baixar vídeo/gravar som no editor), `FileProvider`
(compartilhar .zip) e as activities novas. Nada disso é necessário para o pacote oficial funcionar.

## 10. Problemas encontrados e soluções

1. **Assets comprimidos no APK** → `openFd()` falha. Solução: `noCompress "webp", "opus", "m4a"`.
2. **Authority fora do package** → provider quebra. Solução: gerar a partir do `applicationId` no Gradle.
3. **Som rejeitando o pacote inteiro**: `.m4a` com edit list e `.opus` com buracos de timestamp após
   `loudnorm`. Solução: preferir Opus com `aresample=48000:async=1:first_pts=0`; m4a só com `-use_editlist 0`;
   validador local espelhando as regras do WhatsApp antes de oferecer o pacote.
4. **WebP animado acima de 500 KB** → escada fps/qualidade (15/70 → 6/30) até caber.
5. **WhatsApp não atualiza o pacote** após trocar arquivos → esquecer de subir `image_data_version`.
6. **Build offline neste ambiente**: o wrapper tenta baixar o Gradle; usou-se o toolchain local
   (`~/workspace/android-toolchain/`: JDK 17, SDK, Gradle 8.7, `local-maven` com as dependências já
   baixadas, declarado como repositório nos `build.gradle`). Em máquina normal com internet,
   os repositórios `google()`/`mavenCentral()` bastam e a linha do `local-maven` pode sair.
7. **v3 "erro ao salvar no WhatsApp"**: não diagnosticado. Hipótese de trabalho: pacote dinâmico do
   `PackStore` inválido para o WhatsApp (contagem, mistura estática/animada, tray ou som), porque o
   pacote `gso1` em assets é idêntico ao da v1 que funcionou. Diagnóstico correto: build DEBUG e ler o
   extra `validation_error` no `onActivityResult`.

## 11. Compilar e gerar o APK

Pré-requisitos: JDK 17, Android SDK (platform 30, build-tools 34), internet para o primeiro download
(ou o `local-maven` deste ambiente).

```bash
cd gabriel-santos-figurinhas-app
export JAVA_HOME=/caminho/jdk17
export ANDROID_HOME=/caminho/android-sdk
# local.properties precisa de: sdk.dir=/caminho/android-sdk
./gradlew assembleDebug
# APK em app/build/outputs/apk/debug/app-debug.apk
```

Release: configurar `signingConfigs` com keystore própria, `./gradlew assembleRelease`
(minify/shrink já ligados no buildType release) e publicar. Trocar o `applicationId` depois de publicar
cria outro app — e outra authority — então ele é definitivo: `com.gabrielsantosooficial.figurinhas`.

---

# Blogspot: como armazenar e consumir as figurinhas sem quebrar

## Diagnóstico do que existe hoje

- As figurinhas do app vivem **dentro do APK** (`assets/gso1/`). O site **não consegue** ler de lá.
- No tema do Blogspot, o álbum de figurinhas é um array fixo (`STK`) no JavaScript do tema e o progresso
  do visitante fica no Firebase Realtime Database (`meu-site-parceria`) — ou seja, hoje **não há catálogo
  de arquivos de figurinha hospedado** para o site consumir; qualquer imagem vem de URL solta colada no tema.
  É daí que vêm os três sintomas: **quebrada** (URL morta/errada), **duplicada** (mesma figurinha colada
  duas vezes com URLs diferentes) e **incompatível** (formato/tamanho que o navegador ou o WhatsApp recusa).
- O Blogger não é bom hospedeiro para isto: ele reprocessa imagens (URLs `blogger.googleusercontent.com`
  com segmento de tamanho tipo `/s640/`, que muda a entrega) e não hospeda `.opus` de forma confiável.

## Arquitetura correta (uma fonte da verdade)

1. **Hospedar os arquivos fora do Blogger**, num lugar com URL estável e CORS liberado:
   Firebase Storage (o projeto `meu-site-parceria` já existe; conferir regras) ou GitHub Pages/Cloudflare.
   Estrutura espelhando o app:
   ```
   figurinhas/
     catalogo.json
     gso1/tray.png
     gso1/01_coringa.webp
     gso1/01_coringa.opus
     ...
   ```
2. **`catalogo.json` gerado, nunca editado à mão**, com identidade por conteúdo:
   ```json
   { "versao": 3, "pacotes": [ { "identifier": "gso1", "nome": "Gabriel Santos Oficial",
     "tray": "gso1/tray.png", "figurinhas": [
       { "id": "sha256-do-webp", "imagem": "gso1/01_coringa.webp",
         "som": "gso1/01_coringa.opus", "som_sha256": "sha256-do-opus",
         "largura": 512, "altura": 512, "animada": true, "aprovada": true } ] } ] }
   ```
   O `id` por **hash do arquivo** é o que mata duplicada: mesmo conteúdo = mesmo id, mesmo com nome/URL
   diferente. É o mesmo princípio do script do Termux, que casa WebP↔áudio pelo `sound-sha256` do EXIF —
   nunca por nome ou data.
3. **Pipeline de publicação** (só entra o que o Gabriel escutou, aprovou e favoritou/postou — nunca tudo
   que a varredura encontra): validar antes de subir (512×512, WebP ≤ 500 KB animada/100 KB estática,
   opus ≤ 256 KB e ≤ 10 s), gerar hash, deduplicar pelo hash, subir arquivos + novo `catalogo.json`
   com `versao` incrementada.
4. **Site consumindo**: buscar o catálogo, deduplicar por `id` de novo no cliente (defesa em profundidade),
   montar a grade a partir dele, tocar o som no clique (navegador bloqueia autoplay com som) e esconder
   item cuja imagem falhar, em vez de mostrar ícone quebrado:

```js
const BASE = 'https://SEU-HOST/figurinhas/';
fetch(BASE + 'catalogo.json?v=' + Date.now())
  .then(r => r.json())
  .then(cat => {
    const vistos = new Set(), itens = [];
    for (const p of cat.pacotes) for (const f of p.figurinhas) {
      if (!f.aprovada || vistos.has(f.id)) continue;   // sem duplicada, só aprovada
      vistos.add(f.id); itens.push(f);
    }
    const grade = document.getElementById('grade-figurinhas');
    grade.innerHTML = '';
    for (const f of itens) {
      const img = new Image();
      img.src = BASE + f.imagem; img.alt = ''; img.loading = 'lazy';
      img.onerror = () => img.remove();               // nada de imagem quebrada na tela
      img.onclick = () => { if (f.som) new Audio(BASE + f.som).play(); };
      grade.appendChild(img);
    }
  });
```

5. **Regras para não voltar a quebrar**: nunca colar URL de figurinha direto no tema (sempre via catálogo);
   nunca renomear arquivo já publicado (URL nova = cache e link velho quebrados; publique arquivo novo e
   suba a `versao`); WebP animado funciona em `<img>` nos navegadores atuais, mas para compartilhar no
   WhatsApp quem manda é o app/pacote — o site é vitrine e álbum, não substitui a importação do pacote.

## O que falta decidir para executar a correção no site

- Onde hospedar (Firebase Storage do projeto existente x GitHub Pages) e quem sobe os arquivos;
- Se o álbum atual (`STK` no tema) passa a ler do `catalogo.json` (recomendado) mantendo o progresso
  já salvo no Firebase, mapeado pelo novo `id` de hash.
