import { ChangeDetectorRef, Component, ViewChild } from '@angular/core';
import { NgFor, NgIf } from '@angular/common';
import { FormBuilder, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { AuthService } from '../core/services/auth.service';
import { AuthRequest } from '../core/models/auth-request.interface';
import { safeInternalReturnUrl } from '../core/utils/return-url';
import { APP_MESSAGES } from '../core/messages/app-messages';
import { getUserFacingError } from '../core/utils/user-facing-error';
import { AlertMessageComponent } from '../shared/components/alert-message/alert-message.component';
import { BrandMarkComponent } from '../shared/components/brand-mark/brand-mark.component';
import { finalize } from 'rxjs/operators';
import { CaptchaChallengeComponent } from './captcha-challenge.component';
import { getCaptchaConfig, getSocialSignInUrl } from '../core/config/runtime-config';

@Component({
  selector: 'app-login',
  standalone: true,
  imports: [NgIf, NgFor, ReactiveFormsModule, RouterLink, AlertMessageComponent, BrandMarkComponent, CaptchaChallengeComponent],
  templateUrl: './login.component.html',
  styleUrl: './auth.component.css'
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
  captchaToken = '';
  @ViewChild(CaptchaChallengeComponent) private captchaChallenge?: CaptchaChallengeComponent;
  readonly captchaEnabled = getCaptchaConfig().enabled;
  readonly socialProviders = [
    { name: 'Google', mark: 'G', key: 'google' as const, url: getSocialSignInUrl('google') },
    { name: 'GitHub', mark: 'GH', key: 'github' as const, url: getSocialSignInUrl('github') },
    { name: 'LinkedIn', mark: 'in', key: 'linkedin' as const, url: getSocialSignInUrl('linkedin') }
  ];

  constructor(
    private fb: FormBuilder,
    private authService: AuthService,
    private router: Router,
    private route: ActivatedRoute,
    private cdr: ChangeDetectorRef
  ) {
    this.loginForm = this.fb.group({
      tenantId: ['', [Validators.required, Validators.minLength(3), Validators.maxLength(100)]],
      username: ['', [Validators.required, Validators.minLength(3), Validators.maxLength(100)]],
      password: ['', [Validators.required, Validators.minLength(8), Validators.maxLength(128)]],
      code: [''],
      trustBrowser: [false]
    });
    this.error = this.oauthErrorMessage(this.route.snapshot.queryParamMap.get('oauthError'));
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
    } else if (!this.captchaToken) {
      this.error = 'Complete the security check before signing in.';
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
      this.authService.verifyLoginCode(this.challengeId, code, trustBrowser).pipe(
        finalize(() => {
          this.loading = false;
          this.cdr.markForCheck();
        })
      ).subscribe({
        next: () => this.finishLogin(),
        error: err => {
          this.error = getUserFacingError(err, APP_MESSAGES.errors.verifyLoginCode);
          this.cdr.markForCheck();
        }
      });
      return;
    }

    const formValue = this.loginForm.getRawValue();
    const authRequest: AuthRequest = {
      tenantId: formValue.tenantId,
      username: formValue.username,
      password: formValue.password,
      captchaToken: this.captchaToken || undefined
    };
    this.authService.login(authRequest).pipe(
      finalize(() => {
        this.loading = false;
        this.cdr.markForCheck();
      })
    ).subscribe({
      next: user => {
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
        this.captchaChallenge?.reset();
        this.error = getUserFacingError(err, APP_MESSAGES.errors.login);
        this.cdr.markForCheck();
      }
    });
  }

  resendVerification(): void {
    const { tenantId, username } = this.loginForm.getRawValue();
    this.loading = true;
    this.error = null;
    this.authService.resendVerification(username, tenantId).pipe(
      finalize(() => this.loading = false)
    ).subscribe({
      next: () => {
        this.notice = 'If this account needs verification, a confirmation email has been sent.';
      },
      error: err => {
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

  private oauthErrorMessage(code: string | null): string | null {
    switch (code) {
      case 'not-configured':
        return 'Social sign-in is not configured yet.';
      case 'invalid-request':
        return 'This social sign-in request was invalid. Please start again.';
      case 'email-unavailable':
        return 'The provider did not share a usable email address.';
      case 'email-unverified':
        return 'Verify your email address with the provider before continuing.';
      case 'account-not-linked':
        return 'This verified email could not be matched to an active account.';
      case 'account-disabled':
        return 'This account is not available for social sign-in. Contact your workspace administrator.';
      case 'signup-expired':
        return 'Your social registration expired. Please start again.';
      case 'oauth-denied':
        return 'Social sign-in was cancelled or could not be verified.';
      case 'oauth-failed':
        return 'Social sign-in could not be completed. Please try again.';
      default:
        return null;
    }
  }
}
