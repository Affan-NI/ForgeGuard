(() => {
    const id = Number(document.body.dataset.machineId);
    const $ = i => document.getElementById(i);

    const risk = PDM.lineChart($('riskChart'),
        [{label: 'P(failure)', data: [], borderColor: '#dc3545', backgroundColor: 'rgba(220,53,69,.12)', fill: true}],
        {scales: {y: {min: 0, max: 1}}});
    const mech = PDM.lineChart($('mechChart'),
        [{label: 'Torque [Nm]', data: [], borderColor: '#0d6efd', yAxisID: 'y'},
         {label: 'Speed [rpm]', data: [], borderColor: '#6f42c1', yAxisID: 'y1'}],
        {scales: {y: {position: 'left'}, y1: {position: 'right', grid: {drawOnChartArea: false}}}});
    const temp = PDM.lineChart($('tempChart'),
        [{label: 'Air [K]', data: [], borderColor: '#20c997'}, {label: 'Process [K]', data: [], borderColor: '#fd7e14'}]);
    const wear = PDM.lineChart($('wearChart'),
        [{label: 'Tool wear [min]', data: [], borderColor: '#795548'}]);

    async function load() {
        const [m, rows, alerts, logs] = await Promise.all([
            PDM.api('GET', `/api/machines/${id}`),
            PDM.api('GET', `/api/sensors/machine/${id}?limit=80`),
            PDM.api('GET', `/api/alerts?machineId=${id}&limit=10`),
            PDM.api('GET', `/api/maintenance?machineId=${id}&limit=10`)]);

        $('title').textContent = `${m.machineCode} - ${m.name}`;
        $('statusBadge').outerHTML = PDM.statusBadge(m.status).replace('<span', '<span id="statusBadge"');
        $('meta').textContent = `Variant ${m.type} | ${m.location || 'no location'} | health ${PDM.num(m.healthScore, 0)} | last reading ${PDM.ago(m.lastReadingAt)}`;

        const labels = rows.map(r => PDM.time(r.timestamp));
        const fill = (chart, ...series) => {
            chart.data.labels = labels;
            series.forEach((s, i) => chart.data.datasets[i].data = s);
            chart.update();
        };
        fill(risk, rows.map(r => r.failureProbability));
        fill(mech, rows.map(r => r.torque), rows.map(r => r.rotationalSpeed));
        fill(temp, rows.map(r => r.airTemperature), rows.map(r => r.processTemperature));
        fill(wear, rows.map(r => r.toolWear));

        $('readingTable').querySelector('tbody').innerHTML = rows.slice().reverse().slice(0, 25).map(r => `
            <tr class="${r.alertRaised ? 'table-danger' : ''}">
                <td>${PDM.time(r.timestamp)}</td><td>${PDM.num(r.airTemperature)}</td><td>${PDM.num(r.processTemperature)}</td>
                <td>${PDM.num(r.rotationalSpeed, 0)}</td><td>${PDM.num(r.torque)}</td><td>${PDM.num(r.toolWear, 0)}</td>
                <td class="mono">${PDM.pct(r.failureProbability)}</td><td>${PDM.esc(r.predictedMode || '')}</td></tr>`).join('');

        $('alertList').innerHTML = alerts.map(a => `
            <li class="list-group-item small">${PDM.sevBadge(a.severity)} ${PDM.alertStatusBadge(a.status)}
                ${PDM.esc(a.predictedModeName || 'Failure risk')} - ${PDM.pct(a.peakProbability)} (${PDM.ago(a.createdAt)})</li>`).join('')
            || '<li class="list-group-item text-muted small">No alerts.</li>';
        $('logList').innerHTML = logs.map(l => `
            <li class="list-group-item small"><strong>${PDM.esc(l.type)}</strong> by ${PDM.esc(l.performedBy)} - ${PDM.dateTime(l.performedAt)}
                <div>${PDM.esc(l.description)}${l.downtimeMinutes != null ? ` <em>(${l.downtimeMinutes} min down)</em>` : ''}</div></li>`).join('')
            || '<li class="list-group-item text-muted small">No maintenance recorded.</li>';
    }

    if ($('logSave')) {
        $('logSave').addEventListener('click', async () => {
            $('logError').textContent = '';
            try {
                await PDM.api('POST', '/api/maintenance', {
                    machineId: id, type: $('logType').value, description: $('logDesc').value,
                    downtimeMinutes: $('logDowntime').value === '' ? null : Number($('logDowntime').value)});
                $('logDesc').value = ''; $('logDowntime').value = '';
                PDM.toast('Maintenance logged', 'success'); load();
            } catch (e) { $('logError').textContent = e.message; }
        });
    }
    PDM.poll(load, 5000);
})();
