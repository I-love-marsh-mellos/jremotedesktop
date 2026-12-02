package com.ilmm.jremotedesktop;

import com.sun.net.httpserver.*;

import java.io.*;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;

public class WebSocketServer {
    private final InetSocketAddress inet;
    private ServerSocket serverSocket;
    private WebSocketListener listener = null;

    private static final Map<Integer, String> REASONS = new HashMap<>();

    static {
        REASONS.put(200, "OK");
        REASONS.put(201, "Created");
        REASONS.put(202, "Accepted");
        REASONS.put(204, "No Content");
        REASONS.put(206, "Partial Content");
        REASONS.put(301, "Moved Permanently");
        REASONS.put(302, "Found");
        REASONS.put(304, "Not Modified");
        REASONS.put(400, "Bad Request");
        REASONS.put(401, "Unauthorized");
        REASONS.put(403, "Forbidden");
        REASONS.put(404, "Not Found");
        REASONS.put(405, "Method Not Allowed");
        REASONS.put(412, "Precondition Failed");
        REASONS.put(413, "Content Too Large");
        REASONS.put(415, "Unsupported Media Type");
        REASONS.put(418, "I'm a teapot");
        REASONS.put(500, "Internal Server Error");
        REASONS.put(501, "Not Implemented");
        REASONS.put(503, "Service Unavailable");
        REASONS.put(505, "HTTP Version Not Supported");
    }

    private HttpHandler handler;


    public WebSocketServer(InetSocketAddress inet) {
        this.inet = inet;
    }

    public void setListener(WebSocketListener listener) {
        this.listener = listener;
    }

    public void start() throws IOException {
        serverSocket = new ServerSocket(inet.getPort(), 0, inet.getAddress());

        Thread thread = new Thread(() -> {
            try {
                while (true) {
                    Socket socket = serverSocket.accept();
                    new Thread(new WebSocketConnection(socket)).start();
                }
            } catch (IOException ignored) {
            }
        });

        thread.start();
    }


    public class WebSocketConnection implements Runnable {
        private final InputStream in;
        private final OutputStream out;
        private final Socket socket;

        public WebSocketConnection(Socket socket) throws IOException {
            this.socket = socket;
            this.in = socket.getInputStream();
            this.out = socket.getOutputStream();
        }

        private String readMessage() throws IOException {
            int b = in.read();
            if (b == -1) return null;
            b = in.read();
            if (b == -1) return null;
            int payloadLength = b & 0x7F;
            if (payloadLength == 126) {
                payloadLength = (in.read() << 8) | in.read();
            } else if (payloadLength == 127) {
                payloadLength = 0;
            }

            byte[] mask = new byte[4];
            in.read(mask, 0, 4);
            byte[] payload = new byte[payloadLength];
            int read = 0;
            while (read < payloadLength) {
                int r = in.read(payload, read, payloadLength - read);
                if (r == -1) break;
                read += r;
            }
            for (int i = 0; i < payloadLength; i++) {
                payload[i] = (byte) (payload[i] ^ mask[i % 4]);
            }

            return new String(payload, StandardCharsets.UTF_8);
        }

        public void send(String message) {
            try {
                byte[] payload = message.getBytes(StandardCharsets.UTF_8);
                int payloadLength = payload.length;
                ByteArrayOutputStream frame = new ByteArrayOutputStream();
                frame.write(0x81);
                if (payloadLength <= 125) {
                    frame.write(payloadLength);
                } else if (payloadLength <= 65535) {
                    frame.write(126);
                    frame.write((payloadLength >> 8) & 0xFF);
                    frame.write(payloadLength & 0xFF);
                } else {
                    frame.write(127);
                    for (int i = 7; i >= 0; i--) {
                        frame.write((payloadLength >> (8 * i)) & 0xFF);
                    }
                }
                frame.write(payload);
                out.write(frame.toByteArray());
                out.flush();
            } catch (IOException e) {
                if (listener != null) listener.onClose(this);
            }
        }

