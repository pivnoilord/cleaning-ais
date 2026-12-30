(() => {
  const trigger = document.getElementById("support-btn");
  const cleanerSchedule = document.getElementById("shifts-list");
  let cleanerSection = cleanerSchedule?.getAttribute("aria-label");

  if (cleanerSchedule) {
    function rememberSection(event) {
      const section = event.target.closest("main section[aria-label]");
      if (section) cleanerSection = section.getAttribute("aria-label");
    }
    document.addEventListener("focusin", rememberSection);
    document.addEventListener("pointerdown", rememberSection);
  }

  const dialog = document.createElement("dialog");
  dialog.className = "support-dialog";
  dialog.setAttribute("aria-labelledby", "support-title");
  dialog.innerHTML = `
    <div class="support-row">
      <h2 id="support-title">Техподдержка</h2>
      <form method="dialog"><button class="btn btn-secondary" autofocus>Закрыть</button></form>
    </div>
    <p>Учебные контакты<br>@cleaning_ais_support · support@example.ru</p>
    <h3>Частые вопросы</h3>
    <ul>
      <li><strong>Не могу войти.</strong> Проверьте логин и раскладку клавиатуры.</li>
      <li><strong>Не вижу смену.</strong> Обновите расписание и проверьте назначение у руководителя.</li>
      <li><strong>Смена на доработке.</strong> Откройте комментарий руководителя в карточке смены.</li>
      <li><strong>Не сходятся суммы.</strong> Проверьте период, объект и расшифровку отчёта.</li>
    </ul>
    <div class="support-row support-actions">
      <a class="btn btn-secondary" href="https://t.me/cleaning_ais_support" target="_blank" rel="noopener noreferrer">Открыть Telegram</a>
      <button class="btn btn-primary" type="button" data-copy>Скопировать обращение</button>
    </div>
    <p class="message" role="status"></p>
    <textarea aria-label="Текст обращения" rows="5" readonly hidden></textarea>`;
  document.body.append(dialog);

  const status = dialog.querySelector('[role="status"]');
  const draft = dialog.querySelector("textarea");
  trigger.addEventListener("click", () => {
    const role = document.getElementById("user-role").textContent.trim();
    const section = document.querySelector('[role="tab"][aria-selected="true"]')?.textContent.trim()
      ?? cleanerSection;
    draft.value = `Здравствуйте!\nРоль: ${role}\nРаздел: ${section}\nОписание проблемы: `;
    status.textContent = "";
    draft.hidden = true;
    dialog.showModal();
  });

  dialog.querySelector("[data-copy]").addEventListener("click", async () => {
    try {
      await navigator.clipboard.writeText(draft.value);
      status.textContent = "Обращение скопировано.";
    } catch {
      draft.hidden = false;
      draft.focus();
      draft.select();
      status.textContent = "Скопируйте выделенный текст вручную.";
    }
  });
})();
