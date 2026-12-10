import { Injectable, signal } from '@angular/core';

export type ToastType = 'success' | 'error';

export interface ToastMessage {
  message: string;
  type: ToastType;
}

@Injectable({ providedIn: 'root' })
export class ToastService {
  private static readonly DISPLAY_DURATION_MS = 3500;

  readonly current = signal<ToastMessage | null>(null);
  private timeoutId: ReturnType<typeof setTimeout> | null = null;

  show(message: string, type: ToastType = 'success'): void {
    this.clearTimer();
    this.current.set({ message, type });
    this.timeoutId = setTimeout(() => {
      this.current.set(null);
      this.timeoutId = null;
    }, ToastService.DISPLAY_DURATION_MS);
  }

  dismiss(): void {
    this.clearTimer();
    this.current.set(null);
  }

  private clearTimer(): void {
    if (this.timeoutId !== null) {
      clearTimeout(this.timeoutId);
      this.timeoutId = null;
    }
  }
}
