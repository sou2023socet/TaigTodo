import { ChangeDetectorRef, Component, DestroyRef, OnInit, ViewChild } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { NgIf } from '@angular/common';
import { FormBuilder, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { AuthService } from '../core/services/auth.service';
import { APP_MESSAGES } from '../core/messages/app-messages';
import { getUserFacingError } from '../core/utils/user-facing-error';
import { AlertMessageComponent } from '../shared/components/alert-message/alert-message.component';
import { BrandMarkComponent } from '../shared/components/brand-mark/brand-mark.component';
import { finalize } from 'rxjs/operators';
import { CaptchaChallengeComponent } from './captcha-challenge.component';

@Component({
  selector: 'app-password-reset',
  standalone: true,
  imports: [NgIf, ReactiveFormsModule, RouterLink, AlertMessageComponent, BrandMarkComponent, CaptchaChallengeComponent],
  styleUrl: './auth.component.css',
  template: `
    <main class="auth-shell">
      <section class="auth-panel">
        <div class="auth-brand" aria-label="TaigTodo"><app-brand-mark></app-brand-mark><strong>TaigTodo</strong><span class="auth-brand-label">PASSWORD RESET</span></div>
        <h1>{{ token ? 'Choose a new password' : 'Reset your password' }}</h1>
        <p class="muted">{{ token ? 'Set a new password to secure your account and get back to work.' : 'We’ll email a secure reset link if the account matches.' }}</p>
        <form *ngIf="!complete" [formGroup]="form" (ngSubmit)="submit()" class="form-stack">
          <ng-container *ngIf="!token; else newPasswordFields">
            <label class="field"><span>Workspace ID</span><input formControlName="tenantId" minlength="3" maxlength="100" autocomplete="organization"></label>
            <p *ngIf="form.get('tenantId')?.touched && form.get('tenantId')?.invalid" class="form-hint">
              {{ form.get('tenantId')?.hasError('required') ? messages.validation.required('Workspace ID') : messages.validation.lengthRange('Workspace ID', 3, 100) }}
            </p>
            <label class="field"><span>Email address</span><input formControlName="emailAddress" type="email" maxlength="254" autocomplete="email"></label>
            <p *ngIf="form.get('emailAddress')?.touched && form.get('emailAddress')?.invalid" class="form-hint">
              {{ form.get('emailAddress')?.hasError('required') ? messages.validation.required('Email address') : messages.validation.email('Email address') }}
            </p>
            <app-captcha-challenge (tokenChange)="captchaToken = $event"></app-captcha-challenge>
          </ng-container>
          <ng-template #newPasswordFields>
            <label class="field"><span>New password</span><input formControlName="password" type="password" minlength="8" maxlength="128" autocomplete="new-password"></label>
            <p *ngIf="form.get('password')?.touched && form.get('password')?.invalid" class="form-hint">
              {{ form.get('password')?.hasError('required') ? messages.validation.required('Password') : (form.get('password')?.hasError('maxlength') ? messages.validation.maxLength('Password', 128) : messages.validation.passwordRequirements) }}
            </p>
            <label class="field"><span>Confirm new password</span><input formControlName="confirmPassword" type="password" maxlength="128" autocomplete="new-password"></label>
            <p *ngIf="form.get('confirmPassword')?.touched && form.get('confirmPassword')?.hasError('required')" class="form-hint">
              {{ messages.validation.required('Password confirmation') }}
            </p>
            <p *ngIf="form.hasError('mismatch')" class="form-hint">{{ messages.validation.passwordMismatch }}</p>
          </ng-template>
          <app-alert-message [message]="error" kind="error"></app-alert-message>
          <app-alert-message [message]="notice" kind="success"></app-alert-message>
          <button class="button button-primary button-wide" type="submit" [disabled]="loading">
            <span *ngIf="loading" class="spinner"></span>
            {{ loading ? 'Please wait…' : (token ? 'Update password' : 'Send reset link') }}
          </button>
        </form>
        <app-alert-message [message]="complete ? notice : null" kind="success"></app-alert-message>
        <p class="auth-footer"><a routerLink="/login" queryParamsHandling="preserve">Back to sign in</a></p>
        <p class="auth-trust-note"><span aria-hidden="true">✓</span> Reset links expire after 30 minutes and can be used once.</p>
      </section>
    </main>
  `
})
export class PasswordResetComponent implements OnInit {
  readonly messages = APP_MESSAGES;
  token: string | null = null;
  loading = false;
  complete = false;
  error: string | null = null;
  notice: string | null = null;
  captchaToken = '';
  readonly form: FormGroup;
  @ViewChild(CaptchaChallengeComponent) private captchaChallenge?: CaptchaChallengeComponent;

  constructor(
    private fb: FormBuilder,
    private route: ActivatedRoute,
    private authService: AuthService,
    private destroyRef: DestroyRef,
    private cdr: ChangeDetectorRef
  ) {
    this.form = this.fb.group({
      tenantId: ['', [Validators.minLength(3), Validators.maxLength(100)]],
      emailAddress: ['', [Validators.email, Validators.maxLength(254)]],
      password: ['', [Validators.minLength(8), Validators.maxLength(128)]],
      confirmPassword: ['']
    });
  }

  ngOnInit(): void {
    this.route.queryParamMap.pipe(takeUntilDestroyed(this.destroyRef)).subscribe(params => {
      this.token = params.get('token');
      if (this.token) {
        this.form.get('password')?.setValidators([
          Validators.required,
          Validators.minLength(8),
          Validators.maxLength(128),
          Validators.pattern(/(?=.*[A-Z])(?=.*[a-z])(?=.*\d)(?=.*[!@#$%^&*()_+\-=[\]{};':"\\|,.<>/?])/)
        ]);
        this.form.get('confirmPassword')?.setValidators([Validators.required]);
        this.form.get('password')?.updateValueAndValidity();
        this.form.get('confirmPassword')?.updateValueAndValidity();
      } else {
        this.form.get('tenantId')?.setValidators([Validators.required, Validators.minLength(3), Validators.maxLength(100)]);
        this.form.get('emailAddress')?.setValidators([Validators.required, Validators.email, Validators.maxLength(254)]);
        this.form.get('tenantId')?.updateValueAndValidity();
        this.form.get('emailAddress')?.updateValueAndValidity();
      }
    });
  }

  submit(): void {
    if (this.loading) return;
    this.error = null;
    this.notice = null;
    this.form.setErrors(null);
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    if (this.token && this.form.get('password')?.value !== this.form.get('confirmPassword')?.value) {
      this.form.setErrors({ mismatch: true });
      return;
    }
    if (!this.token && !this.captchaToken) {
      this.error = 'Complete the security check before continuing.';
      return;
    }
    this.loading = true;
    const request = this.token
      ? this.authService.resetPassword(this.token, this.form.get('password')?.value || '')
      : this.authService.requestPasswordReset(
        this.form.get('emailAddress')?.value || '',
        this.form.get('tenantId')?.value || '',
        this.captchaToken
      );
    request.pipe(
      finalize(() => {
        this.loading = false;
        if (!this.token) this.captchaChallenge?.reset();
        this.cdr.markForCheck();
      })
    ).subscribe({
      next: () => {
        this.notice = this.token
          ? APP_MESSAGES.alerts.passwordUpdated
          : APP_MESSAGES.alerts.passwordResetRequested;
        this.complete = !!this.token;
      },
      error: err => {
        this.error = getUserFacingError(
          err,
          this.token ? APP_MESSAGES.errors.resetPassword : APP_MESSAGES.errors.requestPasswordReset
        );
      }
    });
  }
}
