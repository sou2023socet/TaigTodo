import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { AuthService } from './auth.service';

describe('AuthService trusted browser requests', () => {
  let authService: AuthService;
  let httpTestingController: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()]
    });
    authService = TestBed.inject(AuthService);
    httpTestingController = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpTestingController.verify();
    sessionStorage.clear();
  });

  it('includes browser cookies when submitting the password login', () => {
    authService.login({ username: 'member', password: 'password', tenantId: 'tenant' }).subscribe();
    const request = httpTestingController.expectOne('/api/auth/login');

    expect(request.request.withCredentials).toBe(true);
    request.flush({ data: { username: 'member', tenantId: 'tenant', requiresEmailCode: true } });
  });

  it('sends the browser trust selection with OTP verification and includes cookies', () => {
    authService.verifyLoginCode('challenge', '123456', true).subscribe();
    const request = httpTestingController.expectOne('/api/auth/login/verify');

    expect(request.request.withCredentials).toBe(true);
    expect(request.request.body).toEqual({
      challengeId: 'challenge',
      code: '123456',
      trustBrowser: true
    });
    request.flush({ data: { username: 'member', tenantId: 'tenant', token: 'issued-jwt' } });
    expect(authService.getToken()).toBe('issued-jwt');
  });

  it('requests account recovery with only email and CAPTCHA', () => {
    authService.requestAccountRecovery('user@example.com', 'captcha-token').subscribe();
    const request = httpTestingController.expectOne('/api/auth/account/recovery/request');
    expect(request.request.body).toEqual({
      emailAddress: 'user@example.com',
      captchaToken: 'captcha-token'
    });
    request.flush({ data: null });
  });

  it('submits an authenticated password change', () => {
    authService.changePassword('CurrentPass1!', 'NewPass1!').subscribe();
    const request = httpTestingController.expectOne('/api/users/me/password');

    expect(request.request.method).toBe('POST');
    expect(request.request.body).toEqual({
      currentPassword: 'CurrentPass1!',
      newPassword: 'NewPass1!'
    });
    request.flush({ data: null });
  });

  it('completes social registration and persists the returned session', () => {
    authService.beginSocialSignup({
      signupToken: 'signup-token',
      emailAddress: 'member@example.com',
      name: 'Workspace Member',
      suggestedUsername: 'member'
    });

    authService.completeSocialSignup({
      signupToken: 'signup-token',
      username: 'member',
      tenantId: 'workspace',
      password: 'StrongPass1!',
      captchaToken: 'captcha-token'
    }).subscribe();

    const request = httpTestingController.expectOne('/api/auth/oauth/signup');
    expect(request.request.body.username).toBe('member');
    request.flush({ data: { username: 'member', tenantId: 'workspace', token: 'social-jwt' } });
    expect(authService.getToken()).toBe('social-jwt');
    expect(authService.getPendingSocialSignup()).toBeNull();
  });

  it('sends CAPTCHA with password recovery requests', () => {
    authService.requestPasswordReset('user@example.com', 'demo-1', 'captcha-token').subscribe();

    const request = httpTestingController.expectOne('/api/auth/password/forgot');
    expect(request.request.body).toEqual({
      emailAddress: 'user@example.com',
      tenantId: 'demo-1',
      captchaToken: 'captcha-token'
    });
    request.flush({ data: null });
  });

  it('loads a local CAPTCHA challenge through the configured API service', () => {
    authService.getCaptchaChallenge().subscribe(challenge => {
      expect(challenge).toEqual({
        challengeId: 'captcha-challenge',
        question: '3 + 4',
        expiresAt: '2026-12-25T00:00:00Z'
      });
    });

    const request = httpTestingController.expectOne('/api/auth/captcha');
    expect(request.request.method).toBe('GET');
    request.flush({
      data: {
        challengeId: 'captcha-challenge',
        question: '3 + 4',
        expiresAt: '2026-12-25T00:00:00Z'
      }
    });
  });
});
