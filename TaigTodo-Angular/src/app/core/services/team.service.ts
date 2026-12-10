import { Injectable } from '@angular/core';
import { Observable, map } from 'rxjs';
import { ApiService } from './api.service';
import { Member } from '../models/member.interface';
import { CreateMemberRequest } from '../models/create-member-request.interface';
import { TeamSettings } from '../models/team-settings.interface';
import { Permission } from '../models/permission.enum';
import { WorkspaceRole } from '../models/workspace-role.interface';
import { ProjectMembership } from '../models/project-membership.interface';

@Injectable({ providedIn: 'root' })
export class TeamService {
  constructor(private apiService: ApiService) {}

  getMembers(): Observable<Member[]> {
    return this.apiService.get<Member[]>('/team/members').pipe(map(response => response.data ?? []));
  }

  getSettings(): Observable<TeamSettings> {
    return this.apiService.get<TeamSettings>('/team/settings').pipe(map(response => response.data!));
  }

  updateRole(username: string, role: string, permissions?: Permission[], deniedPermissions?: Permission[]): Observable<Member> {
    return this.apiService.put<Member>(`/team/members/${encodeURIComponent(username)}/role`, { role, permissions, deniedPermissions })
      .pipe(map(response => response.data!));
  }

  updateMemberProfile(
    username: string,
    profile: Pick<Member, 'name' | 'emailAddress'> & { username: string; temporaryPassword?: string }
  ): Observable<Member> {
    return this.apiService.put<Member>(`/team/members/${encodeURIComponent(username)}`, profile)
      .pipe(map(response => response.data!));
  }

  updateMemberStatus(username: string, status: 'ACTIVE' | 'DISABLED'): Observable<Member> {
    return this.apiService.patch<Member>(`/team/members/${encodeURIComponent(username)}/status`, { status })
      .pipe(map(response => response.data!));
  }

  addMember(request: CreateMemberRequest): Observable<Member> {
    return this.apiService.post<Member>('/team/members', request).pipe(map(response => response.data!));
  }

  getProjectOptions(): Observable<string[]> {
    return this.apiService.get<string[]>('/team/projects').pipe(map(response => response.data ?? []));
  }

  getMemberProjects(username: string): Observable<ProjectMembership> {
    return this.apiService.get<ProjectMembership>(`/team/members/${encodeURIComponent(username)}/projects`)
      .pipe(map(response => response.data!));
  }

  updateMemberProjects(username: string, projectNames: string[]): Observable<ProjectMembership> {
    return this.apiService.put<ProjectMembership>(
      `/team/members/${encodeURIComponent(username)}/projects`, { projectNames })
      .pipe(map(response => response.data!));
  }

  deleteMember(username: string): Observable<void> {
    return this.apiService.delete<void>(`/team/members/${encodeURIComponent(username)}`).pipe(map(() => {}));
  }

  getRoles(): Observable<WorkspaceRole[]> {
    return this.apiService.get<WorkspaceRole[]>('/team/roles').pipe(map(response => response.data ?? []));
  }

  createRole(role: Omit<WorkspaceRole, 'system'>): Observable<WorkspaceRole> {
    return this.apiService.post<WorkspaceRole>('/team/roles', role).pipe(map(response => response.data!));
  }

  updateRoleDefinition(name: string, role: Omit<WorkspaceRole, 'system'>): Observable<WorkspaceRole> {
    return this.apiService.put<WorkspaceRole>(`/team/roles/${encodeURIComponent(name)}`, role).pipe(map(response => response.data!));
  }

  deleteRoleDefinition(name: string): Observable<void> {
    return this.apiService.delete<void>(`/team/roles/${encodeURIComponent(name)}`).pipe(map(() => {}));
  }
}
