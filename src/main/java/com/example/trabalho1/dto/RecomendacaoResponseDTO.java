package com.example.trabalho1.dto;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Jogos indicados pela IA a partir das avaliações do usuário autenticado")
public record RecomendacaoResponseDTO(
        @Schema(description = "Da mais para a menos indicada; vazia se não houver jogo a indicar")
        List<Item> recomendacoes
) {

    @Schema(name = "RecomendacaoItem", description = "Um jogo indicado e o motivo da indicação")
    public record Item(
            JogoResponseDTO jogo,

            @Schema(description = "Texto gerado pela IA",
                    example = "Você elogiou o combate exigente de outro RPG; este segue a mesma linha.")
            String justificativa
    ) {
    }
}
