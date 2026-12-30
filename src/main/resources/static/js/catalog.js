(function () {
  "use strict";

  var api = window.AppApi;

  var tabButtons = Array.prototype.slice.call(document.querySelectorAll(".tab-btn"));
  var tabPanels = {
    work: document.getElementById("tab-work"),
    costs: document.getElementById("tab-costs"),
    report: document.getElementById("tab-report"),
    currencies: document.getElementById("tab-currencies"),
    clients: document.getElementById("tab-clients"),
    contracts: document.getElementById("tab-contracts"),
    objects: document.getElementById("tab-objects")
  };

  var clientFormEl = document.getElementById("client-form");
  var clientNameEl = document.getElementById("client-name");
  var clientPhoneEl = document.getElementById("client-phone");
  var clientEmailEl = document.getElementById("client-email");
  var clientSubmitBtn = document.getElementById("client-submit");
  var clientCancelBtn = document.getElementById("client-cancel");
  var clientMessageEl = document.getElementById("client-message");
  var clientsBodyEl = document.getElementById("clients-body");
  var clientsEmptyEl = document.getElementById("clients-empty");

  var contractFormEl = document.getElementById("contract-form");
  var contractClientEl = document.getElementById("contract-client");
  var contractNumberEl = document.getElementById("contract-number");
  var contractCurrencyEl = document.getElementById("contract-currency");
  var contractStartsOnEl = document.getElementById("contract-starts-on");
  var contractEndsOnEl = document.getElementById("contract-ends-on");
  var contractSubmitBtn = document.getElementById("contract-submit");
  var contractCancelBtn = document.getElementById("contract-cancel");
  var contractMessageEl = document.getElementById("contract-message");
  var contractsBodyEl = document.getElementById("contracts-body");
  var contractsEmptyEl = document.getElementById("contracts-empty");

  var objectFormEl = document.getElementById("object-form");
  var objectContractEl = document.getElementById("object-contract");
  var objectNameEl = document.getElementById("object-name");
  var objectAddressEl = document.getElementById("object-address");
  var objectAreaEl = document.getElementById("object-area");
  var objectExitPriceEl = document.getElementById("object-exit-price");
  var objectCurrencyHintEl = document.getElementById("object-currency-hint");
  var objectSubmitBtn = document.getElementById("object-submit");
  var objectCancelBtn = document.getElementById("object-cancel");
  var objectMessageEl = document.getElementById("object-message");
  var objectsBodyEl = document.getElementById("objects-body");
  var objectsEmptyEl = document.getElementById("objects-empty");
  var objectCardEl = document.getElementById("object-card");
  var objectCardContentEl = document.getElementById("object-card-content");
  var objectCardCloseBtn = document.getElementById("object-card-close");

  var clients = [];
  var contracts = [];
  var objects = [];
  var currencies = [];
  var editingClientId = null;
  var editingContractId = null;
  var editingObjectId = null;

  function showMessage(el, text, type) {
    el.textContent = text || "";
    el.className = "message " + (type || "message-muted");
  }

  function setBusy(buttons, busy) {
    buttons.forEach(function (btn) {
      if (btn) {
        btn.disabled = !!busy;
      }
    });
  }

  function trimValue(value) {
    return value === null || value === undefined ? "" : String(value).trim();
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

  function formatRate(value) {
    var num = Number(value);
    if (!Number.isFinite(num)) {
      return String(value);
    }
    return num.toLocaleString("ru-RU", {
      minimumFractionDigits: 0,
      maximumFractionDigits: 8
    });
  }

  function fillSelect(select, items, valueFn, labelFn, emptyLabel) {
    var previous = select.value;
    select.innerHTML = "";
    if (items.length === 0) {
      var emptyOption = document.createElement("option");
      emptyOption.value = "";
      emptyOption.textContent = emptyLabel;
      select.appendChild(emptyOption);
      return;
    }
    items.forEach(function (item) {
      var option = document.createElement("option");
      option.value = String(valueFn(item));
      option.textContent = labelFn(item);
      select.appendChild(option);
    });
    if (previous) {
      var exists = items.some(function (item) {
        return String(valueFn(item)) === previous;
      });
      if (exists) {
        select.value = previous;
      }
    }
  }

  function activateTab(name) {
    if (location.hash !== "#" + name) history.pushState(null, "", "#" + name);
    tabButtons.forEach(function (btn) {
      var active = btn.getAttribute("data-tab") === name;
      btn.classList.toggle("active", active);
      btn.setAttribute("aria-selected", active ? "true" : "false");
      btn.tabIndex = active ? 0 : -1;
    });
    Object.keys(tabPanels).forEach(function (key) {
      if (tabPanels[key]) {
        tabPanels[key].hidden = key !== name;
      }
    });
    if (["work", "costs", "report"].includes(name)) {
      document.dispatchEvent(new CustomEvent("operations", { detail: name }));
    } else if (name === "clients") {
      loadClients();
    } else if (name === "contracts") {
      loadClients().then(function () { return loadContracts(); });
    } else if (name === "objects") {
      loadContracts().then(function () { return loadObjects(); });
    }
  }

  // ---------- Clients ----------

  function renderClients() {
    clientsBodyEl.innerHTML = "";
    clientsEmptyEl.hidden = clients.length !== 0;
    clients.forEach(function (client) {
      var tr = document.createElement("tr");

      var tdId = document.createElement("td");
      tdId.textContent = String(client.id);
      tr.appendChild(tdId);

      var tdName = document.createElement("td");
      tdName.textContent = client.name || "";
      tr.appendChild(tdName);

      var tdPhone = document.createElement("td");
      tdPhone.textContent = client.phone || "—";
      tr.appendChild(tdPhone);

      var tdEmail = document.createElement("td");
      tdEmail.textContent = client.email || "—";
      tr.appendChild(tdEmail);

      var tdActions = document.createElement("td");
      var editBtn = document.createElement("button");
      editBtn.type = "button";
      editBtn.className = "btn btn-secondary btn-small";
      editBtn.textContent = "Изменить";
      editBtn.addEventListener("click", function () {
        startEditClient(client);
      });
      tdActions.appendChild(editBtn);
      tr.appendChild(tdActions);

      clientsBodyEl.appendChild(tr);
    });
  }

  function startEditClient(client) {
    editingClientId = client.id;
    clientNameEl.value = client.name || "";
    clientPhoneEl.value = client.phone || "";
    clientEmailEl.value = client.email || "";
    clientSubmitBtn.textContent = "Сохранить изменения";
    clientCancelBtn.hidden = false;
    showMessage(clientMessageEl, "", "message-muted");
    clientFormEl.scrollIntoView({ behavior: "smooth", block: "start" });
  }

  function resetClientForm() {
    editingClientId = null;
    clientFormEl.reset();
    clientSubmitBtn.textContent = "Создать клиента";
    clientCancelBtn.hidden = true;
  }

  function renderContractClientOptions() {
    fillSelect(contractClientEl, clients, function (client) {
      return client.id;
    }, function (client) {
      return client.name + " (#" + client.id + ")";
    }, "Нет клиентов — сначала создайте клиента");
  }

  async function loadClients() {
    try {
      var response = await api.apiFetch("/api/manager/clients", { method: "GET" });
      if (!response.ok) {
        showMessage(clientMessageEl, "Не удалось загрузить клиентов.", "message-error");
        return;
      }
      clients = (await api.readJsonSafe(response)) || [];
      renderClients();
      renderContractClientOptions();
    } catch (e) {
      showMessage(clientMessageEl, "Ошибка сети при загрузке клиентов.", "message-error");
    }
  }

  async function submitClient(event) {
    event.preventDefault();
    showMessage(clientMessageEl, "", "message-muted");

    var wasEdit = editingClientId !== null;
    var payload = {
      name: trimValue(clientNameEl.value),
      phone: trimValue(clientPhoneEl.value) || null,
      email: trimValue(clientEmailEl.value) || null
    };
    var url = wasEdit
      ? "/api/manager/clients/" + encodeURIComponent(editingClientId)
      : "/api/manager/clients";
    var method = wasEdit ? "PUT" : "POST";

    setBusy([clientSubmitBtn, clientCancelBtn], true);
    try {
      var response = await api.apiFetch(url, {
        method: method,
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify(payload)
      });
      var data = await api.readJsonSafe(response);
      if (!response.ok) {
        showMessage(clientMessageEl, (data && data.error) || "Не удалось сохранить клиента.", "message-error");
        return;
      }
      resetClientForm();
      await loadClients();
      await loadContracts();
      await loadObjects();
      showMessage(clientMessageEl, wasEdit ? "Клиент обновлён." : "Клиент создан.", "message-success");
    } catch (e) {
      showMessage(clientMessageEl, "Ошибка сети при сохранении клиента.", "message-error");
    } finally {
      setBusy([clientSubmitBtn, clientCancelBtn], false);
    }
  }

  // ---------- Contracts ----------

  function renderContracts() {
    contractsBodyEl.innerHTML = "";
    contractsEmptyEl.hidden = contracts.length !== 0;
    contracts.forEach(function (contract) {
      var tr = document.createElement("tr");

      var tdNumber = document.createElement("td");
      tdNumber.textContent = contract.number || "";
      tr.appendChild(tdNumber);

      var tdClient = document.createElement("td");
      tdClient.textContent = contract.clientName || "—";
      tr.appendChild(tdClient);

      var tdCurrency = document.createElement("td");
      tdCurrency.textContent = (contract.currencyCode || "") + " (" + (contract.currencySymbol || "") + ")";
      tr.appendChild(tdCurrency);

      var tdPeriod = document.createElement("td");
      tdPeriod.textContent = (contract.startsOn || "—") + " — " + (contract.endsOn || "—");
      tr.appendChild(tdPeriod);

      var tdCount = document.createElement("td");
      tdCount.textContent = String(contract.objectCount);
      tr.appendChild(tdCount);

      var tdActions = document.createElement("td");
      var editBtn = document.createElement("button");
      editBtn.type = "button";
      editBtn.className = "btn btn-secondary btn-small";
      editBtn.textContent = "Изменить";
      editBtn.addEventListener("click", function () {
        startEditContract(contract);
      });
      tdActions.appendChild(editBtn);
      tr.appendChild(tdActions);

      contractsBodyEl.appendChild(tr);
    });
  }

  function renderCurrencyOptions() {
    fillSelect(contractCurrencyEl, currencies, function (currency) {
      return currency.code;
    }, function (currency) {
      return currency.code + " — " + currency.name + " (" + currency.symbol + ")";
    }, "Нет валют");
  }

  function startEditContract(contract) {
    editingContractId = contract.id;
    contractClientEl.value = String(contract.clientId);
    contractNumberEl.value = contract.number || "";
    contractCurrencyEl.value = contract.currencyCode || "";
    contractStartsOnEl.value = contract.startsOn || "";
    contractEndsOnEl.value = contract.endsOn || "";
    contractSubmitBtn.textContent = "Сохранить изменения";
    contractCancelBtn.hidden = false;
    showMessage(contractMessageEl, "", "message-muted");
    contractFormEl.scrollIntoView({ behavior: "smooth", block: "start" });
  }

  function resetContractForm() {
    editingContractId = null;
    contractFormEl.reset();
    contractSubmitBtn.textContent = "Создать договор";
    contractCancelBtn.hidden = true;
  }

  async function loadContracts() {
    try {
      var response = await api.apiFetch("/api/manager/contracts", { method: "GET" });
      if (!response.ok) {
        showMessage(contractMessageEl, "Не удалось загрузить договоры.", "message-error");
        return;
      }
      contracts = (await api.readJsonSafe(response)) || [];
      renderContracts();
      renderObjectContractOptions();
      updateObjectCurrencyHint();
    } catch (e) {
      showMessage(contractMessageEl, "Ошибка сети при загрузке договоров.", "message-error");
    }
  }

  async function submitContract(event) {
    event.preventDefault();
    showMessage(contractMessageEl, "", "message-muted");

    var wasEdit = editingContractId !== null;
    var clientId = contractClientEl.value;
    var number = trimValue(contractNumberEl.value);
    var currencyCode = contractCurrencyEl.value;
    var startsOn = contractStartsOnEl.value;
    var endsOn = contractEndsOnEl.value;

    if (!clientId) {
      showMessage(contractMessageEl, "Клиент обязателен", "message-error");
      return;
    }
    if (!number) {
      showMessage(contractMessageEl, "Номер договора обязателен", "message-error");
      return;
    }
    if (!currencyCode) {
      showMessage(contractMessageEl, "Валюта договора обязательна", "message-error");
      return;
    }
    if (!startsOn) {
      showMessage(contractMessageEl, "Дата начала обязательна", "message-error");
      return;
    }
    if (!endsOn) {
      showMessage(contractMessageEl, "Дата окончания обязательна", "message-error");
      return;
    }
    if (endsOn < startsOn) {
      showMessage(contractMessageEl, "Дата окончания не может быть раньше даты начала", "message-error");
      return;
    }

    var url = wasEdit
      ? "/api/manager/contracts/" + encodeURIComponent(editingContractId)
      : "/api/manager/contracts";
    var method = wasEdit ? "PUT" : "POST";

    setBusy([contractSubmitBtn, contractCancelBtn], true);
    try {
      var response = await api.apiFetch(url, {
        method: method,
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({
          clientId: Number(clientId),
          number: number,
          currencyCode: currencyCode,
          startsOn: startsOn,
          endsOn: endsOn
        })
      });
      var data = await api.readJsonSafe(response);
      if (!response.ok) {
        showMessage(contractMessageEl, (data && data.error) || "Не удалось сохранить договор.", "message-error");
        return;
      }
      resetContractForm();
      await loadContracts();
      await loadObjects();
      showMessage(contractMessageEl, wasEdit ? "Договор обновлён." : "Договор создан.", "message-success");
    } catch (e) {
      showMessage(contractMessageEl, "Ошибка сети при сохранении договора.", "message-error");
    } finally {
      setBusy([contractSubmitBtn, contractCancelBtn], false);
    }
  }

  // ---------- Objects ----------

  function renderObjectContractOptions() {
    fillSelect(objectContractEl, contracts, function (contract) {
      return contract.id;
    }, function (contract) {
      return contract.number + " — " + contract.clientName + " — " + contract.currencyCode;
    }, "Нет договоров — сначала создайте договор");
  }

  function findContract(id) {
    for (var i = 0; i < contracts.length; i++) {
      if (String(contracts[i].id) === String(id)) {
        return contracts[i];
      }
    }
    return null;
  }

  function updateObjectCurrencyHint() {
    var contract = findContract(objectContractEl.value);
    if (!contract) {
      objectCurrencyHintEl.textContent = "Валюта договора: выберите договор";
      return;
    }
    var symbol = contract.currencySymbol || "";
    objectCurrencyHintEl.textContent = "Валюта договора: " + contract.currencyCode +
      (symbol ? " (" + symbol + ")" : "");
  }

  function renderObjects() {
    objectsBodyEl.innerHTML = "";
    objectsEmptyEl.hidden = objects.length !== 0;
    objects.forEach(function (item) {
      var tr = document.createElement("tr");

      var tdObject = document.createElement("td");
      var nameDiv = document.createElement("div");
      nameDiv.className = "cell-title";
      nameDiv.textContent = item.name || "";
      var addressDiv = document.createElement("div");
      addressDiv.className = "cell-sub";
      addressDiv.textContent = item.address || "";
      tdObject.appendChild(nameDiv);
      tdObject.appendChild(addressDiv);
      tr.appendChild(tdObject);

      var tdClient = document.createElement("td");
      tdClient.textContent = item.clientName || "—";
      tr.appendChild(tdClient);

      var tdContract = document.createElement("td");
      var contractDiv = document.createElement("div");
      contractDiv.textContent = item.contractNumber || "—";
      var periodDiv = document.createElement("div");
      periodDiv.className = "cell-sub";
      periodDiv.textContent = (item.contractStartsOn || "—") + " — " + (item.contractEndsOn || "—");
      tdContract.appendChild(contractDiv);
      tdContract.appendChild(periodDiv);
      tr.appendChild(tdContract);

      var tdPrice = document.createElement("td");
      var priceDiv = document.createElement("div");
      priceDiv.textContent = api.formatMoney(item.exitPrice) + " " + (item.currencySymbol || "");
      var currencyDiv = document.createElement("div");
      currencyDiv.className = "cell-sub";
      currencyDiv.textContent = item.currencyCode || "";
      tdPrice.appendChild(priceDiv);
      tdPrice.appendChild(currencyDiv);
      tr.appendChild(tdPrice);

      var tdEquivalent = document.createElement("td");
      if (item.rateSet && item.rubEquivalent !== null && item.rubEquivalent !== undefined) {
        tdEquivalent.textContent = api.formatMoney(item.rubEquivalent) + " ₽";
      } else {
        var noteSpan = document.createElement("span");
        noteSpan.className = "rate-warning";
        noteSpan.textContent = item.rateNote ||
          ("Курс " + item.currencyCode + " не задан — эквивалент в RUB недоступен");
        tdEquivalent.appendChild(noteSpan);
      }
      tr.appendChild(tdEquivalent);

      var tdActions = document.createElement("td");
      var actionsWrap = document.createElement("div");
      actionsWrap.className = "row-actions";

      var cardBtn = document.createElement("button");
      cardBtn.type = "button";
      cardBtn.className = "btn btn-primary btn-small";
      cardBtn.textContent = "Карточка";
      cardBtn.addEventListener("click", function () {
        openObjectCard(item.id);
      });
      actionsWrap.appendChild(cardBtn);

      var editBtn = document.createElement("button");
      editBtn.type = "button";
      editBtn.className = "btn btn-secondary btn-small";
      editBtn.textContent = "Изменить";
      editBtn.addEventListener("click", function () {
        startEditObject(item);
      });
      actionsWrap.appendChild(editBtn);

      tdActions.appendChild(actionsWrap);
      tr.appendChild(tdActions);

      objectsBodyEl.appendChild(tr);
    });
  }

  async function loadObjects() {
    try {
      var response = await api.apiFetch("/api/manager/objects", { method: "GET" });
      if (!response.ok) {
        showMessage(objectMessageEl, "Не удалось загрузить объекты.", "message-error");
        return;
      }
      objects = (await api.readJsonSafe(response)) || [];
      renderObjects();
    } catch (e) {
      showMessage(objectMessageEl, "Ошибка сети при загрузке объектов.", "message-error");
    }
  }

  function startEditObject(item) {
    editingObjectId = item.id;
    objectContractEl.value = String(item.contractId);
    if (objectContractEl.value !== String(item.contractId)) {
      objectContractEl.value = "";
    }
    objectNameEl.value = item.name || "";
    objectAddressEl.value = item.address || "";
    objectAreaEl.value = item.areaSqm !== null && item.areaSqm !== undefined ? String(item.areaSqm) : "";
    objectExitPriceEl.value = item.exitPrice !== null && item.exitPrice !== undefined ? String(item.exitPrice) : "";
    updateObjectCurrencyHint();
    objectSubmitBtn.textContent = "Сохранить изменения";
    objectCancelBtn.hidden = false;
    showMessage(objectMessageEl, "", "message-muted");
    objectFormEl.scrollIntoView({ behavior: "smooth", block: "start" });
  }

  function resetObjectForm() {
    editingObjectId = null;
    objectFormEl.reset();
    updateObjectCurrencyHint();
    objectSubmitBtn.textContent = "Создать объект";
    objectCancelBtn.hidden = true;
  }

  function isPositiveDecimal(raw) {
    return /^\d+(\.\d+)?$/.test(raw) && Number(raw) > 0;
  }

  async function submitObject(event) {
    event.preventDefault();
    showMessage(objectMessageEl, "", "message-muted");

    var wasEdit = editingObjectId !== null;
    var contractId = objectContractEl.value;
    var name = trimValue(objectNameEl.value);
    var address = trimValue(objectAddressEl.value);
    var areaRaw = trimValue(objectAreaEl.value).replace(",", ".");
    var priceRaw = trimValue(objectExitPriceEl.value).replace(",", ".");

    if (!contractId) {
      showMessage(objectMessageEl, "Договор обязателен", "message-error");
      return;
    }
    if (!name) {
      showMessage(objectMessageEl, "Название объекта обязательно", "message-error");
      return;
    }
    if (!address) {
      showMessage(objectMessageEl, "Адрес объекта обязателен", "message-error");
      return;
    }
    if (!priceRaw) {
      showMessage(objectMessageEl, "Цена выхода обязательна", "message-error");
      return;
    }
    if (!isPositiveDecimal(priceRaw)) {
      showMessage(objectMessageEl, "Цена выхода должна быть числом больше нуля", "message-error");
      return;
    }
    if (areaRaw && !isPositiveDecimal(areaRaw)) {
      showMessage(objectMessageEl, "Площадь должна быть числом больше нуля или пустой", "message-error");
      return;
    }

    var url = wasEdit
      ? "/api/manager/objects/" + encodeURIComponent(editingObjectId)
      : "/api/manager/objects";
    var method = wasEdit ? "PUT" : "POST";

    setBusy([objectSubmitBtn, objectCancelBtn], true);
    try {
      var response = await api.apiFetch(url, {
        method: method,
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({
          contractId: Number(contractId),
          name: name,
          address: address,
          areaSqm: areaRaw ? areaRaw : null,
          exitPrice: priceRaw
        })
      });
      var data = await api.readJsonSafe(response);
      if (!response.ok) {
        showMessage(objectMessageEl, (data && data.error) || "Не удалось сохранить объект.", "message-error");
        return;
      }
      resetObjectForm();
      await loadObjects();
      await loadContracts();
      showMessage(objectMessageEl, wasEdit ? "Объект обновлён." : "Объект создан.", "message-success");
    } catch (e) {
      showMessage(objectMessageEl, "Ошибка сети при сохранении объекта.", "message-error");
    } finally {
      setBusy([objectSubmitBtn, objectCancelBtn], false);
    }
  }

  // ---------- Object card ----------

  function addCardBlock(container, title, rows) {
    var block = document.createElement("div");
    block.className = "info-block";
    var heading = document.createElement("h3");
    heading.textContent = title;
    block.appendChild(heading);
    rows.forEach(function (row) {
      var line = document.createElement("p");
      line.className = "info-line" + (row.warning ? " info-line-warning" : "");
      var label = document.createElement("span");
      label.className = "info-label";
      label.textContent = (row.label || "") + ": ";
      var value = document.createElement("span");
      value.className = "info-value";
      value.textContent = row.value === null || row.value === undefined || row.value === "" ? "—" : String(row.value);
      line.appendChild(label);
      line.appendChild(value);
      block.appendChild(line);
    });
    container.appendChild(block);
  }

  function renderObjectCard(card) {
    objectCardContentEl.textContent = "";

    addCardBlock(objectCardContentEl, "Клиент", [
      { label: "Имя", value: card.clientName || "—" },
      { label: "Телефон", value: card.clientPhone || "—" },
      { label: "Email", value: card.clientEmail || "—" }
    ]);

    addCardBlock(objectCardContentEl, "Договор", [
      { label: "Номер", value: card.contractNumber || "—" },
      { label: "Период", value: (card.contractStartsOn || "—") + " — " + (card.contractEndsOn || "—") },
      { label: "Валюта", value: (card.currencyCode || "—") + " (" + (card.currencySymbol || "") + ")" }
    ]);

    addCardBlock(objectCardContentEl, "Объект", [
      { label: "Название", value: card.name || "—" },
      { label: "Адрес", value: card.address || "—" },
      {
        label: "Площадь",
        value: card.areaSqm !== null && card.areaSqm !== undefined
          ? api.formatMoney(card.areaSqm) + " м²"
          : "Не указана"
      }
    ]);

    var calcRows = [{
      label: "Цена выхода",
      value: api.formatMoney(card.exitPrice) + " " + (card.currencySymbol || "") + " (" + (card.currencyCode || "") + ")"
    }];

    if (card.rateSet && card.rubEquivalent !== null && card.rubEquivalent !== undefined) {
      var isBase = Number(card.rubPerUnit) === 1 && !card.rateEffectiveAt;
      if (isBase) {
        calcRows.push({ label: "Курс", value: "Базовая валюта, курс 1" });
      } else {
        calcRows.push({
          label: "Курс",
          value: "1 " + card.currencyCode + " = " + formatRate(card.rubPerUnit) + " RUB"
        });
      }
      calcRows.push({ label: "Эквивалент в RUB", value: api.formatMoney(card.rubEquivalent) + " ₽" });
      if (card.rateEffectiveAt) {
        calcRows.push({ label: "Дата курса", value: formatDateTime(card.rateEffectiveAt) });
      }
    } else {
      calcRows.push({
        label: "Курс",
        value: card.rateNote || ("Курс " + card.currencyCode + " не задан — эквивалент в RUB недоступен"),
        warning: true
      });
      calcRows.push({
        label: "Эквивалент в RUB",
        value: "Недоступен: курс " + card.currencyCode + " не задан",
        warning: true
      });
    }

    addCardBlock(objectCardContentEl, "Расчёт", calcRows);
  }

  async function openObjectCard(id) {
    showMessage(objectMessageEl, "", "message-muted");
    try {
      var response = await api.apiFetch("/api/manager/objects/" + encodeURIComponent(id), { method: "GET" });
      var data = await api.readJsonSafe(response);
      if (!response.ok) {
        showMessage(objectMessageEl, (data && data.error) || "Не удалось загрузить карточку объекта.", "message-error");
        return;
      }
      renderObjectCard(data);
      objectCardEl.hidden = false;
      objectCardEl.scrollIntoView({ behavior: "smooth", block: "start" });
    } catch (e) {
      showMessage(objectMessageEl, "Ошибка сети при загрузке карточки объекта.", "message-error");
    }
  }

  async function loadCurrencies() {
    try {
      var response = await api.apiFetch("/api/currencies", { method: "GET" });
      if (!response.ok) {
        return;
      }
      currencies = (await api.readJsonSafe(response)) || [];
      renderCurrencyOptions();
    } catch (e) {
      // Ignore; the currency tab shows its own error message.
    }
  }

  // ---------- Wiring ----------

  tabButtons.forEach(function (btn) {
    btn.addEventListener("click", function () {
      activateTab(btn.getAttribute("data-tab"));
    });
    btn.addEventListener("keydown", function (event) {
      var index = tabButtons.indexOf(btn);
      var target = null;
      if (event.key === "ArrowRight") {
        target = tabButtons[(index + 1) % tabButtons.length];
      } else if (event.key === "ArrowLeft") {
        target = tabButtons[(index - 1 + tabButtons.length) % tabButtons.length];
      }
      if (target) {
        event.preventDefault();
        target.focus();
        activateTab(target.getAttribute("data-tab"));
      }
    });
  });

  clientFormEl.addEventListener("submit", submitClient);
  clientCancelBtn.addEventListener("click", function () {
    resetClientForm();
    showMessage(clientMessageEl, "", "message-muted");
  });

  contractFormEl.addEventListener("submit", submitContract);
  contractCancelBtn.addEventListener("click", function () {
    resetContractForm();
    showMessage(contractMessageEl, "", "message-muted");
  });

  objectFormEl.addEventListener("submit", submitObject);
  objectCancelBtn.addEventListener("click", function () {
    resetObjectForm();
    showMessage(objectMessageEl, "", "message-muted");
  });
  objectContractEl.addEventListener("change", updateObjectCurrencyHint);

  objectCardCloseBtn.addEventListener("click", function () {
    objectCardEl.hidden = true;
  });

  async function init() {
    await api.refreshCsrf().catch(function () {});
    await loadCurrencies();
    await loadClients();
    await loadContracts();
    await loadObjects();
  }

  function restoreTab() {
    var name = location.hash.slice(1);
    activateTab(Object.hasOwn(tabPanels, name) ? name : "work");
  }
  window.addEventListener("hashchange", restoreTab);
  window.addEventListener("DOMContentLoaded", restoreTab);
  init();
})();
