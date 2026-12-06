"use strict";
window.ws = (() => {
    let ws;
    let connectCb;
    let disconnectCb;
    let caps = "";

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

            if (typeof connectCb === "function") connectCb();
        };

        ws.onclose = () => {
            ws.onerror();
        };

        ws.onerror = () => {
            setTimeout(connect, 3000);
            if (typeof disconnectCb === "function") disconnectCb();
        };

        ws.onmessage = e => {
            const msg = fromSearchParams(e.data);
            
            if (msg.authenticated === "true") {
                caps = msg.caps;
            }
        };

        window.wsDebug = ws;
    }

    function send(o) {
        ws.send(toSearchParams(o));
    }

    function keyDown(key) {
        if (!caps.includes("keyboard")) return;
        send({
            type: "k-press",
            key
        });
    }

    function keyUp(key) {
        if (!caps.includes("keyboard")) return;
        send({
            type: "k-release",
            key
        });
    }

    function mouseDown(key) {
        if (!caps.includes("mouse")) return;
        send({
            type: "m-press",
            key
        });
    }

    function mouseUp(key) {
        if (!caps.includes("mouse")) return;
        send({
            type: "m-release",
            key
        });
    }

    function mouseMove(x, y) {
        if (!caps.includes("mouse")) return;
        send({
            type: "m-move",
            x, y
        });
    }

    function scroll(delta) {
        if (!caps.includes("mouse")) return;
        send({
            type: "m-scroll",
            delta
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

    function fromSearchParams(params) {
        return Object.fromEntries(new URLSearchParams(params));
    }

    function releaseAll() {

    }

    function onConnect(cb) {
        connectCb = cb;
    }

    function onDisconnect(cb) {
        disconnectCb = cb;
    }

    function getCapabilities() {
        return caps.split(",");
    }

    return { connect, keyDown, keyUp, mouseDown, mouseUp, mouseMove, scroll, releaseAll, onConnect, onDisconnect, getCapabilities };
})();