package com.example.trabalho1.service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import com.example.trabalho1.ai.AvaliacaoContexto;
import com.example.trabalho1.ai.JogoContexto;
import com.example.trabalho1.ai.RecomendacaoAIAssistant;
import com.example.trabalho1.ai.RespostaIA;
import com.example.trabalho1.dto.JogoResponseDTO;
import com.example.trabalho1.dto.RecomendacaoResponseDTO;
import com.example.trabalho1.entity.Avaliacao;
import com.example.trabalho1.entity.Jogo;
import com.example.trabalho1.exception.BusinessException;
import com.example.trabalho1.repository.AvaliacaoRepository;
import com.example.trabalho1.repository.JogoRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import tools.jackson.databind.ObjectMapper;

/**
 * Indicações de jogos por IA. A IA escolhe entre os jogos do catálogo que o usuário ainda não avaliou, e a
 * resposta dela só é aproveitada depois de conferida.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RecomendacaoService {

    static final int QUANTIDADE_MAXIMA = 10;

    // Limites para o tamanho (e o custo) do prompt.
    static final int MAXIMO_AVALIACOES = 50;
    static final int MAXIMO_CANDIDATOS = 100;

    private static final String FALHA_IA = "Não foi possível gerar indicações via IA no momento";

    private final AvaliacaoRepository avaliacaoRepository;
    private final JogoRepository jogoRepository;
    private final JogoService jogoService;
    private final RecomendacaoAIAssistant assistant;
    private final ObjectMapper objectMapper;

    // Sem @Transactional de propósito: a chamada à IA pode levar segundos e não deve segurar uma conexão do banco.
    public RecomendacaoResponseDTO recomendar(Long usuarioId, int quantidade) {
        if (quantidade < 1 || quantidade > QUANTIDADE_MAXIMA) {
            throw new BusinessException("A quantidade deve estar entre 1 e " + QUANTIDADE_MAXIMA);
        }

        List<Avaliacao> historico = avaliacaoRepository.findHistoricoByUsuarioIdOrderByDataAvaliacaoDesc(usuarioId);
        if (historico.isEmpty()) {
            throw new BusinessException(
                    "Avalie pelo menos um jogo para receber indicações", HttpStatus.UNPROCESSABLE_CONTENT);
        }

        Map<Long, Jogo> candidatos = jogoRepository.findNaoAvaliadosPor(usuarioId).stream()
                .limit(MAXIMO_CANDIDATOS)
                .collect(Collectors.toMap(Jogo::getId, Function.identity(), (a, b) -> a, LinkedHashMap::new));
        if (candidatos.isEmpty()) {
            return new RecomendacaoResponseDTO(List.of());
        }

        List<RespostaIA.Indicacao> indicacoes = consultarIA(historico, candidatos, quantidade);
        log.info("Indicações geradas: usuarioId={}, quantidade={}", usuarioId, indicacoes.size());
        return montarResposta(indicacoes, candidatos);
    }

    // -------------------------------------------------------------------------
    // Helpers privados
    // -------------------------------------------------------------------------

    private List<RespostaIA.Indicacao> consultarIA(
            List<Avaliacao> historico, Map<Long, Jogo> candidatos, int quantidade) {

        String historicoJson = objectMapper.writeValueAsString(historico.stream()
                .limit(MAXIMO_AVALIACOES)
                .map(AvaliacaoContexto::fromEntity)
                .toList());
        String candidatosJson = objectMapper.writeValueAsString(candidatos.values().stream()
                .map(JogoContexto::fromEntity)
                .toList());

        // Falha de rede, chave inválida, cota esgotada ou resposta ilegível: para o cliente, a IA está indisponível.
        try {
            String resposta = assistant.recomendarJogos(historicoJson, candidatosJson, quantidade);
            return filtrar(interpretar(resposta), candidatos, quantidade);
        } catch (RuntimeException e) {
            log.warn("Falha ao gerar indicações via IA", e);
            throw new BusinessException(FALHA_IA, HttpStatus.SERVICE_UNAVAILABLE);
        }
    }

    /** Extrai o objeto JSON da resposta; modelos costumam envolvê-lo em markdown apesar do pedido. */
    private RespostaIA interpretar(String resposta) {
        String texto = Objects.requireNonNullElse(resposta, "");
        int inicio = texto.indexOf('{');
        int fim = texto.lastIndexOf('}');
        if (inicio < 0 || fim < inicio) {
            throw new IllegalStateException("A resposta da IA não contém JSON: " + texto);
        }

        RespostaIA interpretada = objectMapper.readValue(texto.substring(inicio, fim + 1), RespostaIA.class);
        if (interpretada.recomendacoes() == null) {
            throw new IllegalStateException("A resposta da IA não traz o campo 'recomendacoes': " + texto);
        }
        return interpretada;
    }

    /** Descarta jogos inventados, já avaliados ou repetidos e respeita a quantidade pedida. */
    private List<RespostaIA.Indicacao> filtrar(RespostaIA resposta, Map<Long, Jogo> candidatos, int quantidade) {
        Map<Long, RespostaIA.Indicacao> validas = new LinkedHashMap<>();
        resposta.recomendacoes().stream()
                .filter(Objects::nonNull)
                .filter(i -> i.jogoId() != null && candidatos.containsKey(i.jogoId()))
                .forEach(i -> validas.putIfAbsent(i.jogoId(), i));
        return validas.values().stream().limit(quantidade).toList();
    }

    private RecomendacaoResponseDTO montarResposta(
            List<RespostaIA.Indicacao> indicacoes, Map<Long, Jogo> candidatos) {

        List<JogoResponseDTO> jogos = jogoService.paraRespostas(
                indicacoes.stream().map(i -> candidatos.get(i.jogoId())).toList());

        List<RecomendacaoResponseDTO.Item> itens = new ArrayList<>();
        for (int i = 0; i < indicacoes.size(); i++) {
            itens.add(new RecomendacaoResponseDTO.Item(jogos.get(i), indicacoes.get(i).justificativa()));
        }
        return new RecomendacaoResponseDTO(itens);
    }
}
