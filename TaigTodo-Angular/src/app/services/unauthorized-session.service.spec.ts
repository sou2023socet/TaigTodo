import { TestBed } from '@angular/core/testing';
import { Router } from '@angular/router';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { AuthService } from './auth.service';
import { UnauthorizedSessionService } from './unauthorized-session.service';

describe('UnauthorizedSessionService', () => {
  let service: UnauthorizedSessionService;
  let logout: ReturnType<typeof vi.fn>;
  let navigate: ReturnType<typeof vi.fn>;

  beforeEach(() => {
    vi.useFakeTimers();
    logout = vi.fn();
    navigate = vi.fn(() => Promise.resolve(true));
    TestBed.configureTestingModule({
      providers: [
        UnauthorizedSessionService,
        { provide: AuthService, useValue: { logout } },
        { provide: Router, useValue: { navigate } }
      ]
    });
    service = TestBed.inject(UnauthorizedSessionService);
  });

  afterEach(() => {
    vi.useRealTimers();
  });

  it('counts down from ten and signs out when the countdown ends', async () => {
    service.beginUnauthorizedCountdown();
    expect(service.remainingSeconds()).toBe(10);

    await vi.advanceTimersByTimeAsync(9000);
    expect(service.remainingSeconds()).toBe(1);
    expect(logout).not.toHaveBeenCalled();

    await vi.advanceTimersByTimeAsync(1000);
    expect(service.remainingSeconds()).toBeNull();
    expect(logout).toHaveBeenCalledOnce();
    expect(navigate).toHaveBeenCalledWith(
      ['/login'], { queryParams: { reason: 'session-expired' } });
  });

  it('does not restart the timer for repeated unauthorized responses', async () => {
    service.beginUnauthorizedCountdown();
    await vi.advanceTimersByTimeAsync(3000);
    service.beginUnauthorizedCountdown();

    expect(service.remainingSeconds()).toBe(7);
    await vi.advanceTimersByTimeAsync(7000);
    expect(logout).toHaveBeenCalledOnce();
  });

  it('allows immediate sign-out and cancels the countdown', async () => {
    service.beginUnauthorizedCountdown();
    service.signOutNow();
    await vi.advanceTimersByTimeAsync(10000);

    expect(logout).toHaveBeenCalledOnce();
    expect(navigate).toHaveBeenCalledOnce();
  });
});
