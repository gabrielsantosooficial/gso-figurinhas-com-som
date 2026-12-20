# Notificações — o que está pronto e o que falta (v10)

## Resposta direta

Sim: é notificação **nativa de verdade**, igual à de app baixado na Play
Store. Não é sininho de site. O usuário dá a permissão do Android
(`POST_NOTIFICATIONS`), a notificação aparece na bandeja do celular e
toca o som personalizado do app (o jingle de abertura).

O que já funciona na v10, sem nenhuma conta:

- Permissão pedida **só no ADM** (botão "Ativar notificações"), nunca
  na abertura do app.
- Canal de notificação próprio, importância alta, com som
  personalizado (`res/raw/abertura.wav`) e vibração.
- ADM cria notificação personalizada (título + texto), envia na hora
  ou programa para daqui a X minutos — neste aparelho, para testar.
- Aviso automático local quando surgem figurinhas novas no app
  (ligável/desligável no ADM), se a permissão estiver dada.

## O que falta para o ADM disparar para TODOS os celulares

Push de verdade precisa de um servidor de push ligado à conta do
dono do app. Sem isso, nenhum app consegue avisar outros celulares —
é limitação da plataforma, não do código. Não inventei chaves e
nenhuma chave de servidor entra no APK (isso vazaria para qualquer
pessoa que baixasse o app).

Passo a passo exato para o Gabriel:

1. Criar conta gratuita no OneSignal (onesignal.com) com o e-mail dele.
2. Criar um app no OneSignal escolhendo a plataforma **Google Android**.
3. O OneSignal pede as credenciais do Firebase Cloud Messaging (FCM):
   criar um projeto gratuito no Firebase (console.firebase.google.com)
   com o package `com.gabrielsantosooficial.figurinhas`, baixar o
   `google-services.json` e gerar a chave de conta de serviço FCM v1
   para colar no painel do OneSignal (nunca no app, nunca no chat).
4. No painel do OneSignal, copiar o **App ID** (é público, pode ir no
   app). A **REST API Key** é secreta: guardar só no cofre de senhas,
   nunca colar no APK nem mandar em texto aberto.
5. Passar para o Muse: o App ID (pode ser no chat) e confirmar que o
   FCM está ligado no OneSignal. Com isso o Muse:
   - embute o SDK do OneSignal no app e inicializa com o App ID;
   - liga o botão do ADM para disparar imediato/programado para todos
     via API do OneSignal a partir do servidor (robô), usando a chave
     REST guardada no cofre;
   - liga o aviso automático de figurinhas novas para todos quando um
     pacote novo for publicado.

Enquanto isso, o ADM da v10 já tem o campo para guardar o App ID e
toda a tela pronta (título, texto, imediato, programado, som).
