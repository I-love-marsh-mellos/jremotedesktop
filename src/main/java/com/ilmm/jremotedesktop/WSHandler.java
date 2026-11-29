package com.ilmm.jremotedesktop;

import com.ilmm.jremotedesktop.auth.AuthProvider;
import com.ilmm.jremotedesktop.auth.AuthRegistry;
import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpContext;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpPrincipal;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URI;
import java.util.HashMap;
import java.util.Map;

public class WSHandler implements WebSocketListener {
    private final AuthRegistry registry;
    private final HashMap<WebSocketServer.WebSocketConnection, Capabilities> sessions = new HashMap<>();

    public WSHandler(AuthRegistry registry) {
        this.registry = registry;
    }

    @Override
    public void onOpen(WebSocketServer.WebSocketConnection conn, Map<String, String> headers) {
//        Map<String, String> cookies = Utils.parseClientCookies(headers.get("Cookie"));
        conn.send("connected");
        try {

            int caps = 0;
            HttpExchange exchange = new HttpExchange() {
                @Override
                public Headers getRequestHeaders() {
                    Headers h = new Headers();
                    for (Map.Entry<String, String> entry : headers.entrySet()) {
                        h.set(entry.getKey(), entry.getKey());
                    }

                    return h;
                }

                @Override
                public Headers getResponseHeaders() {
                    return new Headers();
                }

                @Override
                public URI getRequestURI() {
                    return URI.create("/");
                }

                @Override
                public String getRequestMethod() {
                    return "GET";
                }

                @Override
                public HttpContext getHttpContext() {
                    return null;
                }

                @Override
                public void close() {

                }

                @Override
                public InputStream getRequestBody() {
                    return InputStream.nullInputStream();
                }

                @Override
                public OutputStream getResponseBody() {
                    return OutputStream.nullOutputStream();
                }

                @Override
                public void sendResponseHeaders(int i, long l) throws IOException {

                }

                @Override
                public InetSocketAddress getRemoteAddress() {
                    return null;
                }

                @Override
                public int getResponseCode() {
                    return 0;
                }

                @Override
                public InetSocketAddress getLocalAddress() {
                    return null;
                }

                @Override
                public String getProtocol() {
                    return null;
                }

                @Override
                public Object getAttribute(String s) {
                    return null;
                }

                @Override
                public void setAttribute(String s, Object o) {

                }

                @Override
                public void setStreams(InputStream inputStream, OutputStream outputStream) {

                }

                @Override
                public HttpPrincipal getPrincipal() {
                    return null;
                }
            };

            conn.send("checking");
            for (AuthProvider provider : registry.getProviders()) {
                Capabilities login = provider.isValidSession(new LoginHttpExchange(exchange, null));
                if (login == null) continue;
                if (login.hasKeyboardInput()) caps |= Capabilities.KEYBOARD_INPUT;
                if (login.hasMouseInput()) caps |= Capabilities.MOUSE_INPUT;
            }

            Capabilities capabilities = new Capabilities(caps);

            if (capabilities.hasKeyboardInput() || capabilities.hasMouseInput()) {
                sessions.put(conn, capabilities);
                conn.send("authorized " + caps);
                return;
            }
        } catch (Throwable o) {
            System.out.println("WS Auth error");
            o.printStackTrace();
            conn.close();
        }

        conn.send("Unauthorized");
    }

    @Override
    public void onMessage(WebSocketServer.WebSocketConnection conn, String message) {
        Capabilities caps = sessions.get(conn);
        if (caps == null) {
            conn.close();
            return;
        }

        if (caps.hasMouseInput()) {

        }

        if (caps.hasKeyboardInput()) {

        }
    }

    @Override
    public void onClose(WebSocketServer.WebSocketConnection conn) {
        sessions.remove(conn);
    }
}