        @Override
        public void run() {
            boolean isWebSocket = true;

            try {
                Map<String, String> headers = new HashMap<>();

                List<String> list = readHeaderLines(in);
                String key = null;
                String path = null;
                for (String line : list) {
                    if (line.startsWith("Sec-WebSocket-Key:")) {
                        key = line.substring("Sec-WebSocket-Key:".length()).trim();
                    }
                    if (line.startsWith("GET ")) {
                        path = line.substring("GET ".length()).trim();
                        path = path.substring(0, path.lastIndexOf(" HTTP/"));
                    }
                }

                if (key == null) {
                    isWebSocket = false;
                    handle(list, in, socket);
                    return;
                }

                String acceptKey = generateAcceptKey(key);
                String response = """                                                                                                                                                              
                        HTTP/1.1 101 Switching Protocols\r
                        Upgrade: websocket\r
                        Connection: Upgrade\r
                        Sec-WebSocket-Accept:""" + acceptKey + "\r\n\r\n";
                out.write(response.getBytes(StandardCharsets.UTF_8));
                out.flush();

                if (listener != null) listener.onOpen(this, path, headers);

                while (!socket.isClosed()) {
                    String s = readMessage();
                    if (s == null) break;

                    if (listener != null) listener.onMessage(this, s);
                }
            } catch (Exception ignored) {
            } finally {
                if (listener != null && isWebSocket) listener.onClose(this);
                try {
                    socket.close();
                } catch (IOException ignored) {}
            }
        }

        private List<String> readHeaderLines(InputStream in) throws IOException {
            List<String> lines = new ArrayList<>();
            ByteArrayOutputStream lineBuffer = new ByteArrayOutputStream();
            int prev = -1, curr;

            while ((curr = in.read()) != -1) {
                if (prev == '\r' && curr == '\n') {
                    String line = lineBuffer.toString().trim();
                    if (line.isEmpty()) break;
                    lines.add(line);
                    lineBuffer.reset();
                    prev = -1;
                    continue;
                }

                if (prev != -1) lineBuffer.write(prev);
                prev = curr;
            }

            return lines;
        }



