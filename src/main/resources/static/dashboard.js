/* ─── Cronos Dashboard JS ──────────────────────────────────────────── */
'use strict';

const API = '/api/v1';
let currentSection = 'dashboard';

// ── Boot ────────────────────────────────────────────────────────────
document.addEventListener('DOMContentLoaded', () => {
    startClock();
    loadDashboard();
    // Auto-refresh dashboard every 15s
    setInterval(() => {
        if (currentSection === 'dashboard') loadDashboard();
        if (currentSection === 'jobs')       loadJobs();
        if (currentSection === 'executions') loadExecutions();
        if (currentSection === 'workers')    loadWorkers();
    }, 15_000);
});

// ── Clock ────────────────────────────────────────────────────────────
function startClock() {
    const el = document.getElementById('topbar-time');
    const tick = () => {
        const now = new Date();
        el.textContent = now.toUTCString().replace(' GMT', ' UTC');
    };
    tick();
    setInterval(tick, 1000);
}

// ── Navigation ───────────────────────────────────────────────────────
function showSection(name, linkEl) {
    event && event.preventDefault();
    currentSection = name;

    // Hide all sections
    document.querySelectorAll('.section').forEach(s => s.classList.add('hidden'));
    // Show target
    const target = document.getElementById(`section-${name}`);
    if (target) target.classList.remove('hidden');

    // Update nav active
    document.querySelectorAll('.nav-item').forEach(n => n.classList.remove('active'));
    if (linkEl) linkEl.classList.add('active');

    // Update topbar
    const titles = { dashboard: ['Dashboard','System Overview'], jobs: ['Jobs','Manage Scheduled Jobs'],
                     executions: ['Executions','Execution History'], workers: ['Workers','Registered Worker Nodes'] };
    const [t, s] = titles[name] || ['Cronos', ''];
    document.getElementById('page-title').textContent = t;
    document.getElementById('page-subtitle').textContent = s;

    // Load data
    const loaders = { dashboard: loadDashboard, jobs: loadJobs, executions: loadExecutions, workers: loadWorkers };
    loaders[name]?.();
}

function refreshCurrent() {
    const icon = document.getElementById('refresh-icon');
    icon.style.transition = 'transform 0.5s';
    icon.style.transform = 'rotate(360deg)';
    setTimeout(() => { icon.style.transform = ''; }, 500);
    showSection(currentSection, document.getElementById(`nav-${currentSection}`));
}

// ── API Helpers ──────────────────────────────────────────────────────
async function apiFetch(path, opts = {}) {
    const res = await fetch(API + path, {
        headers: { 'Content-Type': 'application/json', ...opts.headers },
        ...opts
    });
    const json = await res.json();
    if (!res.ok || json.success === false) throw new Error(json.message || 'Request failed');
    return json.data;
}

// ── Dashboard ────────────────────────────────────────────────────────
async function loadDashboard() {
    try {
        const [jobsPage, execPage, workers] = await Promise.all([
            apiFetch('/jobs?size=200'),
            apiFetch('/executions?size=200'),
            apiFetch('/workers')
        ]);

        const jobs = jobsPage.content || [];
        const execs = execPage.content || [];

        // Stats
        document.getElementById('stat-total-jobs').textContent = jobs.length;
        const activeJobs = jobs.filter(j => j.status === 'ACTIVE').length;
        document.getElementById('stat-active-jobs').textContent = `${activeJobs} Active`;

        const activeWorkers = workers.filter(w => w.status === 'ACTIVE');
        document.getElementById('stat-workers').textContent = activeWorkers.length;
        const totalThreads = activeWorkers.reduce((a, w) => a + w.maxThreads, 0);
        document.getElementById('stat-worker-threads').textContent = `${totalThreads} threads available`;

        document.getElementById('stat-executions').textContent = execs.length;
        const completed = execs.filter(e => e.status === 'COMPLETED').length;
        document.getElementById('stat-success-rate').textContent = `${completed} Completed`;

        const failed = execs.filter(e => e.status === 'FAILED' || e.status === 'TIMEOUT').length;
        document.getElementById('stat-failed').textContent = failed;

        // Recent executions (last 10)
        const recent = [...execs].sort((a, b) => new Date(b.createdAt) - new Date(a.createdAt)).slice(0, 10);
        renderRecentExecs(recent);

        // Worker online status
        document.getElementById('node-label').textContent =
            activeWorkers.length > 0 ? `${activeWorkers.length} Node(s) Online` : 'No Active Nodes';

    } catch (err) {
        console.error('Dashboard load error:', err);
    }
}

