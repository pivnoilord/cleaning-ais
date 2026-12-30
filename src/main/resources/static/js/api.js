(function () {
  "use strict";

  const tools = document.querySelector(".login-tools, .topbar-row");
  if (tools) {
    const toggle = document.createElement("button");
    toggle.type = "button";
    toggle.className = "btn btn-secondary theme";
    function theme(dark) {
      document.documentElement.classList.toggle("dark", dark);
      toggle.textContent = dark ? "☀ Светлая" : "☾ Тёмная";
      toggle.setAttribute("aria-label", "Включить " + (dark ? "светлую" : "тёмную") + " тему");
    }
    theme(document.cookie.split("; ").includes("appearance=dark"));
    let switchingTheme = false;
    toggle.onclick = async () => {
      if (switchingTheme) return;
      const dark = !document.documentElement.classList.contains("dark");
      const applyTheme = () => {
        theme(dark);
        document.cookie = "appearance=" + (dark ? "dark" : "light") + "; Path=/; SameSite=Lax; Max-Age=31536000";
      };
      if (!document.startViewTransition || matchMedia("(prefers-reduced-motion: reduce)").matches) {
        applyTheme();
        return;
      }

      const button = toggle.getBoundingClientRect();
      const x = button.left + button.width / 2;
      const y = button.top + button.height / 2;
      const radius = Math.hypot(Math.max(x, innerWidth - x), Math.max(y, innerHeight - y));
      switchingTheme = true;
      const transition = document.startViewTransition(applyTheme);
      try {
        await transition.ready;
        document.documentElement.animate(
          { clipPath: [`circle(0px at ${x}px ${y}px)`, `circle(${radius}px at ${x}px ${y}px)`] },
          { duration: 480, easing: "ease-in-out", pseudoElement: "::view-transition-new(root)" }
        );
      } catch {
        // A skipped transition still applies the theme.
      } finally {
        await transition.finished.catch(() => {});
        switchingTheme = false;
      }
    };
    tools.append(toggle);
  }
  document.getElementById("reveal")?.addEventListener("change", function () {
    document.getElementById("password").type = this.checked ? "text" : "password";
  });

  function getCookie(name) {
    var prefix = name + "=";
    var parts = document.cookie ? document.cookie.split(";") : [];
    for (var i = 0; i < parts.length; i++) {
      var part = parts[i].trim();
      if (part.indexOf(prefix) === 0) {
        return decodeURIComponent(part.substring(prefix.length));
      }
    }
    return null;
  }

  function isSameOrigin(url) {
    try {
      var resolved = new URL(url, window.location.origin);
      return resolved.origin === window.location.origin;
    } catch (e) {
      return false;
    }
  }

  function isMutating(method) {
    var m = (method || "GET").toUpperCase();
    return m === "POST" || m === "PUT" || m === "PATCH" || m === "DELETE";
  }

  async function refreshCsrf() {
    var response = await fetch("/api/auth/csrf?ts=" + Date.now(), {
      method: "GET",
      credentials: "same-origin",
      cache: "no-store",
      headers: {
        "Accept": "application/json"
      }
    });
    if (!response.ok) {
      throw new Error("Не удалось получить CSRF-токен");
    }
    return true;
  }

  async function apiFetch(url, options) {
    var opts = options || {};
    var method = (opts.method || "GET").toUpperCase();
    var headers = new Headers(opts.headers || {});

    if (!headers.has("Accept")) {
      headers.set("Accept", "application/json");
    }

    if (isMutating(method) && isSameOrigin(url)) {
      var xsrf = getCookie("XSRF-TOKEN");
      if (xsrf) {
        headers.set("X-XSRF-TOKEN", xsrf);
      }
    }

    var response = await fetch(url, {
      method: method,
      credentials: "same-origin",
      cache: opts.cache || "no-store",
      headers: headers,
      body: opts.body,
      redirect: opts.redirect || "follow"
    });

    if (response.status === 401) {
      var path = window.location.pathname;
      var onProtectedPage = path === "/manager" || path === "/manager.html" ||
        path === "/cleaner" || path === "/cleaner.html";
      if (onProtectedPage) {
        window.location.replace("/login");
        return response;
      }
    }

    return response;
  }

  async function readJsonSafe(response) {
    var text = await response.text();
    if (!text) {
      return null;
    }
    try {
      return JSON.parse(text);
    } catch (e) {
      return null;
    }
  }

  function formatMoney(value) {
    if (value === null || value === undefined || value === "") {
      return "—";
    }
    var num = Number(value);
    if (!Number.isFinite(num)) {
      return String(value);
    }
    return num.toLocaleString("ru-RU", {
      minimumFractionDigits: 2,
      maximumFractionDigits: 2
    });
  }

  function escapeHtml(value) {
    return String(value)
      .replace(/&/g, "&amp;")
      .replace(/</g, "&lt;")
      .replace(/>/g, "&gt;")
      .replace(/"/g, "&quot;")
      .replace(/'/g, "&#39;");
  }

  window.AppApi = {
    apiFetch: apiFetch,
    refreshCsrf: refreshCsrf,
    readJsonSafe: readJsonSafe,
    formatMoney: formatMoney,
    escapeHtml: escapeHtml
  };
})();
