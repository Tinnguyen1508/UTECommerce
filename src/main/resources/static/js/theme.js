(() => {
  const STORAGE_KEY = 'ute-theme';
  const root = document.documentElement;
  const button = document.getElementById('theme-toggle');

  function getSavedTheme() {
    try {
      return localStorage.getItem(STORAGE_KEY) === 'dark' ? 'dark' : 'light';
    } catch {
      return 'light';
    }
  }

  function applyTheme(theme) {
    const isDark = theme === 'dark';
    root.setAttribute('data-theme', isDark ? 'dark' : 'light');
    root.setAttribute('data-bs-theme', isDark ? 'dark' : 'light');
    if (button) {
      button.setAttribute('aria-pressed', isDark ? 'true' : 'false');
      const isEn = root.lang === 'en';
      const label = isDark
        ? (isEn ? 'Switch to Light Mode' : 'Chuyển sang giao diện sáng')
        : (isEn ? 'Switch to Dark Mode' : 'Chuyển sang giao diện tối');
      button.setAttribute('aria-label', label);
      button.setAttribute('title', label);
    }
  }

  applyTheme(getSavedTheme());

  button?.addEventListener('click', () => {
    const next = root.getAttribute('data-theme') === 'dark' ? 'light' : 'dark';
    try {
      localStorage.setItem(STORAGE_KEY, next);
    } catch {}
    applyTheme(next);
  });

  window.addEventListener('storage', (event) => {
    if (event.key === STORAGE_KEY) {
      applyTheme(event.newValue === 'dark' ? 'dark' : 'light');
    }
  });
})();
