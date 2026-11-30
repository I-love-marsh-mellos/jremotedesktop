package com.ilmm.jremotedesktop;

import com.sun.net.httpserver.HttpExchange;

import java.io.IOException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;

public class KeyRequestHandler implements HttpHandlerWithHelpers {
    private final Map<String, Capabilities> keys = new HashMap<>();
    private final SecureRandom SECURE_RANDOM = new SecureRandom();

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        handle(exchange, null);
    }

    @Override
    public void handle(HttpExchange exchange, Capabilities capabilities) throws IOException {
        if (capabilities == null || !capabilities.hasAnything()) {
            exchange.sendResponseHeaders(401, -1);
            exchange.close();
            return;
        }

        byte[] bytes = new byte[32];
        SECURE_RANDOM.nextBytes(bytes);

        String key = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        keys.put(key, capabilities);

        new Thread(() -> {
            try {
                Thread.sleep(60000);
            } catch (InterruptedException e) {
                throw new RuntimeException(e);
            }
            keys.remove(key);
        }).start();

        exchange.sendResponseHeaders(200, key.length());
        exchange.getResponseBody().write(key.getBytes());
        exchange.close();
    }

    public Map<String, Capabilities> validKeys() {
        return keys;
    }
}