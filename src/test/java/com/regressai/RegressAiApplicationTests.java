package com.regressai;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;

/**
 * Pure wiring smoke test: does the whole context (JPA/H2, web layer, and
 * the Spring AI ChatClient + tool beans) come up cleanly? Uses a dummy API
 * key so it never needs network access or a real credential.
 */
@SpringBootTest
@TestPropertySource(properties = {
        "spring.ai.openai.api-key=test-key-for-context-load-only"
})
class RegressAiApplicationTests {

    @Test
    void contextLoads() {
    }
}
