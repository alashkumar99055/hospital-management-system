/* Hospital Management System - Frontend JavaScript */
'use strict';

/* ── API ──────────────────────────────────────────────────────── */
function getApiBaseUrl() { return (window.HOSPITAL_CONFIG || {}).apiBaseUrl || ''; }
function apiUrl(path)    { return `${getApiBaseUrl()}${path}`; }

/* ── Auth ─────────────────────────────────────────────────────── */
function getToken()    { return sessionStorage.getItem('hms-token'); }
function getUsername() { return sessionStorage.getItem('hms-username') || ''; }
function authHeaders(extra = {}) {
    const t = getToken();
    return { ...extra, ...(t ? { Authorization: 'Bearer ' + t } : {}) };
}
function handleUnauthorized() {
    sessionStorage.removeItem('hms-token');
    sessionStorage.removeItem('hms-username');
    window.location.replace('./login.html');
}
(function guard() { if (!getToken()) window.location.replace('./login.html'); })();

/* ── State ────────────────────────────────────────────────────── */
let allPatients      = [];
let allDoctors       = [];
let allAppointments  = [];
let currentView      = 'dashboard';
let pendingDeleteId   = null;
let pendingDeleteType = null;
let editingId         = null;
let editingType       = null;

/* ── Settings ─────────────────────────────────────────────────── */
function getSetting(k, d) { return localStorage.getItem('hms-' + k) ?? d; }
function setSetting(k, v) { localStorage.setItem('hms-' + k, v); }

/* ── DOM ──────────────────────────────────────────────────────── */
const $ = id => document.getElementById(id);
const sidebar        = $('sidebar');
const sidebarOverlay = $('sidebarOverlay');
const sidebarToggle  = $('sidebarToggle');
const pageTitle      = $('pageTitle');
const usernameLabel  = $('usernameLabel');
const sidebarAvatar  = $('sidebarAvatar');
const logoutBtn      = $('logoutBtn');
const themeToggle    = $('themeToggle');

/* ── Initialization ───────────────────────────────────────────── */
document.addEventListener('DOMContentLoaded', async () => {
    const username = getUsername();
    usernameLabel.textContent = username;
    sidebarAvatar.textContent = username.charAt(0).toUpperCase();

    // Event listeners
    document.querySelectorAll('.nav-item').forEach(btn => {
        btn.addEventListener('click', e => switchView(e.currentTarget.dataset.view));
    });

    logoutBtn.addEventListener('click', handleLogout);
    themeToggle.addEventListener('click', toggleTheme);
    sidebarToggle.addEventListener('click', toggleSidebar);
    sidebarOverlay.addEventListener('click', toggleSidebar);

    // Modal controls
    document.querySelectorAll('.modal-close, [data-modal]').forEach(btn => {
        btn.addEventListener('click', e => {
            const modalId = e.currentTarget.dataset.modal;
            if (modalId) closeModal(modalId);
        });
    });

    // Add buttons
    $('addPatientBtn')?.addEventListener('click', () => openPatientModal());
    $('addDoctorBtn')?.addEventListener('click', () => openDoctorModal());
    $('addAppointmentBtn')?.addEventListener('click', () => openAppointmentModal());

    // Forms
    $('patientForm')?.addEventListener('submit', savePatient);
    $('doctorForm')?.addEventListener('submit', saveDoctor);
    $('appointmentForm')?.addEventListener('submit', saveAppointment);

    // Search/Filter
    $('patientSearchInput')?.addEventListener('input', filterPatients);
    $('doctorSearchInput')?.addEventListener('input', filterDoctors);
    $('appointmentStatusFilter')?.addEventListener('change', filterAppointments);

    // Settings
    $('logoutSettingsBtn')?.addEventListener('click', handleLogout);

    // Confirm delete
    $('confirmDeleteBtn')?.addEventListener('click', confirmDelete);

    // Theme on load
    const savedTheme = getSetting('theme', 'light');
    document.documentElement.setAttribute('data-theme', savedTheme);

    // Load initial data
    await refreshDashboard();
    switchView('dashboard');
});

