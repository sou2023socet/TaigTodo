import { Component, OnInit, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { ProjectsService } from '../../services/projects.service';
import { TodoService } from '../../services/todo.service';
import { ProjectSummary } from '../../models/project.interface';
import { IconComponent } from '../icon/icon.component';
import { LoadingSkeletonComponent } from '../loading-skeleton/loading-skeleton.component';
import { APP_MESSAGES } from '../../messages/app-messages';
import { getUserFacingError } from '../../utils/user-facing-error';

@Component({
  selector: 'app-projects',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink, IconComponent, LoadingSkeletonComponent],
  templateUrl: './projects.component.html'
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
