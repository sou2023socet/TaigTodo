import { AbstractControl, FormBuilder, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { Component } from '@angular/core';
import { NgIf } from '@angular/common';
import { Router, RouterLink } from '@angular/router';
import { AuthService } from '../core/services/auth.service';
import { APP_MESSAGES } from '../core/messages/app-messages';
import { getUserFacingError } from '../core/utils/user-facing-error';
import { AlertMessageComponent } from '../shared/components/alert-message/alert-message.component';
import { BrandMarkComponent } from '../shared/components/brand-mark/brand-mark.component';

@Component({
  selector: 'app-register',
  standalone: true,
  imports: [NgIf, ReactiveFormsModule, RouterLink, AlertMessageComponent, BrandMarkComponent],
  templateUrl: './register.component.html'
})
export class RegisterComponent {
  readonly messages = APP_MESSAGES;
  registerForm: FormGroup;
  loading = false;
  error: string | null = null;
  registered = false;

  constructor(
    private fb: FormBuilder,
    private authService: AuthService,
    private router: Router
  ) {
    this.registerForm = this.fb.group({
      tenantId: ['', [Validators.required, Validators.minLength(3), Validators.maxLength(100)]],
      name: ['', [Validators.required, Validators.maxLength(200)]],
      username: ['', [Validators.required, Validators.minLength(3), Validators.maxLength(100)]],
      emailAddress: ['', [Validators.required, Validators.email, Validators.maxLength(254)]],
      password: ['', [Validators.required, Validators.minLength(8), Validators.maxLength(128), this.passwordValidator]],
      confirmPassword: ['', [Validators.required]]
    }, { validators: this.passwordMatchValidator });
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

    this.loading = true;
    this.error = null;
    const { confirmPassword, ...authRequest } = this.registerForm.getRawValue();
    this.authService.register(authRequest).subscribe({
      next: () => {
        this.loading = false;
        this.registered = true;
      },
      error: err => {
        this.loading = false;
        this.error = getUserFacingError(err, APP_MESSAGES.errors.registration);
      }
    });
  }
}