/* ── Navigation ────────────────────────────────────────────────– */
async function switchView(view) {
    currentView = view;
    pageTitle.textContent = {
        'dashboard': 'Dashboard',
        'patients': 'Patient Management',
        'doctors': 'Doctor Management',
        'appointments': 'Appointment Management',
        'settings': 'Settings'
    }[view] || view;

    document.querySelectorAll('.view-section').forEach(v => v.style.display = 'none');
    const viewEl = $(`${view}-view`);
    if (viewEl) viewEl.style.display = 'block';

    document.querySelectorAll('.nav-item').forEach(n => n.classList.remove('nav-item--active'));
    document.querySelector(`[data-view="${view}"]`)?.classList.add('nav-item--active');

    closeSidebar();

    if (view === 'dashboard') await refreshDashboard();
    else if (view === 'patients') await loadPatients();
    else if (view === 'doctors') await loadDoctors();
    else if (view === 'appointments') await loadAppointments();
    else if (view === 'settings') updateSettingsView();
}

function toggleSidebar() {
    sidebar.classList.toggle('sidebar--open');
    sidebarOverlay.style.display = sidebar.classList.contains('sidebar--open') ? 'block' : 'none';
}

function closeSidebar() {
    sidebar.classList.remove('sidebar--open');
    sidebarOverlay.style.display = 'none';
}

/* ── Dashboard ─────────────────────────────────────────────────– */
async function refreshDashboard() {
    try {
        const res = await fetch(apiUrl('/api/dashboard'), {
            headers: authHeaders()
        });
        if (res.status === 401) { handleUnauthorized(); return; }
        if (!res.ok) throw new Error(`Dashboard failed: ${res.status}`);
        
        const data = await res.json();
        $('statPatients').textContent = data.patients || 0;
        $('statDoctors').textContent = data.doctors || 0;
        $('statScheduled').textContent = data.scheduled || 0;
        $('statCompleted').textContent = data.completed || 0;
        
        // Update badges
        $('navBadgePatients').textContent = data.patients || 0;
        $('navBadgeDoctors').textContent = data.doctors || 0;
        $('navBadgeAppointments').textContent = (data.scheduled || 0) + (data.completed || 0);

        // Recent appointments
        const recentList = $('recentAppointmentsList');
        if (data.recentAppointments && data.recentAppointments.length > 0) {
            recentList.innerHTML = data.recentAppointments.map(a => `
                <div class="appointment-card">
                    <div class="appointment-time">${formatDateTime(a.appointmentDate)}</div>
                    <div class="appointment-details">
                        <div class="appointment-title">${escapeHtml(a.patientName)} → ${escapeHtml(a.doctorName)}</div>
                        <div class="appointment-status appointment-status--${a.status.toLowerCase()}">${a.status}</div>
                    </div>
                </div>
            `).join('');
        } else {
            recentList.innerHTML = '<p class="empty-state">No recent appointments</p>';
        }
    } catch (e) {
        console.error('Dashboard error:', e);
        showToast('Failed to load dashboard', 'error');
    }
}

/* ── Patients ──────────────────────────────────────────────────– */
async function loadPatients() {
    try {
        const res = await fetch(apiUrl('/api/patients'), {
            headers: authHeaders()
        });
        if (res.status === 401) { handleUnauthorized(); return; }
        if (!res.ok) throw new Error(`Load patients failed: ${res.status}`);
        
        allPatients = await res.json();
        renderPatients(allPatients);
    } catch (e) {
        console.error('Load patients error:', e);
        showToast('Failed to load patients', 'error');
    }
}

function filterPatients() {
    const search = $('patientSearchInput')?.value?.toLowerCase() || '';
    const filtered = allPatients.filter(p =>
        p.name.toLowerCase().includes(search) ||
        p.phone.toLowerCase().includes(search) ||
        p.email.toLowerCase().includes(search)
    );
    renderPatients(filtered);
}

