(() => {
  const scheme = location.protocol === "https:" ? "wss" : "ws";
  let socket;
  let reconnectDelay = 2000;
  const terminator = String.fromCharCode(0);
  const connect = () => {
    socket = new WebSocket(scheme + "://" + location.host + "/ws", ["v12.stomp"]);
    socket.onopen = () => {
      socket.send("CONNECT\\naccept-version:1.2\\nheart-beat:0,0\\n\\n" + terminator);
      reconnectDelay = 2000;
    };
    socket.onmessage = event => {
      const raw = String(event.data);
      const split = raw.indexOf("\\n\\n");
      const command = split < 0 ? raw : raw.slice(0, split);
      const body = split < 0 ? "" : raw.slice(split + 2).replaceAll(terminator, "");
      if (command.startsWith("CONNECTED")) {
        socket.send("SUBSCRIBE\\nid:ute-notifications\\ndestination:/user/queue/notifications\\nack:auto\\n\\n" + terminator);
      } else if (command.startsWith("MESSAGE")) {
        try {
          const item = JSON.parse(body);
          const toast = document.createElement("aside");
          toast.className = "realtime-toast";
          const title = document.createElement("strong");
          title.textContent = item.title || "Thông báo mới";
          const text = document.createElement("span");
          text.textContent = item.body || "";
          toast.append(title, text);
          document.body.append(toast);
          setTimeout(() => toast.remove(), 7000);
        } catch {}
      }
    };
    socket.onclose = () => setTimeout(connect, reconnectDelay);
  };
  connect();
})();
