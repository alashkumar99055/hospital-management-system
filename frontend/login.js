// ===============================
// Hospital Management System
// Login JavaScript
// ===============================

document.addEventListener("DOMContentLoaded", () => {

    if (sessionStorage.getItem("hms-token")) {
        window.location.replace("./index.html");
        return;
    }

    const loginForm = document.getElementById("loginForm");
    const usernameInput = document.getElementById("username");
    const passwordInput = document.getElementById("password");
    const loginBtn = document.getElementById("loginBtn");
    const message = document.getElementById("message");

    if (!loginForm) {
        console.error("Login form not found.");
        return;
    }

    // --------------------------------
    // Backend URL
    // --------------------------------

    const API_BASE_URL =
        (window.HOSPITAL_CONFIG || {}).apiBaseUrl ||
        window.API_BASE_URL ||
        window.BACKEND_URL ||
        "http://localhost:8080";


    // --------------------------------
    // Show message
    // --------------------------------

    function showMessage(text, type = "error") {

        if (!message) {
            alert(text);
            return;
        }

        message.textContent = text;
        message.className = "message " + type;
    }


    // --------------------------------
    // Login
    // --------------------------------

    loginForm.addEventListener("submit", async (event) => {

        event.preventDefault();

        const username = usernameInput.value.trim();
        const password = passwordInput.value;

        if (!username) {
            showMessage("Please enter your username.");
            usernameInput.focus();
            return;
        }

        if (!password) {
            showMessage("Please enter your password.");
            passwordInput.focus();
            return;
        }


        // Disable button
        loginBtn.disabled = true;
        loginBtn.textContent = "Signing in...";


        try {

            const response = await fetch(
                `${API_BASE_URL}/api/login`,
                {
                    method: "POST",

                    headers: {
                        "Content-Type": "application/json"
                    },

                    body: JSON.stringify({
                        username: username,
                        password: password
                    })
                }
            );


            let data = {};

            try {
                data = await response.json();
            } catch (e) {
                data = {};
            }


            // --------------------------------
            // Login successful
            // --------------------------------

            if (response.ok) {

                if (!data.token) {
                    throw new Error("Login response did not include a session token.");
                }

                sessionStorage.setItem("hms-token", data.token);
                sessionStorage.setItem("hms-username", data.username || username);


                showMessage(
                    "Login successful!",
                    "success"
                );


                // Go to Hospital Dashboard
                setTimeout(() => {
                    window.location.href = "index.html";
                }, 500);

                return;
            }


            // --------------------------------
            // Login failed
            // --------------------------------

            const errorMessage =
                data.message ||
                data.error ||
                "Invalid username or password.";

            showMessage(errorMessage, "error");


        } catch (error) {

            console.error(
                "Login error:",
                error
            );

            showMessage(
                "Unable to connect to the server. Please make sure the backend is running.",
                "error"
            );

        } finally {

            loginBtn.disabled = false;
            loginBtn.textContent = "Sign In";

        }

    });

});