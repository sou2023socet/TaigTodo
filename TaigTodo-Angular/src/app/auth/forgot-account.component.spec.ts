import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of, Subject } from 'rxjs';
import { describe, expect, it, vi } from 'vitest';

import { AuthService } from '../core/services/auth.service';
import { ForgotAccountComponent } from './forgot-account.component';

describe('ForgotAccountComponent', () => {
  function configure(requestRecovery: ReturnType<typeof vi.fn>) {
    TestBed.configureTestingModule({
      imports: [ForgotAccountComponent],
      providers: [
        provideRouter([]),
        {
          provide: AuthService,
          useValue: { requestAccountRecovery: requestRecovery }
        }
      ]
    });
    return TestBed.createComponent(ForgotAccountComponent);
  }

  it('requests account details with email and CAPTCHA only', () => {
    const requestRecovery = vi.fn(() => of(undefined));
    const fixture = configure(requestRecovery);
    const component = fixture.componentInstance;
    component.form.patchValue({ emailAddress: 'user@example.com' });
    component.captchaToken = 'captcha-token';

    component.submit();

    expect(requestRecovery).toHaveBeenCalledWith('user@example.com', 'captcha-token');
    expect(component.requested).toBe(true);
  });

  it('requires CAPTCHA before requesting account details', () => {
    const requestRecovery = vi.fn(() => of(undefined));
    const component = configure(requestRecovery).componentInstance;
    component.form.patchValue({ emailAddress: 'user@example.com' });

    component.submit();

    expect(requestRecovery).not.toHaveBeenCalled();
    expect(component.error).toContain('security check');
  });

  it('prevents repeated requests while the recovery request is pending', () => {
    const request = new Subject<void>();
    const requestRecovery = vi.fn(() => request);
    const component = configure(requestRecovery).componentInstance;
    component.form.patchValue({ emailAddress: 'user@example.com' });
    component.captchaToken = 'captcha-token';

    component.submit();
    component.submit();

    expect(requestRecovery).toHaveBeenCalledTimes(1);
    expect(component.loading).toBe(true);
  });

  it('shows a generic inbox notice without exposing whether the address exists', () => {
    const fixture = configure(vi.fn(() => of(undefined)));
    fixture.componentInstance.requested = true;
    fixture.detectChanges();

    expect(fixture.nativeElement.textContent).toContain('Check your inbox');
    expect(fixture.nativeElement.textContent).toContain('If an account matches');
    expect(fixture.nativeElement.textContent).not.toContain('user@example.com');
  });

  it('resets the request and CAPTCHA state to let the user try another email', () => {
    const component = configure(vi.fn(() => of(undefined))).componentInstance;
    component.form.patchValue({ emailAddress: 'first@example.com' });
    component.requested = true;
    component.captchaToken = 'captcha-token';

    component.resetRequest();

    expect(component.requested).toBe(false);
    expect(component.error).toBeNull();
    expect(component.captchaToken).toBe('');
    expect(component.form.get('emailAddress')?.value).toBe('first@example.com');
  });
});
