import { Component, DestroyRef, OnInit, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { NgFor, NgIf } from '@angular/common';
import { NavigationEnd, Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { filter } from 'rxjs';
import { AuthService } from '../../core/services/auth.service';
import { TodoService } from '../../core/services/todo.service';
import { AuthResponse } from '../../core/models/auth-response.interface';
import { UserProfile } from '../../core/models/user-profile.interface';
import { UserProfileService } from '../../core/services/user-profile.service';
import { APP_MESSAGES } from '../../core/messages/app-messages';
import { getUserFacingError } from '../../core/utils/user-facing-error';
import { BrandMarkComponent } from '../../shared/components/brand-mark/brand-mark.component';

@Component({
  selector: 'app-workspace-layout',
  standalone: true,
  imports: [NgFor, NgIf, RouterLink, RouterLinkActive, RouterOutlet, BrandMarkComponent],
  templateUrl: './workspace-layout.component.html',
  styleUrl: './workspace-layout.component.css'
})
export class WorkspaceLayoutComponent implements OnInit {
  currentUser = signal<AuthResponse | null>(null);
  profile = signal<UserProfile | null>(null);
  sections = signal<string[]>([]);
  mobileNavOpen = signal(false);
  theme = signal<'light' | 'dark'>('light');
  navigationError = signal<string | null>(null);

  constructor(
    private authService: AuthService,
    private todoService: TodoService,
    private profileService: UserProfileService,
    private router: Router,
    private destroyRef: DestroyRef
  ) {}

  ngOnInit(): void {
    this.theme.set(localStorage.getItem('todo-theme') === 'dark' ? 'dark' : 'light');
    document.documentElement.dataset['theme'] = this.theme();
    this.authService.currentUser$.pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe(user => this.currentUser.set(user));
    this.profileService.getProfile().subscribe({
      next: profile => this.profile.set(profile),
      error: err => this.navigationError.set(getUserFacingError(err, APP_MESSAGES.errors.loadProfile))
    });
    this.loadSections();
    this.router.events.pipe(
      filter((event): event is NavigationEnd => event instanceof NavigationEnd),
      takeUntilDestroyed(this.destroyRef)
    )
      .subscribe(() => {
        this.mobileNavOpen.set(false);
        this.loadSections();
        queueMicrotask(() => window.scrollTo({ top: 0, left: 0, behavior: 'auto' }));
      });
  }

  private loadSections(): void {
    this.todoService.getSections().subscribe({
      next: sections => {
        this.sections.set(sections);
        this.navigationError.set(null);
      },
      error: err => this.navigationError.set(getUserFacingError(err, APP_MESSAGES.errors.loadProjectNavigation))
    });
  }

  toggleTheme(): void {
    this.theme.set(this.theme() === 'light' ? 'dark' : 'light');
    document.documentElement.dataset['theme'] = this.theme();
    localStorage.setItem('todo-theme', this.theme());
  }

  closeMobileNav(): void {
    this.mobileNavOpen.set(false);
  }

  toggleMobileNav(): void {
    this.mobileNavOpen.update(isOpen => !isOpen);
  }

  logout(): void {
    this.authService.logout();
    this.router.navigate(['/login']);
  }
}
