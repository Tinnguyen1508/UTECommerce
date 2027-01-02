(() => {
  const cards = [...document.querySelectorAll('.author-product-card')];
  const empty = document.getElementById('author-products-no-filter-results');
  const filterButtons = [...document.querySelectorAll('[data-product-filter]')];
  const actionPanels = document.getElementById('author-action-panels');
  const panelButtons = [...document.querySelectorAll('[data-author-panel]')];
  const panels = [...document.querySelectorAll('.author-action-panel')];
  const productList = document.getElementById('author-product-list');

  function closePanels() {
    for (const panel of panels) panel.hidden = true;
    if (actionPanels) actionPanels.hidden = true;
    for (const button of panelButtons) button.setAttribute('aria-expanded', 'false');
  }

  function filter(status) {
    let shown = 0;
    for (const card of cards) {
      const current = card.dataset.productStatus;
      const matches = current === status;
      card.hidden = !matches;
      if (matches) shown++;
    }
    for (const button of filterButtons) {
      const active = button.dataset.productFilter === status;
      button.setAttribute('aria-pressed', String(active));
      button.classList.toggle('outline', !active);
    }
    if (empty) empty.hidden = shown !== 0 || cards.length === 0;
  }

  for (const button of filterButtons) {
    button.addEventListener('click', () => {
      filter(button.dataset.productFilter);
      if (productList) productList.hidden = false;
      productList?.scrollIntoView({behavior: 'smooth', block: 'start'});
    });
  }
  document.querySelector('[data-hide-product-list]')?.addEventListener('click', () => {
    if (productList) productList.hidden = true;
  });

  for (const button of panelButtons) {
    button.addEventListener('click', () => {
      const panel = document.getElementById(button.dataset.authorPanel);
      if (!panel) return;
      const alreadyOpen = !panel.hidden;
      closePanels();
      if (!alreadyOpen) {
        panel.hidden = false;
        actionPanels.hidden = false;
        button.setAttribute('aria-expanded', 'true');
        panel.scrollIntoView({behavior: 'smooth', block: 'start'});
      }
    });
  }
  document.querySelectorAll('[data-close-author-panels]').forEach((button) => {
    button.addEventListener('click', closePanels);
  });

  function wireFilePicker(inputId, nameId, emptyText, acceptFile) {
    const input = document.getElementById(inputId);
    const name = document.getElementById(nameId);
    const dropZone = input?.closest('.author-upload-card');
    if (!input || !name) return;
    const showFile = () => { name.textContent = input.files?.[0]?.name || emptyText; };
    input.addEventListener('change', showFile);
    if (dropZone) {
      dropZone.addEventListener('dragover', (event) => { event.preventDefault(); dropZone.classList.add('drag-over'); });
      dropZone.addEventListener('dragleave', () => dropZone.classList.remove('drag-over'));
      dropZone.addEventListener('drop', (event) => {
        event.preventDefault();
        dropZone.classList.remove('drag-over');
        const file = [...(event.dataTransfer?.files || [])].find(acceptFile);
        if (!file) return;
        const transfer = new DataTransfer();
        transfer.items.add(file);
        input.files = transfer.files;
        input.dispatchEvent(new Event('change', {bubbles: true}));
      });
    }
  }
  wireFilePicker('new-product-zip', 'new-product-zip-name', 'Kéo thả file ZIP vào đây', (file) =>
    file.name.toLowerCase().endsWith('.zip') || file.type === 'application/zip');
  wireFilePicker('new-product-video', 'new-product-video-name', 'Chưa chọn video', (file) =>
    file.type.startsWith('video/') || /\.(mp4|webm|ogv)$/i.test(file.name));
  filter('APPROVED');
})();
