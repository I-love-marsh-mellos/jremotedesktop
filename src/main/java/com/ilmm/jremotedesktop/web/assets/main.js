"use strict";
(async () => {
    ws.connect();

    let hostname;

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

        document.querySelector(".title").textContent = hostname;
    });

    hostname = await (await fetch("/api/hostname")).text();
    if (document.querySelector(".title")) {
        document.querySelector(".title").textContent = hostname;
    }

    window.addEventListener("keydown", e => {
        e.preventDefault();
    });

    window.addEventListener("keyup", e => {
        e.preventDefault();
    });

    window.addEventListener("mousedown", e => {
        console.log(e);
        e.preventDefault();
    });

    window.addEventListener("mouseup", e => {
        console.log(e);
        e.preventDefault();
    });

    window.addEventListener("contextmenu", e => {
        e.preventDefault();
    });
})();