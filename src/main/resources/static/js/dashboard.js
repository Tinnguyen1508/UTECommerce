(() => {
  const $ = (id) => document.getElementById(id);
  const svgNs = 'http://www.w3.org/2000/svg';
  const money = (value) => new Intl.NumberFormat('vi-VN').format(Number(value || 0)) + ' ₫';
  const compactMoney = (value) => {
    const amount = Number(value || 0);
    if (amount >= 1_000_000_000) return `${(amount / 1_000_000_000).toFixed(1)} tỷ`;
    if (amount >= 1_000_000) return `${(amount / 1_000_000).toFixed(0)} tr`;
    return `${Math.round(amount / 1000)} k`;
  };
  const count = (value) => new Intl.NumberFormat('vi-VN').format(Number(value || 0));
  const today = new Date();
  const toDateInput = (date) => new Date(date.getTime() - date.getTimezoneOffset() * 60000).toISOString().slice(0, 10);
  const start = new Date(today); start.setDate(today.getDate() - 29);
  $('dash-from').value = toDateInput(start); $('dash-to').value = toDateInput(today);

  function element(name, attrs = {}, parent) {
    const node = document.createElementNS(svgNs, name);
    for (const [key, value] of Object.entries(attrs)) node.setAttribute(key, String(value));
    if (parent) parent.append(node);
    return node;
  }

  function emptyChart(target, message) {
    const host = $(target); host.replaceChildren();
    const empty = document.createElement('p'); empty.className = 'dashboard-empty'; empty.textContent = message;
    host.append(empty);
  }

  function groupRevenue(items) {
    const period = $('dash-period').value;
    const rangeStart = new Date(`${$('dash-from').value}T00:00:00`);
    const groups = new Map();
    for (const item of items || []) {
      const date = new Date(`${item.date_value}T00:00:00`);
      let key; let label;
      if (period === 'month') {
        key = `${date.getFullYear()}-${date.getMonth()}`;
        label = `${String(date.getMonth() + 1).padStart(2, '0')}/${date.getFullYear()}`;
      } else {
        const week = Math.floor((date - rangeStart) / (7 * 24 * 60 * 60 * 1000));
        key = String(week);
        label = `Tuần ${week + 1}`;
      }
      if (!groups.has(key)) groups.set(key, {label, revenue: 0, author_share: 0, affiliate_share: 0, platform_share: 0});
      const row = groups.get(key);
      for (const field of ['revenue', 'author_share', 'affiliate_share', 'platform_share']) row[field] += Number(item[field] || 0);
    }
    return [...groups.values()];
  }

  function renderRevenue(items) {
    const host = $('chart-revenue'); host.replaceChildren();
    const groups = groupRevenue(items);
    if (!groups.length) return emptyChart('chart-revenue', 'Chưa có đơn thanh toán trong khoảng đã chọn.');
    const width = Math.max(560, groups.length * 82 + 76); const height = 260;
    const margin = {top: 12, right: 12, bottom: 36, left: 55};
    const plotWidth = width - margin.left - margin.right; const plotHeight = height - margin.top - margin.bottom;
    const max = Math.max(1, ...groups.map((item) => item.revenue));
    const svg = element('svg', {viewBox: `0 0 ${width} ${height}`, role: 'img', 'aria-label': 'Doanh thu đã thanh toán chia theo phần sàn, tác giả và Affiliate'});
    const axisMax = Math.ceil(max / 4 / 1000000) * 1000000 * 4 || max;
    for (let tick = 0; tick <= 4; tick++) {
      const y = margin.top + plotHeight - tick / 4 * plotHeight;
      element('line', {x1: margin.left, y1: y, x2: width - margin.right, y2: y, class: 'chart-gridline'}, svg);
      const label = element('text', {x: margin.left - 8, y: y + 4, 'text-anchor': 'end', class: 'chart-axis-label'}, svg);
      label.textContent = compactMoney(axisMax * tick / 4);
    }
    const slot = plotWidth / groups.length; const barWidth = Math.min(38, slot * .52);
    const series = [
      {key: 'platform_share', className: 'bar-platform'},
      {key: 'author_share', className: 'bar-author'},
      {key: 'affiliate_share', className: 'bar-affiliate'}
    ];
    groups.forEach((item, index) => {
      let cursorY = margin.top + plotHeight;
      const x = margin.left + index * slot + (slot - barWidth) / 2;
      for (const field of series) {
        const value = Number(item[field.key] || 0);
        const segmentHeight = value / axisMax * plotHeight;
        if (segmentHeight > 0) {
          const rect = element('rect', {x, y: cursorY - segmentHeight, width: barWidth, height: segmentHeight, rx: 3, class: field.className}, svg);
          const title = element('title', {}, rect); title.textContent = `${item.label} · ${money(value)}`;
          cursorY -= segmentHeight;
        }
      }
      const label = element('text', {x: x + barWidth / 2, y: height - 13, 'text-anchor': 'middle', class: 'chart-axis-label'}, svg);
      label.textContent = item.label;
      const total = element('text', {x: x + barWidth / 2, y: Math.max(margin.top + 10, cursorY - 7), 'text-anchor': 'middle', class: 'chart-bar-value'}, svg);
      total.textContent = compactMoney(item.revenue);
    });
    host.append(svg);
  }

  function renderActivity(items) {
    const host = $('chart-activity'); host.replaceChildren();
    if (!items?.length) return emptyChart('chart-activity', 'Chưa có lượt tải hoặc kích hoạt trong khoảng đã chọn.');
    const width = 700; const height = 270; const margin = {top: 14, right: 18, bottom: 35, left: 43};
    const plotWidth = width - margin.left - margin.right; const plotHeight = height - margin.top - margin.bottom;
    const max = Math.max(1, ...items.flatMap((item) => [Number(item.downloads || 0), Number(item.activations || 0)]));
    const svg = element('svg', {viewBox: `0 0 ${width} ${height}`, role: 'img', 'aria-label': 'Lượt tải và kích hoạt license theo ngày'});
    for (let tick = 0; tick <= 4; tick++) {
      const y = margin.top + plotHeight - tick / 4 * plotHeight;
      element('line', {x1: margin.left, y1: y, x2: width - margin.right, y2: y, class: 'chart-gridline'}, svg);
      const label = element('text', {x: margin.left - 8, y: y + 4, 'text-anchor': 'end', class: 'chart-axis-label'}, svg);
      label.textContent = count(max * tick / 4);
    }
    const xAt = (index) => margin.left + (items.length < 2 ? plotWidth / 2 : index / (items.length - 1) * plotWidth);
    const yAt = (value) => margin.top + plotHeight - Number(value || 0) / max * plotHeight;
    for (const series of [
      {key: 'downloads', className: 'line-download', pointClass: 'point-download'},
      {key: 'activations', className: 'line-activation', pointClass: 'point-activation'}
    ]) {
      const points = items.map((item, index) => `${xAt(index)},${yAt(item[series.key])}`).join(' ');
      element('polyline', {points, class: series.className}, svg);
      items.forEach((item, index) => {
        const circle = element('circle', {cx: xAt(index), cy: yAt(item[series.key]), r: items.length > 18 ? 2.7 : 4, class: series.pointClass}, svg);
        const title = element('title', {}, circle); title.textContent = `${item.activity_day}: ${count(item[series.key])}`;
      });
    }
    const stride = Math.max(1, Math.ceil(items.length / 6));
    items.forEach((item, index) => {
      if (index % stride !== 0 && index !== items.length - 1) return;
      const label = element('text', {x: xAt(index), y: height - 10, 'text-anchor': 'middle', class: 'chart-axis-label'}, svg);
      label.textContent = item.activity_day.slice(5);
    });
    host.append(svg);
  }

  function renderLeadFunnel(data) {
    const host = $('chart-leads'); host.replaceChildren();
    const leads = Number(data.leads || 0); const converted = Math.min(leads, Number(data.converted || 0));
    const rate = leads ? converted / leads * 100 : 0;
    const summary = document.createElement('div'); summary.className = 'lead-funnel-rate';
    const percentage = document.createElement('strong'); percentage.textContent = leads ? `${rate.toFixed(2)}%` : '—';
    const caption = document.createElement('span'); caption.textContent = 'lead chuyển thành đơn trả phí'; summary.append(percentage, caption);
    host.append(summary);
    const stages = [
      {label: 'Nhận tài nguyên miễn phí', value: leads, width: 100, className: 'funnel-leads'},
      {label: 'Mua trong 30 ngày', value: converted, width: rate, className: 'funnel-paid'}
    ];
    for (const stage of stages) {
      const row = document.createElement('div'); row.className = 'lead-funnel-stage';
      const head = document.createElement('div'); head.className = 'lead-funnel-label';
      const label = document.createElement('span'); label.textContent = stage.label;
      const value = document.createElement('b'); value.textContent = count(stage.value);
      head.append(label, value);
      const track = document.createElement('div'); track.className = 'lead-funnel-track';
      const fill = document.createElement('i'); fill.className = stage.className; fill.style.width = `${stage.width}%`; track.append(fill);
      row.append(head, track); host.append(row);
    }
  }

  function bars(target, items, value, formatter = (v) => v) {
    const host = $(target); host.replaceChildren();
    if (!items?.length) { host.textContent = 'Chưa có dữ liệu trong khoảng đã chọn.'; return; }
    const max = Math.max(1, ...items.map((item) => Number(value(item) || 0)));
    for (const item of items) {
      const row = document.createElement('div'); row.className = 'secondary-bar-row';
      const label = document.createElement('span'); label.textContent = String(item.event_type || '');
      const track = document.createElement('span'); track.className = 'secondary-bar-track';
      const fill = document.createElement('i'); fill.style.width = `${Math.max(2, Number(value(item) || 0) / max * 100)}%`; track.append(fill);
      const amount = document.createElement('b'); amount.textContent = formatter(value(item));
      row.append(label, track, amount); host.append(row);
    }
  }

  function renderSources(items) {
    const host = $('chart-sources'); host.replaceChildren();
    if (!items?.length) { host.textContent = 'Chưa có dữ liệu nguồn.'; return; }
    for (const source of items) {
      const row = document.createElement('div'); row.className = 'secondary-list-row';
      const name = document.createElement('span'); name.textContent = source.source;
      const details = document.createElement('b'); details.textContent = `${count(source.sessions)} session · ${count(source.paid_orders)} đơn · ${money(source.revenue)}`;
      row.append(name, details); host.append(row);
    }
  }

  function renderSafety(data) {
    const host = $('chart-safety'); host.replaceChildren();
    for (const [labelText, value] of [['Sự kiện bảo mật', data.security_events], ['Thanh toán thất bại', data.failed_payments], ['Click nghi vấn', data.suspicious_clicks]]) {
      const row = document.createElement('div'); row.className = 'secondary-list-row';
      const label = document.createElement('span'); label.textContent = labelText;
      const amount = document.createElement('b'); amount.textContent = count(value);
      row.append(label, amount); host.append(row);
    }
  }

  async function load() {
    const error = $('dash-error'); error.hidden = true;
    const params = new URLSearchParams({from: $('dash-from').value, to: $('dash-to').value, origin: $('dash-origin').value});
    if ($('dash-category').value) params.set('categoryId', $('dash-category').value);
    if ($('dash-channel').value.trim()) params.set('channel', $('dash-channel').value.trim());
    try {
      const response = await fetch(`/admin/api/dashboard?${params}`, {headers: {Accept: 'application/json'}});
      if (!response.ok) throw new Error('Không tải được dashboard. Kiểm tra bộ lọc ngày rồi thử lại.');
      const data = await response.json();
      $('kpi-revenue').textContent = money(data.revenue.revenue);
      $('kpi-orders').textContent = `${count(data.revenue.paid_orders)} đơn đã thanh toán`;
      $('kpi-platform').textContent = money(data.revenue.platform_share);
      $('kpi-author').textContent = money(data.revenue.author_share);
      $('kpi-affiliate').textContent = money(data.revenue.affiliate_share);
      $('kpi-downloads').textContent = count(Number(data.downloads.paid_downloads || 0) + Number(data.downloads.free_downloads || 0));
      $('kpi-download-detail').textContent = `${count(data.downloads.paid_downloads)} trả phí · ${count(data.downloads.free_downloads)} miễn phí`;
      $('kpi-activations').textContent = count(data.downloads.activations);
      const conversion = Number(data.leads.leads) ? Number(data.leads.converted) / Number(data.leads.leads) * 100 : null;
      $('kpi-conversion').textContent = conversion == null ? '—' : `${conversion.toFixed(2)}%`;
      $('kpi-conversion-detail').textContent = `${count(data.leads.converted)} / ${count(data.leads.leads)} lead đã mua`;
      renderRevenue(data.dailyRevenue);
      renderActivity(data.dailyActivity);
      $('activity-total').textContent = `${count(data.downloads.paid_downloads)} lượt tải trả phí · ${count(data.downloads.free_downloads)} lượt tải miễn phí · ${count(data.downloads.activations)} lần kích hoạt`;
      renderLeadFunnel(data.leads);
      bars('chart-funnel', data.funnel, (item) => Number(item.sessions || 0), count);
      renderSources(data.sources);
      renderSafety(data.safety);
    } catch (exception) {
      error.textContent = exception.message || 'Không tải được dữ liệu dashboard.';
      error.hidden = false;
    }
  }

  $('dash-filter').addEventListener('submit', (event) => { event.preventDefault(); load(); });
  $('dash-period').addEventListener('change', load);
  $('dash-reset').addEventListener('click', () => {
    const end = new Date(); const first = new Date(end); first.setDate(end.getDate() - 29);
    $('dash-from').value = toDateInput(first); $('dash-to').value = toDateInput(end);
    $('dash-category').value = ''; $('dash-channel').value = ''; $('dash-origin').value = 'ALL'; load();
  });
  load();
})();
