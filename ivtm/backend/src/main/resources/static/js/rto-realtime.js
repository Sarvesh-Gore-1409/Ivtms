/**
 * IVTMS RTO Dashboard — Real-Time Integration Module
 * Loaded by dashboard-rto.html (included at bottom of file)
 *
 * Modules:
 *  1. SSE Connection — receives new_application events, triggers toast + queue refresh
 *  2. Live Analytics — fetches /api/rto/analytics and renders Chart.js charts
 *  3. Live Queue     — fetches /api/rto/queue, renders table with action buttons
 *  4. Officer Actions — quickUpdateStatus, quickRejectPrompt, quickHoldPrompt, etc.
 *  5. Document Verify — verifyDocumentRto()
 *  6. Notification Badge — polls /api/notifications/unread-count every 60s
 *  7. Audit Log    — loadAuditLogs()
 */

// ── 1. SSE Connection ──────────────────────────────────────────────────────
(function initRtoSse() {
    if (!window.EventSource) return;
    let reconnectDelay = 3000;

    function connect() {
        const evtSource = new EventSource('/api/sse/stream');

        evtSource.addEventListener('connected', function () {
            console.log('[SSE-RTO] Connected');
            reconnectDelay = 3000;
        });

        // Citizen submitted new application → show officer alert + refresh queue
        evtSource.addEventListener('new_application', function (e) {
            try {
                const data = JSON.parse(e.data);
                const riskHtml = data.riskLevel === 'HIGH'
                    ? '<span style="background:#fee2e2;color:#ef4444;padding:2px 8px;border-radius:20px;font-size:.8rem;font-weight:700">HIGH RISK</span>'
                    : data.riskLevel === 'MEDIUM'
                        ? '<span style="background:#fef3c7;color:#f59e0b;padding:2px 8px;border-radius:20px;font-size:.8rem;font-weight:700">MEDIUM</span>'
                        : '<span style="background:#d1fae5;color:#10b981;padding:2px 8px;border-radius:20px;font-size:.8rem;font-weight:700">LOW</span>';

                if (window.Swal) {
                    Swal.fire({
                        toast: true, position: 'top-end', icon: 'info',
                        title: 'New Application Received',
                        html: '<strong>' + data.applicantName + '</strong><br>' + data.type + ' ' + riskHtml,
                        showConfirmButton: false, timer: 6000, timerProgressBar: true
                    });
                }

                // Increment sidebar badge
                const badge = document.querySelector('.nav-badge');
                if (badge) badge.textContent = (parseInt(badge.textContent) || 0) + 1;

                // Auto-refresh queue table
                loadQueueFromApi();
            } catch (err) {
                console.warn('[SSE-RTO] Parse error', err);
            }
        });

        // Status update (for same-session awareness)
        evtSource.addEventListener('status_update', function (e) {
            try {
                const data = JSON.parse(e.data);
                loadQueueFromApi();
            } catch (err) {}
        });

        evtSource.onerror = function () {
            evtSource.close();
            setTimeout(connect, reconnectDelay);
            reconnectDelay = Math.min(reconnectDelay * 2, 30000);
        };
    }

    connect();
})();

