package com.ilmm.jremotedesktop;

import com.sun.net.httpserver.HttpExchange;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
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
                Rectangle bounds = Main.capture.getBounds();

                BufferedImage image = new BufferedImage(bounds.width, bounds.height, BufferedImage.TYPE_INT_RGB);
                Graphics2D g2d = image.createGraphics();

                g2d.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

                g2d.setColor(Color.BLACK);
                g2d.fillRect(0, 0, bounds.width, bounds.height);
                g2d.setColor(Color.GRAY);
                g2d.drawRect(1, 1, bounds.width - 2, bounds.height - 2);

                String message = "No display permission";
                int maxWidth = (int) (bounds.width * 0.9);
                int maxHeight = (int) (bounds.height * 0.9);
                
                int fontSize = 100;
                Font font = new Font("SansSerif", Font.BOLD, fontSize);
                FontMetrics metrics = g2d.getFontMetrics(font);

                while ((metrics.stringWidth(message) > maxWidth || metrics.getHeight() > maxHeight) && fontSize > 6) {
                    fontSize--;
                    font = font.deriveFont((float) fontSize);
                    metrics = g2d.getFontMetrics(font);
                }

                int x = (bounds.width - metrics.stringWidth(message)) / 2;
                int y = ((bounds.height - metrics.getHeight()) / 2) + metrics.getAscent();

                g2d.setFont(font);
                g2d.setColor(Color.WHITE);
                g2d.drawString(message, x, y);

                g2d.dispose();

                ByteArrayOutputStream baos = new ByteArrayOutputStream();
                ImageIO.write(image, "jpg", baos);
                byte[] imageBytes = baos.toByteArray();

                exchange.getResponseHeaders().set("Content-Type", "image/jpeg");
                exchange.sendResponseHeaders(200, imageBytes.length);

                try (OutputStream os = exchange.getResponseBody()) {
                    os.write(imageBytes);
                }

                baos.reset();
                exchange.close();
                return;
            }

            handleVideoStream(exchange);
        } catch (Throwable o) {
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

        try (exchange) {
            // Block this thread from exiting so the connection stays alive
            latch.await();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            Main.capture.removeListener(listener);
        }
    }
}