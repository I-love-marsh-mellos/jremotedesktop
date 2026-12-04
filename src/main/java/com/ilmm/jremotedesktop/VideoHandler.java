package com.ilmm.jremotedesktop;

import com.sun.net.httpserver.HttpExchange;

import java.io.IOException;
import java.io.OutputStream;
import java.util.concurrent.CountDownLatch;

public class VideoHandler implements HttpHandlerWithHelpers {
    @Override
    public void handle(HttpExchange exchange, Capabilities capabilities) throws IOException {
        try {
            if (capabilities == null) {
                exchange.sendResponseHeaders(401, -1);
                exchange.close();
                return;
            }

            if (!capabilities.hasViewDisplay()) {
                Utils.jsonResponse(401, exchange, "{\"message\":\"This user is not allowed to view display\"}");
                return;
            }

            handleVideoStream(exchange);
        } catch (Throwable o) {
            o.printStackTrace();
            exchange.sendResponseHeaders(500, -1);
            exchange.close();
        }
    }

    private static void handleVideoStream(HttpExchange exchange) throws IOException {
        exchange.getResponseHeaders().set("Content-Type", "multipart/x-mixed-replace; boundary=--frame");
        exchange.sendResponseHeaders(200, 0);

        OutputStream outputStream = exchange.getResponseBody();
        CountDownLatch latch = new CountDownLatch(1);

        FrameCaptureListener listener = new FrameCaptureListener() {
            @Override
            public void framePacket(byte[] jpegFrame) {
                try {
                    outputStream.write(jpegFrame);
                    outputStream.flush(); // Ensure data is pushed immediately
                } catch (IOException e) {
                    Main.capture.removeListener(this);
                    latch.countDown(); // Unblock the handler thread
                }
            }
        };

        Main.capture.addListener(listener);

        try {
            // Block this thread from exiting so the connection stays alive
            latch.await();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            Main.capture.removeListener(listener);
            exchange.close();
        }
    }
}