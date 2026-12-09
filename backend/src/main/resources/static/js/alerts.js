(() => {
    const $ = i => document.getElementById(i);
    const body = document.querySelector('#alertTable tbody');
    let resolveId = null;
    const modal = () => bootstrap.Modal.getOrCreateInstance($('resolveModal'));

    function url() {
        const f = $('filter').value;
        if (f === 'active') return '/api/alerts?active=true&limit=200';
        if (f === 'all') return '/api/alerts?limit=200';
        return `/api/alerts?status=${f}&limit=200`;
    }

    async function load() {
        const alerts = await PDM.api('GET', url());
        body.innerHTML = alerts.map(a => `
            <tr>
                <td>${a.id}</td><td class="small">${PDM.dateTime(a.createdAt)}</td>
                <td><a href="/machines/${a.machineId}"><strong>${PDM.esc(a.machineCode)}</strong></a></td>
                <td>${PDM.esc(a.predictedModeName || 'Unspecified')}</td>
                <td class="mono">${PDM.pct(a.peakProbability)}</td>
                <td>${PDM.sevBadge(a.severity)}</td><td>${PDM.alertStatusBadge(a.status)}</td>
                <td>${a.occurrenceCount}</td>
                <td class="text-end text-nowrap">
                    ${a.status === 'OPEN' ? `<button class="btn btn-outline-secondary btn-sm py-0" data-ack="${a.id}">Acknowledge</button>` : ''}
                    ${PDM.isEngineer && a.status !== 'RESOLVED' ? `<button class="btn btn-outline-success btn-sm py-0" data-resolve="${a.id}">Resolve</button>` : ''}
                    ${a.status === 'RESOLVED' ? `<span class="small text-muted" title="${PDM.esc(a.resolutionNote || '')}">by ${PDM.esc(a.resolvedBy || '')}</span>` : ''}
                </td>
            </tr>`).join('') || '<tr><td colspan="9" class="text-muted">Nothing here.</td></tr>';
        body.querySelectorAll('[data-ack]').forEach(b => b.addEventListener('click', async () => {
            try { await PDM.api('POST', `/api/alerts/${b.dataset.ack}/acknowledge`); load(); }
            catch (e) { PDM.toast(e.message, 'danger'); }
        }));
        body.querySelectorAll('[data-resolve]').forEach(b => b.addEventListener('click', () => {
            resolveId = b.dataset.resolve; $('resolveId').textContent = '#' + resolveId;
            $('resolveNote').value = ''; $('resolveDowntime').value = ''; modal().show();
        }));
    }

    $('resolveConfirm').addEventListener('click', async () => {
        try {
            await PDM.api('POST', `/api/alerts/${resolveId}/resolve`, {
                note: $('resolveNote').value,
                downtimeMinutes: $('resolveDowntime').value === '' ? null : Number($('resolveDowntime').value)});
            modal().hide(); PDM.toast('Alert resolved', 'success'); load();
        } catch (e) { PDM.toast(e.message, 'danger'); }
    });
    $('filter').addEventListener('change', load);
    PDM.poll(load, 5000);
})();