function renderRecentExecs(execs) {
    const tbody = document.getElementById('recent-exec-body');
    if (!execs.length) {
        tbody.innerHTML = `<tr><td colspan="6" class="empty-row">No executions yet</td></tr>`;
        return;
    }
    tbody.innerHTML = execs.map(e => {
        const duration = (e.startedAt && e.finishedAt)
            ? formatDuration(new Date(e.finishedAt) - new Date(e.startedAt))
            : e.startedAt ? 'Running…' : '—';
        return `<tr>
            <td style="color:var(--text-primary);font-weight:500">${esc(e.jobName)}</td>
            <td>${statusBadge(e.status)}</td>
            <td class="mono">${esc(e.workerHost || '—')}</td>
            <td class="mono" style="font-size:11px">${formatTime(e.startedAt)}</td>
            <td class="mono">${duration}</td>
            <td style="text-align:center">${e.attemptNumber}</td>
        </tr>`;
    }).join('');
}

// ── Jobs ─────────────────────────────────────────────────────────────
async function loadJobs() {
    try {
        const page = await apiFetch('/jobs?size=100&sort=createdAt,desc');
        const jobs = page.content || [];
        renderJobsTable(jobs);
    } catch (err) {
        document.getElementById('jobs-body').innerHTML =
            `<tr><td colspan="7" class="empty-row">Failed to load jobs: ${esc(err.message)}</td></tr>`;
    }
}

function renderJobsTable(jobs) {
    const tbody = document.getElementById('jobs-body');
    if (!jobs.length) {
        tbody.innerHTML = `<tr><td colspan="7" class="empty-row">No jobs yet. Create one with "+ New Job".</td></tr>`;
        return;
    }
    tbody.innerHTML = jobs.map(j => `
        <tr>
            <td>
                <div style="font-weight:600;color:var(--text-primary)">${esc(j.name)}</div>
                <div style="font-size:11px;color:var(--text-muted)">${esc(j.description || '')}</div>
            </td>
            <td>${typeBadge(j.jobType)}</td>
            <td>${statusBadge(j.status)}</td>
            <td style="text-align:center">${priorityBadge(j.priority)}</td>
            <td class="mono" style="font-size:11px">${formatTime(j.nextRunAt)}</td>
            <td><div class="cmd-cell" title="${esc(j.command)}">${esc(j.command)}</div></td>
            <td>
                <div class="action-group">
                    <button class="btn-icon" onclick="triggerJob('${j.id}')" title="Trigger Now">▶ Run</button>
                    ${j.status === 'ACTIVE'
                        ? `<button class="btn-icon" onclick="pauseJob('${j.id}')" title="Pause">⏸</button>`
                        : j.status === 'PAUSED'
                        ? `<button class="btn-icon" onclick="resumeJob('${j.id}')" title="Resume">▶</button>`
                        : ''}
                    <button class="btn-icon danger" onclick="deleteJob('${j.id}')" title="Cancel">✕</button>
                </div>
            </td>
        </tr>
    `).join('');
}

async function triggerJob(id) {
    try {
        await apiFetch(`/jobs/${id}/trigger`, { method: 'POST' });
        showToast('Job triggered immediately!', 'success');
        loadJobs();
    } catch (err) { showToast(err.message, 'error'); }
}

async function pauseJob(id) {
    try {
        await apiFetch(`/jobs/${id}/pause`, { method: 'POST' });
        showToast('Job paused', 'success');
        loadJobs();
    } catch (err) { showToast(err.message, 'error'); }
}

async function resumeJob(id) {
    try {
        await apiFetch(`/jobs/${id}/resume`, { method: 'POST' });
        showToast('Job resumed', 'success');
        loadJobs();
    } catch (err) { showToast(err.message, 'error'); }
}

