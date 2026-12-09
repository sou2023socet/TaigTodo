import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { AuthService } from '../../services/auth.service';
import { APP_MESSAGES } from '../../messages/app-messages';
import { getUserFacingError } from '../../utils/user-facing-error';

@Component({
  selector: 'app-verify-email',
  standalone: true,
  imports: [CommonModule, RouterLink],
  template: `
    <main class="auth-shell">
      <section class="auth-panel">
        <div class="auth-brand" aria-label="TaigTodo"><span class="brand-mark taiga-mark">T</span><strong>TaigTodo</strong></div>
        <h1>Email confirmation</h1>
        <p *ngIf="loading" class="muted">Confirming your email…</p>
        <p *ngIf="success" class="alert alert-success">{{ success }}</p>
        <p *ngIf="error" class="alert alert-error">{{ error }}</p>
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
