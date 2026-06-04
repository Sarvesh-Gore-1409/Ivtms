// theme.js
document.addEventListener("DOMContentLoaded", () => {
    const themeToggleBtn = document.getElementById("theme-toggle");
    const currentTheme = localStorage.getItem("theme") || localStorage.getItem("rto-theme");

    // Apply the saved theme on load
    if (currentTheme) {
        document.documentElement.setAttribute("data-theme", currentTheme);
        if (themeToggleBtn) {
            themeToggleBtn.innerHTML = currentTheme === "dark" 
                ? '<i class="bi bi-sun-fill"></i>' 
                : '<i class="bi bi-moon-stars-fill"></i>';
        }
    }

    if (themeToggleBtn) {
        themeToggleBtn.addEventListener("click", () => {
            let theme = document.documentElement.getAttribute("data-theme") || "dark";
            if (theme === "dark") {
                document.documentElement.setAttribute("data-theme", "light");
                localStorage.setItem("theme", "light");
                localStorage.setItem("rto-theme", "light");
                themeToggleBtn.innerHTML = '<i class="bi bi-moon-stars-fill"></i>';
            } else {
                document.documentElement.setAttribute("data-theme", "dark");
                localStorage.setItem("theme", "dark");
                localStorage.setItem("rto-theme", "dark");
                themeToggleBtn.innerHTML = '<i class="bi bi-sun-fill"></i>';
            }
        });
    }
});