function renderPatients(patients) {
    const list = $('patientsList');
    if (patients.length === 0) {
        list.innerHTML = '<div class="empty-state">No patients found</div>';
        return;
    }
    
    list.innerHTML = patients.map(p => `
        <div class="item-card">
            <div class="item-avatar">${p.name.charAt(0).toUpperCase()}</div>
            <div class="item-content">
                <div class="item-title">${escapeHtml(p.name)}</div>
                <div class="item-subtitle">${escapeHtml(p.phone)}</div>
                <div class="item-meta">${formatDate(p.dateOfBirth)} • ${p.gender}</div>
            </div>
            <div class="item-actions">
                <button class="btn btn-small" onclick="editPatient('${p.id}')">Edit</button>
                <button class="btn btn-small btn-danger" onclick="deletePatient('${p.id}', '${escapeHtml(p.name)}')">Delete</button>
            </div>
        </div>
    `).join('');
}

function openPatientModal(patientId = null) {
    const modal = $('patientModal');
    const form = $('patientForm');
    
    if (patientId) {
        editingId = patientId;
        editingType = 'patient';
        const p = allPatients.find(x => x.id === patientId);
        $('patientModalTitle').textContent = 'Edit Patient';
        $('patientId').value = p.id;
        $('patientName').value = p.name;
        $('patientPhone').value = p.phone;
        $('patientEmail').value = p.email;
        $('patientDOB').value = p.dateOfBirth;
        $('patientGender').value = p.gender;
        $('patientAddress').value = p.address;
        $('patientMedicalHistory').value = p.medicalHistory;
    } else {
        editingId = null;
        editingType = null;
        $('patientModalTitle').textContent = 'Add Patient';
        form.reset();
        $('patientId').value = '';
    }
    
    modal.style.display = 'block';
    document.querySelector('[data-modal="patientModal"]').onclick = () => closeModal('patientModal');
}

function closeModal(modalId) {
    const modal = $(modalId);
    if (modal) modal.style.display = 'none';
}

async function savePatient(e) {
    e.preventDefault();
    const patientId = $('patientId').value;
    const payload = {
        name: $('patientName').value,
        phone: $('patientPhone').value,
        email: $('patientEmail').value,
        dateOfBirth: $('patientDOB').value || '1990-01-01',
        gender: $('patientGender').value,
        address: $('patientAddress').value,
        medicalHistory: $('patientMedicalHistory').value
    };

    try {
        const method = patientId ? 'PUT' : 'POST';
        const endpoint = patientId ? `/api/patients/${patientId}` : '/api/patients';
        const res = await fetch(apiUrl(endpoint), {
            method,
            headers: { ...authHeaders(), 'Content-Type': 'application/json' },
            body: JSON.stringify(payload)
        });

        if (res.status === 401) { handleUnauthorized(); return; }
        if (!res.ok) throw new Error(`Save failed: ${res.status}`);

        showToast(patientId ? 'Patient updated' : 'Patient added', 'success');
        closeModal('patientModal');
        await loadPatients();
    } catch (e) {
        console.error('Save patient error:', e);
        showToast('Failed to save patient', 'error');
    }
}

function editPatient(id) {
    openPatientModal(id);
}

function deletePatient(id, name) {
    if (!id) {
        showToast('Unable to delete patient: missing patient ID', 'error');
        return;
    }
    pendingDeleteId = id;
    pendingDeleteType = 'patient';
    $('deleteConfirmMessage').textContent = `Are you sure you want to delete patient "${escapeHtml(name)}"?`;
    $('confirmDeleteModal').style.display = 'block';
}

async function confirmDelete() {
    if (!pendingDeleteId) return;
    
    try {
        const endpoint = pendingDeleteType === 'patient' ? `/api/patients/${pendingDeleteId}` :
                        pendingDeleteType === 'doctor' ? `/api/doctors/${pendingDeleteId}` :
                        `/api/appointments/${pendingDeleteId}`;
        
        const res = await fetch(apiUrl(endpoint), {
            method: 'DELETE',
            headers: authHeaders()
        });

        if (res.status === 401) { handleUnauthorized(); return; }
        if (!res.ok) {
            let details = '';
            try {
                const data = await res.json();
                details = data.message || data.error || '';
            } catch (e) { /* Response may not be JSON. */ }
            throw new Error(details || `Delete failed: ${res.status}`);
        }

        showToast(`${pendingDeleteType === 'patient' ? 'Patient' : pendingDeleteType === 'doctor' ? 'Doctor' : 'Appointment'} deleted`, 'success');
        $('confirmDeleteModal').style.display = 'none';
        
        if (pendingDeleteType === 'patient') await loadPatients();
        else if (pendingDeleteType === 'doctor') await loadDoctors();
        else if (pendingDeleteType === 'appointment') await loadAppointments();
    } catch (e) {
        console.error('Delete error:', e);
        showToast('Failed to delete', 'error');
    }
    
    pendingDeleteId = null;
    pendingDeleteType = null;
}

