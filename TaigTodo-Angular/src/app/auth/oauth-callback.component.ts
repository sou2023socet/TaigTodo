import { ChangeDetectorRef, Component, OnInit } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { NgIf } from '@angular/common';
import { finalize } from 'rxjs/operators';
import { AuthService } from '../core/services/auth.service';
import { SocialSignupContext } from '../core/models/social-signup.interface';
import { BrandMarkComponent } from '../shared/components/brand-mark/brand-mark.component';

@Component({
  selector: 'app-oauth-callback',
  standalone: true,
  imports: [NgIf, RouterLink, BrandMarkComponent],
  template: `
    <main class="auth-shell">
      <section class="auth-panel">
        <div class="auth-brand" aria-label="TaigTodo"><app-brand-mark></app-brand-mark><strong>TaigTodo</strong></div>
        <h1>{{ loading ? 'Securely connecting your account' : 'Connection needs another try' }}</h1>
        <p class="muted">{{ loading ? 'Please wait while we finish connecting your account.' : error }}</p>
        <a *ngIf="!loading" class="button button-primary button-wide" routerLink="/login">Back to sign in</a>
        <p class="auth-trust-note"><span aria-hidden="true">✓</span> Your account details are protected.</p>
      </section>
    </main>
  `,
  styleUrl: './auth.component.css'
})
export class OAuthCallbackComponent implements OnInit {
  loading = true;
  error = 'This social registration has expired. Start again from sign in.';

  constructor(
    private authService: AuthService,
    private router: Router,
    private cdr: ChangeDetectorRef
  ) {}

  ngOnInit(): void {
    const params = new URLSearchParams(window.location.hash.replace(/^#/, ''));
    const token = params.get('access_token');
    const username = params.get('username');
    const tenantId = params.get('tenantId');
    const signupToken = params.get('signup_token');
    window.history.replaceState(null, '', window.location.pathname + window.location.search);

    if (token && username && tenantId) {
      this.authService.completeSocialLogin(username, tenantId, token);
      void this.router.navigate(['/projects']);
      return;
    }
    if (!signupToken) {
      this.loading = false;
      this.error = 'The social sign-in response was incomplete. Please try again.';
      return;
    }

    this.authService.loadSocialSignupDetails(signupToken).pipe(
      finalize(() => {
        this.loading = false;
        this.cdr.markForCheck();
      })
    ).subscribe({
      next: details => {
        const context: SocialSignupContext = { signupToken, ...details };
        this.authService.beginSocialSignup(context);
        void this.router.navigate(['/register']);
      },
      error: () => {
        this.error = 'This social registration expired. Start again from sign in.';
        this.cdr.markForCheck();
      }
    });
  }
}
