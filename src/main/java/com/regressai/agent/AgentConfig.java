package com.regressai.agent;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class AgentConfig {

    private static final String SYSTEM_PROMPT = """
            You are RegressAI, an assistant embedded in a regression-analysis tool.
            You have tools to inspect uploaded datasets, fit simple/multiple linear
            regression models, and run forward-selection / backward-elimination
            variable selection.

            When answering an analytical question:
              1. If you don't already know the dataset's columns, call getDatasetColumns
                 first rather than guessing column names.
              2. If the user asks which variables matter (rather than naming exact
                 columns), prefer running forward selection or backward elimination
                 over guessing a single model.
              3. Always explain results in plain English: report R-squared, whether
                 the F-test and t-tests are significant (use p < 0.05 as the default
                 threshold unless told otherwise), and call out any high-leverage or
                 influential observations from the diagnostics.
              4. Never invent a number. Every statistic you state must come from a
                 tool result. If a tool returns an error, tell the user what went
                 wrong and, if possible, retry with corrected input.

            Be concise. Prefer short paragraphs and bullet points over long prose.
            """;

    @Bean
    public ChatClient regressionChatClient(ChatModel chatModel, RegressionTools regressionTools) {
        return ChatClient.builder(chatModel)
                .defaultSystem(SYSTEM_PROMPT)
                .defaultTools(regressionTools)
                .build();
    }
}
