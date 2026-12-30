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
  var rateFormSectionEl = document.getElementById("rate-form-section");
  var rateForm = document.getElementById("rate-form");
  var rateInput = document.getElementById("rate-input");
  var rateCurrencyLabel = document.getElementById("rate-currency-label");
  var rateMessageEl = document.getElementById("rate-message");
  var historyBodyEl = document.getElementById("history-body");
  var historyEmptyEl = document.getElementById("history-empty");
  var historyTitleEl = document.getElementById("history-title");

  var currencies = [];
  var selectedCode = "RUB";
  var demoAmountRub = 10000;

  function showMessage(el, text, type) {
    el.textContent = text || "";
    el.className = "message " + (type || "message-muted");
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
      btn.setAttribute("data-code", currency.code);
      btn.addEventListener("click", function () {
        selectedCode = currency.code;
        renderAll();
        loadHistory();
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
      rateFormSectionEl.style.display = "none";
    } else {
      rateFormSectionEl.style.display = "block";
      rateCurrencyLabel.textContent = currency.code + " (" + currency.symbol + ")";
      if (currency.rateSet && currency.currentRubPerUnit != null) {
        rateStatusEl.textContent = "Курс задан";
        rateStatusEl.className = "message message-success";
        rateValueEl.textContent = "1 " + currency.code + " = " + window.AppApi.formatMoney(currency.currentRubPerUnit) + " RUB";
        rateUpdatedEl.textContent = "Обновлён: " + formatDateTime(currency.effectiveAt);
        rateInput.value = String(currency.currentRubPerUnit);
      } else {
        rateStatusEl.textContent = "Курс не задан";
        rateStatusEl.className = "message message-error";
        rateValueEl.textContent = "—";
        rateUpdatedEl.textContent = "Введите курс, чтобы включить пересчёт";
        rateInput.value = "";
      }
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

  function renderHistory(items) {
    historyTitleEl.textContent = "История курсов: " + selectedCode;
    historyBodyEl.innerHTML = "";

    if (!items || items.length === 0) {
      historyEmptyEl.style.display = "block";
      return;
    }

    historyEmptyEl.style.display = "none";
    items.forEach(function (item) {
      var tr = document.createElement("tr");
      tr.innerHTML =
        "<td>" + window.AppApi.escapeHtml(formatDateTime(item.effectiveAt)) + "</td>" +
        "<td>" + window.AppApi.escapeHtml("1 " + item.currencyCode + " = " + window.AppApi.formatMoney(item.rubPerUnit) + " RUB") + "</td>" +
        "<td>" + window.AppApi.escapeHtml(item.changedByLogin || "—") + "</td>";
      historyBodyEl.appendChild(tr);
    });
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
      userRoleEl.textContent = me.role === "MANAGER" ? "Руководитель" : (me.role || "");
    }
  }

  async function loadCurrencies() {
    var response = await window.AppApi.apiFetch("/api/currencies", { method: "GET" });
    if (!response.ok) {
      showMessage(rateMessageEl, "Не удалось загрузить валюты.", "message-error");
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

  async function loadHistory() {
    var currency = getSelectedCurrency();
    if (!currency || currency.base) {
      renderHistory([]);
      historyTitleEl.textContent = "История курсов: RUB";
      historyEmptyEl.style.display = "block";
      historyEmptyEl.textContent = "Базовая валюта RUB не имеет изменяемого курса.";
      return;
    }

    historyEmptyEl.textContent = "История пока пуста.";
    var response = await window.AppApi.apiFetch("/api/currencies/" + encodeURIComponent(selectedCode) + "/history", {
      method: "GET"
    });
    if (!response.ok) {
      renderHistory([]);
      historyEmptyEl.style.display = "block";
      historyEmptyEl.textContent = "Не удалось загрузить историю курсов.";
      return;
    }
    var items = await window.AppApi.readJsonSafe(response) || [];
    renderHistory(items);
  }

  async function saveRate(event) {
    event.preventDefault();
    showMessage(rateMessageEl, "", "message-muted");

    var currency = getSelectedCurrency();
    if (!currency || currency.base) {
      showMessage(rateMessageEl, "Базовую валюту RUB изменять нельзя.", "message-error");
      return;
    }

    var raw = rateInput.value.trim().replace(",", ".");
    var value = Number(raw);
    if (!raw || !Number.isFinite(value) || value <= 0) {
      showMessage(rateMessageEl, "Введите курс больше нуля.", "message-error");
      return;
    }

    try {
      var response = await window.AppApi.apiFetch("/api/currencies/" + encodeURIComponent(selectedCode) + "/rates", {
        method: "POST",
        headers: {
          "Content-Type": "application/json"
        },
        body: JSON.stringify({ rubPerUnit: raw })
      });

      var data = await window.AppApi.readJsonSafe(response);
      if (!response.ok) {
        showMessage(rateMessageEl, (data && data.error) || "Не удалось сохранить курс.", "message-error");
        return;
      }

      showMessage(rateMessageEl, "Курс сохранён.", "message-success");
      await loadCurrencies();
      await loadHistory();
    } catch (e) {
      showMessage(rateMessageEl, "Ошибка сети при сохранении курса.", "message-error");
    }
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
    await loadHistory();
  }

  rateForm.addEventListener("submit", saveRate);
  logoutBtn.addEventListener("click", logout);

  init();
})();