// ── 2. Live Analytics Charts ───────────────────────────────────────────────
async function refreshRtoAnalytics() {
    try {
        const res = await fetch('/api/rto/analytics');
        if (!res.ok) return;
        const data = await res.json();

        // Update stat cards
        var statMap = {
            'stat-pending': data.pendingCount, 'stat-approved': data.approvedCount,
            'stat-rejected': data.rejectedCount, 'stat-action': data.actionRequired,
            'stat-vehicles': data.totalVehicles, 'stat-citizens': data.totalCitizens
        };
        Object.keys(statMap).forEach(function (id) {
            var el = document.getElementById(id);
            if (el && statMap[id] !== undefined) el.textContent = statMap[id];
        });

        // Destroy existing charts before re-creating
        ['appTypeChart', 'appStatusChart', 'riskChart', 'applicationsChart', 'complianceChart'].forEach(function (id) {
            var el = document.getElementById(id);
            if (el) { var c = Chart.getChart(el); if (c) c.destroy(); }
        });

        // Application Type Doughnut
        var typeEl = document.getElementById('appTypeChart') || document.getElementById('applicationsChart');
        if (typeEl && data.byType) {
            new Chart(typeEl, {
                type: 'doughnut',
                data: {
                    labels: Object.keys(data.byType),
                    datasets: [{ data: Object.values(data.byType),
                        backgroundColor: ['#3b82f6','#10b981','#f59e0b','#ef4444','#8b5cf6','#06b6d4','#f97316'] }]
                },
                options: { responsive: true, maintainAspectRatio: false, plugins: { legend: { position: 'bottom' } } }
            });
        }

        // Status Bar Chart
        var statusEl = document.getElementById('appStatusChart');
        if (statusEl && data.byStatus) {
            new Chart(statusEl, {
                type: 'bar',
                data: {
                    labels: Object.keys(data.byStatus),
                    datasets: [{ label: 'Applications', data: Object.values(data.byStatus),
                        backgroundColor: ['#3b82f6','#10b981','#ef4444','#f59e0b','#8b5cf6','#94a3b8'] }]
                },
                options: { responsive: true, maintainAspectRatio: false,
                    plugins: { legend: { display: false } },
                    scales: { y: { beginAtZero: true, ticks: { precision: 0 } } } }
            });
        }

        // Risk Distribution
        var riskEl = document.getElementById('riskChart');
        if (riskEl && data.riskDistribution) {
            new Chart(riskEl, {
                type: 'doughnut',
                data: {
                    labels: ['High Risk','Medium Risk','Low Risk'],
                    datasets: [{ data: [data.riskDistribution.HIGH, data.riskDistribution.MEDIUM, data.riskDistribution.LOW],
                        backgroundColor: ['#ef4444','#f59e0b','#10b981'] }]
                },
                options: { responsive: true, maintainAspectRatio: false, plugins: { legend: { position: 'bottom' } } }
            });
        }
    } catch (err) {
        console.warn('[Analytics] Error:', err);
    }
}

// ── 3. Live Queue from API ─────────────────────────────────────────────────
async function loadQueueFromApi(statusFilter, typeFilter) {
    try {
        var params = new URLSearchParams();
        if (statusFilter) params.set('status', statusFilter);
        if (typeFilter) params.set('type', typeFilter);

        var res = await fetch('/api/rto/queue?' + params.toString());
        if (!res.ok) return;
        var data = await res.json();
        var apps = data.applications || [];

        var tbody = document.getElementById('live-queue-tbody');
        if (!tbody) return;
        tbody.innerHTML = '';

        if (apps.length === 0) {
            tbody.innerHTML = '<tr><td colspan="7" class="text-center text-muted py-4">No applications found</td></tr>';
            return;
        }

        var statusClassMap = {
            'PENDING_APPROVAL': 'primary', 'APPROVED': 'success', 'REJECTED': 'danger',
            'ACTION_REQUIRED': 'warning', 'UNDER_REVIEW': 'info', 'HOLD': 'secondary',
            'ESCALATED': 'dark', 'ESCALATE': 'dark'
        };

        apps.forEach(function (app) {
            var riskClass = app.riskLevel === 'HIGH' ? 'danger' : app.riskLevel === 'MEDIUM' ? 'warning' : 'success';
            var statusClass = statusClassMap[app.status] || 'secondary';
            var statusLabel = (app.status || '').replace(/_/g, ' ');

            tbody.innerHTML += '<tr id="app-row-' + app.id + '">' +
                '<td><code>' + app.appId + '</code></td>' +
                '<td>' + (app.applicantName || '-') + '</td>' +
                '<td>' + (app.type || '-') + '</td>' +
                '<td><small>' + app.submittedAt + '</small></td>' +
                '<td><span class="badge bg-' + riskClass + '">' + app.riskLevel + '</span></td>' +
                '<td><span class="badge bg-' + statusClass + '">' + statusLabel + '</span></td>' +
                '<td>' +
                    '<div class="d-flex gap-1 flex-wrap">' +
                        '<button class="btn btn-sm btn-outline-primary" onclick="showAppModal(' + app.id + ')" title="View Details"><i class="bi bi-eye"></i></button>' +
                        '<button class="btn btn-sm btn-success" onclick="quickUpdateStatus(' + app.id + ',\'APPROVED\')">Approve</button>' +
                        '<button class="btn btn-sm btn-danger" onclick="quickRejectPrompt(' + app.id + ')">Reject</button>' +
                        '<button class="btn btn-sm btn-warning" onclick="quickUpdateStatus(' + app.id + ',\'UNDER_REVIEW\')">Review</button>' +
                        '<button class="btn btn-sm btn-secondary" onclick="quickHoldPrompt(' + app.id + ')">Hold</button>' +
                        '<button class="btn btn-sm btn-dark" onclick="quickUpdateStatus(' + app.id + ',\'ESCALATED\')">Escalate</button>' +
                        '<button class="btn btn-sm btn-info text-white" onclick="quickRequestDocs(' + app.id + ')">Docs+</button>' +
                    '</div>' +
                '</td>' +
                '</tr>';
        });

        var countEl = document.getElementById('queue-total-count');
        if (countEl) countEl.textContent = data.totalCount;
    } catch (err) {
        console.warn('[Queue] Error:', err);
    }
}

