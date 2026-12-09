import { Component, OnInit, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { NavigationEnd, Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { filter } from 'rxjs';
import { AuthService } from '../../services/auth.service';
import { TodoService } from '../../services/todo.service';
import { AuthResponse } from '../../models/auth-response.interface';
import { UserProfile } from '../../models/user-profile.interface';
import { UserProfileService } from '../../services/user-profile.service';
import { APP_MESSAGES } from '../../messages/app-messages';
import { getUserFacingError } from '../../utils/user-facing-error';

@Component({
  selector: 'app-workspace-layout',
  standalone: true,
  imports: [CommonModule, RouterLink, RouterLinkActive, RouterOutlet],
  templateUrl: './workspace-layout.component.html'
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
    private router: Router
  ) {}

  ngOnInit(): void {
    this.theme.set(localStorage.getItem('todo-theme') === 'dark' ? 'dark' : 'light');
    document.documentElement.dataset['theme'] = this.theme();
    this.authService.currentUser$.subscribe(user => this.currentUser.set(user));
    this.profileService.getProfile().subscribe({
      next: profile => this.profile.set(profile),
      error: err => this.navigationError.set(getUserFacingError(err, APP_MESSAGES.errors.loadProfile))
    });
    this.loadSections();
    this.router.events.pipe(filter((event): event is NavigationEnd => event instanceof NavigationEnd))
      .subscribe(() => this.loadSections());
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
