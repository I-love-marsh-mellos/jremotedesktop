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

    ws.onConnect(() => {
        const img = document.getElementById("stream");
        const streamUrl = img.src;
        console.log("Reconnecting MJPEG");
        img.src = "";
        img.src = `${streamUrl}?t=${Date.now()}`;
    });

    function mbToName(which) {
        if (which === 1) {
            return "primary";
        }

        if (which === 3) {
            return "secondary";
        }

        if (which === 2) {
            return "middle";
        }
    }

    function getRenderedImageBounds(img) {
        const rect = img.getBoundingClientRect();

        // unloaded image
        if (!img.naturalWidth || !img.naturalHeight) {
            return { x: rect.left, y: rect.top, width: 0, height: 0 };
        }

        const naturalRatio = img.naturalWidth / img.naturalHeight;
        const elementRatio = rect.width / rect.height;

        let width, height, offsetX, offsetY;

        if (naturalRatio > elementRatio) {
            // Image is wider than the container (letterboxed top and bottom)
            width = rect.width;
            height = rect.width / naturalRatio;
            offsetX = 0;
            offsetY = (rect.height - height) / 2;
        } else {
            // Image is taller than the container (pillarboxed left and right)
            height = rect.height;
            width = rect.height * naturalRatio;
            offsetX = (rect.width - width) / 2;
            offsetY = 0;
        }

        return {
            x: rect.left + offsetX,     // Viewport X (matches clientX)
            y: rect.top + offsetY,      // Viewport Y (matches clientY)
            width,
            height,
            offsetX,                    // Offset from <img> left edge
            offsetY                     // Offset from <img> top edge
        };
    }


    hostname = await (await fetch("/api/hostname")).text();
    if (document.querySelector(".title")) {
        document.querySelector(".title").textContent = hostname;
    }

    window.addEventListener("keydown", e => {
        ws.keyDown(e.key);
        e.preventDefault();
    });

    window.addEventListener("keyup", e => {
        ws.keyUp(e.key);
        e.preventDefault();
    });

    window.addEventListener("mousedown", e => {
        ws.mouseDown(mbToName(e.which));
        e.preventDefault();
    });

    window.addEventListener("mouseup", e => {
        ws.mouseUp(mbToName(e.which));
        e.preventDefault();
    });

    window.addEventListener("mousemove", e => {
        const img = document.getElementById("stream");
        if (!img || !img.naturalWidth) return;

        const bounds = getRenderedImageBounds(img);

        const relX = e.clientX - bounds.x;
        const relY = e.clientY - bounds.y;

        if (relX < 0 || relX > bounds.width || relY < 0 || relY > bounds.height) {
            return;
        }

        const naturalX = Math.round((relX / bounds.width) * img.naturalWidth);
        const naturalY = Math.round((relY / bounds.height) * img.naturalHeight);

        ws.mouseMove(naturalX, naturalY);
    });

    window.addEventListener("contextmenu", e => {
        e.preventDefault();
    });

    window.addEventListener("blur", () => {
    });
})();