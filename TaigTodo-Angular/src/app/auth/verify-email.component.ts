import { Component, OnInit } from '@angular/core';
import { NgIf } from '@angular/common';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { AuthService } from '../core/services/auth.service';
import { APP_MESSAGES } from '../core/messages/app-messages';
import { getUserFacingError } from '../core/utils/user-facing-error';
import { AlertMessageComponent } from '../shared/components/alert-message/alert-message.component';
import { BrandMarkComponent } from '../shared/components/brand-mark/brand-mark.component';

@Component({
  selector: 'app-verify-email',
  standalone: true,
  imports: [NgIf, RouterLink, AlertMessageComponent, BrandMarkComponent],
  template: `
    <main class="auth-shell">
      <section class="auth-panel">
        <div class="auth-brand" aria-label="TaigTodo"><app-brand-mark></app-brand-mark><strong>TaigTodo</strong></div>
        <h1>Email confirmation</h1>
        <p *ngIf="loading" class="muted">Confirming your email…</p>
        <app-alert-message [message]="success" kind="success"></app-alert-message>
        <app-alert-message [message]="error" kind="error"></app-alert-message>
        <a class="button button-primary button-wide" routerLink="/login" queryParamsHandling="preserve">Continue to sign in</a>
      </section>
    </main>
  `
})
export class VerifyEmailComponent implements OnInit {
  loading = true;
  success: string | null = null;
  error: string | null = null;

  constructor(private route: ActivatedRoute, private authService: AuthService) {}

  ngOnInit(): void {
    const token = this.route.snapshot.queryParamMap.get('token');
    if (!token) {
      this.loading = false;
      this.error = 'This confirmation link is incomplete.';
      return;
    }
    this.authService.verifyRegistration(token).subscribe({
      next: () => {
        this.loading = false;
        this.success = 'Your email is verified. You can now sign in.';
      },
      error: err => {
        this.loading = false;
        this.error = getUserFacingError(err, APP_MESSAGES.errors.invalidConfirmationLink);
      }
    });
  }
}
