import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap, provideRouter } from '@angular/router';
import { Subject, of, throwError } from 'rxjs';
import { describe, expect, it, vi } from 'vitest';

import { PasswordResetComponent } from './password-reset.component';
import { AuthService } from '../core/services/auth.service';

describe('PasswordResetComponent async reliability', () => {
  function configure(requestReset: ReturnType<typeof vi.fn>): PasswordResetComponent {
    TestBed.configureTestingModule({
      imports: [PasswordResetComponent],
      providers: [
        provideRouter([]),
        {
          provide: ActivatedRoute,
          useValue: { queryParamMap: of(convertToParamMap({})) }
        },
        {
          provide: AuthService,
          useValue: {
            requestPasswordReset: requestReset,
            resetPassword: vi.fn(() => of(undefined))
          }
        }
      ]
    });
    return TestBed.createComponent(PasswordResetComponent).componentInstance;
  }

  it('prevents repeated submissions while loading', () => {
    const request = new Subject<void>();
    const requestReset = vi.fn(() => request);
    const component = configure(requestReset);
    component.form.patchValue({ tenantId: 'tenant-a', emailAddress: 'user@example.com' });
    component.captchaToken = 'captcha-token';

    component.submit();
    component.submit();

    expect(requestReset).toHaveBeenCalledTimes(1);
    expect(component.loading).toBe(true);
  });

  it('restores loading on success', () => {
    const requestReset = vi.fn(() => of(undefined));
    const component = configure(requestReset);
    component.form.patchValue({ tenantId: 'tenant-a', emailAddress: 'user@example.com' });
    component.captchaToken = 'captcha-token';

    component.submit();

    expect(component.loading).toBe(false);
    expect(component.complete).toBe(false);
    expect(component.notice).not.toBeNull();
  });

  it('restores loading and exposes an error on failure', () => {
    const requestReset = vi.fn(() => throwError(() => ({ status: 500 })));
    const component = configure(requestReset);
    component.form.patchValue({ tenantId: 'tenant-a', emailAddress: 'user@example.com' });
    component.captchaToken = 'captcha-token';

    component.submit();

    expect(component.loading).toBe(false);
    expect(component.error).not.toBeNull();
  });

  it('requires CAPTCHA before requesting a password reset', () => {
    const requestReset = vi.fn(() => of(undefined));
    const component = configure(requestReset);
    component.form.patchValue({ tenantId: 'tenant-a', emailAddress: 'user@example.com' });

    component.submit();

    expect(requestReset).not.toHaveBeenCalled();
    expect(component.error).toContain('security check');
  });

  it('sends the completed CAPTCHA token with a password reset request', () => {
    const requestReset = vi.fn(() => of(undefined));
    const component = configure(requestReset);
    component.form.patchValue({ tenantId: 'tenant-a', emailAddress: 'user@example.com' });
    component.captchaToken = 'captcha-token';

    component.submit();

    expect(requestReset).toHaveBeenCalledWith('user@example.com', 'tenant-a', 'captcha-token');
  });

  it('renders a CAPTCHA on the password reset request screen', () => {
    const challenge = new Subject<{
      challengeId: string;
      question: string;
      expiresAt: string;
    }>();
    TestBed.configureTestingModule({
      imports: [PasswordResetComponent],
      providers: [
        provideRouter([]),
        {
          provide: ActivatedRoute,
          useValue: { queryParamMap: of(convertToParamMap({})) }
        },
        {
          provide: AuthService,
          useValue: {
            requestPasswordReset: vi.fn(() => of(undefined)),
            resetPassword: vi.fn(() => of(undefined)),
            getCaptchaChallenge: vi.fn(() => challenge)
          }
        }
      ]
    });
    const fixture = TestBed.createComponent(PasswordResetComponent);
    fixture.detectChanges();
    challenge.next({
      challengeId: 'challenge',
      question: '3 + 4',
      expiresAt: '2026-12-25T00:00:00Z'
    });
    fixture.detectChanges();

    expect(fixture.nativeElement.querySelector('app-captcha-challenge')).not.toBeNull();
    expect(fixture.nativeElement.textContent).toContain('3 + 4');
  });
});
