class ClipboardWrapper {
  constructor({ pollInterval = 1000 } = {}) {
    this.pollInterval = pollInterval;
    this.lastText = null;
    this.onTextChangeCallback = null;
    this.pollTimer = null;
    this.hasPermission = false;

    this._handleCheck = this._handleCheck.bind(this);
    this._handleVisibility = this._handleVisibility.bind(this);
  }

  async request() {
    if (!navigator.clipboard?.readText) {
      console.warn('Clipboard API not supported in this browser.');
      return false;
    }

    try {
      // Calling readText() inside a user click triggers the browser's permission prompt
      this.lastText = await navigator.clipboard.readText();
      this.hasPermission = true;
      return true;
    } catch (err) {
      this.hasPermission = false;
      console.warn('Clipboard read permission denied or blocked:', err);
      return false;
    }
  }

  setOnTextChange(callback) {
    this._stopListening();
    this.onTextChangeCallback = callback;

    if (!callback) return;

    // Use native clipboardchange event if available (Chrome/Edge 144+)
    if ('onclipboardchange' in navigator.clipboard) {
      navigator.clipboard.addEventListener('clipboardchange', this._handleCheck);
    }

    window.addEventListener('focus', this._handleCheck);
    document.addEventListener('visibilitychange', this._handleVisibility);

    if (!('onclipboardchange' in navigator.clipboard)) {
      this._startPolling();
    }
  }

  async setText(text) {
    if (!navigator.clipboard?.writeText) {
      console.warn('Clipboard writeText not supported.');
      return false;
    }

    try {
      await navigator.clipboard.writeText(text);
      // Update lastText so our own write doesn't trigger setOnTextChange
      this.lastText = text;
      return true;
    } catch (err) {
      console.error('Failed to write to clipboard:', err);
      return false;
    }
  }

  async _handleCheck() {
    if (!this.onTextChangeCallback || !document.hasFocus()) return;

    try {
      const currentText = await navigator.clipboard.readText();
      this.hasPermission = true;

      if (currentText !== this.lastText) {
        const previousText = this.lastText;
        this.lastText = currentText;
        this.onTextChangeCallback(currentText, previousText);
      }
    } catch {}
  }

  _handleVisibility() {
    if (document.visibilityState === 'visible') {
      this._handleCheck();
      if (!('onclipboardchange' in navigator.clipboard)) {
        this._startPolling();
      }
    } else {
      this._stopPolling();
    }
  }

  _startPolling() {
    this._stopPolling();
    this.pollTimer = setInterval(this._handleCheck, this.pollInterval);
  }

  _stopPolling() {
    if (this.pollTimer) {
      clearInterval(this.pollTimer);
      this.pollTimer = null;
    }
  }

  _stopListening() {
    this._stopPolling();
    if (navigator.clipboard?.removeEventListener) {
      navigator.clipboard.removeEventListener('clipboardchange', this._handleCheck);
    }
    window.removeEventListener('focus', this._handleCheck);
    document.removeEventListener('visibilitychange', this._handleVisibility);
  }
}