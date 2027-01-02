(() => {
  const icons = {
    back: '<path d="M19 12H5m7 7-7-7 7-7"/>',
    login: '<path d="M10 17l5-5-5-5M15 12H3"/><path d="M13 3h5a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2h-5"/>',
    logout: '<path d="M14 17l5-5-5-5M19 12H7"/><path d="M11 3H5a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h6"/>',
    add: '<path d="M12 5v14M5 12h14"/>',
    cart: '<path d="M3 4h2l2.1 10.1a2 2 0 0 0 2 1.6h7.8a2 2 0 0 0 1.9-1.4L20 8H6"/><circle cx="9.5" cy="19" r="1"/><circle cx="17" cy="19" r="1"/>',
    heart: '<path d="M20.8 8.8c0 5.2-8.8 10.2-8.8 10.2S3.2 14 3.2 8.8A4.6 4.6 0 0 1 12 6.7a4.6 4.6 0 0 1 8.8 2.1Z"/>',
    download: '<path d="M12 3v12m-5-5 5 5 5-5M4 20h16"/>',
    pay: '<rect x="3" y="5" width="18" height="14" rx="2"/><path d="M3 10h18M7 15h3"/>',
    save: '<path d="M5 3h12l3 3v15H4V3h1Z"/><path d="M8 3v6h8V3M8 21v-7h8v7"/>',
    search: '<circle cx="10.8" cy="10.8" r="6.5"/><path d="m16 16 4.5 4.5"/>',
    filter: '<path d="M4 6h16M7 12h10m-7 6h4"/>',
    remove: '<path d="M4 7h16M10 11v6m4-6v6M6 7l1 14h10l1-14M9 7V4h6v3"/>',
    profile: '<circle cx="12" cy="8" r="3.5"/><path d="M5 20a7 7 0 0 1 14 0"/>',
    orders: '<path d="M6 3h12a2 2 0 0 1 2 2v16l-3-2-3 2-3-2-3 2-3-2V5a2 2 0 0 1 1-2Z"/><path d="M9 8h6M9 12h6"/>',
    license: '<circle cx="8" cy="15" r="4"/><path d="m11 12 8-8 2 2-2 2 2 2-3 3-2-2-2 2"/>',
    roles: '<path d="m12 3 8 3v5c0 5-3.5 8-8 10-4.5-2-8-5-8-10V6l8-3Z"/><path d="m9 12 2 2 4-4"/>',
    products: '<path d="m12 3 9 5-9 5-9-5 9-5Z"/><path d="M3 8v8l9 5 9-5V8M12 13v8"/>',
    wallet: '<rect x="3" y="5" width="18" height="15" rx="2"/><path d="M3 9h18m-5 5h2"/>',
    affiliate: '<circle cx="6" cy="12" r="3"/><circle cx="18" cy="6" r="3"/><circle cx="18" cy="18" r="3"/><path d="m9 11 6-4m-6 6 6 4"/>',
    edit: '<path d="m14 5 5 5M4 20l4.5-1 10-10a2.1 2.1 0 0 0-3-3l-10 10L4 20Z"/>',
    arrow: '<path d="M5 12h14m-6-6 6 6-6 6"/>',
    check: '<path d="m5 12 4 4L19 6"/>',
    generic: '<path d="M12 5v14M5 12h14"/>'
  };

  function iconKind(label) {
    const value = label.toLocaleLowerCase('vi');
    if (/quay lại|back|trở về/.test(value)) return 'back';
    if (/đăng nhập|log in/.test(value)) return 'login';
    if (/đăng xuất|log out/.test(value)) return 'logout';
    if (/yêu thích|wishlist/.test(value)) return 'heart';
    if (/hồ sơ|profile|tài khoản/.test(value)) return 'profile';
    if (/đơn mua|orders/.test(value)) return 'orders';
    if (/license/.test(value)) return 'license';
    if (/vai trò|roles/.test(value)) return 'roles';
    if (/sản phẩm/.test(value)) return 'products';
    if (/ví tác giả|wallet/.test(value)) return 'wallet';
    if (/affiliate|tiếp thị liên kết/.test(value)) return 'affiliate';
    if (/giỏ|cart|thêm vào giỏ/.test(value)) return 'cart';
    if (/lấy ngay|tải|download/.test(value)) return 'download';
    if (/thanh toán|checkout|mua ngay|mua sản phẩm/.test(value)) return 'pay';
    if (/lọc|filter/.test(value)) return 'filter';
    if (/tìm kiếm|^tìm\b|search/.test(value)) return 'search';
    if (/bỏ|xóa|hủy|remove|delete/.test(value)) return 'remove';
    if (/lưu|cập nhật|save|update/.test(value)) return 'save';
    if (/thêm|add|tạo|create/.test(value)) return 'add';
    if (/đã đọc|duyệt|xác nhận|kích hoạt|approve|confirm/.test(value)) return 'check';
    if (/khám phá|tiếp tục|xem|mở|explore|continue|view|open/.test(value)) return 'arrow';
    return 'generic';
  }

  document.querySelectorAll('button:not(.language-switch), a.button, .text-button, .account-menu-panel > a').forEach(element => {
    if (element.querySelector('svg, img, .button-icon') || element.classList.contains('wishlist-icon-button')) return;
    const icon = document.createElement('span');
    icon.className = 'button-icon';
    icon.setAttribute('aria-hidden', 'true');
    icon.innerHTML = `<svg viewBox="0 0 24 24" focusable="false">${icons[iconKind(element.textContent)]}</svg>`;
    element.prepend(icon);
  });

  document.querySelectorAll('[data-history-back]').forEach(link => {
    link.addEventListener('click', event => {
      try {
        if (document.referrer && new URL(document.referrer).origin === location.origin && history.length > 1) {
          event.preventDefault();
          history.back();
        }
      } catch {}
    });
  });

  document.querySelectorAll('[data-focus-target]').forEach(button => {
    button.addEventListener('click', () => document.getElementById(button.dataset.focusTarget)?.focus());
  });

  document.addEventListener('submit', async event => {
    const form = event.target;
    const button = form.querySelector('[data-ajax-wishlist]');
    if (!button) return;
    event.preventDefault();
    if (button.disabled) return;
    button.disabled = true;
    try {
      const response = await fetch(form.action, {
        method: 'POST',
        body: new URLSearchParams(new FormData(form)),
        headers: { 'X-Requested-With': 'XMLHttpRequest', 'Accept': 'application/json' },
        credentials: 'same-origin'
      });
      if (!response.ok) throw new Error('Wishlist update failed');
      const result = await response.json();
      button.classList.toggle('is-saved', result.saved);
      button.setAttribute('aria-pressed', String(result.saved));
      button.setAttribute('aria-label', result.saved ? 'Bỏ khỏi yêu thích' : 'Thêm vào yêu thích');
      button.title = result.saved ? 'Bỏ khỏi yêu thích' : 'Thêm vào yêu thích';
      button.textContent = result.saved ? '♥' : '♡';
      if (!result.saved && location.pathname === '/wishlist') {
        const row = form.closest('.order-row');
        const panel = row?.parentElement;
        row?.remove();
        if (panel && !panel.querySelector('.order-row')) {
          const empty = document.createElement('div');
          empty.className = 'empty';
          empty.textContent = 'Chưa lưu sản phẩm nào.';
          panel.append(empty);
        }
      }
    } catch {
      // Keep the current page in place; the user can retry without risking a duplicate toggle.
    } finally {
      button.disabled = false;
    }
  });
})();