// ── 4. Officer Action Functions ────────────────────────────────────────────
async function quickUpdateStatus(appId, status, remarks) {
    try {
        var res = await fetch('/api/applications/' + appId + '/status', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ status: status, remarks: remarks || '' })
        });
        var data = await res.json();
        if (res.ok) {
            if (window.Swal) Swal.fire({ toast: true, position: 'top-end', icon: 'success',
                title: 'Status \u2192 ' + status.replace(/_/g, ' '), timer: 2500, showConfirmButton: false });
            loadQueueFromApi();
        } else {
            if (window.Swal) Swal.fire('Error', data.error || JSON.stringify(data), 'error');
        }
    } catch (e) {
        if (window.Swal) Swal.fire('Error', e.message, 'error');
    }
}

async function quickRejectPrompt(appId) {
    if (!window.Swal) { var r = prompt('Rejection reason:'); if (r) quickUpdateStatus(appId, 'REJECTED', r); return; }
    var result = await Swal.fire({
        title: 'Reject Application', input: 'textarea',
        inputLabel: 'Rejection Reason (required)', inputPlaceholder: 'Specify the reason...',
        showCancelButton: true, confirmButtonColor: '#ef4444', confirmButtonText: 'Reject',
        inputValidator: function (v) { if (!v || !v.trim()) return 'Rejection reason is required'; }
    });
    if (result.value) await quickUpdateStatus(appId, 'REJECTED', result.value);
}

async function quickHoldPrompt(appId) {
    if (!window.Swal) { quickUpdateStatus(appId, 'HOLD', 'Pending review'); return; }
    var result = await Swal.fire({
        title: 'Place on Hold', input: 'textarea', inputLabel: 'Hold Reason',
        inputPlaceholder: 'Specify the hold reason...', showCancelButton: true, confirmButtonText: 'Place on Hold'
    });
    if (result.isDismissed) return;
    await quickUpdateStatus(appId, 'HOLD', result.value || 'Pending senior review');
}

async function quickRequestDocs(appId) {
    if (!window.Swal) { var d = prompt('Documents needed:'); if (d) quickUpdateStatus(appId, 'ACTION_REQUIRED', d); return; }
    var result = await Swal.fire({
        title: 'Request Additional Documents', input: 'textarea',
        inputLabel: 'List the documents required',
        inputPlaceholder: 'e.g. Updated Insurance Certificate, Valid PUC...',
        showCancelButton: true, confirmButtonText: 'Send Request'
    });
    if (result.value) await quickUpdateStatus(appId, 'ACTION_REQUIRED', result.value);
}

