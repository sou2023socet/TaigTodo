import { Injectable } from '@angular/core';
import { map, Observable } from 'rxjs';
import { ApiService } from './api.service';
import { BacklogTicket, ProjectSettings } from '../models/project.interface';
import { ProjectList } from '../models/project-list.interface';
import { PageResponse } from '../models/page-response.interface';

@Injectable({ providedIn: 'root' })
export class ProjectsService {
  constructor(private apiService: ApiService) {}

  listProjects(): Observable<ProjectList> {
    return this.apiService.get<ProjectList>('/projects')
      .pipe(map(response => response.data!));
  }

  getBacklog(
    projectName: string,
    page: number,
    search: string,
    status: string
  ): Observable<PageResponse<BacklogTicket>> {
    const params: Record<string, string | number> = { page, size: 100 };
    if (search.trim()) params['search'] = search.trim();
    if (status) params['status'] = status;
    return this.apiService.get<PageResponse<BacklogTicket>>(
      `/projects/${encodeURIComponent(projectName)}/backlog`,
      params
    ).pipe(map(response => response.data!));
  }

  getSettings(projectName: string): Observable<ProjectSettings> {
    return this.apiService.get<ProjectSettings>(
      `/projects/${encodeURIComponent(projectName)}/settings`
    ).pipe(map(response => response.data!));
  }

  updateSettings(projectName: string, settings: Pick<ProjectSettings, 'name' | 'description' | 'icon'>): Observable<ProjectSettings> {
    return this.apiService.put<ProjectSettings>(
      `/projects/${encodeURIComponent(projectName)}/settings`,
      settings
    ).pipe(map(response => response.data!));
  }

  archiveProject(projectName: string): Observable<void> {
    return this.apiService.delete<void>(`/projects/${encodeURIComponent(projectName)}`)
      .pipe(map(() => {}));
  }
}