/* ── Doctors ───────────────────────────────────────────────────– */
async function loadDoctors() {
    try {
        const res = await fetch(apiUrl('/api/doctors'), {
            headers: authHeaders()
        });
        if (res.status === 401) { handleUnauthorized(); return; }
        if (!res.ok) throw new Error(`Load doctors failed: ${res.status}`);
        
        allDoctors = await res.json();
        renderDoctors(allDoctors);
    } catch (e) {
        console.error('Load doctors error:', e);
        showToast('Failed to load doctors', 'error');
    }
}

function filterDoctors() {
    const search = $('doctorSearchInput')?.value?.toLowerCase() || '';
    const filtered = allDoctors.filter(d =>
        d.name.toLowerCase().includes(search) ||
        d.specialty.toLowerCase().includes(search)
    );
    renderDoctors(filtered);
}

function renderDoctors(doctors) {
    const list = $('doctorsList');
    if (doctors.length === 0) {
        list.innerHTML = '<div class="empty-state">No doctors found</div>';
        return;
    }
    
    list.innerHTML = doctors.map(d => `
        <div class="item-card">
            <div class="item-avatar">${d.name.charAt(0).toUpperCase()}</div>
            <div class="item-content">
                <div class="item-title">${escapeHtml(d.name)}</div>
                <div class="item-subtitle">${escapeHtml(d.specialty)}</div>
                <div class="item-meta">${escapeHtml(d.phone)} • Fee: ${d.consultationFee}</div>
            </div>
            <div class="item-actions">
                <button class="btn btn-small" onclick="editDoctor('${d.id}')">Edit</button>
                <button class="btn btn-small btn-danger" onclick="deleteDoctor('${d.id}', '${escapeHtml(d.name)}')">Delete</button>
            </div>
        </div>
    `).join('');
}

function openDoctorModal(doctorId = null) {
    const form = $('doctorForm');
    
    if (doctorId) {
        editingId = doctorId;
        editingType = 'doctor';
        const d = allDoctors.find(x => x.id === doctorId);
        $('doctorModalTitle').textContent = 'Edit Doctor';
        $('doctorId').value = d.id;
        $('doctorName').value = d.name;
        $('doctorPhone').value = d.phone;
        $('doctorEmail').value = d.email;
        $('doctorSpecialty').value = d.specialty;
        $('doctorQualifications').value = d.qualifications;
        $('doctorLicense').value = d.licenseNumber;
        $('doctorDays').value = d.availableDays;
        $('doctorConsultationFee').value = d.consultationFee;
    } else {
        editingId = null;
        editingType = null;
        $('doctorModalTitle').textContent = 'Add Doctor';
        form.reset();
        $('doctorId').value = '';
    }
    
    $('doctorModal').style.display = 'block';
}

async function saveDoctor(e) {
    e.preventDefault();
    const doctorId = $('doctorId').value;
    const payload = {
        name: $('doctorName').value,
        phone: $('doctorPhone').value,
        email: $('doctorEmail').value,
        specialty: $('doctorSpecialty').value,
        qualifications: $('doctorQualifications').value,
        licenseNumber: $('doctorLicense').value,
        availableDays: $('doctorDays').value,
        consultationFee: $('doctorConsultationFee').value
    };

    try {
        const method = doctorId ? 'PUT' : 'POST';
        const endpoint = doctorId ? `/api/doctors/${doctorId}` : '/api/doctors';
        const res = await fetch(apiUrl(endpoint), {
            method,
            headers: { ...authHeaders(), 'Content-Type': 'application/json' },
            body: JSON.stringify(payload)
        });

        if (res.status === 401) { handleUnauthorized(); return; }
        if (!res.ok) throw new Error(`Save failed: ${res.status}`);

        showToast(doctorId ? 'Doctor updated' : 'Doctor added', 'success');
        closeModal('doctorModal');
        await loadDoctors();
    } catch (e) {
        console.error('Save doctor error:', e);
        showToast('Failed to save doctor', 'error');
    }
}

