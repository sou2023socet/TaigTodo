import { Component } from '@angular/core';
import { FormBuilder, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { CommonModule } from '@angular/common';
import { AuthService } from '../../services/auth.service';
import { AuthRequest } from '../../models/auth-request.interface';
import { safeInternalReturnUrl } from '../../utils/return-url';
import { APP_MESSAGES } from '../../messages/app-messages';
import { getUserFacingError } from '../../utils/user-facing-error';

@Component({
  selector: 'app-login',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, RouterLink],
  templateUrl: './login.component.html'
})
export class LoginComponent {
  readonly messages = APP_MESSAGES;
  loginForm: FormGroup;
  loading = false;
  error: string | null = null;
  notice: string | null = null;
  loginCodeStep = false;
  verificationRequired = false;
  challengeId: string | null = null;

  constructor(
    private fb: FormBuilder,
    private authService: AuthService,
    private router: Router,
    private route: ActivatedRoute
  ) {
    this.loginForm = this.fb.group({
      tenantId: ['', [Validators.required, Validators.minLength(3), Validators.maxLength(100)]],
      username: ['', [Validators.required, Validators.minLength(3), Validators.maxLength(100)]],
      password: ['', [Validators.required, Validators.minLength(8), Validators.maxLength(128)]],
      code: [''],
      trustBrowser: [false]
    });
  }

  onSubmit(): void {
    if (this.loading) return;
    if (this.loginCodeStep) {
      if (!/^\d{6}$/.test(String(this.loginForm.get('code')?.value || '').trim())) {
        this.error = 'Enter the six-digit code sent to your email.';
        return;
      }
    } else if (this.loginForm.invalid) {
      this.loginForm.markAllAsTouched();
      return;
    }

    this.loading = true;
    this.error = null;
    if (this.loginCodeStep) {
      const code = String(this.loginForm.get('code')?.value || '').trim();
      if (!this.challengeId) {
        this.loading = false;
        this.error = 'Your sign-in challenge expired. Please sign in again.';
        this.loginCodeStep = false;
        return;
      }
      const trustBrowser = this.loginForm.get('trustBrowser')?.value === true;
      this.authService.verifyLoginCode(this.challengeId, code, trustBrowser).subscribe({
        next: () => this.finishLogin(),
        error: err => {
          this.loading = false;
          this.error = getUserFacingError(err, APP_MESSAGES.errors.verifyLoginCode);
        }
      });
      return;
    }

    const formValue = this.loginForm.getRawValue();
    const authRequest: AuthRequest = {
      tenantId: formValue.tenantId,
      username: formValue.username,
      password: formValue.password
    };
    this.authService.login(authRequest).subscribe({
      next: user => {
        this.loading = false;
        if (user.requiresEmailCode && user.challengeId) {
          this.challengeId = user.challengeId;
          this.loginCodeStep = true;
          this.notice = 'A sign-in code was sent to your email. It expires in 10 minutes.';
          this.loginForm.get('password')?.reset();
          return;
        }
        if (user.emailVerificationRequired) {
          this.verificationRequired = true;
          this.notice = 'Verify your email address before signing in.';
          return;
        }
        if (user.token) this.finishLogin();
      },
      error: err => {
        this.loading = false;
        this.error = getUserFacingError(err, APP_MESSAGES.errors.login);
      }
    });
  }

  resendVerification(): void {
    const { tenantId, username } = this.loginForm.getRawValue();
    this.loading = true;
    this.error = null;
    this.authService.resendVerification(username, tenantId).subscribe({
      next: () => {
        this.loading = false;
        this.notice = 'If this account needs verification, a confirmation email has been sent.';
      },
      error: err => {
        this.loading = false;
        this.error = getUserFacingError(err, APP_MESSAGES.errors.sendVerificationEmail);
      }
    });
  }

  backToSignIn(): void {
    this.loginCodeStep = false;
    this.challengeId = null;
    this.notice = null;
    this.loginForm.patchValue({ code: '', trustBrowser: false });
  }

  private finishLogin(): void {
    this.loading = false;
    const returnUrl = safeInternalReturnUrl(
      this.route.snapshot.queryParamMap.get('returnUrl'),
      '/dashboard'
    );
    this.router.navigateByUrl(returnUrl);
  }
}
