/*!
 * Icons from Google Material Symbols / Material Icons
 * Copyright Google LLC. Licensed under the Apache License 2.0
 * https://apache.org
 */

"use strict";
(async () => {
    const SVGs = {
        fullscreen: `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 24 24" height="24px" width="24px" fill="currentColor"><path d="M3,21V16H5v3H8v2H3Zm13,0V19h3V16h2v5H16ZM3,8V3H8V5H5V8H3ZM19,8V5H16V3h5V8H19Z"/></svg>`,
        exitFullscreen: `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 24 24" height="24px" width="24px" fill="currentColor"><path d="M6,21V18H3V16H8v5H6Zm10,0V16h5v2H18v3H16ZM3,8V6H6V3H8V8H3ZM16,8V3h2V6h3V8H16Z"/></svg>`
    };

    const clipboard = new ClipboardWrapper();
    clipboard.onTextChangeCallback = t => {
        console.log("New Clipboard Content " + t);
        ws.setClipboardText(t);
    };

    ws.connect();

    ws.onClipboardContents(t => {
        console.log("Updated clipboard from server " + t);
        if (window.clipboard) clipboard.setText(t);
    });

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
        document.querySelector(".disconnected").style.display = "none";

        console.log("WS Connected");
    });

    ws.onDisconnect(() => {
        console.log("Disconnected");
        document.querySelector(".disconnected").style.display = "flex";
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

        setTimeout(() => {
            if (ws.getCapabilities().includes("clipboard")) {
                clipboard.request();
                window.clipboard = clipboard;

                clipboard._startPolling();
            }
        }, 500);
    });

    window.addEventListener("mouseup", e => {
        ws.mouseUp(mbToName(e.which));
        e.preventDefault();
    });

    window.addEventListener("keydown", e => {
        if (ws.getCapabilities().includes("clipboard")) {
            if (e.key === "c" && e.ctrlKey) {e
                console.log("Copying from server clipboard");
                ws.getClipboardContents();
            }
        }
    }, { capture: true });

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

    window.addEventListener("wheel", e => {
        ws.scroll(Math.trunc(e.deltaY / 100));
    });

    window.addEventListener("contextmenu", e => {
        e.preventDefault();
    });

    window.addEventListener("blur", () => {
        ws.releaseAll();
    });

    const fullscreenBtn = document.querySelector(".fullscreen");
    fullscreenBtn.addEventListener("click", () => {
        if (!document.fullscreenElement) {
            fullscreenBtn.innerHTML = SVGs.exitFullscreen;
            document.documentElement.requestFullscreen().catch((err) => {
                console.error(`Error enabling fullscreen: ${err.message}`);
                fullscreenBtn.innerHTML = SVGs.fullscreen;
            });
        } else {
            document.exitFullscreen();
            fullscreenBtn.innerHTML = SVGs.fullscreen;
        }
    });
})();

function hideToolbar() {
    document.getElementById("toolbar").style.display = "none";
    document.getElementById("stream").classList.add("full");
}

function redirectLogin() {
    location.href = "/login";
}