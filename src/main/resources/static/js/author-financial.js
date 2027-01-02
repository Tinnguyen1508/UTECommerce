(() => {
  const $ = (id) => document.getElementById(id);
  const money = (value) => `${new Intl.NumberFormat('vi-VN').format(Number(value || 0))} VND`;
  const dateValue = (date) => new Date(date.getTime() - date.getTimezoneOffset() * 60000).toISOString().slice(0, 10);

  function setLast30Days() {
    const to = new Date();
    const from = new Date(to);
    from.setDate(to.getDate() - 29);
    $('financial-from').value = dateValue(from);
    $('financial-to').value = dateValue(to);
  }

  function renderBars(id, items, labelField, valueField, formatter = money) {
    const host = $(id);
    host.replaceChildren();
    if (!items.length) {
      host.textContent = 'Chưa có dữ liệu trong khoảng ngày này.';
      return;
    }
    const max = Math.max(1, ...items.map((item) => Number(item[valueField] || 0)));
    for (const item of items) {
      const row = document.createElement('div');
      row.className = 'chart-row';
      const label = document.createElement('span');
      label.textContent = String(item[labelField] ?? '');
      const track = document.createElement('span');
      track.className = 'chart-track';
      const fill = document.createElement('i');
      fill.style.width = `${Math.max(2, Number(item[valueField] || 0) / max * 100)}%`;
      track.append(fill);
      const value = document.createElement('b');
      value.textContent = formatter(item[valueField]);
      row.title = `${label.textContent}: ${value.textContent}`;
      row.append(label, track, value);
      host.append(row);
    }
  }

  async function load() {
    const error = $('financial-error');
    error.hidden = true;
    const params = new URLSearchParams({from: $('financial-from').value, to: $('financial-to').value});
    try {
      const response = await fetch(`/author/api/financial?${params}`, {headers: {Accept: 'application/json'}});
      if (!response.ok) throw new Error('Không tải được số liệu. Hãy kiểm tra khoảng ngày rồi thử lại.');
      const data = await response.json();
      $('financial-orders').textContent = Number(data.summary.paid_orders || 0).toLocaleString('vi-VN');
      $('financial-gross').textContent = money(data.summary.gross_revenue);
      $('financial-income').textContent = money(data.summary.author_income);
      renderBars('financial-revenue-chart', data.daily, 'date_value', 'gross_revenue');
      renderBars('financial-income-chart', data.daily, 'date_value', 'author_income');
      renderBars('financial-products-chart', data.products, 'name', 'author_income');
    } catch (cause) {
      error.textContent = cause.message;
      error.hidden = false;
    }
  }

  setLast30Days();
  $('author-financial-filter').addEventListener('submit', (event) => { event.preventDefault(); load(); });
  $('financial-reset').addEventListener('click', () => { setLast30Days(); load(); });
  load();
})();
