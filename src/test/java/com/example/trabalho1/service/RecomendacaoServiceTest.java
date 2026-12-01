package com.example.trabalho1.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import com.example.trabalho1.ai.RecomendacaoAIAssistant;
import com.example.trabalho1.dto.JogoResponseDTO;
import com.example.trabalho1.dto.RecomendacaoResponseDTO;
import com.example.trabalho1.entity.Avaliacao;
import com.example.trabalho1.entity.Desenvolvedora;
import com.example.trabalho1.entity.Jogo;
import com.example.trabalho1.exception.BusinessException;
import com.example.trabalho1.repository.AvaliacaoRepository;
import com.example.trabalho1.repository.JogoRepository;

import tools.jackson.databind.json.JsonMapper;

@ExtendWith(MockitoExtension.class)
class RecomendacaoServiceTest {

    private static final long USUARIO = 1L;

    @Mock
    private AvaliacaoRepository avaliacaoRepository;

    @Mock
    private JogoRepository jogoRepository;

    @Mock
    private JogoService jogoService;

    @Mock
    private RecomendacaoAIAssistant assistant;

    private RecomendacaoService service;

    private Avaliacao avaliacao;
    private Jogo primeiro;
    private Jogo segundo;

    @BeforeEach
    void setUp() {
        service = new RecomendacaoService(
                avaliacaoRepository, jogoRepository, jogoService, assistant, JsonMapper.builder().build());

        avaliacao = new Avaliacao();
        avaliacao.setNota(5);
        avaliacao.setComentario("Adorei o combate \"difícil\"");
        avaliacao.setJogo(jogo(10L, "Jogo Avaliado"));

        primeiro = jogo(20L, "Primeiro Candidato");
        segundo = jogo(30L, "Segundo Candidato");

        lenient().when(jogoService.paraRespostas(any())).thenAnswer(chamada -> {
            List<Jogo> jogos = chamada.getArgument(0);
            return jogos.stream().map(j -> JogoResponseDTO.fromEntity(j, null, 0)).toList();
        });
    }

    @Test
    void deveEnviarNotasComentariosECandidatosParaAIA() {
        comHistoricoECandidatos();
        quandoIAResponder("{\"recomendacoes\":[]}");

        service.recomendar(USUARIO, 5);

        ArgumentCaptor<String> historico = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> candidatos = ArgumentCaptor.forClass(String.class);
        verify(assistant).recomendarJogos(historico.capture(), candidatos.capture(), anyInt());

        assertThat(historico.getValue())
                .contains("\"nota\":5", "Adorei o combate \\\"difícil\\\"", "Jogo Avaliado");
        assertThat(candidatos.getValue())
                .contains("\"jogoId\":20", "Primeiro Candidato", "Segundo Candidato")
                .doesNotContain("Jogo Avaliado");
    }

    @Test
    void deveRetornarAsIndicacoesNaOrdemDaIAComAJustificativa() {
        comHistoricoECandidatos();
        quandoIAResponder("""
                {"recomendacoes":[
                  {"jogoId":30,"justificativa":"Segue o combate que você elogiou"},
                  {"jogoId":20,"justificativa":"Mesmo gênero"}
                ]}""");

        RecomendacaoResponseDTO resposta = service.recomendar(USUARIO, 5);

        assertThat(resposta.recomendacoes())
                .extracting(item -> item.jogo().id(), RecomendacaoResponseDTO.Item::justificativa)
                .containsExactly(
                        tuple(30L, "Segue o combate que você elogiou"),
                        tuple(20L, "Mesmo gênero"));
    }

    @Test
    void deveAceitarJsonEnvolvidoEmMarkdown() {
        comHistoricoECandidatos();
        quandoIAResponder("```json\n{\"recomendacoes\":[{\"jogoId\":20,\"justificativa\":\"x\"}]}\n```");

        assertThat(service.recomendar(USUARIO, 5).recomendacoes()).hasSize(1);
    }

