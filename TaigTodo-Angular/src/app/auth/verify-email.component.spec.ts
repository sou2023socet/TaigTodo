import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, provideRouter } from '@angular/router';
import { throwError } from 'rxjs';
import { describe, expect, it, vi } from 'vitest';

import { AuthService } from '../core/services/auth.service';
import { VerifyEmailComponent } from './verify-email.component';

describe('VerifyEmailComponent', () => {
  it('clears loading and shows an error for an invalid confirmation link', () => {
    const authService = {
      verifyRegistration: vi.fn(() =>
        throwError(() => ({ status: 400, error: { message: 'Invalid or expired confirmation token' } }))
      )
    };

    TestBed.configureTestingModule({
      imports: [VerifyEmailComponent],
      providers: [
        provideRouter([]),
        { provide: AuthService, useValue: authService },
        {
          provide: ActivatedRoute,
          useValue: { snapshot: { queryParamMap: { get: () => 'invalid-token' } } }
        }
      ]
    });

    const component = TestBed.createComponent(VerifyEmailComponent).componentInstance;
    component.ngOnInit();

    expect(component.loading).toBe(false);
    expect(component.success).toBeNull();
    expect(component.error).toBe('This confirmation link is invalid or expired.');
  });
});
