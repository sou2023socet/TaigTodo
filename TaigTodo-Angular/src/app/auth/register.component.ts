import { AbstractControl, FormBuilder, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { ChangeDetectorRef, Component, ViewChild } from '@angular/core';
import { NgFor, NgIf } from '@angular/common';
import { Router, RouterLink } from '@angular/router';
import { AuthService } from '../core/services/auth.service';
import { APP_MESSAGES } from '../core/messages/app-messages';
import { SocialSignupContext } from '../core/models/social-signup.interface';
import { getUserFacingError } from '../core/utils/user-facing-error';
import { AlertMessageComponent } from '../shared/components/alert-message/alert-message.component';
import { BrandMarkComponent } from '../shared/components/brand-mark/brand-mark.component';
import { finalize } from 'rxjs/operators';
import { CaptchaChallengeComponent } from './captcha-challenge.component';
import { getCaptchaConfig, getSocialSignInUrl } from '../core/config/runtime-config';

@Component({
  selector: 'app-register',
  standalone: true,
  imports: [NgIf, NgFor, ReactiveFormsModule, RouterLink, AlertMessageComponent, BrandMarkComponent, CaptchaChallengeComponent],
  templateUrl: './register.component.html',
  styleUrl: './auth.component.css'
})
export class RegisterComponent {
  readonly messages = APP_MESSAGES;
  registerForm: FormGroup;
  loading = false;
  error: string | null = null;
  registered = false;
  captchaToken = '';
  readonly socialSignup: SocialSignupContext | null;
  @ViewChild(CaptchaChallengeComponent) private captchaChallenge?: CaptchaChallengeComponent;
  readonly captchaEnabled = getCaptchaConfig().enabled;
  readonly socialProviders = [
    { name: 'Google', mark: 'G', key: 'google', url: getSocialSignInUrl('google') },
    { name: 'GitHub', mark: 'GH', key: 'github', url: getSocialSignInUrl('github') },
    { name: 'LinkedIn', mark: 'in', key: 'linkedin', url: getSocialSignInUrl('linkedin') }
  ];

  constructor(
    private fb: FormBuilder,
    private authService: AuthService,
    private router: Router,
    private cdr: ChangeDetectorRef
  ) {
    this.socialSignup = this.authService.getPendingSocialSignup();
    this.registerForm = this.fb.group({
      tenantId: ['', [Validators.required, Validators.minLength(3), Validators.maxLength(100)]],
      name: [this.socialSignup?.name || '', this.socialSignup ? [] : [Validators.required, Validators.maxLength(200)]],
      username: [this.socialSignup?.suggestedUsername || '', [Validators.required, Validators.minLength(3), Validators.maxLength(100)]],
      emailAddress: [this.socialSignup?.emailAddress || '', this.socialSignup ? [] : [Validators.required, Validators.email, Validators.maxLength(254)]],
      password: ['', [Validators.required, Validators.minLength(8), Validators.maxLength(128), this.passwordValidator]],
      confirmPassword: ['', [Validators.required]]
    }, { validators: this.passwordMatchValidator });
  }

  get isSocialSignup(): boolean {
    return this.socialSignup !== null;
  }

  passwordValidator(control: AbstractControl): { [key: string]: boolean } | null {
    const value = control.value;
    if (!value) return null;
    const valid = /[A-Z]/.test(value) && /[a-z]/.test(value) && /\d/.test(value) && /[!@#$%^&*()_+\-=[\]{};':"\\|,.<>/?]/.test(value);
    return valid ? null : { invalidPassword: true };
  }

  passwordMatchValidator(group: AbstractControl): { [key: string]: boolean } | null {
    const password = group.get('password')?.value;
    const confirmation = group.get('confirmPassword')?.value;
    return password && confirmation && password !== confirmation ? { passwordMismatch: true } : null;
  }

  onSubmit(): void {
    if (this.loading) return;
    if (this.registerForm.invalid) {
      this.registerForm.markAllAsTouched();
      return;
    }
    if (!this.captchaToken) {
      this.error = 'Complete the security check before creating your account.';
      return;
    }

    this.loading = true;
    this.error = null;
    if (this.socialSignup) {
      const values = this.registerForm.getRawValue();
      this.authService.completeSocialSignup({
        signupToken: this.socialSignup.signupToken,
        username: values.username,
        tenantId: values.tenantId,
        password: values.password,
        captchaToken: this.captchaToken
      }).pipe(
        finalize(() => {
          this.loading = false;
          this.cdr.markForCheck();
        })
      ).subscribe({
        next: user => {
          if (user.token) {
            void this.router.navigate(['/projects']);
            return;
          }
          this.error = 'Your account was created, but sign-in could not be completed. Please sign in.';
        },
        error: err => {
          this.captchaChallenge?.reset();
          this.error = getUserFacingError(err, APP_MESSAGES.errors.registration);
        }
      });
      return;
    }

    const { confirmPassword, ...authRequest } = this.registerForm.getRawValue();
    authRequest.captchaToken = this.captchaToken || undefined;
    this.authService.register(authRequest).pipe(
      finalize(() => {
        this.loading = false;
        this.cdr.markForCheck();
      })
    ).subscribe({
      next: () => {
        this.registered = true;
      },
      error: err => {
        this.captchaChallenge?.reset();
        this.error = getUserFacingError(err, APP_MESSAGES.errors.registration);
      }
    });
  }

  cancelSocialSignup(): void {
    this.authService.clearPendingSocialSignup();
    void this.router.navigate(['/login']);
  }
}