    @Test
    void deveDescartarIdsForaDosCandidatosERepetidos() {
        comHistoricoECandidatos();
        quandoIAResponder("""
                {"recomendacoes":[
                  null,
                  {"jogoId":999,"justificativa":"inventado"},
                  {"jogoId":10,"justificativa":"já avaliado"},
                  {"justificativa":"sem id"},
                  {"jogoId":20,"justificativa":"primeira"},
                  {"jogoId":20,"justificativa":"repetida"}
                ]}""");

        RecomendacaoResponseDTO resposta = service.recomendar(USUARIO, 5);

        assertThat(resposta.recomendacoes()).singleElement()
                .satisfies(item -> {
                    assertThat(item.jogo().id()).isEqualTo(20L);
                    assertThat(item.justificativa()).isEqualTo("primeira");
                });
    }

    @Test
    void deveRespeitarAQuantidadePedida() {
        comHistoricoECandidatos();
        quandoIAResponder("{\"recomendacoes\":[{\"jogoId\":20},{\"jogoId\":30}]}");

        assertThat(service.recomendar(USUARIO, 1).recomendacoes()).hasSize(1);
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1, 11})
    void deveRecusarQuantidadeForaDoIntervalo(int quantidade) {
        assertThatThrownBy(() -> service.recomendar(USUARIO, quantidade))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST));

        verifyNoInteractions(avaliacaoRepository, assistant);
    }

    @Test
    void deveRetornar422SemChamarAIAQuandoNaoHaAvaliacoes() {
        when(avaliacaoRepository.findHistoricoByUsuarioIdOrderByDataAvaliacaoDesc(USUARIO)).thenReturn(List.of());

        assertThatThrownBy(() -> service.recomendar(USUARIO, 5))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT));

        verifyNoInteractions(assistant);
    }

    @Test
    void deveRetornarListaVaziaSemChamarAIAQuandoNaoHaCandidatos() {
        when(avaliacaoRepository.findHistoricoByUsuarioIdOrderByDataAvaliacaoDesc(USUARIO))
                .thenReturn(List.of(avaliacao));
        when(jogoRepository.findNaoAvaliadosPor(USUARIO)).thenReturn(List.of());

        assertThat(service.recomendar(USUARIO, 5).recomendacoes()).isEmpty();

        verifyNoInteractions(assistant);
    }

    @Test
    void deveRetornar503QuandoAChamadaAIAFalha() {
        comHistoricoECandidatos();
        when(assistant.recomendarJogos(anyString(), anyString(), anyInt()))
                .thenThrow(new RuntimeException("429 Too Many Requests"));

        esperarIAIndisponivel();
    }

    @ParameterizedTest
    @ValueSource(strings = {"Desculpe, não consigo ajudar.", "{quebrado", "{\"recomendacoes\": }", "{\"outro\":1}", ""})
    void deveRetornar503QuandoARespostaDaIAForIlegivel(String resposta) {
        comHistoricoECandidatos();
        quandoIAResponder(resposta);

        esperarIAIndisponivel();
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private void comHistoricoECandidatos() {
        when(avaliacaoRepository.findHistoricoByUsuarioIdOrderByDataAvaliacaoDesc(USUARIO))
                .thenReturn(List.of(avaliacao));
        when(jogoRepository.findNaoAvaliadosPor(USUARIO)).thenReturn(List.of(primeiro, segundo));
    }

    private void quandoIAResponder(String resposta) {
        when(assistant.recomendarJogos(anyString(), anyString(), anyInt())).thenReturn(resposta);
    }

    private void esperarIAIndisponivel() {
        assertThatThrownBy(() -> service.recomendar(USUARIO, 5))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE));
    }

    private static Jogo jogo(Long id, String titulo) {
        Desenvolvedora desenvolvedora = new Desenvolvedora();
        desenvolvedora.setId(1L);
        desenvolvedora.setNome("Estúdio");

        Jogo jogo = new Jogo();
        jogo.setId(id);
        jogo.setTitulo(titulo);
        jogo.setPreco(BigDecimal.TEN);
        jogo.setDesenvolvedora(desenvolvedora);
        return jogo;
    }
}
