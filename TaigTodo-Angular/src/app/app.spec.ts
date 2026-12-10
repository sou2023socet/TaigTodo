import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { App } from './app';
import { UnauthorizedSessionService } from './core/services/unauthorized-session.service';
import { vi } from 'vitest';

describe('App', () => {
  const remainingSeconds = signal<number | null>(null);
  const signOutNow = vi.fn();

  beforeEach(async () => {
    remainingSeconds.set(null);
    signOutNow.mockReset();
    await TestBed.configureTestingModule({
      imports: [App],
      providers: [
        provideRouter([]),
        { provide: UnauthorizedSessionService, useValue: { remainingSeconds, signOutNow } }
      ],
    }).compileComponents();
  });

  it('should create the app', () => {
    const fixture = TestBed.createComponent(App);
    const app = fixture.componentInstance;
    expect(app).toBeTruthy();
  });

  it('should render the router outlet', async () => {
    const fixture = TestBed.createComponent(App);
    await fixture.whenStable();
    const compiled = fixture.nativeElement as HTMLElement;
    expect(compiled.querySelector('router-outlet')).toBeTruthy();
  });

  it('shows the centered session alert and allows immediate sign-out', async () => {
    const fixture = TestBed.createComponent(App);
    remainingSeconds.set(10);
    fixture.detectChanges();

    const compiled = fixture.nativeElement as HTMLElement;
    expect(compiled.querySelector('[role="alertdialog"]')?.textContent).toContain('10');
    compiled.querySelector<HTMLButtonElement>('.session-expired-dialog button')?.click();
    expect(signOutNow).toHaveBeenCalledOnce();
  });
});
