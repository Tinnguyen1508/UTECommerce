(() => {
  const scheme = location.protocol === "https:" ? "wss" : "ws";
  let socket;
  let reconnectDelay = 2000;
  let stopped = false;
  const terminator = String.fromCharCode(0);

  const showToast = (item) => {
    const toast = document.createElement("aside");
    toast.className = "realtime-toast";
    toast.setAttribute("role", "status");
    const title = document.createElement("strong");
    title.textContent = item.title || "Thông báo mới";
    const text = document.createElement("span");
    text.textContent = item.body || "";
    toast.append(title, text);
    if (item.targetUrl && typeof item.targetUrl === "string" && item.targetUrl.startsWith("/")) {
      toast.style.cursor = "pointer";
      toast.addEventListener("click", () => { location.href = item.targetUrl; });
    }
    document.body.append(toast);
    setTimeout(() => toast.remove(), 7000);
  };

  const connect = () => {
    if (stopped) return;
    try {
      socket = new WebSocket(scheme + "://" + location.host + "/ws", ["v12.stomp"]);
    } catch {
      return;
    }
    socket.onopen = () => {
      socket.send("CONNECT\naccept-version:1.2\nhost:" + location.hostname + "\nheart-beat:0,0\n\n" + terminator);
      reconnectDelay = 2000;
    };
    socket.onmessage = (event) => {
      const raw = String(event.data || "").replace(/\r\n/g, "\n");
      const split = raw.indexOf("\n\n");
      const command = split < 0 ? raw : raw.slice(0, split);
      const body = split < 0 ? "" : raw.slice(split + 2).replaceAll(terminator, "");
      if (command.startsWith("CONNECTED")) {
        socket.send("SUBSCRIBE\nid:ute-notifications\ndestination:/user/queue/notifications\nack:auto\n\n" + terminator);
      } else if (command.startsWith("MESSAGE")) {
        try {
          showToast(JSON.parse(body));
        } catch {}
      }
    };
    socket.onclose = (event) => {
      if (event.code === 1008 || event.code === 4401 || event.code === 4403) {
        stopped = true;
        return;
      }
      reconnectDelay = Math.min(reconnectDelay * 2, 30000);
      setTimeout(connect, reconnectDelay);
    };
  };

  connect();
})();
