import { TestBed } from '@angular/core/testing';
import { ActivatedRouteSnapshot, convertToParamMap, provideRouter, Router, RouterStateSnapshot } from '@angular/router';
import { describe, expect, it } from 'vitest';

import { AuthGuard } from './auth.guard';
import { AuthService } from '../services/auth.service';

describe('AuthGuard', () => {
  function state(url: string): RouterStateSnapshot {
    return { url } as RouterStateSnapshot;
  }

  function route(): ActivatedRouteSnapshot {
    return { paramMap: convertToParamMap({}) } as unknown as ActivatedRouteSnapshot;
  }

  it('allows an authenticated route', () => {
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        AuthGuard,
        { provide: AuthService, useValue: { isAuthenticated: () => true } }
      ]
    });

    expect(TestBed.inject(AuthGuard).canActivate(route(), state('/projects'))).toBe(true);
  });

  it('redirects unauthenticated users to login with the requested return URL', () => {
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        AuthGuard,
        { provide: AuthService, useValue: { isAuthenticated: () => false } }
      ]
    });

    const guard = TestBed.inject(AuthGuard);
    const router = TestBed.inject(Router);
    const result = guard.canActivate(route(), state('/projects'));
    const urlTree = router.parseUrl('/login?returnUrl=%2Fprojects');

    expect(result).toEqual(urlTree);
  });
});
