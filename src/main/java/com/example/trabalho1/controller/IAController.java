package com.example.trabalho1.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.example.trabalho1.dto.RecomendacaoResponseDTO;
import com.example.trabalho1.exception.ErrorResponse;
import com.example.trabalho1.security.UsuarioPrincipal;
import com.example.trabalho1.service.RecomendacaoService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

@Tag(name = "IA", description = "Recursos da loja apoiados por inteligência artificial")
@RestController
@RequestMapping("/api/ia")
@RequiredArgsConstructor
public class IAController {

    private final RecomendacaoService recomendacaoService;

    @Operation(summary = "Pedir indicações de jogos",
            description = "A IA analisa as notas e os comentários do usuário autenticado e indica jogos do catálogo "
                    + "que ele ainda não avaliou, parecidos com os que agradaram e diferentes dos que desagradaram. "
                    + "Requer a chave da API de IA configurada no servidor.")
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Indicações geradas (a lista pode vir vazia)"),
            @ApiResponse(responseCode = "400", description = "Quantidade fora de 1 a 10",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Token ausente ou inválido",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "422", description = "O usuário ainda não avaliou nenhum jogo",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "503", description = "Serviço de IA indisponível ou mal configurado",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @GetMapping("/recomendacoes")
    public ResponseEntity<RecomendacaoResponseDTO> recomendar(
            @Parameter(description = "Máximo de jogos indicados, de 1 a 10")
            @RequestParam(defaultValue = "5") int quantidade,
            @AuthenticationPrincipal UsuarioPrincipal usuarioLogado) {
        return ResponseEntity.ok(recomendacaoService.recomendar(usuarioLogado.getId(), quantidade));
    }
}
