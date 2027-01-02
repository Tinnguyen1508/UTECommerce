(() => {
  const $ = (id) => document.getElementById(id);
  const svgNs = 'http://www.w3.org/2000/svg';
  const money = (value) => `${new Intl.NumberFormat('vi-VN').format(Number(value || 0))} ₫`;
  const count = (value) => new Intl.NumberFormat('vi-VN').format(Number(value || 0));
  const dateValue = (date) => new Date(date.getTime() - date.getTimezoneOffset() * 60000).toISOString().slice(0, 10);
  const setText = (id, value) => { const node = $(id); if (node) node.textContent = value; };

  function setLast30Days() {
    const to = new Date(); const from = new Date(to); from.setDate(to.getDate() - 29);
    $('financial-from').value = dateValue(from); $('financial-to').value = dateValue(to);
  }

  function svgElement(name, attrs = {}, parent) {
    const node = document.createElementNS(svgNs, name);
    for (const [key, value] of Object.entries(attrs)) node.setAttribute(key, String(value));
    if (parent) parent.append(node);
    return node;
  }

  function renderLine(id, items, field, colorClass) {
    const host = $(id); host.replaceChildren();
    if (!items?.length) {
      const empty = document.createElement('p'); empty.className = 'dashboard-empty';
      empty.textContent = 'Chưa có dữ liệu trong khoảng ngày này.'; host.append(empty); return;
    }
    const width = 700; const height = 260; const margin = {top: 16, right: 18, bottom: 34, left: 58};
    const plotWidth = width - margin.left - margin.right; const plotHeight = height - margin.top - margin.bottom;
    const maxValue = Math.max(1, ...items.map((item) => Number(item[field] || 0)));
    const axisMax = Math.max(maxValue, Math.ceil(maxValue / 4 / 1000000) * 1000000 * 4);
    const xAt = (index) => margin.left + (items.length < 2 ? plotWidth / 2 : index / (items.length - 1) * plotWidth);
    const yAt = (value) => margin.top + plotHeight - Number(value || 0) / axisMax * plotHeight;
    const svg = svgElement('svg', {viewBox: `0 0 ${width} ${height}`, role: 'img', 'aria-label': field === 'gross_revenue' ? 'Doanh số sản phẩm theo ngày' : 'Thu nhập tác giả theo ngày'});
    for (let tick = 0; tick <= 4; tick++) {
      const y = margin.top + plotHeight - tick / 4 * plotHeight;
      svgElement('line', {x1: margin.left, y1: y, x2: width - margin.right, y2: y, class: 'chart-gridline'}, svg);
      const label = svgElement('text', {x: margin.left - 8, y: y + 4, 'text-anchor': 'end', class: 'chart-axis-label'}, svg);
      label.textContent = axisMax >= 1000000 ? `${(axisMax * tick / 4 / 1000000).toFixed(0)} tr` : count(axisMax * tick / 4);
    }
    const points = items.map((item, index) => `${xAt(index)},${yAt(item[field])}`).join(' ');
    svgElement('polyline', {points, class: colorClass}, svg);
    items.forEach((item, index) => {
      const circle = svgElement('circle', {cx: xAt(index), cy: yAt(item[field]), r: items.length > 18 ? 2.8 : 4, class: `${colorClass}-point`}, svg);
      const title = svgElement('title', {}, circle); title.textContent = `${item.date_value}: ${money(item[field])}`;
    });
    const stride = Math.max(1, Math.ceil(items.length / 6));
    items.forEach((item, index) => {
      if (index % stride !== 0 && index !== items.length - 1) return;
      const label = svgElement('text', {x: xAt(index), y: height - 10, 'text-anchor': 'middle', class: 'chart-axis-label'}, svg);
      label.textContent = item.date_value.slice(5);
    });
    host.append(svg);
  }

  function renderProducts(items) {
    const host = $('financial-products-chart'); host.replaceChildren();
    if (!items?.length) {
      const empty = document.createElement('p'); empty.className = 'dashboard-empty';
      empty.textContent = 'Chưa có sản phẩm phát sinh đơn trong khoảng ngày này.'; host.append(empty); return;
    }
    const max = Math.max(1, ...items.map((item) => Number(item.author_income || 0)));
    for (const item of items) {
      const row = document.createElement('div'); row.className = 'author-product-rank';
      const heading = document.createElement('div'); heading.className = 'author-product-rank-heading';
      const name = document.createElement('span'); name.textContent = item.name;
      const value = document.createElement('b'); value.textContent = money(item.author_income);
      heading.append(name, value);
      const track = document.createElement('div'); track.className = 'author-product-rank-track';
      const fill = document.createElement('i'); fill.style.width = `${Math.max(2, Number(item.author_income || 0) / max * 100)}%`; track.append(fill);
      const detail = document.createElement('small'); detail.textContent = `${count(item.paid_orders)} đơn · doanh số ${money(item.gross_revenue)}`;
      row.append(heading, track, detail); host.append(row);
    }
  }

  async function load() {
    const error = $('financial-error'); error.hidden = true;
    const params = new URLSearchParams({from: $('financial-from').value, to: $('financial-to').value});
    try {
      const response = await fetch(`/author/api/financial?${params}`, {headers: {Accept: 'application/json'}});
      if (!response.ok) throw new Error('Không tải được số liệu. Hãy kiểm tra khoảng ngày rồi thử lại.');
      const data = await response.json();
      const gross = Number(data.summary.gross_revenue || 0);
      const income = Number(data.summary.author_income || 0);
      const paidOrders = Number(data.summary.paid_orders || 0);
      setText('financial-orders', count(paidOrders));
      setText('financial-gross', money(gross));
      setText('financial-income', money(income));
      setText('financial-top-income', money(data.products.length
        ? Math.max(...data.products.map((product) => Number(product.author_income || 0))) : 0));
      setText('financial-average-order', money(paidOrders ? gross / paidOrders : 0));
      setText('financial-share-rate', gross ? `${(income / gross * 100).toFixed(1)}%` : '—');
      renderLine('financial-revenue-chart', data.daily, 'gross_revenue', 'line-author-gross');
      renderLine('financial-income-chart', data.daily, 'author_income', 'line-author-income');
      renderProducts(data.products);
    } catch (cause) {
      error.textContent = cause.message || 'Không tải được số liệu.';
      error.hidden = false;
    }
  }

  setLast30Days();
  $('author-financial-filter').addEventListener('submit', (event) => { event.preventDefault(); load(); });
  $('financial-reset').addEventListener('click', () => { setLast30Days(); load(); });
  load();
})();
