import { TestBed } from '@angular/core/testing';
import { HttpErrorResponse, HttpHandler, HttpRequest, HttpResponse } from '@angular/common/http';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { of, throwError } from 'rxjs';
import { AuthService } from '../services/auth.service';
import { UnauthorizedSessionService } from '../services/unauthorized-session.service';
import { AuthInterceptor } from './auth.interceptor';

describe('AuthInterceptor unauthorized session handling', () => {
  let token: string | null;
  let beginUnauthorizedCountdown: ReturnType<typeof vi.fn>;
  let interceptor: AuthInterceptor;

  beforeEach(() => {
    token = 'session-token';
    beginUnauthorizedCountdown = vi.fn();
    TestBed.configureTestingModule({
      providers: [
        AuthInterceptor,
        { provide: AuthService, useValue: { getToken: () => token } },
        { provide: UnauthorizedSessionService, useValue: { beginUnauthorizedCountdown } }
      ]
    });
    interceptor = TestBed.inject(AuthInterceptor);
  });

  afterEach(() => {
    TestBed.resetTestingModule();
  });

  it('starts the countdown for a protected request returning 401', () => {
    const request = new HttpRequest('GET', 'http://localhost:8080/api/todo');
    let forwardedAuthorization: string | null = null;
    const next: HttpHandler = {
      handle: forwarded => {
        forwardedAuthorization = forwarded.headers.get('Authorization');
        return throwError(() => new HttpErrorResponse({ status: 401 }));
      }
    };

    interceptor.intercept(request, next).subscribe({ error: () => {} });

    expect(forwardedAuthorization).toBe('Bearer session-token');
    expect(beginUnauthorizedCountdown).toHaveBeenCalledOnce();
  });

  it('does not start the countdown for authentication or forbidden responses', () => {
    const authRequest = new HttpRequest('POST', 'http://localhost:8080/api/auth/login', {});
    const forbiddenRequest = new HttpRequest('GET', 'http://localhost:8080/api/todo');
    const authNext: HttpHandler = {
      handle: vi.fn(() => throwError(() => new HttpErrorResponse({ status: 401 })))
    };
    const forbiddenNext: HttpHandler = {
      handle: vi.fn(() => throwError(() => new HttpErrorResponse({ status: 403 })))
    };
    const unauthenticatedNext: HttpHandler = {
      handle: vi.fn(() => throwError(() => new HttpErrorResponse({ status: 401 })))
    };

    interceptor.intercept(authRequest, authNext).subscribe({ error: () => {} });
    interceptor.intercept(forbiddenRequest, forbiddenNext).subscribe({ error: () => {} });
    token = null;
    interceptor.intercept(forbiddenRequest, unauthenticatedNext).subscribe({ error: () => {} });

    expect(beginUnauthorizedCountdown).not.toHaveBeenCalled();
  });

  it('does not attach a stale bearer token to public authentication requests', () => {
    const request = new HttpRequest('POST', 'http://localhost:8080/api/auth/login', {});
    let forwardedAuthorization: string | null = null;
    const next: HttpHandler = {
      handle: forwarded => {
        forwardedAuthorization = forwarded.headers.get('Authorization');
        return of(new HttpResponse());
      }
    };

    interceptor.intercept(request, next).subscribe();

    expect(forwardedAuthorization).toBeNull();
  });
});
