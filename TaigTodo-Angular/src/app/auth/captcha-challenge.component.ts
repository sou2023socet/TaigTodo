import { CommonModule } from '@angular/common';
import { AfterViewInit, ChangeDetectorRef, Component, ElementRef, EventEmitter, Output, ViewChild } from '@angular/core';
import { getCaptchaConfig } from '../core/config/runtime-config';
import { AuthService } from '../core/services/auth.service';

declare global {
  interface Window {
    turnstile?: {
      render(container: HTMLElement, options: Record<string, unknown>): string;
      reset(widgetId?: string): void;
    };
  }
}

@Component({
  selector: 'app-captcha-challenge',
  standalone: true,
  imports: [CommonModule],
  styleUrl: './captcha-challenge.component.css',
  template: `
    <div class="captcha-wrap">
      <span class="captcha-label">Security verification</span>
      <ng-container *ngIf="enabled; else localCaptcha">
        <div #captchaHost class="captcha-host"></div>
      </ng-container>
      <ng-template #localCaptcha>
        <div class="captcha-local-row">
          <span class="captcha-question">{{ localQuestion || 'Loading verification…' }}</span>
          <input class="captcha-answer"
                 type="text"
                 inputmode="numeric"
                 maxlength="6"
                 [value]="localAnswer"
                 (input)="onLocalAnswer($event)"
                 aria-label="CAPTCHA answer"
                 placeholder="Answer">
          <button type="button" class="captcha-refresh" (click)="loadLocalChallenge()" aria-label="Refresh CAPTCHA">↻</button>
        </div>
      </ng-template>
      <p *ngIf="captchaError" class="captcha-error" role="alert">{{ captchaError }}</p>
      <button *ngIf="captchaError && canRetry" type="button" class="button button-secondary captcha-retry"
        (click)="retry()">Retry security check</button>
      <span *ngIf="!token && !captchaError" class="form-hint">Complete the security check to continue.</span>
    </div>
  `
})
export class CaptchaChallengeComponent implements AfterViewInit {
  @ViewChild('captchaHost') captchaHost?: ElementRef<HTMLElement>;
  @Output() tokenChange = new EventEmitter<string>();
  readonly enabled: boolean;
  readonly siteKey: string;
  token = '';
  localAnswer = '';
  localQuestion = '';
  captchaError: string | null = null;
  loading = false;
  private localChallengeId = '';
  private widgetId: string | null = null;

  constructor(
    private authService: AuthService,
    private cdr: ChangeDetectorRef
  ) {
    const config = getCaptchaConfig();
    this.enabled = config.enabled;
    this.siteKey = config.siteKey;
  }

  ngAfterViewInit(): void {
    if (this.enabled) {
      if (!this.siteKey) {
        this.captchaError = 'Turnstile is enabled, but its public site key is missing.';
        return;
      }
      this.initializeTurnstile();
    } else {
      void this.loadLocalChallenge();
    }
  }

  get canRetry(): boolean {
    return !this.enabled || !!this.siteKey;
  }

  reset(): void {
    this.captchaError = null;
    if (this.enabled) {
      this.clearToken();
      if (this.widgetId && window.turnstile) window.turnstile.reset(this.widgetId);
      return;
    }
    void this.loadLocalChallenge();
  }

  loadLocalChallenge(): void {
    this.loading = true;
    this.captchaError = null;
    this.localAnswer = '';
    this.clearToken();
    this.localChallengeId = '';
    this.localQuestion = 'Loading verification…';
    this.authService.getCaptchaChallenge().subscribe({
      next: challenge => {
        this.loading = false;
        this.localChallengeId = challenge.challengeId;
        this.localQuestion = challenge.question;
        this.cdr.markForCheck();
      },
      error: () => {
        this.loading = false;
        this.localQuestion = '';
        this.captchaError = 'Security verification could not be loaded.';
        this.cdr.markForCheck();
      }
    });
  }

  retry(): void {
    if (this.enabled) {
      this.initializeTurnstile();
      return;
    }
    this.loadLocalChallenge();
  }

  onLocalAnswer(event: Event): void {
    const value = (event.target as HTMLInputElement).value.trim();
    this.localAnswer = value;
    if (this.localChallengeId && /^-?\d+$/.test(value)) {
      this.token = `local:${this.localChallengeId}:${value}`;
      this.tokenChange.emit(this.token);
    } else {
      this.token = '';
      this.tokenChange.emit('');
    }
  }

  private initializeTurnstile(): void {
    this.loading = true;
    this.captchaError = null;
    this.loadScript()
      .then(() => this.render())
      .then(() => {
        this.loading = false;
        this.cdr.markForCheck();
      })
      .catch(() => {
        this.loading = false;
        this.captchaError = 'Security verification could not be loaded. Check your connection and retry.';
        this.cdr.markForCheck();
      });
  }

  private loadScript(): Promise<void> {
    if (window.turnstile) return Promise.resolve();

    const existing = document.querySelector<HTMLScriptElement>('script[data-taigtodo-turnstile]');
    if (existing) {
      if (existing.dataset['loaded'] === 'true' || existing.dataset['failed'] === 'true') {
        existing.remove();
        return this.loadScript();
      }
      return new Promise((resolve, reject) => {
        existing.addEventListener('load', () => {
          existing.dataset['loaded'] = 'true';
          resolve();
        }, { once: true });
        existing.addEventListener('error', () => {
          existing.dataset['failed'] = 'true';
          existing.remove();
          reject(new Error('Unable to load CAPTCHA'));
        }, { once: true });
      });
    }
    return new Promise((resolve, reject) => {
      const script = document.createElement('script');
      script.src = 'https://challenges.cloudflare.com/turnstile/v0/api.js';
      script.async = true;
      script.defer = true;
      script.dataset['taigtodoTurnstile'] = 'true';
      script.addEventListener('load', () => {
        script.dataset['loaded'] = 'true';
        resolve();
      }, { once: true });
      script.addEventListener('error', () => {
        script.dataset['failed'] = 'true';
        script.remove();
        reject(new Error('Unable to load CAPTCHA'));
      }, { once: true });
      document.head.appendChild(script);
    });
  }

  private render(): Promise<void> {
    const host = this.captchaHost?.nativeElement;
    if (!host || !window.turnstile) {
      return Promise.reject(new Error('CAPTCHA widget is unavailable'));
    }
    this.widgetId = window.turnstile.render(host, {
      sitekey: this.siteKey,
      callback: (token: string) => {
        this.token = token;
        this.captchaError = null;
        this.tokenChange.emit(token);
        this.cdr.markForCheck();
      },
      'expired-callback': () => {
        this.clearToken();
        this.captchaError = 'Security verification expired. Complete it again.';
        this.cdr.markForCheck();
      },
      'error-callback': () => {
        this.clearToken();
        this.captchaError = 'Security verification failed. Retry the check.';
        this.cdr.markForCheck();
      }
    });
    return Promise.resolve();
  }

  private clearToken(): void {
    this.token = '';
    this.tokenChange.emit('');
  }
}
