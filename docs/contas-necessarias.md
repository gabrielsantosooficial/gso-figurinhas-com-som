# Contas necessárias — GitHub, OneSignal, Firebase e votos em tempo real

Resumo honesto: o aplicativo já está pronto do lado do código.
Push para todos os celulares e contagem de votos somando entre
aparelhos precisam de servidor ligado a contas **suas** — ninguém
pode criar essas contas em seu nome. Abaixo, o que você cria, o que
me passa e o que eu configuro depois. Segredo nunca vai em chat
aberto nem dentro do APK: só ID público no chat, chave secreta no
cofre.

## 1. GitHub (para o ChatGPT editar e para atualização do app)

Tempo estimado: 10 minutos.

1. Criar conta gratuita em github.com com seu e-mail.
2. Criar um repositório novo (pode ser privado) chamado, por
   exemplo, `gabriel-santos-figurinhas`.
3. Subir o conteúdo do ZIP `gabriel-santos-figurinhas-github.zip`
   (no site do GitHub: "uploading an existing file", arrastar os
   arquivos descompactados).
4. Me passar: o link do repositório.

O que eu configuro depois: confiro se o Actions compilou o APK,
cadastro com você o secret da chave de assinatura
(`DEBUG_KEYSTORE_BASE64`, para o APK novo instalar por cima sem
desinstalar) e deixo o GitHub Releases como link fixo de
atualização: a cada versão, publicamos `versao.json` + APK no
Release e o app avisa sozinho "Nova atualização disponível — clique
aqui para atualizar", baixa e abre o instalador. Você não precisa
ficar baixando APK na mão, e ninguém que usa o app também.

Observação: o Android sempre baixa o pacote novo por baixo dos
panos — o app automatiza tudo dentro dele. Atualização totalmente
silenciosa, sem nenhuma tela, só existe via Play Store.

## 2. OneSignal + Firebase (notificação para todos, com som)

Tempo estimado: 20–30 minutos.

1. Criar conta gratuita no OneSignal (onesignal.com).
2. Criar um app no OneSignal, plataforma **Google Android**.
3. Criar projeto gratuito no Firebase (console.firebase.google.com)
   com o package `com.gabrielsantosooficial.figurinhas`, baixar o
   `google-services.json` e gerar a chave de conta de serviço do
   Firebase Cloud Messaging (FCM v1) para colar **no painel do
   OneSignal** — nunca no app, nunca no chat.
4. No painel do OneSignal, copiar o **App ID** (é público).
5. Me passar: só o App ID (pode ser no chat) e confirmar que o FCM
   está ligado. A **REST API Key** do OneSignal é secreta: guardar
   no cofre de senhas; quando formos ligar o envio, ela entra no
   servidor/robô pelo cofre, nunca no APK.

O que eu configuro depois: embuto o SDK do OneSignal no app com o
seu App ID, ligo a permissão nativa de notificação (igual app da
Play Store, com o som personalizado do app), o ADM passa a disparar
notificação personalizada imediata ou programada **para todos**, e
o aviso automático de figurinhas novas para todos quando um pacote
novo for publicado.

Enquanto isso, na v11 já funciona neste aparelho: permissão pedida
só no ADM, notificação nativa com som, envio imediato/programado de
teste e campo para guardar o App ID.

## 3. Votos em tempo real para todos

Tempo estimado: depende da escolha; com Firebase, reaproveita a
conta do item 2 (mais ~15 minutos).

Hoje os votos ficam neste aparelho, com botão de enviar o ranking
pelo WhatsApp — votos de celulares diferentes ainda não se somam.
O código já está preparado: a tela de votação usa a interface
`VoteClient`, hoje local; ligando um servidor, troca-se só a
implementação e a tela passa a mostrar a contagem de todos em tempo
real, sem refazer o app.

Opções de servidor (todas com plano gratuito para começar):

- **Firebase Firestore** — reaproveita o projeto do item 2.
- **Cloudflare Workers + D1/KV** — conta gratuita separada.
- **Supabase** — conta gratuita separada.

O que me passar: qual opção você prefere e o ID público do projeto.
Chaves de servidor vão para o cofre, nunca para o APK. Eu configuro
o cliente remoto, as regras de segurança (um voto por aparelho por
figurinha) e o ranking em tempo real na central de votação e no ADM.

## Ordem recomendada

1. GitHub primeiro (destrava ChatGPT + atualização automática).
2. OneSignal + Firebase em seguida (destrava push para todos).
3. Votos em tempo real por último, reaproveitando o Firebase.
