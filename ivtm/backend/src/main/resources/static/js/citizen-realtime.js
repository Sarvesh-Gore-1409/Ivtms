/**
 * IVTMS Citizen Dashboard — Real-Time Integration Module
 *
 * Features:
 *  1. SSE Connection — receives status_update and notification events
 *  2. Real-time status badge updates in the applications table
 *  3. Toast notifications for any push event
 *  4. Auto-refresh applications list every 30 seconds (polling fallback)
 *  5. Unread notification badge update
 */

(function initCitizenRealTime() {
    'use strict';

    // ── Helper: show a slide-in toast notification ─────────────────────────
    function showToast(message, type) {
        type = type || 'info';
        if (window.Swal) {
            var iconMap = {
                'APPROVED': 'success', 'REJECTED': 'error',
                'UNDER_REVIEW': 'info', 'ACTION_REQUIRED': 'warning',
                'APPLICATION_HOLD': 'warning', 'APPLICATION_ESCALATED': 'info',
                'DOCUMENT_VERIFIED': 'success', 'DOCUMENT_REJECTED': 'error'
            };
            Swal.fire({
                toast: true, position: 'top-end',
                icon: iconMap[type] || 'info',
                title: message,
                showConfirmButton: false,
                timer: 6000, timerProgressBar: true
            });
        } else {
            console.info('[IVTMS Notification]', message);
        }
    }

    // ── Helper: update status badge in the applications table ──────────────
    function updateApplicationRowStatus(appId, newStatus) {
        // Find all status badges in the page with the matching app ID
        var rows = document.querySelectorAll('[data-app-id="' + appId + '"]');
        var statusClassMap = {
            'PENDING_APPROVAL': ['bg-primary', 'Pending Approval'],
            'APPROVED': ['bg-success', 'Approved'],
            'REJECTED': ['bg-danger', 'Rejected'],
            'ACTION_REQUIRED': ['bg-warning', 'Action Required'],
            'UNDER_REVIEW': ['bg-info', 'Under Review'],
            'HOLD': ['bg-secondary', 'On Hold'],
            'ESCALATED': ['bg-dark', 'Escalated']
        };
        var mapped = statusClassMap[newStatus] || ['bg-secondary', newStatus.replace(/_/g,' ')];

        rows.forEach(function (row) {
            var badge = row.querySelector('.app-status-badge');
            if (badge) {
                badge.className = 'badge app-status-badge ' + mapped[0];
                badge.textContent = mapped[1];
            }
        });

        // Also update any visible status text spans with matching data attributes
        document.querySelectorAll('[data-status-for="' + appId + '"]').forEach(function (el) {
            el.textContent = mapped[1];
            el.className = el.className.replace(/bg-\w+/, mapped[0]);
        });
    }

    // ── Helper: refresh applications list via AJAX ─────────────────────────
    async function refreshApplicationsList() {
        try {
            var res = await fetch('/api/user/applications');
            if (!res.ok) return;
            var apps = await res.json();
            if (!Array.isArray(apps)) return;

            // Update individual row statuses found on page
            apps.forEach(function (app) {
                updateApplicationRowStatus(app.appId, app.status);

                // Update ETA text if element exists
                var etaEl = document.querySelector('[data-eta-for="' + app.appId + '"]');
                if (etaEl) etaEl.textContent = app.estimatedProcessingTime || '';

                // Update remarks if element exists
                var remarksEl = document.querySelector('[data-remarks-for="' + app.appId + '"]');
                if (remarksEl && app.remarks) remarksEl.textContent = app.remarks;
            });
        } catch (err) {
            console.warn('[Citizen] Refresh failed:', err);
        }
    }

    // ── Helper: update notification badge ──────────────────────────────────
    async function refreshCitizenNotifBadge() {
        try {
            var res = await fetch('/api/notifications/unread-count');
            if (!res.ok) return;
            var data = await res.json();
            var count = data.count || 0;

            var badge = document.querySelector('.notif-badge, [id*="notif-count"], [id*="notification-count"]');
            if (badge) { badge.textContent = count > 0 ? count : ''; badge.style.display = count > 0 ? 'inline' : 'none'; }

            // Also update nav badge if present
            var navBadge = document.querySelector('.nav-badge');
            if (navBadge) navBadge.textContent = count > 0 ? count : '';
        } catch (err) {}
    }

    // ── SSE Connection ─────────────────────────────────────────────────────
    function connectSse() {
        if (!window.EventSource) return;
        var reconnectDelay = 3000;

        function connect() {
            var evtSource = new EventSource('/api/sse/stream');

            evtSource.addEventListener('connected', function () {
                console.log('[SSE-Citizen] Connected');
                reconnectDelay = 3000;
            });

            // Status update from RTO officer action
            evtSource.addEventListener('status_update', function (e) {
                try {
                    var data = JSON.parse(e.data);
                    // Update the badge on the page immediately
                    updateApplicationRowStatus(data.appId, data.status);

                    // Show toast
                    var statusMessages = {
                        'APPROVED': 'Your application ' + data.appId + ' has been APPROVED! ',
                        'REJECTED': 'Your application ' + data.appId + ' was rejected.',
                        'UNDER_REVIEW': 'Your application ' + data.appId + ' is now under review.',
                        'ACTION_REQUIRED': 'Action required: ' + (data.remarks || 'Please check your application.'),
                        'HOLD': 'Your application ' + data.appId + ' is on hold: ' + (data.remarks || ''),
                        'ESCALATED': 'Your application ' + data.appId + ' has been escalated.'
                    };
                    showToast(statusMessages[data.status] || 'Application ' + data.appId + ' updated to ' + data.status, data.status);

                    // Refresh the full list
                    refreshApplicationsList();
                } catch (err) {}
            });

            // General notification push
            evtSource.addEventListener('notification', function (e) {
                try {
                    var data = JSON.parse(e.data);
                    showToast(data.message, data.type);
                    refreshCitizenNotifBadge();
                } catch (err) {}
            });

            evtSource.onerror = function () {
                evtSource.close();
                setTimeout(connect, reconnectDelay);
                reconnectDelay = Math.min(reconnectDelay * 2, 30000);
            };
        }

        connect();
    }

    // ── Initialize ─────────────────────────────────────────────────────────
    window.addEventListener('load', function () {
        connectSse();
        refreshCitizenNotifBadge();

        // Polling fallback: refresh applications every 30 seconds
        setInterval(refreshApplicationsList, 30000);

        // Refresh notification badge every 60 seconds
        setInterval(refreshCitizenNotifBadge, 60000);
    });

})();
