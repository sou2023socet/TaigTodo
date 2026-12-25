import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, Router } from '@angular/router';
import { of, throwError } from 'rxjs';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { AuthService } from '../core/services/auth.service';
import { LoginComponent } from './login.component';

describe('LoginComponent trusted browser', () => {
  let authService: {
    login: ReturnType<typeof vi.fn>;
    verifyLoginCode: ReturnType<typeof vi.fn>;
    resendVerification: ReturnType<typeof vi.fn>;
  };
  let component: LoginComponent;
  let oauthErrorValue: string | null;

  beforeEach(() => {
    oauthErrorValue = null;
    authService = {
      login: vi.fn(),
      verifyLoginCode: vi.fn(() => of({ username: 'member', tenantId: 'tenant', token: 'issued-jwt' })),
      resendVerification: vi.fn()
    };
    TestBed.configureTestingModule({
      imports: [LoginComponent],
      providers: [
        { provide: AuthService, useValue: authService },
        { provide: Router, useValue: { navigateByUrl: vi.fn() } },
        {
          provide: ActivatedRoute,
          useValue: {
            snapshot: {
              queryParamMap: {
                get: (key: string) => key === 'oauthError' ? oauthErrorValue : null
              }
            }
          }
        }
      ]
    });
    component = TestBed.createComponent(LoginComponent).componentInstance;
  });

  it('defaults to not trusting the browser and submits an explicit selection with the code', () => {
    expect(component.loginForm.get('trustBrowser')?.value).toBe(false);
    component.loginCodeStep = true;
    component.challengeId = 'challenge';
    component.loginForm.patchValue({ code: '123456', trustBrowser: true });

    component.onSubmit();

    expect(authService.verifyLoginCode).toHaveBeenCalledWith('challenge', '123456', true);
  });

  it('clears loading and exposes an authentication error after login fails', () => {
    authService.login.mockReturnValue(throwError(() => ({ status: 401, error: { message: 'Invalid credentials' } })));
    component.loginForm.patchValue({
      tenantId: 'demo',
      username: 'demo-admin',
      password: 'Demo@12345'
    });
    component.captchaToken = 'captcha-token';

    component.onSubmit();

    expect(component.loading).toBe(false);
    expect(component.error).toBe("The username or password isn't correct.");
  });

  it('shows a safe message when a social provider is not configured', () => {
    oauthErrorValue = 'not-configured';
    component = TestBed.createComponent(LoginComponent).componentInstance;

    expect(component.error).toBe('Social sign-in is not configured yet.');
  });
});
