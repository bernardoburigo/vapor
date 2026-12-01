package com.example.trabalho1.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import dev.langchain4j.model.chat.ChatModel;

@ExtendWith(MockitoExtension.class)
class ChatModelRecomendacaoAssistantTest {

    @Mock
    private ChatModel chatModel;

    @Test
    void deveEnviarOTemplatePreenchidoEDevolverARespostaDoModelo() {
        when(chatModel.chat(anyString())).thenReturn("resposta do modelo");
        // Cifrão e barra invertida não podem ser interpretados na substituição das variáveis.
        String historico = "[{\"nota\":1,\"comentario\":\"caro demais: R$ 300 \\\\o/\"}]";
        String candidatos = "[{\"jogoId\":7,\"titulo\":\"Candidato\"}]";

        String resposta = new ChatModelRecomendacaoAssistant(chatModel)
                .recomendarJogos(historico, candidatos, 3);

        ArgumentCaptor<String> prompt = ArgumentCaptor.forClass(String.class);
        verify(chatModel).chat(prompt.capture());

        assertThat(resposta).isEqualTo("resposta do modelo");
        assertThat(prompt.getValue())
                .contains("até 3 jogos", historico, candidatos, "{\"recomendacoes\":[")
                .doesNotContain("{{");
    }
}
