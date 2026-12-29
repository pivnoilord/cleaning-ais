(function () {
  "use strict";

  var form = document.getElementById("login-form");
  var messageEl = document.getElementById("login-message");
  var submitBtn = document.getElementById("login-submit");

  function showMessage(text, type) {
    messageEl.textContent = text || "";
    messageEl.className = "message " + (type || "message-muted");
  }

  async function redirectByRole() {
    var response = await window.AppApi.apiFetch("/api/me", { method: "GET" });
    if (!response.ok) {
      return false;
    }
    var me = await window.AppApi.readJsonSafe(response);
    if (!me || !me.role) {
      return false;
    }
    if (me.role === "MANAGER") {
      window.location.replace("/manager");
      return true;
    }
    if (me.role === "CLEANER") {
      window.location.replace("/cleaner");
      return true;
    }
    return false;
  }

  async function init() {
    try {
      await window.AppApi.refreshCsrf();
    } catch (e) {
      showMessage("Не удалось подготовить безопасную сессию. Обновите страницу.", "message-error");
    }

    try {
      var redirected = await redirectByRole();
      if (redirected) {
        return;
      }
    } catch (e) {
      // Stay on login page.
    }
  }

  form.addEventListener("submit", async function (event) {
    event.preventDefault();
    showMessage("", "message-muted");
    submitBtn.disabled = true;

    try {
      await window.AppApi.refreshCsrf();

      var formData = new FormData(form);
      var body = new URLSearchParams();
      body.set("username", (formData.get("username") || "").toString().trim());
      body.set("password", (formData.get("password") || "").toString());

      var response = await window.AppApi.apiFetch("/api/auth/login", {
        method: "POST",
        headers: {
          "Content-Type": "application/x-www-form-urlencoded;charset=UTF-8"
        },
        body: body.toString()
      });

      if (response.status === 204) {
        var ok = await redirectByRole();
        if (!ok) {
          showMessage("Вход выполнен, но не удалось определить роль. Обновите страницу.", "message-error");
        }
        return;
      }

      var data = await window.AppApi.readJsonSafe(response);
      var errorText = (data && data.error) ? data.error : "Не удалось выполнить вход.";
      showMessage(errorText, "message-error");
    } catch (e) {
      showMessage("Ошибка сети. Проверьте подключение и попробуйте снова.", "message-error");
    } finally {
      submitBtn.disabled = false;
    }
  });

  init();
})();
