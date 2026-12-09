import { Component, OnInit, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, RouterLink, Router } from '@angular/router';
import { ProjectsService } from '../../services/projects.service';
import { ProjectSettings } from '../../models/project.interface';
import { ConfirmDialogComponent } from '../confirm-dialog/confirm-dialog.component';
import { IconComponent } from '../icon/icon.component';
import { ToastService } from '../../services/toast.service';
import { LoadingSkeletonComponent } from '../loading-skeleton/loading-skeleton.component';
import { APP_MESSAGES } from '../../messages/app-messages';
import { getUserFacingError } from '../../utils/user-facing-error';

@Component({
  selector: 'app-project-settings',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink, ConfirmDialogComponent, IconComponent, LoadingSkeletonComponent],
  templateUrl: './project-settings.component.html'
})
export class ProjectSettingsComponent implements OnInit {
  readonly messages = APP_MESSAGES;
  projectName = '';
  settings = signal<ProjectSettings | null>(null);
  form = { name: '', description: '', icon: 'grid' };
  readonly icons = ['grid', 'rocket', 'book', 'compass', 'code', 'leaf', 'star', 'chart', 'heart', 'briefcase'];
  loading = signal(true);
  saving = signal(false);
  archiving = signal(false);
  error = signal<string | null>(null);
  confirmation = signal(false);

  constructor(
    private route: ActivatedRoute,
    private router: Router,
    private projectsService: ProjectsService,
    private toastService: ToastService
  ) {}

  ngOnInit(): void {
    this.route.paramMap.subscribe(params => {
      this.projectName = params.get('projectName') || '';
      this.loadSettings();
    });
  }

  loadSettings(): void {
    this.loading.set(true);
    this.projectsService.getSettings(this.projectName).subscribe({
      next: settings => {
        this.settings.set(settings);
        this.form = { name: settings.name, description: settings.description, icon: settings.icon };
        this.loading.set(false);
        this.error.set(null);
      },
      error: err => {
        this.loading.set(false);
        this.error.set(getUserFacingError(err, APP_MESSAGES.errors.loadProjectSettings));
      }
    });
  }

  save(): void {
    if (!this.settings()?.canManageSettings || this.saving()) return;
    this.saving.set(true);
    this.error.set(null);
    this.projectsService.updateSettings(this.projectName, {
      name: this.form.name.trim(),
      description: this.form.description.trim(),
      icon: this.form.icon
    }).subscribe({
      next: settings => {
        this.settings.set(settings);
        this.form = { name: settings.name, description: settings.description, icon: settings.icon };
        this.saving.set(false);
        this.toastService.show(APP_MESSAGES.alerts.projectSettingsSaved);
        if (settings.name !== this.projectName) {
          this.router.navigate(['/projects', settings.name, 'settings'], {
            replaceUrl: true
          });
        }
      },
      error: err => {
        this.saving.set(false);
        this.error.set(getUserFacingError(err, APP_MESSAGES.errors.saveProjectSettings));
      }
    });
  }

  archive(): void {
    if (!this.settings()?.canArchive || this.archiving()) return;
    this.confirmation.set(true);
  }

  confirmArchive(): void {
    if (!this.settings()?.canArchive || this.archiving()) return;
    this.confirmation.set(false);
    this.archiving.set(true);
    this.error.set(null);
    this.projectsService.archiveProject(this.projectName).subscribe({
      next: () => this.router.navigate(['/projects']),
      error: err => {
        this.archiving.set(false);
        this.error.set(getUserFacingError(err, APP_MESSAGES.errors.archiveProject));
      }
    });
  }

  goBack(): void {
    if (window.history.length > 1) {
      window.history.back();
      return;
    }

    void this.router.navigate(['/projects', this.projectName, 'dashboard']);
  }
}
