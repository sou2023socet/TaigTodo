import { ChangeDetectorRef, Component, ViewChild } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormBuilder, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { finalize } from 'rxjs/operators';
import { AuthService } from '../core/services/auth.service';
import { getUserFacingError } from '../core/utils/user-facing-error';
import { AlertMessageComponent } from '../shared/components/alert-message/alert-message.component';
import { BrandMarkComponent } from '../shared/components/brand-mark/brand-mark.component';
import { CaptchaChallengeComponent } from './captcha-challenge.component';

@Component({
  selector: 'app-forgot-account',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, RouterLink, AlertMessageComponent, BrandMarkComponent, CaptchaChallengeComponent],
  styleUrl: './auth.component.css',
  template: `
    <main class="auth-shell">
      <section class="auth-panel">
        <div class="auth-brand" aria-label="TaigTodo">
          <app-brand-mark></app-brand-mark><strong>TaigTodo</strong><span class="auth-brand-label">ACCOUNT RECOVERY</span>
        </div>
        <div class="auth-icon-badge" aria-hidden="true">?</div>
        <h1>Find your account</h1>
        <p class="muted">Enter the email address you used with TaigTodo. We’ll send your username, workspace ID, and a secure password reset link if an account matches.</p>

        <form *ngIf="!requested" [formGroup]="form" (ngSubmit)="submit()" class="form-stack">
          <label class="field">
            <span>Email address</span>
            <input formControlName="emailAddress" type="email" maxlength="254" autocomplete="email" placeholder="you@example.com" required>
          </label>
          <small *ngIf="form.get('emailAddress')?.touched && form.get('emailAddress')?.invalid" class="form-hint">
            {{ form.get('emailAddress')?.hasError('required') ? 'Enter your email address.' : 'Enter a valid email address.' }}
          </small>
          <app-captcha-challenge (tokenChange)="captchaToken = $event"></app-captcha-challenge>
          <app-alert-message [message]="error" kind="error"></app-alert-message>
          <button class="button button-primary button-wide" type="submit" [disabled]="loading">
            <span *ngIf="loading" class="spinner"></span>
            {{ loading ? 'Checking securely…' : 'Email my account details' }}
          </button>
        </form>

        <section *ngIf="requested" class="auth-recovery-result" role="status" aria-live="polite">
          <span class="auth-success-icon" aria-hidden="true">✉</span>
          <h2>Check your inbox</h2>
          <p>If an account matches that email address, we’ve sent its username, workspace ID, and a secure link to create a new password.</p>
          <button class="button button-secondary button-wide" type="button" (click)="resetRequest()">Try another email</button>
        </section>

        <p class="auth-footer"><a routerLink="/login">Back to sign in</a></p>
        <p class="auth-trust-note"><span aria-hidden="true">✓</span> We never reveal whether an email is registered.</p>
      </section>
    </main>
  `
})
export class ForgotAccountComponent {
  readonly form: FormGroup;
  loading = false;
  requested = false;
  error: string | null = null;
  captchaToken = '';
  @ViewChild(CaptchaChallengeComponent) private captchaChallenge?: CaptchaChallengeComponent;

  constructor(
    private fb: FormBuilder,
    private authService: AuthService,
    private cdr: ChangeDetectorRef
  ) {
    this.form = this.fb.group({
      emailAddress: ['', [Validators.required, Validators.email, Validators.maxLength(254)]]
    });
  }

  submit(): void {
    if (this.loading || this.requested) return;
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    if (!this.captchaToken) {
      this.error = 'Complete the security check before requesting account details.';
      return;
    }

    this.loading = true;
    this.error = null;
    this.authService.requestAccountRecovery(
      String(this.form.get('emailAddress')?.value || '').trim(),
      this.captchaToken
    ).pipe(
      finalize(() => {
        this.loading = false;
        this.cdr.markForCheck();
      })
    ).subscribe({
      next: () => {
        this.requested = true;
        this.captchaToken = '';
      },
      error: err => {
        this.captchaChallenge?.reset();
        this.error = getUserFacingError(err, 'Unable to request account details right now.');
      }
    });
  }

  resetRequest(): void {
    this.requested = false;
    this.error = null;
    this.captchaToken = '';
    this.captchaChallenge?.reset();
  }
}
