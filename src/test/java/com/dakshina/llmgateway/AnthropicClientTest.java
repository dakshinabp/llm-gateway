package com.dakshina.llmgateway;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class AnthropicClientTest {

    private HttpServer server;
    private String baseUrl;

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress(0), 0);
        baseUrl = "http://localhost:" + server.getAddress().getPort();
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    private void respondWith(String json) {
        server.createContext("/v1/messages", exchange -> {
            byte[] body = json.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("content-type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(body);
            }
        });
        server.start();
    }

    @Test
    void readsTheTextBlockEvenWhenAThinkingBlockComesFirst() {
        respondWith("""
                {
                  "content": [
                    {"type": "thinking", "thinking": "some reasoning"},
                    {"type": "text", "text": "ok"}
                  ],
                  "usage": {"input_tokens": 11, "output_tokens": 29}
                }
                """);

        AnthropicClient client = new AnthropicClient("test-key", baseUrl, "test-model");

        CompletionResult result = client.complete("hi");

        assertEquals("ok", result.text());
        assertEquals(11, result.inputTokens());
        assertEquals(29, result.outputTokens());
    }

    @Test
    void failsClearlyWhenThereIsNoTextBlockAtAll() {
        respondWith("""
                {
                  "content": [
                    {"type": "thinking", "thinking": "some reasoning"}
                  ],
                  "usage": {"input_tokens": 11, "output_tokens": 29}
                }
                """);

        AnthropicClient client = new AnthropicClient("test-key", baseUrl, "test-model");

        DownstreamException thrown =
                assertThrows(DownstreamException.class, () -> client.complete("hi"));

        assertEquals(502, thrown.status().value());
    }
}