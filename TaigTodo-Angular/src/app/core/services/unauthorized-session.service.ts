import { Injectable, signal } from '@angular/core';
import { Router } from '@angular/router';
import { AuthService } from './auth.service';

@Injectable({ providedIn: 'root' })
export class UnauthorizedSessionService {
  readonly remainingSeconds = signal<number | null>(null);

  private countdownTimer: ReturnType<typeof setInterval> | null = null;
  private signingOut = false;

  constructor(
    private readonly authService: AuthService,
    private readonly router: Router
  ) {}

  beginUnauthorizedCountdown(): void {
    if (this.countdownTimer || this.signingOut) return;

    this.remainingSeconds.set(10);
    this.countdownTimer = setInterval(() => {
      const remaining = this.remainingSeconds();
      if (remaining === null) return;
      if (remaining <= 1) {
        this.signOut();
        return;
      }
      this.remainingSeconds.set(remaining - 1);
    }, 1000);
  }

  signOutNow(): void {
    this.signOut();
  }

  private signOut(): void {
    if (this.signingOut) return;
    this.signingOut = true;
    if (this.countdownTimer) {
      clearInterval(this.countdownTimer);
      this.countdownTimer = null;
    }
    this.remainingSeconds.set(null);
    this.authService.logout();
    void this.router.navigate(['/login'], { queryParams: { reason: 'session-expired' } })
      .finally(() => this.signingOut = false);
  }
}
