(() => {
    const $ = i => document.getElementById(i);
    const body = document.querySelector('#logTable tbody');

    async function load() {
        const logs = await PDM.api('GET', '/api/maintenance?limit=200');
        body.innerHTML = logs.map(l => `
            <tr><td class="small">${PDM.dateTime(l.performedAt)}</td>
                <td><a href="/machines/${l.machineId}">${PDM.esc(l.machineCode)}</a></td>
                <td><span class="badge bg-light text-dark border">${PDM.esc(l.type)}</span></td>
                <td>${PDM.esc(l.description)}</td>
                <td>${l.downtimeMinutes != null ? l.downtimeMinutes + ' min' : '-'}</td>
                <td>${PDM.esc(l.performedBy)}</td></tr>`).join('')
            || '<tr><td colspan="6" class="text-muted">No entries yet.</td></tr>';
    }

    async function loadMachines() {
        const sel = $('logMachine');
        if (!sel) return;
        const ms = await PDM.api('GET', '/api/machines');
        sel.innerHTML = ms.map(m => `<option value="${m.id}">${PDM.esc(m.machineCode)} - ${PDM.esc(m.name)}</option>`).join('');
    }

    if ($('logSave')) {
        $('logSave').addEventListener('click', async () => {
            $('logError').textContent = '';
            try {
                await PDM.api('POST', '/api/maintenance', {
                    machineId: Number($('logMachine').value), type: $('logType').value, description: $('logDesc').value,
                    downtimeMinutes: $('logDowntime').value === '' ? null : Number($('logDowntime').value)});
                $('logDesc').value = ''; $('logDowntime').value = '';
                PDM.toast('Entry added', 'success'); load();
            } catch (e) { $('logError').textContent = e.message; }
        });
    }
    loadMachines();
    PDM.poll(load, 10000);
})();
