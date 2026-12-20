package com.gabrielsantosooficial.figurinhas;

import android.content.Context;

/**
 * Contagem de votos com interface trocável.
 *
 * Hoje: LocalVoteClient (votos só neste aparelho, via AppState).
 * Quando houver servidor (Firebase/Cloudflare/etc.), criar
 * RemoteVoteClient implementando esta mesma interface e trocar
 * VoteClient.create() — a tela de votação não muda.
 * NÃO fingir contagem global sem servidor: sem backend, votos de
 * aparelhos diferentes não se somam.
 */
interface VoteClient {
    int count(String key);
    boolean hasVoted(String key);
    boolean toggle(String key);
    int totalVotes();

    static VoteClient create(Context context) {
        // TODO(servidor): se houver endpoint configurado, retornar
        // RemoteVoteClient; por enquanto, sempre local.
        return new LocalVoteClient(context);
    }
}

final class LocalVoteClient implements VoteClient {
    private final Context context;

    LocalVoteClient(Context context) {
        this.context = context.getApplicationContext();
    }

    @Override public int count(String key) {
        return AppState.voteCount(context, key);
    }

    @Override public boolean hasVoted(String key) {
        return AppState.hasVoted(context, key);
    }

    @Override public boolean toggle(String key) {
        return AppState.toggleVote(context, key);
    }

    @Override public int totalVotes() {
        int total = 0;
        for (int v : AppState.votes(context).values()) total += v;
        return total;
    }
}
