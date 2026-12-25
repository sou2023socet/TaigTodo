window.__TAIGTODO_CONFIG__ = Object.freeze({
  apiBaseUrl: '/api',
  // Optional Cloudflare Turnstile public site key. Backend secret: TAIGTODO_CAPTCHA_SECRET.
  captchaEnabled: false,
  captchaSiteKey: '',
  // Optional provider URLs. Configure each to a backend OAuth callback/start endpoint.
  googleSignInUrl: '/api/auth/oauth/google/start',
  githubSignInUrl: '/api/auth/oauth/github/start',
  linkedinSignInUrl: '/api/auth/oauth/linkedin/start'
});
