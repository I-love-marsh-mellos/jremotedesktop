package com.ilmm.jremotedesktop;

import java.util.Map;

public interface WebSocketListener {
    void onOpen (WebSocketServer.WebSocketConnection webSocketConnection, String path, Map<String, String> headers);
    void onMessage(WebSocketServer.WebSocketConnection webSocketConnection, String message);
    void onClose(WebSocketServer.WebSocketConnection webSocketConnection);

    void onBinary(WebSocketServer.WebSocketConnection webSocketConnection, byte[] message);
}