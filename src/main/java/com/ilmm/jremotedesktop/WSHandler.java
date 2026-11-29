package com.ilmm.jremotedesktop;

import com.ilmm.jremotedesktop.auth.AuthRegistry;

import java.util.Map;

public class WSHandler implements WebSocketListener {
    private AuthRegistry registry;

    public WSHandler(AuthRegistry registry) {
        this.registry = registry;
    }

    @Override
    public void onOpen(WebSocketServer.WebSocketConnection conn, Map<String, String> headers) {

    }

    @Override
    public void onMessage(WebSocketServer.WebSocketConnection conn, String message) {

    }

    @Override
    public void onClose(WebSocketServer.WebSocketConnection conn) {

    }
}