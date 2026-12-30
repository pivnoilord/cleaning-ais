(function () {
  "use strict";

  var userNameEl = document.getElementById("user-name");
  var userRoleEl = document.getElementById("user-role");
  var logoutBtn = document.getElementById("logout-btn");
  var currencySwitcherEl = document.getElementById("currency-switcher");
  var rateStatusEl = document.getElementById("rate-status");
  var rateValueEl = document.getElementById("rate-value");
  var rateUpdatedEl = document.getElementById("rate-updated");
  var exampleAmountEl = document.getElementById("example-amount");
  var pageMessageEl = document.getElementById("page-message");

  var currencies = [];
  var selectedCode = "RUB";
  var demoAmountRub = 10000;

  function showMessage(text, type) {
    pageMessageEl.textContent = text || "";
    pageMessageEl.className = "message " + (type || "message-muted");
  }

  function getSelectedCurrency() {
    for (var i = 0; i < currencies.length; i++) {
      if (currencies[i].code === selectedCode) {
        return currencies[i];
      }
    }
    return null;
  }

  function formatDateTime(value) {
    if (!value) {
      return "—";
    }
    var date = new Date(value);
    if (isNaN(date.getTime())) {
      return String(value);
    }
    return date.toLocaleString("ru-RU");
  }

  function renderCurrencySwitcher() {
    currencySwitcherEl.innerHTML = "";
    currencies.forEach(function (currency) {
      var btn = document.createElement("button");
      btn.type = "button";
      btn.className = "currency-btn" + (currency.code === selectedCode ? " active" : "");
      btn.textContent = currency.symbol;
      btn.title = currency.code + " — " + currency.name;
      btn.addEventListener("click", function () {
        selectedCode = currency.code;
        renderAll();
      });
      currencySwitcherEl.appendChild(btn);
    });
  }

  function renderRateInfo() {
    var currency = getSelectedCurrency();
    if (!currency) {
      return;
    }

    if (currency.base) {
      rateStatusEl.textContent = "Базовая валюта";
      rateStatusEl.className = "message message-muted";
      rateValueEl.textContent = "1 RUB = 1 RUB";
      rateUpdatedEl.textContent = "Курс фиксированный";
    } else if (currency.rateSet && currency.currentRubPerUnit != null) {
      rateStatusEl.textContent = "Курс задан";
      rateStatusEl.className = "message message-success";
      rateValueEl.textContent = "1 " + currency.code + " = " + window.AppApi.formatMoney(currency.currentRubPerUnit) + " RUB";
      rateUpdatedEl.textContent = "Обновлён: " + formatDateTime(currency.effectiveAt);
    } else {
      rateStatusEl.textContent = "Курс не задан";
      rateStatusEl.className = "message message-error";
      rateValueEl.textContent = "—";
      rateUpdatedEl.textContent = "Обратитесь к руководителю для установки курса.";
    }

    renderExample();
  }

  function renderExample() {
    var currency = getSelectedCurrency();
    if (!currency) {
      return;
    }

    if (currency.base) {
      exampleAmountEl.textContent = window.AppApi.formatMoney(demoAmountRub) + " " + currency.symbol;
      return;
    }

    if (!currency.rateSet || currency.currentRubPerUnit == null || Number(currency.currentRubPerUnit) <= 0) {
      exampleAmountEl.textContent = "Курс не задан";
      return;
    }

    var converted = demoAmountRub / Number(currency.currentRubPerUnit);
    exampleAmountEl.textContent = window.AppApi.formatMoney(converted) + " " + currency.symbol +
      " (из " + window.AppApi.formatMoney(demoAmountRub) + " ₽)";
  }

  function renderAll() {
    renderCurrencySwitcher();
    renderRateInfo();
  }

  async function loadMe() {
    var response = await window.AppApi.apiFetch("/api/me", { method: "GET" });
    if (!response.ok) {
      return;
    }
    var me = await window.AppApi.readJsonSafe(response);
    if (me) {
      userNameEl.textContent = me.fullName || me.login || "Пользователь";
      userRoleEl.textContent = me.role === "CLEANER" ? "Клинер" : (me.role || "");
    }
  }

  async function loadCurrencies() {
    var response = await window.AppApi.apiFetch("/api/currencies", { method: "GET" });
    if (!response.ok) {
      showMessage("Не удалось загрузить валюты.", "message-error");
      return;
    }
    currencies = await window.AppApi.readJsonSafe(response) || [];
    if (currencies.length > 0) {
      var exists = currencies.some(function (c) { return c.code === selectedCode; });
      if (!exists) {
        selectedCode = currencies[0].code;
      }
    }
    renderAll();
  }

  async function logout() {
    try {
      await window.AppApi.refreshCsrf();
      await window.AppApi.apiFetch("/api/auth/logout", { method: "POST" });
    } catch (e) {
      // Ignore and redirect.
    } finally {
      try {
        await window.AppApi.refreshCsrf();
      } catch (e) {
        // Ignore.
      }
      window.location.replace("/login");
    }
  }

  async function init() {
    await window.AppApi.refreshCsrf().catch(function () {});
    await loadMe();
    await loadCurrencies();
  }

  logoutBtn.addEventListener("click", logout);
  init();
})();
