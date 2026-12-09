(() => {
    let machines = [];
    let selectedId = null;
    let riskChart, statusChart;

    riskChart = PDM.lineChart(document.getElementById('riskChart'),
        [{label: 'Failure probability', data: [], borderColor: '#dc3545', backgroundColor: 'rgba(220,53,69,.12)', fill: true}],
        {scales: {y: {min: 0, max: 1}}});
    statusChart = new Chart(document.getElementById('statusChart'), {
        type: 'doughnut',
        data: {labels: ['Healthy', 'Warning', 'Critical', 'Maintenance'],
               datasets: [{data: [0, 0, 0, 0], backgroundColor: ['#198754', '#ffc107', '#dc3545', '#6c757d']}]},
        options: {responsive: true, maintainAspectRatio: false, animation: false,
                  plugins: {legend: {position: 'right'}}}
    });

    const $ = id => document.getElementById(id);

    function renderSummary(s) {
        $('kTotal').textContent = s.totalMachines;
        $('kHealthy').textContent = s.healthy;
        $('kWarning').textContent = s.warning;
        $('kCritical').textContent = s.critical;
        $('kAlerts').textContent = s.openAlerts;
        $('kHealth').textContent = PDM.num(s.averageHealth, 0) + '%';
        $('latAvg').textContent = s.latency.samples ? s.latency.avgMs + ' ms' : '-';
        $('latP50').textContent = s.latency.samples ? s.latency.p50Ms + ' ms' : '-';
        $('latP95').textContent = s.latency.samples ? s.latency.p95Ms + ' ms' : '-';
        $('latMax').textContent = s.latency.samples ? s.latency.maxMs + ' ms' : '-';
        $('readingsHour').textContent = s.readingsLastHour;
        const ml = $('mlStatus');
        ml.textContent = s.predictionServiceUp ? 'UP' : 'DOWN / idle';
        ml.className = 'badge ' + (s.predictionServiceUp ? 'bg-success' : 'bg-danger');
        $('mlVersion').textContent = s.modelVersion ? 'model v' + s.modelVersion : '';
        statusChart.data.datasets[0].data = [s.healthy, s.warning, s.critical, s.maintenance];
        statusChart.update();
        const nb = $('navAlertCount');
        nb.textContent = s.openAlerts; nb.classList.toggle('d-none', s.openAlerts === 0);
    }

    function renderMachines() {
        const body = document.querySelector('#machineTable tbody');
        body.innerHTML = machines.map(m => `
            <tr class="clickable ${m.id === selectedId ? 'selected' : ''}" data-id="${m.id}">
                <td><a href="/machines/${m.id}" onclick="event.stopPropagation()"><strong>${PDM.esc(m.machineCode)}</strong></a>
                    <div class="small text-muted">${PDM.esc(m.name)}</div></td>
                <td>${PDM.esc(m.type)}</td>
                <td>${PDM.statusBadge(m.status)}</td>
                <td><div class="progress health-bar"><div class="progress-bar ${PDM.healthColor(m.healthScore)}" style="width:${m.healthScore}%"></div></div>
                    <small class="mono">${PDM.num(m.healthScore, 0)}</small></td>
                <td class="mono">${PDM.pct(m.lastFailureProbability)}</td>
                <td class="small text-muted">${PDM.ago(m.lastReadingAt)}</td>
            </tr>`).join('');
        body.querySelectorAll('tr').forEach(tr => tr.addEventListener('click', () => select(Number(tr.dataset.id))));
    }

    async function loadChart() {
        if (selectedId == null) return;
        const m = machines.find(x => x.id === selectedId);
        $('chartMachine').textContent = m ? `${m.machineCode} - ${m.name}` : '';
        const rows = await PDM.api('GET', `/api/sensors/machine/${selectedId}?limit=60`);
        riskChart.data.labels = rows.map(r => PDM.time(r.timestamp));
        riskChart.data.datasets[0].data = rows.map(r => r.failureProbability);
        riskChart.update();
    }

    function select(id) { selectedId = id; renderMachines(); loadChart().catch(() => {}); }

    function renderAlerts(alerts) {
        const ul = $('alertList');
        if (!alerts.length) { ul.innerHTML = '<li class="list-group-item text-muted">No active alerts &#10003;</li>'; return; }
        ul.innerHTML = alerts.slice(0, 8).map(a => `
            <li class="list-group-item alert-item">
                <div class="d-flex justify-content-between">
                    <strong>${PDM.esc(a.machineCode)}</strong>
                    <span>${PDM.sevBadge(a.severity)} ${PDM.alertStatusBadge(a.status)}</span>
                </div>
                <div class="small">${PDM.esc(a.predictedModeName || 'Failure risk')} &middot; ${PDM.pct(a.peakProbability)} peak
                    &middot; ${a.occurrenceCount}&times; &middot; ${PDM.ago(a.createdAt)}</div>
                <div class="mt-1">
                    ${a.status === 'OPEN' ? `<button class="btn btn-outline-secondary btn-sm py-0" data-ack="${a.id}">Acknowledge</button>` : ''}
                    ${PDM.isEngineer ? `<button class="btn btn-outline-success btn-sm py-0" data-resolve="${a.id}">Resolve</button>` : ''}
                </div>
            </li>`).join('');
        ul.querySelectorAll('[data-ack]').forEach(b => b.addEventListener('click', async () => {
            try { await PDM.api('POST', `/api/alerts/${b.dataset.ack}/acknowledge`); refresh(); }
            catch (e) { PDM.toast(e.message, 'danger'); }
        }));
        ul.querySelectorAll('[data-resolve]').forEach(b => b.addEventListener('click', async () => {
            const note = prompt('What was done to resolve this alert?', '');
            if (note === null) return;
            try { await PDM.api('POST', `/api/alerts/${b.dataset.resolve}/resolve`, {note}); PDM.toast('Alert resolved', 'success'); refresh(); }
            catch (e) { PDM.toast(e.message, 'danger'); }
        }));
    }

    async function refresh() {
        const [summary, ms, alerts] = await Promise.all([
            PDM.api('GET', '/api/dashboard/summary'),
            PDM.api('GET', '/api/machines'),
            PDM.api('GET', '/api/alerts?active=true&limit=50')]);
        machines = ms;
        if (selectedId == null && machines.length) selectedId = machines[0].id;
        renderSummary(summary); renderMachines(); renderAlerts(alerts);
        $('lastUpdate').textContent = 'updated ' + new Date().toLocaleTimeString();
        const sel = $('injectMachine');
        if (sel && sel.options.length !== machines.length) {
            sel.innerHTML = machines.map(m => `<option value="${m.id}">${PDM.esc(m.machineCode)}</option>`).join('');
        }
        await loadChart();
    }

    // ---- simulator controls (engineers only; elements absent for operators)
    async function simStatus() {
        const badge = $('simBadge');
        if (!badge) return;
        const s = await PDM.api('GET', '/api/simulator');
        badge.textContent = s.running ? 'running' : 'stopped';
        badge.className = 'badge ms-1 ' + (s.running ? 'bg-success' : 'bg-secondary');
    }
    if ($('simStart')) {
        $('simStart').addEventListener('click', async () => { await PDM.api('POST', '/api/simulator/start'); simStatus(); });
        $('simStop').addEventListener('click', async () => { await PDM.api('POST', '/api/simulator/stop'); simStatus(); });
        $('injectBtn').addEventListener('click', async () => {
            try {
                const r = await PDM.api('POST', '/api/simulator/inject',
                    {machineId: Number($('injectMachine').value), mode: $('injectMode').value});
                PDM.toast(`Injected: risk ${PDM.pct(r.reading.failureProbability)}` +
                    (r.alertRaised ? ' - ALERT raised' : (r.alertId ? ' - folded into open alert' : ' - below alert threshold')),
                    r.alertRaised ? 'danger' : 'dark');
                refresh();
            } catch (e) { PDM.toast(e.message, 'danger'); }
        });
        PDM.poll(simStatus, 10000);
    }

    PDM.poll(refresh, 5000);
})();
