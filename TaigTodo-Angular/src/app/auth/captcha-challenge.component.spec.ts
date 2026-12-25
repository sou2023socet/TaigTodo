import { TestBed } from '@angular/core/testing';
import { Subject } from 'rxjs';
import { describe, expect, it, vi } from 'vitest';

import { AuthService } from '../core/services/auth.service';
import { CaptchaChallengeComponent } from './captcha-challenge.component';

describe('CaptchaChallengeComponent', () => {
  it('renders the backend challenge and emits an answer token', () => {
    const challenge = new Subject<{
      challengeId: string;
      question: string;
      expiresAt: string;
    }>();
    TestBed.configureTestingModule({
      imports: [CaptchaChallengeComponent],
      providers: [{
        provide: AuthService,
        useValue: {
          getCaptchaChallenge: vi.fn(() => challenge)
        }
      }]
    });
    const fixture = TestBed.createComponent(CaptchaChallengeComponent);
    const tokenChange = vi.spyOn(fixture.componentInstance.tokenChange, 'emit');

    fixture.detectChanges(false);
    challenge.next({
      challengeId: 'captcha-challenge',
      question: '3 + 4',
      expiresAt: '2026-12-25T00:00:00Z'
    });
    expect(fixture.componentInstance.localQuestion).toBe('3 + 4');
    fixture.changeDetectorRef.detectChanges();

    expect(fixture.nativeElement.textContent).toContain('3 + 4');
    const answerInput = fixture.nativeElement.querySelector(
      'input[aria-label="CAPTCHA answer"]'
    ) as HTMLInputElement;
    answerInput.value = '7';
    answerInput.dispatchEvent(new Event('input'));

    expect(tokenChange).toHaveBeenCalledWith('local:captcha-challenge:7');
  });

  it('shows a visible retry action when the local challenge cannot load', () => {
    const challenge = new Subject<{
      challengeId: string;
      question: string;
      expiresAt: string;
    }>();
    TestBed.configureTestingModule({
      imports: [CaptchaChallengeComponent],
      providers: [{
        provide: AuthService,
        useValue: {
          getCaptchaChallenge: vi.fn(() => challenge)
        }
      }]
    });
    const fixture = TestBed.createComponent(CaptchaChallengeComponent);
    fixture.detectChanges(false);
    challenge.error(new Error('network unavailable'));
    fixture.detectChanges();

    expect(fixture.nativeElement.querySelector('[role="alert"]')?.textContent)
      .toContain('Security verification could not be loaded.');
    expect(fixture.nativeElement.textContent).toContain('Retry security check');
  });
});
