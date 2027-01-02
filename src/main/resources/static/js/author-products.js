(() => {
  const cards = [...document.querySelectorAll('.author-product-card')];
  const empty = document.getElementById('author-products-no-filter-results');
  const filterButtons = [...document.querySelectorAll('[data-product-filter]')];
  const actionPanels = document.getElementById('author-action-panels');
  const panelButtons = [...document.querySelectorAll('[data-author-panel]')];
  const panels = [...document.querySelectorAll('.author-action-panel')];
  const productList = document.getElementById('author-product-list');

  for (const form of document.querySelectorAll('.author-editor-form')) {
    form.addEventListener('submit', async (event) => {
      event.preventDefault();
      if (!form.reportValidity()) return;

      const responseMessage = form.querySelector('.author-form-response');
      const submitButton = form.querySelector('[type="submit"]');
      const csrf = form.querySelector('input[name="_csrf"]');
      if (!csrf?.value) {
        if (responseMessage) {
          responseMessage.textContent = 'Không tìm thấy mã bảo mật của biểu mẫu. Hãy tải lại trang rồi thử lại.';
          responseMessage.hidden = false;
        }
        return;
      }

      const oversizedFile = [...form.querySelectorAll('input[type="file"]')]
        .map((input) => input.files?.[0])
        .find((file) => file && file.size > 50 * 1024 * 1024);
      if (oversizedFile) {
        if (responseMessage) {
          responseMessage.textContent = `${oversizedFile.name} vượt quá giới hạn 50 MB. Hãy chọn tệp nhỏ hơn.`;
          responseMessage.hidden = false;
        }
        return;
      }

      if (responseMessage) {
        responseMessage.textContent = '';
        responseMessage.hidden = true;
      }
      if (submitButton) {
        submitButton.disabled = true;
        submitButton.dataset.originalText = submitButton.textContent;
        submitButton.textContent = 'Đang tải lên…';
      }

      try {
        const result = await new Promise((resolve, reject) => {
          const request = new XMLHttpRequest();
          request.open('POST', form.action);
          request.responseType = 'json';
          request.timeout = 180000;
          request.setRequestHeader('X-CSRF-TOKEN', csrf.value);
          request.setRequestHeader('X-Requested-With', 'XMLHttpRequest');
          request.upload.addEventListener('progress', (progress) => {
            if (submitButton && progress.lengthComputable) {
              submitButton.textContent = `Đang tải lên ${Math.round(progress.loaded / progress.total * 100)}%…`;
            }
          });
          request.addEventListener('load', () => {
            if (request.status >= 200 && request.status < 300) resolve(request.response || {});
            else reject({status: request.status, error: request.response?.error});
          });
          request.addEventListener('error', () => reject({network: true}));
          request.addEventListener('timeout', () => reject({timeout: true}));
          request.send(new FormData(form));
        });
        if (result.redirect) window.location.assign(result.redirect);
      } catch (failure) {
        if (responseMessage) {
          responseMessage.textContent = failure.timeout
            ? 'Máy chủ xử lý quá lâu. Tệp có thể đã tải lên; hãy tải lại trang và kiểm tra mục Chờ duyệt trước khi gửi lần nữa.'
            : failure.network
              ? 'Mất kết nối khi gửi sản phẩm. Hãy tải lại trang và kiểm tra mục Chờ duyệt trước khi gửi lần nữa.'
              : failure.error || (failure.status === 403
                ? 'Phiên đăng nhập hoặc quyền Tác giả đã hết hiệu lực. Hãy tải lại trang, đăng nhập lại nếu cần rồi gửi lại.'
                : `Không gửi được sản phẩm (HTTP ${failure.status}). Hãy thử lại.`);
          responseMessage.hidden = false;
        }
      } finally {
        if (submitButton) {
          submitButton.disabled = false;
          submitButton.textContent = submitButton.dataset.originalText || 'Gửi Admin duyệt';
        }
      }
    });
  }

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
    const showFile = () => {
      const file = input.files?.[0];
      name.textContent = file?.name || emptyText;
      const tooLarge = Boolean(file && file.size > 50 * 1024 * 1024);
      input.setCustomValidity(tooLarge ? 'Mỗi tệp tải lên tối đa 50 MB. Hãy chọn tệp nhỏ hơn.' : '');
      const sizeError = document.getElementById('author-upload-size-error');
      const form = input.closest('form');
      const oversizedFile = [...(form?.querySelectorAll('input[type="file"]') || [])]
        .map((field) => field.files?.[0])
        .find((selected) => selected && selected.size > 50 * 1024 * 1024);
      if (sizeError) {
        sizeError.textContent = oversizedFile
          ? `${oversizedFile.name} vượt quá giới hạn 50 MB. Hãy chọn tệp nhỏ hơn.`
          : '';
        sizeError.hidden = !oversizedFile;
      }
    };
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
  document.querySelectorAll('input[name="previewImages"]').forEach((input) => {
    input.addEventListener('change', () => {
      const files = [...(input.files || [])];
      const name = document.getElementById('new-product-images-name');
      const tooMany = files.length > 5;
      const tooLarge = files.find((file) => file.size > 5 * 1024 * 1024);
      const english = document.documentElement.lang === 'en';
      input.setCustomValidity(tooMany
        ? english ? 'Choose no more than 5 preview images.' : 'Chỉ được chọn tối đa 5 ảnh preview.'
        : tooLarge ? english ? `${tooLarge.name} exceeds the 5 MB image limit.` : `Ảnh ${tooLarge.name} vượt quá giới hạn 5 MB.` : '');
      if (name && input.id === 'new-product-images') {
        name.textContent = files.length
          ? english ? `${files.length} image${files.length === 1 ? '' : 's'} selected` : `${files.length} ảnh đã chọn`
          : english ? 'No images selected' : 'Chưa chọn ảnh';
      }
      const message = input.closest('form')?.querySelector('.author-form-response');
      if (message && (tooMany || tooLarge)) {
        message.textContent = input.validationMessage;
        message.hidden = false;
      } else if (message) {
        message.textContent = '';
        message.hidden = true;
      }
    });
  });
  const requestedPanel = document.querySelector('main.page')?.dataset.openPanel;
  if (requestedPanel) document.querySelector(`[data-author-panel="${requestedPanel}"]`)?.click();
  const submitted = new URLSearchParams(window.location.search).get('submitted');
  if (submitted === 'new' || submitted === 'updated') {
    if (productList) {
      productList.hidden = false;
      filter('PENDING');
      productList.scrollIntoView({behavior: 'smooth', block: 'start'});
    }
  } else {
    filter('APPROVED');
  }
})();
