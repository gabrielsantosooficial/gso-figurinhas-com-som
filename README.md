# GSO Figurinhas com Som

Aplicativo Android de **Gabriel Santos Oficial** para criar pacotes de figurinhas pessoais e adicioná-los ao WhatsApp.

## Implementado nesta primeira base
- Aplicativo Android nativo em Kotlin + Jetpack Compose.
- Importação de imagens da galeria.
- Ajuste proporcional para 512 × 512, fundo transparente e exportação WebP.
- Tentativa progressiva de compressão para respeitar o limite de 100 KB por figurinha estática.
- Ícone de bandeja gerado em 96 × 96.
- Importação de áudio OPUS/Ogg ou M4A/MP4 para a figurinha adicionada mais recentemente.
- Validação de duração (até 10 s) e tamanho (até 256 KB) do arquivo de áudio.
- ContentProvider Android com a coluna `sticker_sound_file_name` e entrega dos arquivos pela rota `stickers_asset`.
- Botão de solicitação de inclusão do pacote no WhatsApp.
- Workflow GitHub Actions para gerar APK de depuração.

## Requisitos oficiais do WhatsApp
- Pacotes estáticos: 3 a 30 figurinhas.
- Imagem estática: WebP, exatamente 512 × 512, até 100 KB.
- Ícone da bandeja: 96 × 96, até 50 KB.
- Som opcional por figurinha: Ogg Opus (`.opus`) ou AAC em MP4 (`.m4a`), até 10 segundos e 256 KB.
- O WhatsApp Android precisa ter suporte a Sticker Sounds (a documentação atual indica 2.26.48.10 ou superior).
- O pacote pode misturar figurinhas com e sem som. Não pode misturar figurinhas estáticas e animadas no mesmo pacote.

## Limitações ainda abertas
- A importação de áudio usa o tipo MIME do arquivo e verifica duração/tamanho, mas ainda precisa validar o codec real e normalizar/transcodificar áudio arbitrário (MP3/WAV) para OPUS compatível.
- O áudio é associado à figurinha adicionada mais recentemente; falta seletor para associar/alterar som em qualquer figurinha.
- Falta editor visual com recorte manual, texto, contorno e remoção de fundo.
- Falta exclusão/ordenação de figurinhas e gerenciamento de múltiplos pacotes.
- Falta teste de ponta a ponta em aparelho real com WhatsApp compatível. Não considerar o áudio validado até esse teste.
- A primeira versão gera apenas pacotes estáticos.

## Compilação
O workflow **Build GSO Figurinhas APK** executa em push na branch `main` e também pode ser iniciado manualmente pela aba Actions quando habilitado. O arquivo `app-debug.apk` é publicado como artefato `GSO-Figurinhas-APK`.

## Identidade do app
- Nome: GSO Figurinhas
- Marca: Gabriel Santos Oficial
- Application ID: `com.gabrielsantos.gsofigurinhas`
- Identificador inicial do pacote: `gso_meu_pacote`

## Referências técnicas
- [WhatsApp Stickers - Android](https://github.com/WhatsApp/stickers/tree/main/Android)
- [WhatsApp Sticker Sounds](https://github.com/WhatsApp/stickers/wiki/Sticker-Sounds)

Use somente imagens, gravações e áudios que você criou ou tem direito de utilizar.

## Resultado da primeira compilação

Build #5: compilação `assembleDebug` concluída com sucesso. Artefato `GSO-Figurinhas-APK` publicado no GitHub Actions. Isso confirma a compilação do código, mas não substitui teste de instalação e importação em aparelho real.

## Teste recomendado

1. Instale o APK de depuração em um Android.
2. Use WhatsApp Messenger atualizado para pelo menos 2.26.48.10.
3. Crie um pacote com 3 ou mais WebP válidos.
4. Teste primeiro um pacote sem som.
5. Depois teste sons curtos que você tenha direito de usar, em Ogg Opus `.opus` ou AAC/MP4 `.m4a`, até 10 segundos e 256 KB (preferência: até 100 KB).
6. Não use WhatsApp Business como único teste inicial: há relatos recentes de rejeição de pacotes com som no Business mesmo quando o Messenger regular aceita. O comportamento pode variar conforme a versão/rollout.

**Atenção:** o WhatsApp rejeita o pacote inteiro se qualquer som estiver malformado, com codec/container incorreto ou fora dos limites. A versão atual verifica extensão/MIME, tamanho e duração, mas ainda não inspeciona integralmente o codec/container. Portanto, a importação sonora permanece experimental até os testes e a validação de mídia serem concluídos.