async function deleteJob(id) {
    if (!confirm('Cancel this job? This is irreversible.')) return;
    try {
        await apiFetch(`/jobs/${id}`, { method: 'DELETE' });
        showToast('Job cancelled', 'success');
        loadJobs();
    } catch (err) { showToast(err.message, 'error'); }
}

// ── Executions ───────────────────────────────────────────────────────
async function loadExecutions() {
    const filter = document.getElementById('exec-status-filter')?.value || '';
    const query = filter ? `?status=${filter}&size=50&sort=createdAt,desc` : `?size=50&sort=createdAt,desc`;
    try {
        const page = await apiFetch(`/executions${query}`);
        renderExecutions(page.content || []);
    } catch (err) {
        document.getElementById('executions-body').innerHTML =
            `<tr><td colspan="8" class="empty-row">Error: ${esc(err.message)}</td></tr>`;
    }
}

function renderExecutions(execs) {
    const tbody = document.getElementById('executions-body');
    if (!execs.length) {
        tbody.innerHTML = `<tr><td colspan="8" class="empty-row">No executions found</td></tr>`;
        return;
    }
    tbody.innerHTML = execs.map(e => `
        <tr>
            <td style="font-weight:500;color:var(--text-primary)">${esc(e.jobName)}</td>
            <td>${statusBadge(e.status)}</td>
            <td class="mono">${esc(e.workerHost || '—')}</td>
            <td style="text-align:center">#${e.attemptNumber}</td>
            <td class="mono" style="font-size:11px">${formatTime(e.scheduledFor)}</td>
            <td class="mono" style="font-size:11px">${formatTime(e.startedAt)}</td>
            <td class="mono" style="font-size:11px">${formatTime(e.finishedAt)}</td>
            <td style="text-align:center">
                ${e.exitCode !== null && e.exitCode !== undefined
                    ? `<span class="mono" style="color:${e.exitCode === 0 ? 'var(--green)' : 'var(--red)'}">${e.exitCode}</span>`
                    : '—'}
            </td>
        </tr>
    `).join('');
}

// ── Workers ──────────────────────────────────────────────────────────
async function loadWorkers() {
    try {
        const workers = await apiFetch('/workers');
        renderWorkers(workers);
    } catch (err) {
        document.getElementById('workers-grid').innerHTML =
            `<div class="empty-row">Failed to load workers: ${esc(err.message)}</div>`;
    }
}

function renderWorkers(workers) {
    const grid = document.getElementById('workers-grid');
    if (!workers.length) {
        grid.innerHTML = `<div class="empty-row">No workers registered yet.</div>`;
        return;
    }
    grid.innerHTML = workers.map(w => {
        const isAlive = w.status === 'ACTIVE';
        const hbAgo = w.lastHeartbeat ? Math.floor((Date.now() - new Date(w.lastHeartbeat)) / 1000) : null;
        return `
        <div class="worker-card">
            <div class="worker-header">
                <div>
                    <div class="worker-hostname">${esc(w.hostName)}</div>
                    <div class="worker-ip">${esc(w.ipAddress || '')}</div>
                </div>
                <span class="badge ${isAlive ? 'badge-active' : 'badge-failed'}">
                    ${isAlive ? '● ACTIVE' : '● DEAD'}
                </span>
            </div>
            <div class="worker-meta">
                <div class="worker-meta-row">
                    <span class="worker-meta-label">Max Threads</span>
                    <span class="worker-meta-value">${w.maxThreads}</span>
                </div>
                <div class="worker-meta-row">
                    <span class="worker-meta-label">Last Heartbeat</span>
                    <span class="worker-meta-value">${hbAgo !== null ? `${hbAgo}s ago` : '—'}</span>
                </div>
                <div class="worker-meta-row">
                    <span class="worker-meta-label">Registered</span>
                    <span class="worker-meta-value">${formatTime(w.registeredAt)}</span>
                </div>
            </div>
        </div>`;
    }).join('');
}

