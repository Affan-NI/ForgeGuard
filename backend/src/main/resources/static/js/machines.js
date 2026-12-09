(() => {
    const body = document.querySelector('#machineTable tbody');
    const $ = id => document.getElementById(id);

    async function load() {
        const ms = await PDM.api('GET', '/api/machines');
        body.innerHTML = ms.map(m => `
            <tr>
                <td><a href="/machines/${m.id}"><strong>${PDM.esc(m.machineCode)}</strong></a></td>
                <td>${PDM.esc(m.name)}</td><td>${PDM.esc(m.type)}</td><td>${PDM.esc(m.location || '')}</td>
                <td>${PDM.statusBadge(m.status)}</td>
                <td class="mono">${PDM.num(m.healthScore, 0)}</td>
                <td>${m.simulated ? '<span class="badge bg-light text-dark border">simulated</span>' : '<span class="badge bg-light text-dark border">sensor</span>'}</td>
                <td class="text-end">${PDM.isEngineer ? `<button class="btn btn-outline-danger btn-sm py-0" data-del="${m.id}" data-name="${PDM.esc(m.machineCode)}">Delete</button>` : ''}</td>
            </tr>`).join('') || '<tr><td colspan="8" class="text-muted">No machines yet.</td></tr>';
        body.querySelectorAll('[data-del]').forEach(b => b.addEventListener('click', async () => {
            if (!confirm(`Delete ${b.dataset.name} together with its alerts, maintenance log and telemetry?`)) return;
            try { await PDM.api('DELETE', `/api/machines/${b.dataset.del}`); PDM.toast('Machine deleted', 'success'); load(); }
            catch (e) { PDM.toast(e.message, 'danger'); }
        }));
    }

    if ($('mSave')) {
        $('mSave').addEventListener('click', async () => {
            $('mError').textContent = '';
            try {
                await PDM.api('POST', '/api/machines', {
                    machineCode: $('mCode').value, name: $('mName').value, type: $('mType').value,
                    location: $('mLocation').value, simulated: $('mSim').checked});
                bootstrap.Modal.getInstance($('machineModal')).hide();
                ['mCode', 'mName', 'mLocation'].forEach(i => $(i).value = '');
                PDM.toast('Machine added', 'success'); load();
            } catch (e) { $('mError').textContent = e.message; }
        });
    }
    PDM.poll(load, 10000);
})();