function editDoctor(id) {
    openDoctorModal(id);
}

function deleteDoctor(id, name) {
    pendingDeleteId = id;
    pendingDeleteType = 'doctor';
    $('deleteConfirmMessage').textContent = `Are you sure you want to delete doctor "${escapeHtml(name)}"?`;
    $('confirmDeleteModal').style.display = 'block';
}

/* ── Appointments ──────────────────────────────────────────────– */
async function loadAppointments() {
    try {
        // Reload patients and doctors for selects
        const pRes = await fetch(apiUrl('/api/patients'), { headers: authHeaders() });
        if (!pRes.ok) throw new Error('Load patients failed');
        allPatients = await pRes.json();

        const dRes = await fetch(apiUrl('/api/doctors'), { headers: authHeaders() });
        if (!dRes.ok) throw new Error('Load doctors failed');
        allDoctors = await dRes.json();

        // Load appointments
        const aRes = await fetch(apiUrl('/api/appointments'), { headers: authHeaders() });
        if (aRes.status === 401) { handleUnauthorized(); return; }
        if (!aRes.ok) throw new Error('Load appointments failed');
        allAppointments = await aRes.json();

        // Update select dropdowns
        updateAppointmentSelects();
        renderAppointments(allAppointments);
    } catch (e) {
        console.error('Load appointments error:', e);
        showToast('Failed to load appointments', 'error');
    }
}

function updateAppointmentSelects() {
    const patientSelect = $('appointmentPatient');
    const doctorSelect = $('appointmentDoctor');
    
    patientSelect.innerHTML = '<option value="">-- Select Patient --</option>' +
        allPatients.map(p => `<option value="${p.id}">${escapeHtml(p.name)}</option>`).join('');
    
    doctorSelect.innerHTML = '<option value="">-- Select Doctor --</option>' +
        allDoctors.map(d => `<option value="${d.id}">${escapeHtml(d.name)} - ${escapeHtml(d.specialty)}</option>`).join('');
}

function filterAppointments() {
    const status = $('appointmentStatusFilter')?.value || '';
    const filtered = status ? allAppointments.filter(a => a.status === status) : allAppointments;
    renderAppointments(filtered);
}

function renderAppointments(appointments) {
    const list = $('appointmentsList');
    if (appointments.length === 0) {
        list.innerHTML = '<div class="empty-state">No appointments found</div>';
        return;
    }
    
    list.innerHTML = appointments.map(a => `
        <div class="appointment-card">
            <div class="appointment-header">
                <div>
                    <div class="appointment-title">${escapeHtml(a.patientName)} → ${escapeHtml(a.doctorName)}</div>
                    <div class="appointment-specialty">${escapeHtml(a.doctorSpecialty)}</div>
                </div>
                <div class="appointment-status appointment-status--${a.status.toLowerCase()}">${a.status}</div>
            </div>
            <div class="appointment-details">
                <span>📅 ${formatDateTime(a.appointmentDate)}</span>
                <span>📋 ${escapeHtml(a.reason)}</span>
            </div>
            <div class="appointment-actions">
                <button class="btn btn-small" onclick="editAppointment('${a.id}')">Edit</button>
                <button class="btn btn-small btn-danger" onclick="deleteAppointment('${a.id}')">Delete</button>
            </div>
        </div>
    `).join('');
}

