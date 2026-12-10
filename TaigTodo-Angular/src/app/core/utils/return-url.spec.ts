import { safeInternalReturnUrl } from './return-url';

describe('safeInternalReturnUrl', () => {
  const fallback = '/dashboard';

  it('preserves a safe internal path, query, and fragment', () => {
    const url = '/projects/Website/backlog?search=release&page=2#ticket-list';
    expect(safeInternalReturnUrl(url, fallback)).toBe(url);
  });

  it('uses the fallback for external, malformed, and recursive login destinations', () => {
    for (const candidate of [
      null,
      '',
      'https://example.com',
      '//example.com',
      '/\\example.com',
      '/projects\\settings',
      '/login?returnUrl=%2Fprojects'
    ]) {
      expect(safeInternalReturnUrl(candidate, fallback)).toBe(fallback);
    }
  });
});
