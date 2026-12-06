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
});
