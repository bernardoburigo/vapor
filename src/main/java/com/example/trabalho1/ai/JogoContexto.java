package com.example.trabalho1.ai;

import java.util.List;

import com.example.trabalho1.entity.Categoria;
import com.example.trabalho1.entity.Jogo;

/** O que a IA recebe sobre um jogo. */
public record JogoContexto(
        Long jogoId,
        String titulo,
        String descricao,
        String desenvolvedora,
        List<String> categorias
) {

    public static JogoContexto fromEntity(Jogo jogo) {
        return new JogoContexto(
                jogo.getId(),
                jogo.getTitulo(),
                jogo.getDescricao(),
                jogo.getDesenvolvedora().getNome(),
                jogo.getCategorias().stream().map(Categoria::getNome).sorted().toList());
    }
}
