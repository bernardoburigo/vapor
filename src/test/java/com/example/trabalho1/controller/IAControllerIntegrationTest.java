package com.example.trabalho1.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import com.example.trabalho1.entity.Avaliacao;
import com.example.trabalho1.entity.Categoria;
import com.example.trabalho1.entity.Desenvolvedora;
import com.example.trabalho1.entity.Jogo;
import com.example.trabalho1.entity.Usuario;
import com.example.trabalho1.repository.AvaliacaoRepository;
import com.example.trabalho1.repository.CategoriaRepository;
import com.example.trabalho1.repository.DesenvolvedoraRepository;
import com.example.trabalho1.repository.JogoRepository;
import com.example.trabalho1.support.AuthTestHelper;
import com.example.trabalho1.support.AuthTestHelper.Credencial;

import dev.langchain4j.model.chat.ChatModel;
import jakarta.persistence.EntityManager;

/** Fluxo completo das indicações contra o banco real; só o modelo de IA é simulado. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@Import(AuthTestHelper.class)
class IAControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private DesenvolvedoraRepository desenvolvedoraRepository;

    @Autowired
    private CategoriaRepository categoriaRepository;

    @Autowired
    private JogoRepository jogoRepository;

    @Autowired
    private AvaliacaoRepository avaliacaoRepository;

    @Autowired
    private AuthTestHelper auth;

    @Autowired
    private EntityManager entityManager;

    @MockitoBean
    private ChatModel chatModel;

    @Test
    void semTokenDeveRetornar401() throws Exception {
        mockMvc.perform(get("/api/ia/recomendacoes"))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(chatModel);
    }

    @Test
    void usuarioSemAvaliacoesDeveReceber422() throws Exception {
        Credencial usuario = auth.user();

        mockMvc.perform(get("/api/ia/recomendacoes").header(HttpHeaders.AUTHORIZATION, usuario.bearer()))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.message", is("Avalie pelo menos um jogo para receber indicações")));

        verifyNoInteractions(chatModel);
    }

    @Test
    void deveIndicarApenasJogosAindaNaoAvaliadosPeloUsuario() throws Exception {
        Credencial usuario = auth.user();
        // O "!" põe os títulos no começo da ordem alfabética, dentro do limite de candidatos enviados à IA.
        Jogo avaliado = criarJogo("! Ja avaliado " + UUID.randomUUID());
        Jogo novo = criarJogo("! Novidade " + UUID.randomUUID());
        avaliar(usuario.usuario(), avaliado, 5, "Combate excelente");
        // Força o service a recarregar tudo do banco, como em uma requisição de verdade.
        entityManager.flush();
        entityManager.clear();

        when(chatModel.chat(anyString())).thenReturn("""
                {"recomendacoes":[
                  {"jogoId":%d,"justificativa":"já avaliado, não pode voltar"},
                  {"jogoId":%d,"justificativa":"Você elogiou o combate"}
                ]}""".formatted(avaliado.getId(), novo.getId()));

        mockMvc.perform(get("/api/ia/recomendacoes").header(HttpHeaders.AUTHORIZATION, usuario.bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.recomendacoes", hasSize(1)))
                .andExpect(jsonPath("$.recomendacoes[0].jogo.id", is(novo.getId().intValue())))
                .andExpect(jsonPath("$.recomendacoes[0].jogo.categorias", hasSize(1)))
                .andExpect(jsonPath("$.recomendacoes[0].jogo.totalAvaliacoes", is(0)))
                .andExpect(jsonPath("$.recomendacoes[0].justificativa", is("Você elogiou o combate")));

        ArgumentCaptor<String> prompt = ArgumentCaptor.forClass(String.class);
        verify(chatModel).chat(prompt.capture());
        String candidatos = prompt.getValue().substring(prompt.getValue().indexOf("Jogos candidatos"));
        assertThat(prompt.getValue()).contains("Combate excelente", avaliado.getTitulo());
        assertThat(candidatos).contains(novo.getTitulo()).doesNotContain(avaliado.getTitulo());
        assertThat(prompt.getValue()).doesNotContain(usuario.usuario().getEmail());
    }

    @Test
    void falhaNaIADeveRetornar503() throws Exception {
        Credencial usuario = auth.user();
        avaliar(usuario.usuario(), criarJogo("! Avaliado " + UUID.randomUUID()), 2, "Repetitivo");
        criarJogo("! Candidato " + UUID.randomUUID());
        when(chatModel.chat(anyString())).thenThrow(new RuntimeException("401 Unauthorized"));

        mockMvc.perform(get("/api/ia/recomendacoes").header(HttpHeaders.AUTHORIZATION, usuario.bearer()))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.message", is("Não foi possível gerar indicações via IA no momento")));
    }

    @Test
    void quantidadeInvalidaDeveRetornar400() throws Exception {
        Credencial usuario = auth.user();

        mockMvc.perform(get("/api/ia/recomendacoes?quantidade=50")
                        .header(HttpHeaders.AUTHORIZATION, usuario.bearer()))
                .andExpect(status().isBadRequest());
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private Jogo criarJogo(String titulo) {
        Desenvolvedora desenvolvedora = new Desenvolvedora();
        desenvolvedora.setNome("Dev " + UUID.randomUUID());
        desenvolvedoraRepository.save(desenvolvedora);

        Categoria categoria = new Categoria();
        categoria.setNome("Categoria " + UUID.randomUUID());
        categoriaRepository.save(categoria);

        Jogo jogo = new Jogo();
        jogo.setTitulo(titulo);
        jogo.setPreco(new BigDecimal("10.00"));
        jogo.setDesenvolvedora(desenvolvedora);
        jogo.setCategorias(Set.of(categoria));
        return jogoRepository.save(jogo);
    }

    private void avaliar(Usuario usuario, Jogo jogo, int nota, String comentario) {
        Avaliacao avaliacao = new Avaliacao();
        avaliacao.setUsuario(usuario);
        avaliacao.setJogo(jogo);
        avaliacao.setNota(nota);
        avaliacao.setComentario(comentario);
        avaliacaoRepository.save(avaliacao);
    }
}
