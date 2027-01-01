(() => {
  const cookie = name => document.cookie.split("; ").find(item => item.startsWith(name + "="))?.slice(name.length + 1);
  let sessionId = cookie("ute-session-id");
  if (!sessionId) {
    sessionId = crypto.randomUUID();
    document.cookie = "ute-session-id=" + sessionId + "; Path=/; SameSite=Lax";
  }
  const query = new URLSearchParams(location.search);
  const utm = {};
  for (const key of ["utm_source", "utm_medium", "utm_campaign", "utm_content", "utm_term"]) {
    if (query.has(key)) utm[key] = query.get(key).slice(0, 150);
  }
  const product = location.pathname.match(/^\/products\/(.+)$/);
  const send = (eventType, productId = null) => {
    const refHost = (() => { try { return document.referrer ? new URL(document.referrer).host : ""; } catch { return ""; } })();
    fetch("/api/track", {
      method: "POST",
      credentials: "same-origin",
      keepalive: true,
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        sessionId, eventType, productId, pagePath: location.pathname,
        utm, referrerHost: refHost,
        deviceType: matchMedia("(max-width: 600px)").matches ? "mobile" : "desktop"
      })
    }).catch(() => {});
  };
  send(product ? "product_view" : "page_view");
  document.addEventListener("submit", event => {
    const action = event.target.getAttribute("action") || "";
    const add = action.match(/\/cart\/add\/(\d+)/);
    if (add) send("add_to_cart", Number(add[1]));
    if (action.endsWith("/checkout")) send("begin_checkout");
  }, true);
})();
