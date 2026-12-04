"use strict";
window.ws = (() => {
    let ws;
    let connectCb;

    const pressed = [];

    async function connect() {
        console.log("Connecting WS");
        const res = await fetch("/api/key");
        if (!res.ok) {
            window.location.reload();
            throw new Error("ws auth key request error");
        }

        const key = await res.text();

        ws = new WebSocket(`${location.protocol === "https:" ? "wss:" : "ws:"}//${window.location.hostname}:${window.location.port}`);
        ws.onopen = () => {
            ws.send(toSearchParams({
                type: "auth",
                key
            }));

            console.log("WS Connected");
            if (typeof connectCb === "function") connectCb();
        }

        ws.onclose = () => {
            ws.onerror();
        }

        ws.onerror = () => {
            setTimeout(connect, 3000);
        }

        window.wsDebug = ws;
    }

    function send(o) {
        ws.send(toSearchParams(o));
    }

    function keyDown(key) {
        send({
            type: "k-press",
            key
        });
    }

    function keyUp(key) {
        send({
            type: "k-release",
            key
        });
    }

    function mouseDown(key) {
        send({
            type: "m-press",
            key
        });
    }

    function mouseUp(key) {
        send({
            type: "m-release",
            key
        });
    }

    function mouseMove(x, y) {
        send({
            type: "m-move",
            x, y
        });
    }

    function toSearchParams(obj) {
        const params = new URLSearchParams();

        for (const [key, value] of Object.entries(obj)) {
            if (value === undefined || value === null) continue;

            params.append(key, value);
        }
        return params.toString();
    }

    function releaseAll() {

    }

    function onConnect(cb) {
        connectCb = cb;
    }

    return { connect, keyDown, keyUp, mouseDown, mouseUp, mouseMove, releaseAll, onConnect };
})();