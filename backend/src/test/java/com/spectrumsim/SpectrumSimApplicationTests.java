package com.spectrumsim;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

/** Smoke test: the whole Spring context starts and connects to PostgreSQL. */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class SpectrumSimApplicationTests {

    @Test
    void contextLoads() {
    }
}
