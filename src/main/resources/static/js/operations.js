(() => {
  "use strict";
  const { apiFetch, readJsonSafe, escapeHtml: esc, formatMoney: money } = AppApi;
  const personal = document.getElementById("shifts-list");
  const labels = { PLANNED: "Запланирована", IN_PROGRESS: "В работе", SUBMITTED: "На проверке",
    REWORK: "На доработке", APPROVED: "Принята" };
  const manager = "/api/manager/";
  const currencies = ["RUB", "USD", "EUR", "CNY"];
  const filters = {};
  let generation = 0;
  let templateId = "";
  let view;
  let root;
  let busy = false;

  async function request(path, body, key) {
    const options = body === undefined ? {} : { method: "POST", body };
    if (typeof body === "string") options.headers = { "Content-Type": "application/json" };
    if (key) options.headers = { ...options.headers, "Idempotency-Key": key };
    const response = await apiFetch(path, options);
    const data = await readJsonSafe(response);
    if (!response.ok) throw new Error(data?.error || "Не удалось выполнить запрос (" + response.status + ")");
    return data;
  }

  const stamp = value => value ? new Date(value).toLocaleString("ru-RU", {
    day: "2-digit", month: "2-digit", year: "numeric", hour: "2-digit", minute: "2-digit"
  }) : "идёт работа";
  const btn = (title, secondary = false) =>
    `<button class="btn btn-${secondary ? "secondary" : "primary"}" type="submit">${title}</button>`;
  const field = (label, name, type = "text", attrs = "required") =>
    `<label class="field">${label}<input type="${type}" name="${name}" ${attrs}></label>`;
  function select(label, name, options, chosen = "", required = true) {
    return `<label class="field">${label}<select name="${name}" ${required ? "required" : ""}>
      ${options.map(([id, title]) => `<option value="${esc(id)}" ${String(id) === chosen ? "selected" : ""}>${esc(title)}</option>`).join("")}
      </select></label>`;
  }
  const currency = (chosen = "RUB") => select("Валюта", "currency", currencies.map(c => [c, c]), chosen);
  const form = (action, fields, title, secondary = false) =>
    `<form class="op-row" data-action="${action}">${fields}${btn(title, secondary)}<span role="alert"></span></form>`;
  const hidden = (key, value) => `<input type="hidden" name="${key}" value="${esc(value)}">`;
  const sites = objects => objects.map(o => [o.id, o.name + " · " + o.address]);
  const price = field("Цена", "price", "number", 'min="0.01" step="0.01" required');

  function filterBar(objects, filter, report) {
    const fields = select("Объект", "objectId", [["", "Все объекты"], ...sites(objects)], filter.objectId, false)
      + field("С", "from", "datetime-local", `value="${esc(filter.from || "")}"`)
      + field("До", "to", "datetime-local", `value="${esc(filter.to || "")}"`)
      + (report ? currency(filter.currency) : "");
    return `<section class="section no-print"><h2>${report ? "Параметры отчёта" : "Календарь смен"}</h2>
      ${form("filter", fields, "Показать")}</section>`;
  }

  function planning(objects, workers, tasks) {
    const team = workers.map(w => `<label class="op-check"><input type="checkbox" name="workerIds" value="${w.id}">
      ${esc(w.name)} · ${money(w.rate)} ₽/ч</label>`).join("");
    const create = select("Объект", "objectId", sites(objects), templateId)
      + field("Начало", "startsAt", "datetime-local") + field("Конец", "endsAt", "datetime-local")
      + `<fieldset><legend>Бригада · выберите хотя бы одного клинера</legend>${team}</fieldset>`;
    return `<section class="section">
      <details><summary>Новая смена</summary>
      ${objects.length && workers.length ? form("create", create, "Назначить смену") :
        "<p>Для назначения нужны объект и активный клинер со ставкой.</p>"}</details>
      ${objects.length ? `<details id="template"><summary>Шаблон чек-листа объекта</summary>
      ${form("template", select("Объект", "objectId", sites(objects), templateId), "Открыть", true)}
      ${tasks.map(t => form("remove", hidden("removeId", t.id) + `<span>${esc(t.name)} · ${t.mandatory ? "обязательно" : "по желанию"}</span>`, "Убрать", true)).join("")}
      ${form("add", field("Новая задача", "name") + '<label class="op-check"><input name="mandatory" type="checkbox" checked>Обязательная</label>', "Добавить")}
      <p>Изменения действуют только для новых смен.</p></details>` : ""}
    </section>`;
  }

  function card(s) {
    const editable = personal && ["IN_PROGRESS", "REWORK"].includes(s.status);
    const canClock = editable || (personal && s.status === "PLANNED");
    const path = (personal ? "/api/cleaner/" : manager) + "shifts/" + s.id + "/";
    const running = s.logs.some(l => !l.ended_at);
    const logs = s.logs.map(l => {
      const worker = s.workers?.find(w => w.id === l.worker_id);
      const close = !personal && !l.ended_at ? form(path + "close-log", hidden("logId", l.id)
        + field("Конец интервала (UTC)", "endedAt", "datetime-local"), "Закрыть интервал", true) : "";
      return `<li>${worker ? esc(worker.name) + " · " : ""}${l.kind === "REWORK" ? "Доработка · " : ""}${stamp(l.started_at)} — ${stamp(l.ended_at)}${close}</li>`;
    }).join("");
    const tasks = s.tasks.map(t => {
      const title = esc(t.name) + (t.mandatory ? " (обязательно)" : "");
      return editable ? form(path + "task", hidden("taskId", t.id) + hidden("done", !t.done)
        + `<span>${t.done ? "✓ " : ""}${title}</span>`, t.done ? "Отменить" : "Выполнить", true)
        : `<p>${t.done ? "✓" : "○"} ${title}</p>`;
    }).join("");
    const photos = s.photos.map(p => `<a href="/api/photos/${p.id}" target="_blank" rel="noopener">
      <img loading="lazy" alt="Фото №${p.id}" src="/api/photos/${p.id}"></a>`).join("");
    return `<article class="section" id="shift-${s.id}">
      <div class="op-row"><strong>№${s.id} · ${esc(s.name)}</strong><span class="op-state">${labels[s.status]}</span></div>
      <p>${stamp(s.starts_at)} — ${stamp(s.ends_at)}<br>${esc(s.address)}</p>
      ${personal ? "" : `<p>${s.workers.map(w => esc(w.name)).join(", ")} · Выход ${money(s.exit_price_rub)} ₽</p>`}
      ${s.note ? `<blockquote>Замечание · ${esc(s.note)}</blockquote>` : ""}
      ${logs ? `<ul>${logs}</ul>` : ""}
      ${canClock ? form(path + (running ? "stop" : "start"), "", running ? "Завершить работу" : "Начать работу") : ""}
      ${tasks ? "<h3>Чек-лист</h3>" + tasks : ""}
      <div class="op-photos">${photos}</div>
      ${editable ? `${s.photos.length < 10 ? form(path + "photo", field("Фото · JPEG или PNG до 5 МиБ и 25 Мп, " + s.photos.length + " из 10", "file", "file", 'accept="image/jpeg,image/png" required'), "Прикрепить", true) : ""}
        ${running || s.tasks.some(t => t.mandatory && !t.done) ? "<p>Для отправки завершите работу и все обязательные задачи.</p>" : form(path + "submit", "", "Отправить на проверку")}` : ""}
      ${!personal && s.status === "SUBMITTED" ? form(path + "approve", "", "Принять смену")
        + form(path + "return", field("Замечание", "note"), "На доработку", true) : ""}
    </article>`;
  }

  function costs(workers, materials, shifts) {
    const choices = materials.map(m => [m.id, m.name + " · " + money(m.rub) + " ₽/" + m.unit]);
    const shiftList = shifts.map(s => [s.id, "№" + s.id + " · " + s.name + " · " + stamp(s.starts_at)]);
    return `<section class="section"><h2>Расход на смену</h2>
      ${choices.length && shiftList.length ? form("usage", select("Смена", "shift", shiftList)
        + select("Материал", "materialId", choices) + field("Количество", "qty", "number", 'min="0.001" step="0.001" required'), "Записать расход") : "<p>Сначала создайте смену и добавьте материал.</p>"}
      <p>Расшифровка затрат доступна в разделе «Отчёт».</p></section>
      <section class="section"><h2>Материалы</h2>
      ${materials.map(m => `<p>${esc(m.name)} · ${money(m.price)} ${esc(m.currency)} / ${esc(m.unit)} · ${money(m.rub)} ₽</p>`).join("")}
      ${form(manager + "materials", field("Название", "name") + field("Единица", "unit") + price + currency(), "Добавить")}</section>
      <section class="section"><h2>Почасовая ставка</h2>
      ${form("rate", select("Клинер", "worker", workers.map(w => [w.id, w.name + " · " + money(w.rate) + " ₽/ч"])) + price + currency(), "Обновить")}
      <p>Новая ставка применяется к будущим назначениям.</p></section>`;
  }

  function report(data, filter, objects) {
    const site = objects.find(o => String(o.id) === filter.objectId);
    const unit = !filter.currency || filter.currency === "RUB" ? "₽" : filter.currency;
    const amounts = r => ["income", "labor", "materials", "cost", "profit"].map(k => `<td>${money(r[k])}</td>`).join("")
      + `<td>${r.percent == null ? "Не рассчитывается" : money(r.percent) + "%"}</td>`;
    return `<section class="section statement"><h2>Рентабельность объектов · ${esc(unit)}</h2>
      <p>${esc(site?.name || "Все объекты")} · ${filter.from ? "с " + stamp(filter.from) : "с начала учёта"} · ${filter.to ? "до " + stamp(filter.to) : "без даты окончания"}</p>
      <div class="table-wrap"><table><thead><tr><th>Смена</th><th>Доход</th><th>ФОТ</th><th>Материалы</th><th>Затраты</th><th>Прибыль</th><th>Рентабельность</th></tr></thead>
      <tbody>${data.rows.map(r => `<tr><td>№${r.id} · ${esc(r.name)}<br>${stamp(r.starts_at)} · ${labels[r.status]}</td>${amounts(r)}</tr>`).join("")}</tbody>
      <tfoot><tr><th>Итого</th>${amounts(data.total)}</tr></tfoot></table></div>
      <p>Доход учитывается после приёмки. Прямые затраты включают закрытые интервалы работы и расход материалов. Налоги и накладные расходы исключены.</p>
      ${data.rows.map(r => `<div class="op-breakdown"><h3>№${r.id} · ${esc(r.name)}</h3>
        ${r.people.map(p => `<p>${esc(p.name)} · ${esc(p.hours)} ч × ${money(p.rate)} = ${money(p.amount)}</p>`).join("")}
        ${r.items.map(i => `<p>${esc(i.name)} · ${esc(i.qty)} ${esc(i.unit)} × ${money(i.price)} = ${money(i.amount)}</p>`).join("")}
        ${r.people.length || r.items.length ? "" : "Нет прямых затрат"}</div>`).join("") || "<p>Нет смен за выбранный период.</p>"}
      <button type="button" class="btn btn-primary no-print" data-print>Печать отчёта</button></section>`;
  }

  async function render(page, notice = "", reopen = false) {
    const run = ++generation;
    view = page;
    root = personal || document.getElementById("tab-" + page);
    root.innerHTML = '<p role="status">Загрузка…</p>';
    const filter = filters[page] || {};
    const query = "?" + new URLSearchParams(Object.entries(filter).filter(([, v]) => v));
    let html = "";
    try {
      if (personal) {
        const shifts = await request("/api/cleaner/shifts");
        html = '<div class="op-row"><h2>Моё расписание</h2><button class="btn btn-secondary" data-reload>Обновить</button></div>'
          + (shifts.map(card).join("") || "<p>Назначенных смен пока нет.</p>");
      } else if (page === "costs") {
        html = costs(...await Promise.all(["workers", "materials", "shifts"].map(p => request(manager + p))));
      } else {
        const objects = await request(manager + "objects");
        if (run !== generation) return;
        html = filterBar(objects, filter, page === "report");
        if (page === "report") {
          html += report(await request(manager + "report" + query), filter, objects);
        } else {
          if (!objects.some(o => String(o.id) === templateId)) templateId = String(objects[0]?.id || "");
          const [workers, shifts, tasks] = await Promise.all([request(manager + "workers"),
            request(manager + "shifts" + query), templateId ? request(manager + "objects/" + templateId + "/tasks") : []]);
          html += '<div class="overview" aria-label="Смены по выбранным условиям">' +
            Object.entries(labels).map(([state, title]) =>
              `<div data-state="${state}"><span>${title}</span><strong>${shifts.filter(s => s.status === state).length}</strong></div>`
            ).join("") + "</div>";
          html += planning(objects, workers, tasks) + (shifts.map(card).join("") || "<p>Смен по этим условиям нет.</p>");
        }
      }
    } catch (error) {
      html += `<p role="alert">${esc(error.message)}</p><button class="btn btn-secondary" data-reload>Повторить загрузку</button>`;
    }
    if (run !== generation) return;
    root.innerHTML = (notice ? `<p role="status">${esc(notice)}</p>` : "") + html;
    if (reopen && root.querySelector("#template")) root.querySelector("#template").open = true;
  }

  document.addEventListener("operations", event => render(event.detail));
  document.addEventListener("click", event => {
    if (event.target.matches("[data-print]")) window.print();
    if (event.target.matches("[data-reload]")) render(view);
  });
  document.addEventListener("submit", async event => {
    const f = event.target;
    if (!f.matches(".operations form[data-action]")) return;
    event.preventDefault();
    if (busy) return;
    const action = f.dataset.action;
    const payload = new FormData(f);
    const values = Object.fromEntries(payload);
    if (action === "filter") {
      filters[view] = values;
      return render(view);
    }
    if ((action === "add" || action === "remove") && f.closest("details").querySelector("select").value !== templateId) {
      f.querySelector('[role="alert"]').textContent = "Сначала откройте шаблон выбранного объекта.";
      return;
    }
    if (action === "template") {
      templateId = values.objectId;
      return render(view, "", true);
    }
    const run = generation;
    busy = true;
    const button = f.querySelector("button");
    button.disabled = true;
    const row = f.closest("article");
    try {
      if (action === "create") {
        const workerIds = payload.getAll("workerIds").map(Number);
        if (!workerIds.length) throw new Error("Выберите клинера.");
        await request(manager + "shifts", JSON.stringify({ ...values, objectId: Number(values.objectId), workerIds }));
        filters.work = {};
      } else {
        let path = action;
        if (action === "rate") path = manager + "workers/" + values.worker + "/rate";
        if (action === "usage") path = manager + "shifts/" + values.shift + "/usage";
        if (action === "add" || action === "remove") {
          path = manager + "objects/" + templateId + "/tasks";
          if (action === "add") payload.set("mandatory", String(payload.has("mandatory")));
        }
        payload.delete("worker");
        payload.delete("shift");
        if (values.file && values.file.size > 5 * 1024 * 1024) throw new Error("Фото превышает 5 МиБ.");
        // Retain the same key on a failed response so a retry cannot double-charge.
        if (action === "usage" && !f.dataset.requestKey) f.dataset.requestKey = crypto.randomUUID();
        await request(path, values.file ? payload : new URLSearchParams(payload), action === "usage" ? f.dataset.requestKey : undefined);
      }
      if (run === generation) {
        await render(view, "Сохранено", action === "add" || action === "remove");
        if (row) document.getElementById(row.id)?.scrollIntoView({ block: "nearest" });
      }
    } catch (error) {
      f.querySelector('[role="alert"]').textContent = error.message;
    } finally {
      busy = false;
      button.disabled = false;
    }
  });
  if (personal) render("mine");
})();
