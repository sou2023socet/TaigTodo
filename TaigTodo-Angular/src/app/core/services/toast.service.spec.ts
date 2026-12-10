import { afterEach, describe, expect, it, vi } from 'vitest';
import { ToastService } from './toast.service';

describe('ToastService', () => {
  afterEach(() => {
    vi.useRealTimers();
  });

  it('keeps a toast visible for 3.5 seconds before dismissing it', () => {
    vi.useFakeTimers();
    const service = new ToastService();

    service.show('Profile updated.');
    vi.advanceTimersByTime(3499);
    expect(service.current()).toEqual({ message: 'Profile updated.', type: 'success' });

    vi.advanceTimersByTime(1);
    expect(service.current()).toBeNull();
  });

  it('resets the dismissal timer when a new message replaces the current toast', () => {
    vi.useFakeTimers();
    const service = new ToastService();

    service.show('First message');
    vi.advanceTimersByTime(3000);
    service.show('Second message', 'error');
    vi.advanceTimersByTime(3000);

    expect(service.current()).toEqual({ message: 'Second message', type: 'error' });
  });
});