// ── 5. Document Verification ───────────────────────────────────────────────
async function verifyDocumentRto(appId, docType) {
    if (!window.Swal) return;
    var result = await Swal.fire({
        title: 'Verify: ' + docType, input: 'select',
        inputOptions: { VERIFIED: 'Verified', REJECTED: 'Rejected', EXPIRED: 'Expired' },
        inputPlaceholder: 'Select verdict', showCancelButton: true, confirmButtonText: 'Submit Verdict'
    });
    if (!result.value) return;
    try {
        var res = await fetch('/api/rto/documents/' + appId + '/verify', {
            method: 'POST', headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ docType: docType, verdict: result.value })
        });
        if (res.ok) {
            Swal.fire({ toast: true, position: 'top-end', icon: 'success',
                title: docType + ' marked ' + result.value, timer: 2500, showConfirmButton: false });
        } else { Swal.fire('Error', 'Document verification failed', 'error'); }
    } catch (e) { Swal.fire('Error', e.message, 'error'); }
}

// ── 6. Notification Badge Polling ──────────────────────────────────────────
async function refreshNotificationBadge() {
    try {
        var res = await fetch('/api/notifications/unread-count');
        if (!res.ok) return;
        var data = await res.json();
        var count = data.count || 0;
        var badge = document.querySelector('.nav-badge');
        if (badge) badge.textContent = count > 0 ? count : '';
        var bellCount = document.getElementById('notif-bell-count');
        if (bellCount) { bellCount.textContent = count > 0 ? count : ''; bellCount.style.display = count > 0 ? 'inline' : 'none'; }
    } catch (err) {}
}

// ── 7. Audit Log ──────────────────────────────────────────────────────────
async function loadAuditLogs(page) {
    page = page || 0;
    try {
        var res = await fetch('/api/rto/audit?page=' + page + '&size=25');
        if (!res.ok) return;
        var data = await res.json();
        var tbody = document.getElementById('audit-log-tbody');
        if (!tbody) return;
        tbody.innerHTML = '';
        (data.logs || []).forEach(function (log) {
            var sc = (log.status === 'APPROVED' || log.status === 'SUCCESS') ? 'success' : log.status === 'REJECTED' ? 'danger' : 'secondary';
            tbody.innerHTML += '<tr>' +
                '<td><small>' + ((log.timestamp || '-').replace('T', ' ').slice(0, 19)) + '</small></td>' +
                '<td>' + (log.userEmail || '-') + '</td>' +
                '<td><code>' + (log.action || '-') + '</code></td>' +
                '<td>' + (log.resource || '-') + '</td>' +
                '<td><span class="badge bg-' + sc + '">' + (log.status || '-') + '</span></td>' +
                '<td><small>' + (log.details || '-') + '</small></td>' +
                '<td><small class="text-muted">' + (log.ipAddress || '-') + '</small></td>' +
                '</tr>';
        });
    } catch (err) {}
}

// ── 8. Initialize on Page Load ────────────────────────────────────────────
window.addEventListener('load', function () {
    // Initial loads
    refreshRtoAnalytics();
    loadQueueFromApi();
    refreshNotificationBadge();
    loadAuditLogs(0);

    // Recurring polling
    setInterval(refreshNotificationBadge, 60000);
    setInterval(loadQueueFromApi, 30000);
    setInterval(refreshRtoAnalytics, 120000);

    // Queue filter listeners
    var qsf = document.getElementById('queue-status-filter');
    var qtf = document.getElementById('queue-type-filter');
    if (qsf) qsf.addEventListener('change', function () { loadQueueFromApi(qsf.value, qtf ? qtf.value : ''); });
    if (qtf) qtf.addEventListener('change', function () { loadQueueFromApi(qsf ? qsf.value : '', qtf.value); });

    // Audit log tab listener — load when audit section is opened
    var origSwitch = window.switchSection;
    if (typeof origSwitch === 'function') {
        window.switchSection = function (sectionId, linkElement) {
            origSwitch(sectionId, linkElement);
            if (sectionId === 'audit' || sectionId === 'audit-trail') loadAuditLogs(0);
            if (sectionId === 'analytics' || sectionId === 'overview') refreshRtoAnalytics();
        };
    }
});
