(() => {
  const walletBase = document.querySelector('main.page')?.dataset.walletBase || '/author/wallet';
  const field = document.querySelector('#bank-search');
  const name = field.form.elements.bankBin;
  const options = document.querySelector('#bank-options');
  const status = document.querySelector('#bank-status');
  let banks = [];
  const fold = s => s.toLowerCase().normalize('NFD').replace(/[\u0300-\u036f]/g, '').replaceAll('đ','d');
  function render() {
    options.replaceChildren();
    const query = fold(field.value.trim());
    for (const b of banks.filter(b => fold([b.shortName,b.name,b.code,b.bin].join(' ')).includes(query))) {
      const row = document.createElement('button');
      row.type = 'button';
      if (b.logo && b.logo.startsWith('https://')) {
        const img = document.createElement('img');
        img.src = b.logo;
        img.alt = '';
        img.loading = 'lazy';
        img.referrerPolicy = 'no-referrer';
        row.append(img);
      }
      row.append(document.createTextNode(b.shortName + ' · ' + b.name));
      row.onclick = () => {
        name.value = b.bin;
        field.value = b.shortName;
        changed();
        field.setCustomValidity('');
        options.replaceChildren();
        status.textContent = '';
      };
      options.append(row);
    }
    if (banks.length) status.textContent = options.children.length ? '' : 'Không tìm thấy ngân hàng phù hợp.';
  }
  field.oninput = () => {
    name.value = '';
    changed();
    field.setCustomValidity('Hãy chọn ngân hàng trong danh sách.');
    render();
  };
  field.onfocus = render;
  field.onkeydown = e => { if (e.key === 'Escape') options.replaceChildren(); };
  const account = field.form.elements.accountNumber;
  const consent = document.querySelector('#lookup-consent');
  const holder = document.querySelector('#recipient-name');
  const message = document.querySelector('#lookup-status');
  const retry = document.querySelector('#lookup-retry');
  const submit = document.querySelector('#withdraw-submit');
  let revision = 0, timer;
  function changed() {
    const current = ++revision;
    clearTimeout(timer);
    holder.value = '';
    submit.disabled = true;
    retry.hidden = true;
    message.textContent = '';
    if (!consent.checked || !name.value || !/^[0-9]{6,19}$/.test(account.value)) return;
    timer = setTimeout(async () => {
      message.textContent = 'Đang xác minh người nhận…';
      try {
        const body = new URLSearchParams({bankBin:name.value, accountNumber:account.value});
        const csrf = field.form.querySelector('[name="_csrf"]');
        if (csrf) body.set(csrf.name, csrf.value);
        const reply = await fetch(`${walletBase}/lookup`, {method:'POST',body});
        const data = await reply.json();
        if (current !== revision) return;
        if (!reply.ok || !data.holder) throw Error(data.error || 'Chưa xác minh được tài khoản.');
        holder.value = data.holder;
        message.textContent = 'Đã xác minh người nhận.';
        submit.disabled = false;
      } catch (err) {
        if (current !== revision) return;
        message.textContent = err instanceof SyntaxError ? 'Phiên ví đã hết hạn hoặc dịch vụ không phản hồi.' : err.message;
        retry.hidden = false;
      }
    }, 850);
  }
  account.oninput = consent.onchange = retry.onclick = changed;
  fetch(`${walletBase}/banks`).then(r => r.json()).then(data => {
    if (!Array.isArray(data) || !data.length) throw Error();
    banks = data;
    if (document.activeElement === field) render();
  }).catch(() => {
    status.textContent = 'Chưa tải được danh sách ngân hàng. Hãy tải lại trang hoặc mở khóa lại ví.';
  });
})();
