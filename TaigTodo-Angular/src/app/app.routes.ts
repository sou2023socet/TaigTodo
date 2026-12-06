import { Routes } from '@angular/router';
import { LoginComponent } from './components/auth/login.component';
import { RegisterComponent } from './components/auth/register.component';
import { AuthGuard } from './guards/auth.guard';

export const routes: Routes = [
  { path: '', redirectTo: '/projects', pathMatch: 'full' },
  { path: 'login', component: LoginComponent },
  { path: 'register', component: RegisterComponent },
  { path: 'verify-email', loadComponent: () => import('./components/auth/verify-email.component').then(module => module.VerifyEmailComponent) },
  { path: 'forgot-password', loadComponent: () => import('./components/auth/password-reset.component').then(module => module.PasswordResetComponent) },
  { path: 'reset-password', loadComponent: () => import('./components/auth/password-reset.component').then(module => module.PasswordResetComponent) },
  {
    path: '',
    loadComponent: () => import('./components/workspace-layout/workspace-layout.component').then(module => module.WorkspaceLayoutComponent),
    canActivate: [AuthGuard],
    children: [
      { path: 'dashboard', loadComponent: () => import('./components/dashboard/dashboard.component').then(module => module.DashboardComponent) },
      { path: 'project', redirectTo: 'projects', pathMatch: 'full' },
      { path: 'project/:projectName', redirectTo: 'projects/:projectName/dashboard', pathMatch: 'full' },
      { path: 'projects', loadComponent: () => import('./components/projects/projects.component').then(module => module.ProjectsComponent) },
      { path: 'projects/:projectName/dashboard', loadComponent: () => import('./components/project-dashboard/project-dashboard.component').then(module => module.ProjectDashboardComponent) },
      { path: 'projects/:projectName', redirectTo: 'projects/:projectName/dashboard', pathMatch: 'full' },
      { path: 'projects/:projectName/backlog', loadComponent: () => import('./components/backlog/backlog.component').then(module => module.BacklogComponent) },
      { path: 'projects/:projectName/settings', loadComponent: () => import('./components/project-settings/project-settings.component').then(module => module.ProjectSettingsComponent) },
      { path: 'team/settings', loadComponent: () => import('./components/team-settings/team-settings.component').then(module => module.TeamSettingsComponent) },
      { path: 'settings/profile', loadComponent: () => import('./components/profile-settings/profile-settings.component').then(module => module.ProfileSettingsComponent) },
      { path: 'ticket/:id', loadComponent: () => import('./components/ticket-detail/ticket-detail.component').then(module => module.TicketDetailComponent) }
    ]
  },
  { path: '**', redirectTo: '/login' }
];
