"use strict";
(async () => {
    ws.connect();

    window.addEventListener("DOMContentLoaded", () => {
        const img = document.getElementById("stream");
        const streamUrl = img.src;

        async function monitorStream() {
            while (true) {
                try {
                    // Rejects if the image source is broken or fails to decode
                    await img.decode();
                } catch (err) {
                    console.warn("Reconnecting MJPEG");
                    img.src = "";
                    img.src = `${streamUrl}?t=${Date.now()}`;
                }
                await new Promise((resolve) => setTimeout(resolve, 3000));
            }
        }

        monitorStream();
    });
})();