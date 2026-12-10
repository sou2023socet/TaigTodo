import { Injectable } from '@angular/core';
import { map, Observable } from 'rxjs';
import { ApiService } from './api.service';
import { WorkflowStatus, WorkflowStatusRequest } from '../models/workflow-status.interface';

@Injectable({ providedIn: 'root' })
export class WorkflowStatusService {
  constructor(private apiService: ApiService) {}

  list(): Observable<WorkflowStatus[]> {
    return this.apiService.get<WorkflowStatus[]>('/team/settings/statuses').pipe(map(response => response.data ?? []));
  }

  create(status: WorkflowStatusRequest): Observable<WorkflowStatus> {
    return this.apiService.post<WorkflowStatus>('/team/settings/statuses', status).pipe(map(response => response.data!));
  }

  update(key: string, status: WorkflowStatusRequest): Observable<WorkflowStatus> {
    return this.apiService.put<WorkflowStatus>(`/team/settings/statuses/${encodeURIComponent(key)}`, status)
      .pipe(map(response => response.data!));
  }

  delete(key: string): Observable<void> {
    return this.apiService.delete<void>(`/team/settings/statuses/${encodeURIComponent(key)}`).pipe(map(() => {}));
  }
}
