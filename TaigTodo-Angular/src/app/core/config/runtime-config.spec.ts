import { describe, expect, it } from 'vitest';
import { resolveApiBaseUrl } from './runtime-config';

describe('resolveApiBaseUrl', () => {
  it('uses the relative API path when no runtime URL is configured', () => {
    expect(resolveApiBaseUrl(undefined)).toBe('/api');
  });

  it('normalizes an absolute backend URL for local-web to remote-backend use', () => {
    expect(resolveApiBaseUrl('https://api.example.test/api/')).toBe('https://api.example.test/api');
  });

  it('rejects credentials and unsupported URL schemes', () => {
    expect(() => resolveApiBaseUrl('https://user:password@api.example.test/api')).toThrow();
    expect(() => resolveApiBaseUrl('javascript:alert(1)')).toThrow();
  });
});
