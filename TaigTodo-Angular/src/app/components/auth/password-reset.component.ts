import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormBuilder, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { AuthService } from '../../services/auth.service';

@Component({
  selector: 'app-password-reset',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, RouterLink],
  template: `
    <main class="auth-shell">
      <section class="auth-panel">
        <div class="auth-brand" aria-label="TaigTodo"><span class="brand-mark taiga-mark">T</span><strong>TaigTodo</strong></div>
        <h1>{{ token ? 'Choose a new password' : 'Reset your password' }}</h1>
        <p class="muted">{{ token ? 'Use a new password to recover access to your account.' : 'We will email a secure reset link if the account matches.' }}</p>
        <form *ngIf="!complete" [formGroup]="form" (ngSubmit)="submit()" class="form-stack">
          <ng-container *ngIf="!token; else newPasswordFields">
            <label class="field"><span>Workspace ID</span><input formControlName="tenantId" autocomplete="organization"></label>
            <label class="field"><span>Email address</span><input formControlName="emailAddress" type="email" autocomplete="email"></label>
          </ng-container>
          <ng-template #newPasswordFields>
            <label class="field"><span>New password</span><input formControlName="password" type="password" autocomplete="new-password"></label>
            <label class="field"><span>Confirm new password</span><input formControlName="confirmPassword" type="password" autocomplete="new-password"></label>
            <p *ngIf="form.hasError('mismatch')" class="form-hint">Passwords must match.</p>
          </ng-template>
          <p *ngIf="error" class="alert alert-error">{{ error }}</p>
          <p *ngIf="notice" class="alert alert-success">{{ notice }}</p>
          <button class="button button-primary button-wide" type="submit" [disabled]="loading">
            <span *ngIf="loading" class="spinner"></span>
            {{ loading ? 'Please wait…' : (token ? 'Update password' : 'Send reset link') }}
          </button>
        </form>
        <p *ngIf="complete" class="alert alert-success">{{ notice }}</p>
        <p class="auth-footer"><a routerLink="/login" queryParamsHandling="preserve">Back to sign in</a></p>
      </section>
    </main>
  `
})
export class PasswordResetComponent implements OnInit {
  token: string | null = null;
  loading = false;
  complete = false;
  error: string | null = null;
  notice: string | null = null;
  readonly form: FormGroup;

  constructor(
    private fb: FormBuilder,
    private route: ActivatedRoute,
    private authService: AuthService
  ) {
    this.form = this.fb.group({
      tenantId: ['', [Validators.minLength(3), Validators.maxLength(100)]],
      emailAddress: ['', [Validators.email]],
      password: ['', [Validators.minLength(8), Validators.maxLength(128)]],
      confirmPassword: ['']
    });
  }

  ngOnInit(): void {
    this.route.queryParamMap.subscribe(params => {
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
        this.form.get('emailAddress')?.setValidators([Validators.required, Validators.email]);
        this.form.get('tenantId')?.updateValueAndValidity();
        this.form.get('emailAddress')?.updateValueAndValidity();
      }
    });
  }

  submit(): void {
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
    this.loading = true;
    const request = this.token
      ? this.authService.resetPassword(this.token, this.form.get('password')?.value || '')
      : this.authService.requestPasswordReset(
        this.form.get('emailAddress')?.value || '',
        this.form.get('tenantId')?.value || ''
      );
    request.subscribe({
      next: () => {
        this.loading = false;
        this.notice = this.token
          ? 'Your password has been updated. You can now sign in.'
          : 'If an active account matches those details, password reset instructions will be sent.';
        this.complete = !!this.token;
      },
      error: err => {
        this.loading = false;
        this.error = err.error?.message || (this.token
          ? 'Unable to reset your password. The link may have expired.'
          : 'Unable to request a reset email right now.');
      }
    });
  }
}
