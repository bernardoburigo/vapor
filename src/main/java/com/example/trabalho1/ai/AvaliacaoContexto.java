package com.example.trabalho1.ai;

import com.example.trabalho1.entity.Avaliacao;

/** O que a IA recebe sobre uma avaliação do jogador. Nome e e-mail do usuário ficam de fora de propósito. */
public record AvaliacaoContexto(
        Integer nota,
        String comentario,
        JogoContexto jogo
) {

    public static AvaliacaoContexto fromEntity(Avaliacao avaliacao) {
        return new AvaliacaoContexto(
                avaliacao.getNota(),
                avaliacao.getComentario(),
                JogoContexto.fromEntity(avaliacao.getJogo()));
    }
}
