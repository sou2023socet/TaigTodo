export interface TaigTodoRuntimeConfig {
  apiBaseUrl?: unknown;
}

declare global {
  interface Window {
    __TAIGTODO_CONFIG__?: TaigTodoRuntimeConfig;
  }
}

export function resolveApiBaseUrl(configuredUrl: unknown): string {
  if (configuredUrl === undefined || configuredUrl === null) return '/api';
  if (typeof configuredUrl !== 'string') {
    throw new Error('apiBaseUrl must be a URL string.');
  }

  const value = configuredUrl.trim();
  if (!value) return '/api';
  if (value.startsWith('/') && !value.startsWith('//')) {
    return value.replace(/\/+$/, '') || '/api';
  }

  let url: URL;
  try {
    url = new URL(value);
  } catch {
    throw new Error('apiBaseUrl must be a relative /api path or an absolute HTTP(S) URL.');
  }
  if (!['http:', 'https:'].includes(url.protocol) || !url.host
      || url.username || url.password || url.search || url.hash) {
    throw new Error('apiBaseUrl must not include credentials, query parameters, or a fragment.');
  }

  const path = url.pathname.replace(/\/+$/, '') || '/api';
  return `${url.origin}${path}`;
}

export function getRuntimeApiBaseUrl(): string {
  const config = typeof window === 'undefined' ? undefined : window.__TAIGTODO_CONFIG__;
  return resolveApiBaseUrl(config?.apiBaseUrl);
}
