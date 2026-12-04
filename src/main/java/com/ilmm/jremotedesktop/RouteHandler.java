package com.ilmm.jremotedesktop;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.IOException;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;

public class RouteHandler implements HttpHandler {
    private final Map<String, HttpHandler> handlers = new HashMap<>();
    private HttpHandler notFound;

    public <H extends HttpHandler> H add(String path, H handler) {
        handlers.putIfAbsent(path, handler);
        return handler;
    }

    public <H extends HttpHandler> H remove(String path, H handler) {
        handlers.remove(path);
        return handler;
    }

    public void setNotFoundHandler(HttpHandler handler) {
        notFound = handler;
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        String path = exchange.getRequestURI().getPath();

        HttpHandler bestMatch = handlers.entrySet().stream()
                .filter(entry -> path.startsWith(entry.getKey()))
                .max(Comparator.comparingInt(entry -> entry.getKey().length()))
                .map(Map.Entry::getValue)
                .orElse(null);

        if (bestMatch != null) {
            bestMatch.handle(exchange);
        } else {
            if (notFound != null) {
                notFound.handle(exchange);
                return;
            }

            // Return 404 Not Found
            exchange.sendResponseHeaders(404, -1);
            exchange.close();
        }
    }
}