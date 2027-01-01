(() => {
  const $ = (id) => document.getElementById(id);
  const money = (n) => new Intl.NumberFormat('vi-VN').format(Number(n || 0)) + ' VND';
  const today = new Date();
  const day = (date) => new Date(date.getTime() - date.getTimezoneOffset() * 60000).toISOString().slice(0, 10);
  const from = new Date(today); from.setDate(today.getDate() - 29);
  $('dash-from').value = day(from); $('dash-to').value = day(today);
  function bars(target, items, value, formatter = (v) => v) {
    const host = $(target); host.replaceChildren();
    if (!items?.length) { host.textContent = 'Chưa có dữ liệu trong khoảng đã chọn.'; return; }
    const max = Math.max(1, ...items.map((item) => Number(value(item) || 0)));
    for (const item of items) {
      const row = document.createElement('div'); row.className = 'chart-row';
      const label = document.createElement('span'); label.textContent = String(item.date_value ?? item.activity_day ?? item.event_type ?? item.source ?? '');
      const track = document.createElement('span'); track.className = 'chart-track';
      const fill = document.createElement('i'); fill.style.width = `${Math.max(2, Number(value(item) || 0) / max * 100)}%`; track.append(fill);
      const amount = document.createElement('b'); amount.textContent = formatter(value(item));
      row.title = `${label.textContent}: ${amount.textContent}`;
      row.append(label, track, amount); host.append(row);
    }
  }
  function stacked(target, items, fields, totalField) {
    const host = $(target); host.replaceChildren();
    if (!items?.length) { host.textContent = 'Chưa có dữ liệu trong khoảng đã chọn.'; return; }
    const total = (item) => typeof totalField === 'function' ? Number(totalField(item) || 0) : Number(item[totalField] || 0);
    const max = Math.max(1, ...items.map(total));
    for (const item of items) {
      const row = document.createElement('div'); row.className = 'chart-row';
      const label = document.createElement('span'); label.textContent = String(item.date_value ?? item.activity_day ?? '');
      const track = document.createElement('span'); track.className = 'chart-track chart-stacked';
      for (const field of fields) {
        const segment = document.createElement('i'); segment.className = `segment-${field.key}`;
        segment.style.width = `${Number(item[field.key] || 0) / max * 100}%`; track.append(segment);
      }
      const amount = document.createElement('b'); amount.textContent = totalField === 'revenue' ? money(item.revenue) : `${total(item)} lượt`;
      const formatSegment = (value) => totalField === 'revenue' ? money(value) : `${Number(value || 0)} lượt`;
      row.title = `${label.textContent} · ${fields.map((field) => `${field.label}: ${formatSegment(item[field.key])}`).join(' · ')}`;
      row.append(label, track, amount); host.append(row);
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
      $('kpi-revenue').textContent = money(data.revenue.revenue); $('kpi-orders').textContent = `${data.revenue.paid_orders} đơn PAID`;
      $('kpi-author').textContent = money(data.revenue.author_share); $('kpi-affiliate').textContent = money(data.revenue.affiliate_share); $('kpi-platform').textContent = money(data.revenue.platform_share);
      stacked('chart-revenue', data.dailyRevenue, [
        {key: 'author_share', label: 'Tác giả'}, {key: 'affiliate_share', label: 'Affiliate'}, {key: 'platform_share', label: 'Sàn'}
      ], 'revenue');
      stacked('chart-activity', data.dailyActivity, [
        {key: 'downloads', label: 'Tải'}, {key: 'activations', label: 'Kích hoạt'}
      ], (item) => Number(item.downloads) + Number(item.activations));
      $('activity-total').textContent = `Paid download: ${data.downloads.paid_downloads} · Free download: ${data.downloads.free_downloads} · Activation: ${data.downloads.activations}`;
      $('chart-leads').textContent = `Lead duy nhất: ${data.leads.leads} · Chuyển đổi: ${data.leads.converted} · Tỷ lệ: ${data.leads.leads ? (100 * data.leads.converted / data.leads.leads).toFixed(1) + '%' : 'N/A'}`;
      bars('chart-funnel', data.funnel, (x) => x.sessions, (v) => `${v} session`);
      const sources = $('chart-sources'); sources.replaceChildren();
      if (!data.sources.length) sources.textContent = 'Chưa có dữ liệu nguồn.';
      for (const source of data.sources) {
        const row = document.createElement('div'); row.className = 'metric-row';
        const button = document.createElement('button'); button.type = 'button'; button.className = 'text-button'; button.textContent = source.source; button.title = 'Lọc dashboard theo kênh này'; button.onclick = () => { $('dash-channel').value = source.source; load(); };
        const detail = document.createElement('b'); detail.textContent = `${source.sessions} session · ${source.paid_orders} đơn · ${money(source.revenue)}`;
        row.append(button, detail); sources.append(row);
      }
      const safety = data.safety; $('chart-safety').innerHTML = '';
      for (const [label, value] of [['Sự kiện bảo mật', safety.security_events], ['Thanh toán thất bại', safety.failed_payments], ['Click nghi vấn', safety.suspicious_clicks]]) {
        const row = document.createElement('div'); row.className = 'metric-row'; const span = document.createElement('span'); span.textContent = label; const b = document.createElement('b'); b.textContent = value; row.append(span,b); $('chart-safety').append(row);
      }
    } catch (e) { error.textContent = e.message; error.hidden = false; }
  }
  $('dash-filter').addEventListener('submit', (event) => { event.preventDefault(); load(); });
  $('dash-reset').addEventListener('click', () => { const end = new Date(); const start = new Date(end); start.setDate(end.getDate() - 29); $('dash-from').value = day(start); $('dash-to').value = day(end); $('dash-category').value = ''; $('dash-channel').value = ''; $('dash-origin').value = 'ALL'; load(); });
  load();
})();
