import { describe, expect, it } from 'vitest';
import { APP_MESSAGES } from '../messages/app-messages';
import { getUserFacingError } from './user-facing-error';

describe('getUserFacingError', () => {
  it('uses a concise message for network failures', () => {
    expect(getUserFacingError({ status: 0 })).toBe(APP_MESSAGES.errors.network);
  });

  it('keeps safe, specific client messages', () => {
    expect(getUserFacingError({
      status: 400,
      error: { message: 'Project name already exists.' }
    })).toBe('Project name already exists.');
  });

  it('converts backend validation details to user-friendly field messages', () => {
    expect(getUserFacingError({
      status: 400,
      error: {
        message: 'Validation failed',
        data: { errors: [{ field: 'topic', message: 'must not be blank' }] }
      }
    })).toBe('Ticket title is required.');
  });

  it('does not expose server errors or internal exception text', () => {
    expect(getUserFacingError({
      status: 500,
      error: { message: 'SQL exception at internal server' }
    }, 'Unable to load tickets.')).toBe('Unable to load tickets.');
  });

  it('maps HTTP status errors without exposing status codes', () => {
    expect(getUserFacingError({ status: 403, error: { message: '403 Forbidden' } }))
      .toBe(APP_MESSAGES.errors.forbidden);
  });
});