function openAppointmentModal(appointmentId = null) {
    const form = $('appointmentForm');
    updateAppointmentSelects();
    
    if (appointmentId) {
        editingId = appointmentId;
        editingType = 'appointment';
        const a = allAppointments.find(x => x.id === appointmentId);
        $('appointmentModalTitle').textContent = 'Edit Appointment';
        $('appointmentId').value = a.id;
        $('appointmentPatient').value = a.patientId;
        $('appointmentDoctor').value = a.doctorId;
        $('appointmentDate').value = a.appointmentDate.replace('Z', '');
        $('appointmentStatus').value = a.status;
        $('appointmentReason').value = a.reason;
        $('appointmentNotes').value = a.notes;
    } else {
        editingId = null;
        editingType = null;
        $('appointmentModalTitle').textContent = 'Book Appointment';
        form.reset();
        $('appointmentId').value = '';
    }
    
    $('appointmentModal').style.display = 'block';
}

async function saveAppointment(e) {
    e.preventDefault();
    const appointmentId = $('appointmentId').value;
    const payload = {
        patientId: $('appointmentPatient').value,
        doctorId: $('appointmentDoctor').value,
        appointmentDate: $('appointmentDate').value + 'Z',
        status: $('appointmentStatus').value,
        reason: $('appointmentReason').value,
        notes: $('appointmentNotes').value
    };

    try {
        const method = appointmentId ? 'PUT' : 'POST';
        const endpoint = appointmentId ? `/api/appointments/${appointmentId}` : '/api/appointments';
        const res = await fetch(apiUrl(endpoint), {
            method,
            headers: { ...authHeaders(), 'Content-Type': 'application/json' },
            body: JSON.stringify(payload)
        });

        if (res.status === 401) { handleUnauthorized(); return; }
        if (!res.ok) throw new Error(`Save failed: ${res.status}`);

        showToast(appointmentId ? 'Appointment updated' : 'Appointment booked', 'success');
        closeModal('appointmentModal');
        await loadAppointments();
    } catch (e) {
        console.error('Save appointment error:', e);
        showToast('Failed to save appointment', 'error');
    }
}

function editAppointment(id) {
    openAppointmentModal(id);
}

function deleteAppointment(id) {
    pendingDeleteId = id;
    pendingDeleteType = 'appointment';
    $('deleteConfirmMessage').textContent = 'Are you sure you want to cancel this appointment?';
    $('confirmDeleteModal').style.display = 'block';
}

/* ── Settings ──────────────────────────────────────────────────– */
function updateSettingsView() {
    $('settingsUsername').textContent = getUsername();
}

/* ── Theme Toggle ──────────────────────────────────────────────– */
function toggleTheme() {
    const current = document.documentElement.getAttribute('data-theme') || 'light';
    const next = current === 'light' ? 'dark' : 'light';
    document.documentElement.setAttribute('data-theme', next);
    setSetting('theme', next);
}

/* ── Logout ────────────────────────────────────────────────────– */
async function handleLogout() {
    try {
        await fetch(apiUrl('/api/logout'), {
            method: 'POST',
            headers: authHeaders()
        });
    } catch (e) {
        console.error('Logout error:', e);
    }
    sessionStorage.removeItem('hms-token');
    sessionStorage.removeItem('hms-username');
    window.location.replace('./login.html');
}

/* ── Toast Notifications ───────────────────────────────────────– */
function showToast(message, type = 'info') {
    const toast = $('toast');
    toast.textContent = message;
    toast.className = `toast toast--${type}`;
    toast.style.display = 'block';
    setTimeout(() => { toast.style.display = 'none'; }, 3000);
}

/* ── Helpers ───────────────────────────────────────────────────– */
function escapeHtml(text) {
    const map = { '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#039;' };
    return text.replace(/[&<>"']/g, m => map[m]);
}

function formatDate(dateStr) {
    if (!dateStr) return '';
    try {
        const date = new Date(dateStr + 'T00:00:00Z');
        return date.toLocaleDateString('en-US', { year: 'numeric', month: 'short', day: 'numeric' });
    } catch (e) { return dateStr; }
}

function formatDateTime(dateStr) {
    if (!dateStr) return '';
    try {
        const date = new Date(dateStr);
        return date.toLocaleDateString('en-US', { month: 'short', day: 'numeric', hour: '2-digit', minute: '2-digit' });
    } catch (e) { return dateStr; }
}
