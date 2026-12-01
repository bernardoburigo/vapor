package com.example.trabalho1.ai;

/** Operações de IA da loja. Quem usa esta interface não precisa saber qual modelo responde. */
public interface RecomendacaoAIAssistant {

    /**
     * Pede à IA indicações de jogos com base nas avaliações do jogador.
     *
     * @param historicoJson  avaliações do jogador ({@link AvaliacaoContexto}), em JSON
     * @param candidatosJson jogos que podem ser indicados ({@link JogoContexto}), em JSON
     * @param quantidade     número máximo de indicações
     * @return o texto respondido pelo modelo, esperado no formato de {@link RespostaIA}
     */
    String recomendarJogos(String historicoJson, String candidatosJson, int quantidade);
}
