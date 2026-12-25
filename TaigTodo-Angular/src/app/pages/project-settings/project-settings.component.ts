import { Component, DestroyRef, OnInit, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { NgFor, NgIf, TitleCasePipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, RouterLink, Router } from '@angular/router';
import { ProjectsService } from '../../core/services/projects.service';
import { ProjectSettings } from '../../core/models/project.interface';
import { ConfirmDialogComponent } from '../../shared/components/confirm-dialog/confirm-dialog.component';
import { IconComponent } from '../../shared/components/icon/icon.component';
import { ToastService } from '../../core/services/toast.service';
import { LoadingSkeletonComponent } from '../../shared/components/loading-skeleton/loading-skeleton.component';
import { APP_MESSAGES } from '../../core/messages/app-messages';
import { getUserFacingError } from '../../core/utils/user-facing-error';
import { AlertMessageComponent } from '../../shared/components/alert-message/alert-message.component';
import { catchError, switchMap, tap } from 'rxjs/operators';
import { EMPTY } from 'rxjs';

@Component({
  selector: 'app-project-settings',
  standalone: true,
  imports: [NgFor, NgIf, TitleCasePipe, FormsModule, RouterLink, ConfirmDialogComponent, IconComponent, LoadingSkeletonComponent, AlertMessageComponent],
  templateUrl: './project-settings.component.html',
  styleUrl: './project-settings.component.css'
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
    private toastService: ToastService,
    private destroyRef: DestroyRef
  ) {}

  ngOnInit(): void {
    this.route.paramMap.pipe(
      takeUntilDestroyed(this.destroyRef),
      tap(params => {
        this.projectName = params.get('projectName') || '';
        this.loading.set(true);
      }),
      switchMap(params => {
        const projectName = params.get('projectName') || '';
        if (!projectName) return EMPTY;
        return this.projectsService.getSettings(projectName).pipe(
          tap(settings => {
            this.settings.set(settings);
            this.form = { name: settings.name, description: settings.description, icon: settings.icon };
            this.loading.set(false);
            this.error.set(null);
          }),
          catchError(err => {
            this.loading.set(false);
            this.error.set(getUserFacingError(err, APP_MESSAGES.errors.loadProjectSettings));
            return EMPTY;
          })
        );
      })
    ).subscribe();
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
