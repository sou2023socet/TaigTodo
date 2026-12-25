import { Component, OnInit, signal } from '@angular/core';
import { NgFor, NgIf } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { ProjectsService } from '../../core/services/projects.service';
import { TodoService } from '../../core/services/todo.service';
import { ProjectSummary } from '../../core/models/project.interface';
import { IconComponent } from '../../shared/components/icon/icon.component';
import { LoadingSkeletonComponent } from '../../shared/components/loading-skeleton/loading-skeleton.component';
import { APP_MESSAGES } from '../../core/messages/app-messages';
import { getUserFacingError } from '../../core/utils/user-facing-error';
import { AlertMessageComponent } from '../../shared/components/alert-message/alert-message.component';
import { SearchFieldComponent } from '../../shared/components/search-field/search-field.component';
import { EmptyStateComponent } from '../../shared/components/empty-state/empty-state.component';

@Component({
  selector: 'app-projects',
  standalone: true,
  imports: [NgFor, NgIf, FormsModule, RouterLink, IconComponent, LoadingSkeletonComponent, AlertMessageComponent, SearchFieldComponent, EmptyStateComponent],
  templateUrl: './projects.component.html',
  styleUrl: './projects.component.css'
})
export class ProjectsComponent implements OnInit {
  projects = signal<ProjectSummary[]>([]);
  canCreateProjects = signal(false);
  loading = signal(true);
  error = signal<string | null>(null);
  creating = signal(false);
  projectName = '';
  search = '';

  constructor(
    private projectsService: ProjectsService,
    private todoService: TodoService,
    private router: Router
  ) {}

  ngOnInit(): void {
    this.loadProjects();
  }

  get visibleProjects(): ProjectSummary[] {
    const query = this.search.trim().toLowerCase();
    return this.projects().filter(project =>
      !query || project.name.toLowerCase().includes(query) || project.description.toLowerCase().includes(query));
  }

  loadProjects(): void {
    this.loading.set(true);
    this.projectsService.listProjects().subscribe({
      next: result => {
        this.projects.set(result.projects);
        this.canCreateProjects.set(result.canCreateProjects);
        this.loading.set(false);
        this.error.set(null);
      },
      error: err => {
        this.loading.set(false);
        this.error.set(getUserFacingError(err, APP_MESSAGES.errors.loadProjects));
      }
    });
  }

  createProject(): void {
    const name = this.projectName.trim();
    if (!name || !this.canCreateProjects()) return;
    this.todoService.createSection(name).subscribe({
      next: () => {
        this.projectName = '';
        this.creating.set(false);
        this.router.navigate(['/projects', name, 'dashboard']);
      },
      error: err => this.error.set(getUserFacingError(err, APP_MESSAGES.errors.createProject))
    });
  }

  completionPercent(project: ProjectSummary): number {
    return project.ticketCount ? Math.round(project.completedCount * 100 / project.ticketCount) : 0;
  }

}
