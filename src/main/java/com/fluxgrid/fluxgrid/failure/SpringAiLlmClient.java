package com.fluxgrid.fluxgrid.failure;

import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.converter.BeanOutputConverter;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

@Component
public class SpringAiLlmClient implements LlmClient {

    private final ObjectProvider<ChatModel> chatModelProvider;
    private final BeanOutputConverter<LlmVerdict> converter = new BeanOutputConverter<>(LlmVerdict.class);

    public SpringAiLlmClient(ObjectProvider<ChatModel> chatModelProvider) {
        this.chatModelProvider = chatModelProvider;
    }

    @Override
    public LlmVerdict complete(String instructions) {
        ChatModel chatModel = chatModelProvider.getIfAvailable();
        if (chatModel == null) {
            throw new IllegalStateException("No LLM is configured (spring.ai.model.chat=none)");
        }
        Prompt prompt = new Prompt(instructions + "\n\n" + converter.getFormat());
        String text = chatModel.call(prompt).getResult().getOutput().getText();
        return converter.convert(text);
    }
}