import { Routes } from '@angular/router';
import { AuthGuard } from './core/guards/auth.guard';

export const routes: Routes = [
  { path: '', redirectTo: '/projects', pathMatch: 'full' },
  { path: 'login', loadComponent: () => import('./auth/login.component').then(module => module.LoginComponent) },
  { path: 'register', loadComponent: () => import('./auth/register.component').then(module => module.RegisterComponent) },
  { path: 'verify-email', loadComponent: () => import('./auth/verify-email.component').then(module => module.VerifyEmailComponent) },
  { path: 'forgot-password', loadComponent: () => import('./auth/password-reset.component').then(module => module.PasswordResetComponent) },
  { path: 'forgot-account', loadComponent: () => import('./auth/forgot-account.component').then(module => module.ForgotAccountComponent) },
  { path: 'oauth/callback', loadComponent: () => import('./auth/oauth-callback.component').then(module => module.OAuthCallbackComponent) },
  { path: 'reset-password', loadComponent: () => import('./auth/password-reset.component').then(module => module.PasswordResetComponent) },
  {
    path: '',
    loadComponent: () => import('./layouts/workspace-layout/workspace-layout.component').then(module => module.WorkspaceLayoutComponent),
    canActivate: [AuthGuard],
    children: [
      { path: 'dashboard', loadComponent: () => import('./pages/dashboard/dashboard.component').then(module => module.DashboardComponent) },
      { path: 'project', redirectTo: 'projects', pathMatch: 'full' },
      { path: 'project/:projectName', redirectTo: 'projects/:projectName/dashboard', pathMatch: 'full' },
      { path: 'projects', loadComponent: () => import('./pages/projects/projects.component').then(module => module.ProjectsComponent) },
      { path: 'projects/:projectName/dashboard', loadComponent: () => import('./pages/project-dashboard/project-dashboard.component').then(module => module.ProjectDashboardComponent) },
      { path: 'projects/:projectName', redirectTo: 'projects/:projectName/dashboard', pathMatch: 'full' },
      { path: 'projects/:projectName/backlog', loadComponent: () => import('./pages/backlog/backlog.component').then(module => module.BacklogComponent) },
      { path: 'projects/:projectName/settings', loadComponent: () => import('./pages/project-settings/project-settings.component').then(module => module.ProjectSettingsComponent) },
      { path: 'team/settings', loadComponent: () => import('./pages/team-settings/team-settings.component').then(module => module.TeamSettingsComponent) },
      { path: 'settings/profile', loadComponent: () => import('./pages/profile-settings/profile-settings.component').then(module => module.ProfileSettingsComponent) },
      { path: 'ticket/:id', loadComponent: () => import('./pages/ticket-detail/ticket-detail.component').then(module => module.TicketDetailComponent) }
    ]
  },
  { path: '**', redirectTo: '/login' }
];