// ── Create Job Modal ─────────────────────────────────────────────────
function openCreateJobModal() {
    document.getElementById('modal-overlay').classList.remove('hidden');
    document.getElementById('create-job-form').reset();
    toggleJobTypeFields();
}

function closeModal() {
    document.getElementById('modal-overlay').classList.add('hidden');
}

function toggleJobTypeFields() {
    const type = document.getElementById('f-type').value;
    document.getElementById('cron-field').classList.toggle('hidden', type !== 'CRON');
    document.getElementById('schedule-field').classList.toggle('hidden', type !== 'ONE_TIME');
}

async function submitCreateJob(event) {
    event.preventDefault();
    const btn = document.getElementById('submit-btn');
    btn.textContent = 'Creating…';
    btn.disabled = true;

    const type = document.getElementById('f-type').value;
    let payload = null;
    const payloadStr = document.getElementById('f-payload').value.trim();
    if (payloadStr) {
        try { payload = JSON.parse(payloadStr); }
        catch { showToast('Payload must be valid JSON', 'error'); btn.textContent = 'Create Job'; btn.disabled = false; return; }
    }

    const body = {
        name:           document.getElementById('f-name').value,
        description:    document.getElementById('f-description').value,
        jobType:        type,
        cronExpression: type === 'CRON' ? document.getElementById('f-cron').value : null,
        scheduledAt:    type === 'ONE_TIME' ? new Date(document.getElementById('f-scheduled').value).toISOString() : null,
        command:        document.getElementById('f-command').value,
        priority:       parseInt(document.getElementById('f-priority').value),
        maxRetries:     parseInt(document.getElementById('f-retries').value),
        retryDelaySec:  parseInt(document.getElementById('f-retry-delay').value),
        timeoutSec:     parseInt(document.getElementById('f-timeout').value),
        payload
    };

    try {
        await apiFetch('/jobs', { method: 'POST', body: JSON.stringify(body) });
        closeModal();
        showToast(`Job "${body.name}" created!`, 'success');
        if (currentSection === 'jobs') loadJobs();
        else showSection('jobs', document.getElementById('nav-jobs'));
    } catch (err) {
        showToast(err.message, 'error');
    } finally {
        btn.textContent = 'Create Job';
        btn.disabled = false;
    }
}

// ── Helpers ──────────────────────────────────────────────────────────
function esc(str) {
    if (!str) return '';
    return String(str).replace(/&/g,'&amp;').replace(/</g,'&lt;').replace(/>/g,'&gt;').replace(/"/g,'&quot;');
}

function formatTime(iso) {
    if (!iso) return '—';
    const d = new Date(iso);
    return d.toLocaleString('en-GB', { timeZone: 'UTC', hour12: false }).replace(',', '');
}

function formatDuration(ms) {
    if (ms < 0) return '—';
    if (ms < 1000) return `${ms}ms`;
    if (ms < 60_000) return `${(ms/1000).toFixed(1)}s`;
    return `${Math.floor(ms/60000)}m ${Math.floor((ms%60000)/1000)}s`;
}

function statusBadge(status) {
    const map = {
        ACTIVE:    'badge-active',
        PAUSED:    'badge-paused',
        CANCELLED: 'badge-cancelled',
        COMPLETED: 'badge-completed',
        RUNNING:   'badge-running',
        FAILED:    'badge-failed',
        PENDING:   'badge-pending',
        TIMEOUT:   'badge-timeout',
    };
    return `<span class="badge ${map[status] || ''}">${esc(status)}</span>`;
}

function typeBadge(type) {
    const cls = type === 'CRON' ? 'badge-cron' : 'badge-one-time';
    return `<span class="badge ${cls}">${esc(type)}</span>`;
}

function priorityBadge(p) {
    const cls = p <= 3 ? 'p-high' : p <= 6 ? 'p-med' : 'p-low';
    return `<span class="priority-badge ${cls}">${p}</span>`;
}

function showToast(msg, type = 'success') {
    const t = document.getElementById('toast');
    t.textContent = (type === 'success' ? '✓ ' : '✕ ') + msg;
    t.className = `toast ${type}`;
    clearTimeout(t._timer);
    t._timer = setTimeout(() => t.classList.add('hidden'), 4000);
}
