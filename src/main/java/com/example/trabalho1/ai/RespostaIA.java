package com.example.trabalho1.ai;

import java.util.List;

/** Formato JSON que o prompt pede ao modelo. Nada aqui é confiável até ser conferido pelo service. */
public record RespostaIA(List<Indicacao> recomendacoes) {

    public record Indicacao(Long jogoId, String justificativa) {
    }
}
