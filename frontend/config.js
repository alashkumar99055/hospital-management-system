// Hospital Management System Configuration
window.HOSPITAL_CONFIG = window.HOSPITAL_CONFIG || {};

const isLocalFile = window.location.protocol === 'file:';
const isLocalHost = ['localhost', '127.0.0.1', ''].includes(window.location.hostname);

// Production backend URL on Render (update with actual hospital management system URL)
const deployedApiUrl = ''; // Set to production hospital management backend URL
window.HOSPITAL_CONFIG.apiBaseUrl =
    window.HOSPITAL_CONFIG.apiBaseUrl ||
    (isLocalFile || isLocalHost
        ? 'http://localhost:8080'
        : deployedApiUrl);
