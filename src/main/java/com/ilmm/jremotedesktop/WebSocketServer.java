package com.ilmm.jremotedesktop;

import com.sun.net.httpserver.*;

import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLServerSocketFactory;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;


public class WebSocketServer {
    private final InetSocketAddress inet;
    private final SSLContext ssl;
    private ServerSocket serverSocket;
    private WebSocketListener listener;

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
        this.ssl = null;
    }

    public WebSocketServer(InetSocketAddress inet, SSLContext sslContext) {
        this.inet = inet;
        this.ssl = sslContext;
    }

    public void setListener(WebSocketListener listener) {
        this.listener = listener;
    }

    public void start() throws IOException {
        if (this.ssl != null) {
            SSLServerSocketFactory factory = this.ssl.getServerSocketFactory();
            serverSocket = factory.createServerSocket(inet.getPort(), 0, inet.getAddress());
        } else {
            serverSocket = new ServerSocket(inet.getPort(), 0, inet.getAddress());
        }

        Thread thread = new Thread(() -> {
            try {
                while (true) {
                    Socket socket = serverSocket.accept();
                    new Thread(new WebSocketConnection(socket)).start();
                }
            } catch (IOException ignored) {
            }
        }, "WebSocketServer");

        thread.start();
    }

    public void setHttpHandler(HttpHandler handler) {
        this.handler = handler;
    }

    public void stop() {
        if (serverSocket != null) {
            try {
                serverSocket.close();
                serverSocket = null;
            } catch (IOException ignored) {}
        }
    }

    public class WebSocketConnection implements Runnable {
        private final Socket socket;
        private InputStream in;
        private OutputStream out;
        public final HashMap<String, String> connectionData = new HashMap<>();
        public WebSocketConnection(Socket socket) {
            this.socket = socket;

            try {
                this.in = socket.getInputStream();
                this.out = socket.getOutputStream();
            } catch (IOException e) {
//                e.printStackTrace();

                if (listener != null) {
                    listener.onClose(this);
                }
            }
        }

        private static class WebSocketFrame {
            boolean fin;
            int opcode;
            byte[] payload;

            WebSocketFrame(boolean fin, int opcode, byte[] payload) {
                this.fin = fin;
                this.opcode = opcode;
                this.payload = payload;
            }
        }

        private WebSocketFrame readFrame() throws IOException {
            int b1 = in.read();
            if (b1 == -1) return null;

            int b2 = in.read();
            if (b2 == -1) throw new EOFException();

            boolean fin = (b1 & 0x80) != 0;
            int opcode = b1 & 0x0F;

            boolean masked = (b2 & 0x80) != 0;
            int payloadLength = b2 & 0x7F;

            if (payloadLength == 126) {
                int b3 = in.read();
                int b4 = in.read();

                if (b3 == -1 || b4 == -1) {
                    throw new EOFException();
                }

                payloadLength = (b3 << 8) | b4;

            } else if (payloadLength == 127) {
                long len = 0;

                for (int i = 0; i < 8; i++) {
                    int b = in.read();

                    if (b == -1) {
                        throw new EOFException();
                    }

                    len = (len << 8) | (b & 0xFF);
                }

                if (len > Integer.MAX_VALUE) {
                    throw new IOException("Frame too large");
                }

                payloadLength = (int) len;
            }

            byte[] mask = null;

            if (masked) {
                mask = new byte[4];
                readFully(mask);
            }

            byte[] payload = new byte[payloadLength];
            readFully(payload);

            if (masked) {
                for (int i = 0; i < payload.length; i++) {
                    payload[i] ^= mask[i % 4];
                }
            }

            return new WebSocketFrame(fin, opcode, payload);
        }

        private void readFully(byte[] buffer) throws IOException {
            int offset = 0;

            while (offset < buffer.length) {
                int n = in.read(buffer, offset, buffer.length - offset);

                if (n == -1) {
                    throw new EOFException("Unexpected end of WebSocket frame");
                }

                offset += n;
            }
        }

        public void send(String message) {
            try {
                byte[] payload = message.getBytes(StandardCharsets.UTF_8);
                int payloadLength = payload.length;
                ByteArrayOutputStream frame = new ByteArrayOutputStream();
                frame.write(0x81); // FIN + text frame

                if (payloadLength <= 125) {
                    frame.write(payloadLength);
                } else if (payloadLength <= 65535) {
                    frame.write(126);
                    frame.write((payloadLength >> 8) & 0xFF);
                    frame.write(payloadLength & 0xFF);
                } else {
                    frame.write(127);
                    long len = payload.length;
                    for (int i = 7; i >= 0; i--) {
                        frame.write((int) ((len >> (8 * i)) & 0xFF));
                    }
                }

                frame.write(payload);
                out.write(frame.toByteArray());
                out.flush();
            } catch (IOException e) {
                if (listener != null) {
                    listener.onClose(this);
                }
            }
        }

        public void sendBinary(byte[] data) {
            try {
                int payloadLength = data.length;
                ByteArrayOutputStream frame = new ByteArrayOutputStream();

                frame.write(0x82); // FIN + binary opcode

                if (payloadLength <= 125) {
                    frame.write(payloadLength);
                } else if (payloadLength <= 65535) {
                    frame.write(126);
                    frame.write((payloadLength >> 8) & 0xFF);
                    frame.write(payloadLength & 0xFF);
                } else {
                    frame.write(127);
                    for (int i = 7; i >= 0; i--) {
                        frame.write((int) (((long) payloadLength >> (8 * i)) & 0xFF));
                    }
                }

                frame.write(data);
                out.write(frame.toByteArray());
                out.flush();
            } catch (IOException e) {
                if (listener != null) {
                    listener.onClose(this);
                }
            }
        }

        public boolean isConnected() {
            return socket.isConnected();
        }

        public void close() {
            try {
                socket.close();
            } catch (Exception ignored) {
            }
        }


        private String generateAcceptKey(String key) throws Exception {
            String concat = key + "258EAFA5-E914-47DA-95CA-C5AB0DC85B11";
            MessageDigest md = MessageDigest.getInstance("SHA-1");
            byte[] hash = md.digest(concat.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(hash);
        }

        public void run() {
            boolean isWebsocket = true;

            try {
                List<String> list = readHeaderLines(in);
                String key = null;
                String path = null;
                for (String line : list) {
                    String lowercaseLine = line.toLowerCase();
                    if (lowercaseLine.startsWith("sec-websocket-key:")) {
                        key = line.substring("Sec-WebSocket-Key:".length()).trim();
                    }
                    if (lowercaseLine.startsWith("get ")) {
                        String[] parts = line.split(" ");
                        if (parts.length >= 2) {
                            path = parts[1];
                        }
                    }
                }

                if (key == null) {
                    if (handler != null) {
                        isWebsocket = false;
                        handle(list, in, socket);
                    }
                    return;
                }

                String acceptKey = generateAcceptKey(key);
                String response = """
                        HTTP/1.1 101 Switching Protocols\r
                        Upgrade: websocket\r
                        Connection: Upgrade\r
                        Sec-WebSocket-Accept:""" +  acceptKey + "\r\n\r\n";
                out.write(response.getBytes(StandardCharsets.UTF_8));
                out.flush();

                if (listener != null) listener.onOpen(this, path, parseHeaderLines(list));

                ByteArrayOutputStream messageBuffer = null;
                int messageOpcode = -1;

                while (!socket.isClosed()) {
                    WebSocketFrame frame = readFrame();

                    if (frame == null) {
                        break;
                    }

                    switch (frame.opcode) {
                        case 0x0: // continuation
                            if (messageBuffer == null) {
                                throw new IOException("Unexpected continuation frame");
                            }

                            messageBuffer.write(frame.payload);

                            if (frame.fin) {
                                byte[] message = messageBuffer.toByteArray();

                                if (messageOpcode == 0x1) {
                                    listener.onMessage(
                                            this,
                                            new String(message, StandardCharsets.UTF_8)
                                    );
                                } else if (messageOpcode == 0x2) {
                                    listener.onBinary(this, message);
                                }

                                messageBuffer = null;
                                messageOpcode = -1;
                            }
                            break;

                        case 0x1: // text
                        case 0x2: // binary

                            if (messageBuffer != null) {
                                throw new IOException("New message before previous message finished");
                            }

                            if (frame.fin) {
                                if (frame.opcode == 0x1) {
                                    listener.onMessage(
                                            this,
                                            new String(frame.payload, StandardCharsets.UTF_8)
                                    );
                                } else {
                                    listener.onBinary(this, frame.payload);
                                }
                            } else {
                                messageBuffer = new ByteArrayOutputStream();
                                messageBuffer.write(frame.payload);
                                messageOpcode = frame.opcode;
                            }

                            break;

                        case 0x8: // close
                            socket.close();
                            return;

                        case 0x9: // ping
                            sendPong(frame.payload);
                            break;

                        case 0xA: // pong
                            // Ignore
                            break;

                        default:
                            throw new IOException("Unknown WebSocket opcode: " + frame.opcode);
                    }
                }
            } catch (Throwable o) {
//                o.printStackTrace();
            } finally {
                if (isWebsocket) {
                    if (listener != null) listener.onClose(this);
                    try { socket.close(); } catch(IOException ignored) {}
                }
            }
        }

        private synchronized void sendPong(byte[] payload) throws IOException {
            if (payload.length > 125) {
                throw new IOException("Pong payload cannot exceed 125 bytes");
            }

            out.write(0x8A); // FIN + PONG opcode
            out.write(payload.length);
            out.write(payload);
            out.flush();
        }

        public String toString() {
            return connectionData.values().toString();
        }

        public SocketAddress getRemoteAddress() {
            return socket.getRemoteSocketAddress();
        }
    }

    private void handle(List<String> lines, InputStream in, Socket socket) {
        OutputStream out;
        try {
            out = socket.getOutputStream();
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
                String sanitizedPath = path.replace("[", "%5B").replace("]", "%5D");
                uri = URI.create(sanitizedPath);
            } catch (Exception e) {
                String errResponse = "HTTP/1.1 400 Bad Request\r\nContent-Length: 0\r\n\r\n";
                out.write(errResponse.getBytes(StandardCharsets.ISO_8859_1));
                out.flush();
                return;
            }

            ByteArrayOutputStream requestBodyBuffer = new ByteArrayOutputStream();
            if ("POST".equalsIgnoreCase(method)) {
                String cl = requestHeaders.getFirst("Content-Length");
                if (cl != null) {
                    int contentLength = Integer.parseInt(cl);
                    byte[] body = new byte[contentLength];
                    int bytesRead = 0;

                    while (bytesRead < contentLength) {
                        int r = in.read(body, bytesRead, contentLength - bytesRead);
                        if (r == -1) break;
                        bytesRead += r;
                    }
                    requestBodyBuffer.write(body, 0, bytesRead);
                }
            }

            Headers responseHeaders = new Headers();
            final OutputStream finalOut = out;

            HttpExchange exchange = new HttpExchange() {
                int responseCode = 200;
                boolean headersSent = false;

                @Override public Headers getRequestHeaders() { return requestHeaders; }
                @Override public Headers getResponseHeaders() { return responseHeaders; }
                @Override public URI getRequestURI() { return uri; }
                @Override public String getRequestMethod() { return method; }
                @Override public HttpContext getHttpContext() { return null; }

                private void writeHeaders(long responseLength) throws IOException {
                    if (headersSent) return;

                    if (responseLength > 0) {
                        responseHeaders.set("Content-Length", String.valueOf(responseLength));
                    }

                    StringBuilder response = new StringBuilder();
                    response.append("HTTP/1.1 ").append(responseCode).append(" ").append(REASONS.getOrDefault(responseCode, "OK")).append("\r\n");

                    for (Map.Entry<String, List<String>> entry : responseHeaders.entrySet()) {
                        for (String value : entry.getValue()) {
                            response.append(entry.getKey()).append(": ").append(value).append("\r\n");
                        }
                    }
                    response.append("\r\n");

                    finalOut.write(response.toString().getBytes(StandardCharsets.ISO_8859_1));
                    headersSent = true;
                }

                @Override public void close() {
                    try {
                        if (!headersSent) {
                            writeHeaders(0);
                        }
                        finalOut.flush();
                        // Do NOT close the socket here if you want to support Keep-Alive,
                        // or ensure it only closes when the full exchange lifecycle completes.
                    } catch (IOException ignored) {
                    }
                }

                @Override public InputStream getRequestBody() {
                    return new ByteArrayInputStream(requestBodyBuffer.toByteArray());
                }

                @Override public OutputStream getResponseBody() {
                    return finalOut;
                }

                @Override public void sendResponseHeaders(int rCode, long responseLength) throws IOException {
                    this.responseCode = rCode;
                    writeHeaders(responseLength);
                }

                @Override public InetSocketAddress getRemoteAddress() {
                    return (InetSocketAddress) socket.getRemoteSocketAddress();
                }

                @Override public int getResponseCode() {
                    return responseCode;
                }

                @Override public InetSocketAddress getLocalAddress() {
                    return (InetSocketAddress) socket.getLocalSocketAddress();
                }

                @Override public String getProtocol() {
                    return "HTTP/1.1";
                }

                @Override public Object getAttribute(String name) { return null; }
                @Override public void setAttribute(String name, Object value) {}
                @Override public void setStreams(InputStream i, OutputStream o) {}
                @Override public HttpPrincipal getPrincipal() { return null; }
            };

            try {
                handler.handle(exchange);
            } catch (IOException e) {
                String errResponse = "HTTP/1.1 500 Internal Server Error\r\nContent-Length: 0\r\n\r\n";
                out.write(errResponse.getBytes(StandardCharsets.ISO_8859_1));
                out.flush();
                exchange.close();
            }

        } catch (IOException ignored) {
        } finally {
            try {
                if (socket != null && !socket.isClosed()) {
                    socket.close();
                }
            } catch (IOException ignored) {}
        }
    }

    private static List<String> readHeaderLines(InputStream in) throws IOException {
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

    private static Map<String, String> parseHeaderLines(List<String> lines) {
        Map<String, String> headers = new HashMap<>();
        for (String line : lines) {
            if (line.contains(": ")) {
                String[] split = line.split(": ");
                headers.put(split[0], split[1]);
            }
        }
        return headers;
    }
}