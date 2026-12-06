export function safeInternalReturnUrl(candidate: string | null, fallback: string): string {
  const value = candidate?.trim();
  if (
    !value ||
    !value.startsWith('/') ||
    value.startsWith('//') ||
    value.startsWith('/\\') ||
    value.includes('\\') ||
    /[\u0000-\u001f]/.test(value) ||
    /^\/login(?:[/?#]|$)/i.test(value)
  ) {
    return fallback;
  }

  return value;
}
