/* Shared helpers for every page. Exposes a single global: PDM */
const PDM = (() => {
    const csrfToken = document.querySelector('meta[name="_csrf"]')?.content;
    const csrfHeader = document.querySelector('meta[name="_csrf_header"]')?.content;
    const isEngineer = document.body.dataset.engineer === 'true';

    async function api(method, url, body) {
        const headers = {'Accept': 'application/json'};
        if (body !== undefined) headers['Content-Type'] = 'application/json';
        if (method !== 'GET' && csrfToken) headers[csrfHeader] = csrfToken;   // session + CSRF (dashboard)
        const res = await fetch(url, {method, headers, credentials: 'same-origin',
            body: body !== undefined ? JSON.stringify(body) : undefined});
        if (res.status === 401) { window.location = '/login'; throw new Error('Session expired'); }
        if (res.status === 204) return null;
        const text = await res.text();
        let data = null;
        try { data = text ? JSON.parse(text) : null; } catch (e) { /* not JSON */ }
        if (!res.ok) throw new Error((data && (data.message || data.error)) || ('HTTP ' + res.status));
        return data;
    }

    const esc = s => String(s ?? '').replace(/[&<>"']/g,
        c => ({'&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;'}[c]));
    const pct = p => (p == null ? '-' : (p * 100).toFixed(0) + '%');
    const num = (v, d = 1) => (v == null ? '-' : Number(v).toFixed(d));
    const time = iso => iso ? new Date(iso).toLocaleTimeString() : '-';
    const dateTime = iso => iso ? new Date(iso).toLocaleString() : '-';
    function ago(iso) {
        if (!iso) return 'never';
        const s = Math.max(0, Math.round((Date.now() - new Date(iso)) / 1000));
        if (s < 60) return s + 's ago';
        if (s < 3600) return Math.round(s / 60) + 'm ago';
        return Math.round(s / 3600) + 'h ago';
    }

    const STATUS_CLASS = {HEALTHY: 'success', WARNING: 'warning text-dark', CRITICAL: 'danger', MAINTENANCE: 'secondary'};
    const statusBadge = s => `<span class="badge bg-${STATUS_CLASS[s] || 'secondary'}">${esc(s)}</span>`;
    const SEV_CLASS = {HIGH: 'warning text-dark', CRITICAL: 'danger'};
    const sevBadge = s => `<span class="badge bg-${SEV_CLASS[s] || 'secondary'}">${esc(s)}</span>`;
    const ALERT_CLASS = {OPEN: 'danger', ACKNOWLEDGED: 'warning text-dark', RESOLVED: 'success'};
    const alertStatusBadge = s => `<span class="badge bg-${ALERT_CLASS[s] || 'secondary'}">${esc(s)}</span>`;
    const healthColor = h => h >= 75 ? 'bg-success' : (h >= 45 ? 'bg-warning' : 'bg-danger');

    function toast(message, kind = 'dark') {
        const host = document.getElementById('toasts');
        if (!host) return;
        const el = document.createElement('div');
        el.className = `toast align-items-center text-bg-${kind} border-0`;
        el.innerHTML = `<div class="d-flex"><div class="toast-body">${esc(message)}</div>
            <button type="button" class="btn-close btn-close-white me-2 m-auto" data-bs-dismiss="toast"></button></div>`;
        host.appendChild(el);
        const t = new bootstrap.Toast(el, {delay: 4000});
        el.addEventListener('hidden.bs.toast', () => el.remove());
        t.show();
    }

    /** Polls fn() now and then every `ms`; a failing poll never stops the loop. */
    function poll(fn, ms) {
        const run = async () => { try { await fn(); } catch (e) { console.warn('poll failed:', e.message); } };
        run();
        return setInterval(run, ms);
    }

    async function refreshNavAlertCount() {
        try {
            const s = await api('GET', '/api/dashboard/summary');
            const b = document.getElementById('navAlertCount');
            if (b) { b.textContent = s.openAlerts; b.classList.toggle('d-none', s.openAlerts === 0); }
        } catch (e) { /* ignore */ }
    }

    // Charts use a shared, readable style
    function lineChart(canvas, datasets, opts = {}) {
        return new Chart(canvas, {
            type: 'line',
            data: {labels: [], datasets: datasets.map(d => ({tension: .25, pointRadius: 0, borderWidth: 2, ...d}))},
            options: {
                responsive: true, maintainAspectRatio: false, animation: false,
                interaction: {mode: 'index', intersect: false},
                plugins: {legend: {display: datasets.length > 1}},
                scales: {x: {ticks: {maxTicksLimit: 6}}, ...(opts.scales || {})}
            }
        });
    }

    return {api, esc, pct, num, time, dateTime, ago, statusBadge, sevBadge, alertStatusBadge,
        healthColor, toast, poll, lineChart, refreshNavAlertCount, isEngineer};
})();

if (!location.pathname.startsWith('/dashboard')) PDM.poll(PDM.refreshNavAlertCount, 15000);