        private String generateAcceptKey(String key) throws Exception {
            String concat = key + "258EAFA5-E914-47DA-95CA-C5AB0DC85B11";
            MessageDigest md = MessageDigest.getInstance("SHA-1");
            byte[] hash = md.digest(concat.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(hash);
        }

        private void handle(List<String> lines, InputStream in, Socket socket) {
            try (OutputStream out = socket.getOutputStream()) {
                if (lines.isEmpty()) return;

                String[] requestLine = lines.get(0).split(" ");
                String method = requestLine[0];
                String path = requestLine[1];

                Headers requestHeaders = new Headers();
                for (int i = 1; i < lines.size(); i++) {
                    String headerLine = lines.get(i);
                    int idx = headerLine.indexOf(":");
                    if (idx != -1) {
                        String name = headerLine.substring(0, idx).trim();
                        String value = headerLine.substring(idx + 1).trim();
                        requestHeaders.add(name, value);
                    }
                }

                URI uri;

                try {
                    uri = URI.create(path);
                } catch (Exception e) {
                    out.write("HTTP/1.1 400 Bad Request\r\nContent-Length: 0\r\n\r\n".getBytes());
                    return;
                }

                ByteArrayOutputStream requestBodyBuffer = new ByteArrayOutputStream();
                if ("POST".equalsIgnoreCase(method)) {
                    int contentLength = Integer.parseInt(requestHeaders.getFirst("Content-Length"));
                    String cl = requestHeaders.getFirst("Content-Length");
                    if (cl != null) contentLength = Integer.parseInt(cl);
                    byte[] body = new byte[contentLength];
                    int bytesRead = 0;
                    while (bytesRead < contentLength) {
                        int r = in.read(body, bytesRead, contentLength - bytesRead);
                        if (r == -1)
                            break;
                        bytesRead += r;
                    }
                    requestBodyBuffer.write(body, 0, bytesRead);
                }

                Headers responseHeaders = new Headers();
                ByteArrayOutputStream responseBody = new ByteArrayOutputStream();

                HttpExchange exchange = new HttpExchange() {
                    int responseCode = 200;

                    @Override
                    public Headers getRequestHeaders() {
                        return requestHeaders;
                    }

                    @Override
                    public Headers getResponseHeaders() {
                        return responseHeaders;
                    }

                    @Override
                    public URI getRequestURI() {
                        return uri;
                    }

                    @Override
                    public String getRequestMethod() {
                        return method;
                    }

                    @Override
                    public HttpContext getHttpContext() {
                        return null;
                    }

                    @Override
                    public void close() {
                        try {
                            responseHeaders.add("Content-Length", String.valueOf(responseBody.size()));
                            StringBuilder response = new StringBuilder();
                            response.append("HTTP/1.1 ").append(responseCode).append(" ").append(REASONS.get(responseCode)).append("\r\n");
                            for (Map.Entry<String, List<String>> entry : responseHeaders.entrySet()) {
                                for (String value : entry.getValue()) {
                                    response.append(entry.getKey()).append(": ").append(value).append("\r\n");
                                }
                            }
                            response.append("\r\n");
                            out.write(response.toString().getBytes());
                            responseBody.writeTo(out);
                            out.flush();
                            socket.close();
                        } catch (IOException ignored) {
                        }
                    }

                    @Override
                    public InputStream getRequestBody() {
                        return new ByteArrayInputStream(requestBodyBuffer.toByteArray());
                    }

                    @Override
                    public OutputStream getResponseBody() {
                        return responseBody;
                    }

                    @Override
                    public void sendResponseHeaders(int rCode, long responseLength) {
                        this.responseCode = rCode;
                    }

                    @Override
                    public InetSocketAddress getRemoteAddress() {
                        return (InetSocketAddress) socket.getRemoteSocketAddress();
                    }

                    @Override
                    public int getResponseCode() {
                        return responseCode;
                    }

                    @Override
                    public InetSocketAddress getLocalAddress() {
                        return (InetSocketAddress) socket.getLocalSocketAddress();
                    }

                    @Override
                    public String getProtocol() {
                        return "HTTP/1.1";
                    }

                    @Override
                    public Object getAttribute(String name) {
                        return null;
                    }

                    @Override
                    public void setAttribute(String name, Object value) {
                    }

                    @Override
                    public void setStreams(InputStream i, OutputStream o) {
                    }

                    @Override
                    public HttpPrincipal getPrincipal() {
                        return null;
                    }
                };

                try {
                    if (handler != null) {
                        handler.handle(exchange);
                    } else {
                        exchange.sendResponseHeaders(404, -1);
                        exchange.close();
                    }
                } catch (IOException e) {
                    //                    e.printStackTrace();
                    out.write("HTTP/1.1 500 Internal Server Error\r\nContent-Length: 0\r\n\r\n".getBytes());
                }
                exchange.close();
            } catch (IOException ignored) {

            }
        }


        public void close() {
            try {
                socket.close();
            } catch (IOException ignored) {}
        }
    }

    public void setHttpHandler(HttpHandler handler) {
        this.handler = handler;
    }

    public static void main(String[] args) throws IOException {
        WebSocketServer server = new WebSocketServer(new InetSocketAddress(9001));
        server.start();

        server.setListener(new WebSocketListener() {
            @Override
            public void onOpen(WebSocketConnection webSocketConnection, String path, Map<String, String> headers) {
                System.out.println("Client connected");
                System.out.println(headers);
            }

            @Override
            public void onMessage(WebSocketConnection webSocketConnection, String message) {
                System.out.println("recv msg");
                System.out.println(message);
            }

            @Override
            public void onClose(WebSocketConnection webSocketConnection) {
                System.out.println("Client disconnected");
            }
        });
    }
}