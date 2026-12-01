package com.example.trabalho1.ai;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.input.Prompt;
import dev.langchain4j.model.input.PromptTemplate;

/** Preenche o template de {@code resources/prompts} e envia o prompt ao {@link ChatModel}. */
@Component
public class ChatModelRecomendacaoAssistant implements RecomendacaoAIAssistant {

    private static final String TEMPLATE = "prompts/recomendar-jogos.st";

    private final ChatModel chatModel;
    private final PromptTemplate template;

    public ChatModelRecomendacaoAssistant(ChatModel chatModel) {
        this.chatModel = chatModel;
        this.template = PromptTemplate.from(carregar(TEMPLATE));
    }

    @Override
    public String recomendarJogos(String historicoJson, String candidatosJson, int quantidade) {
        Prompt prompt = template.apply(Map.of(
                "quantidade", quantidade,
                "historico", historicoJson,
                "candidatos", candidatosJson));
        return chatModel.chat(prompt.text());
    }

    private static String carregar(String caminho) {
        try {
            // Lido pelo classpath para funcionar também dentro do .jar.
            return new ClassPathResource(caminho).getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException("Não foi possível ler o template " + caminho, e);
        }
    }
}
