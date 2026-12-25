import { Component, HostListener, OnInit, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { AuthService } from '../../core/services/auth.service';
import { TeamService } from '../../core/services/team.service';
import { WorkflowStatusService } from '../../core/services/workflow-status.service';
import { IconComponent } from '../../shared/components/icon/icon.component';
import { CreateMemberRequest } from '../../core/models/create-member-request.interface';
import { Member } from '../../core/models/member.interface';
import { TeamSettings } from '../../core/models/team-settings.interface';
import { Permission } from '../../core/models/permission.enum';
import { WorkflowStatus } from '../../core/models/workflow-status.interface';
import { WorkspaceRole } from '../../core/models/workspace-role.interface';
import { ConfirmDialogComponent } from '../../shared/components/confirm-dialog/confirm-dialog.component';
import { ToastService } from '../../core/services/toast.service';
import { LoadingSkeletonComponent } from '../../shared/components/loading-skeleton/loading-skeleton.component';
import { APP_MESSAGES } from '../../core/messages/app-messages';
import { getUserFacingError } from '../../core/utils/user-facing-error';
import { AlertMessageComponent } from '../../shared/components/alert-message/alert-message.component';
import { SearchFieldComponent } from '../../shared/components/search-field/search-field.component';

@Component({
  selector: 'app-team-settings',
  standalone: true,
  imports: [CommonModule, FormsModule, ConfirmDialogComponent, IconComponent, LoadingSkeletonComponent, AlertMessageComponent, SearchFieldComponent],
  templateUrl: './team-settings.component.html',
  styleUrls: ['./team-settings.component.css', './team-settings.members.css', './team-settings.roles.css']
})
export class TeamSettingsComponent implements OnInit {
  readonly permission = Permission;
  settings = signal<TeamSettings | null>(null);
  roles = signal<WorkspaceRole[]>([]);
  statuses = signal<WorkflowStatus[]>([]);
  projects = signal<string[]>([]);
  memberProjects = signal<string[]>([]);
  selectedUsername = signal<string | null>(null);
  memberReadOnly = signal(false);
  memberPanelSection = signal<'details' | 'permissions' | 'projects' | 'view'>('details');
  projectAssignmentsLoading = signal(false);
  projectsLoading = signal(false);
  loading = signal(true);
  saving = signal(false);
  error = signal<string | null>(null);
  openActionMenu = signal<string | null>(null);
  confirmation = signal<{ title: string; message: string; confirmLabel: string; action: () => void } | null>(null);
  showInvite = false;
  showRoleForm = false;
  editingRole = signal<string | null>(null);
  showStatusForm = false;
  editingStatusKey = signal<string | null>(null);
  activeSection = signal<'members' | 'roles' | 'workflow'>('members');
  memberSearch = '';
  permissionOptions = Object.values(Permission);
  inviteForm: CreateMemberRequest = this.emptyInvite();
  memberForm = this.emptyMemberForm();
  roleForm = this.emptyRoleForm();
  statusForm = this.emptyStatusForm();

  constructor(
    private teamService: TeamService,
    private authService: AuthService,
    private workflowStatusService: WorkflowStatusService,
    private toastService: ToastService,
    private router: Router
  ) {}

  get selectedMember(): Member | null {
    const username = this.selectedUsername();
    return this.settings()?.members.find(member => member.username === username) ?? null;
  }

  get assignableRoles(): string[] {
    return this.roles().map(role => role.name).filter(role => role !== 'OWNER' || this.settings()?.role === 'OWNER');
  }

  get filteredMembers(): Member[] {
    const query = this.memberSearch.trim().toLocaleLowerCase();
    const members = this.settings()?.members ?? [];
    return query
      ? members.filter(member =>
        [member.name, member.username, member.emailAddress ?? ''].some(value => value.toLocaleLowerCase().includes(query))
      )
      : members;
  }

  get activeMemberCount(): number {
    return this.settings()?.members.filter(member => member.accountStatus !== 'DISABLED').length ?? 0;
  }

  ngOnInit(): void {
    this.loadSettings();
  }

  toggleInviteForm(): void {
    this.activeSection.set('members');
    this.showInvite = !this.showInvite;
  }

  toggleRoleForm(): void {
    this.showRoleForm = !this.showRoleForm;
    this.editingRole.set(null);
    this.roleForm = this.emptyRoleForm();
  }

  toggleStatusForm(): void {
    this.showStatusForm = !this.showStatusForm;
    this.editingStatusKey.set(null);
    this.statusForm = this.emptyStatusForm();
  }

  loadSettings(): void {
    this.loading.set(true);
    this.teamService.getSettings().subscribe({
      next: settings => {
        this.settings.set(settings);
        this.loading.set(false);
        this.error.set(null);
        this.workflowStatusService.list().subscribe({
          next: statuses => this.statuses.set(statuses),
          error: err => this.error.set(getUserFacingError(err, APP_MESSAGES.errors.loadTicketStatuses))
        });
        if (settings.canAssignRoles) {
          this.teamService.getRoles().subscribe({
            next: roles => this.roles.set(roles),
            error: err => this.error.set(getUserFacingError(err, APP_MESSAGES.errors.loadWorkspaceRoles))
          });
        }
        if (settings.canManageMembers) {
          this.projectsLoading.set(true);
          this.teamService.getProjectOptions().subscribe({
            next: projects => {
              this.projects.set(projects);
              this.projectsLoading.set(false);
            },
            error: err => {
              this.projectsLoading.set(false);
              this.error.set(getUserFacingError(err, APP_MESSAGES.errors.loadProjectOptions));
            }
          });
        } else {
          this.projects.set([]);
        }
      },
      error: err => {
        this.loading.set(false);
        this.error.set(getUserFacingError(err, APP_MESSAGES.errors.loadTeamSettings));
      }
    });
  }

  selectMember(member: Member): void {
    this.memberReadOnly.set(false);
    this.memberPanelSection.set('details');
    this.openActionMenu.set(null);
    this.selectedUsername.set(member.username);
    this.memberProjects.set([]);
    this.memberForm = {
      username: member.username,
      name: member.name || '',
      emailAddress: member.emailAddress || '',
      temporaryPassword: '',
      role: member.role,
      permissions: [...(member.permissions ?? [])],
      deniedPermissions: [...(member.deniedPermissions ?? [])]
    };
    if (this.settings()?.canManageMembers) {
      this.projectAssignmentsLoading.set(true);
      this.teamService.getMemberProjects(member.username).subscribe({
        next: assignments => {
          if (this.selectedUsername() === member.username) {
            this.memberProjects.set(assignments.projectNames);
            this.projectAssignmentsLoading.set(false);
          }
        },
        error: err => {
          if (this.selectedUsername() === member.username) {
            this.projectAssignmentsLoading.set(false);
            this.error.set(getUserFacingError(err, APP_MESSAGES.errors.loadMemberProjectAccess));
          }
        }
      });
    }
  }

  viewMember(member: Member): void {
    this.selectMember(member);
    this.memberReadOnly.set(true);
    this.memberPanelSection.set('view');
  }

  editMember(member: Member): void {
    if (!this.settings()?.canAssignRoles) return;
    this.selectMember(member);
  }

  editMemberPermissions(member: Member): void {
    if (!this.canEditMemberPermissions(member)) return;
    this.selectMember(member);
    this.memberPanelSection.set('permissions');
  }

  editMemberProjects(member: Member): void {
    if (!this.settings()?.canManageMembers) return;
    this.selectMember(member);
    this.memberPanelSection.set('projects');
  }

  toggleInviteProject(projectName: string): void {
    this.inviteForm.projectNames = this.toggleValue(this.inviteForm.projectNames, projectName);
  }

  toggleMemberProject(projectName: string): void {
    this.memberProjects.update(projectNames => this.toggleValue(projectNames, projectName));
  }

  saveMemberProjects(): void {
    const username = this.selectedUsername();
    if (!username || !this.settings()?.canManageMembers || this.saving()
        || this.memberReadOnly() || this.projectAssignmentsLoading() || this.projectsLoading()) return;
    this.saving.set(true);
    this.error.set(null);
    this.teamService.updateMemberProjects(username, this.memberProjects()).subscribe({
      next: assignments => {
        this.memberProjects.set(assignments.projectNames);
        this.saving.set(false);
        this.toastService.show(APP_MESSAGES.alerts.projectAccessUpdated(username));
      },
      error: err => {
        this.saving.set(false);
        this.error.set(getUserFacingError(err, APP_MESSAGES.errors.updateMemberProjectAccess));
      }
    });
  }

  isMemberPermissionAllowed(permission: Permission): boolean {
    if (this.memberForm.deniedPermissions.includes(permission)) return false;
    if (this.memberForm.permissions.includes(permission)) return true;
    const member = this.selectedMember;
    const selectedRole = this.roles().find(role => role.name === this.memberForm.role);
    if (selectedRole) return selectedRole.permissions.includes(permission);
    if (member?.role !== this.memberForm.role) return false;
    return member?.basePermissions?.includes(permission)
      ?? member?.effectivePermissions?.includes(permission)
      ?? false;
  }

  setMemberPermission(permission: Permission, allowed: boolean): void {
    this.memberForm = allowed
      ? {
        ...this.memberForm,
        permissions: this.memberForm.permissions.includes(permission)
          ? this.memberForm.permissions
          : [...this.memberForm.permissions, permission],
        deniedPermissions: this.memberForm.deniedPermissions.filter(value => value !== permission)
      }
      : {
        ...this.memberForm,
        permissions: this.memberForm.permissions.filter(value => value !== permission),
        deniedPermissions: this.memberForm.deniedPermissions.includes(permission)
          ? this.memberForm.deniedPermissions
          : [...this.memberForm.deniedPermissions, permission]
      };
  }

  onMemberPermissionToggle(permission: Permission, event: Event): void {
    const input = event.currentTarget;
    if (input instanceof HTMLInputElement) {
      this.setMemberPermission(permission, input.checked);
    }
  }

  saveMember(): void {
    const member = this.selectedMember;
    const teamSettings = this.settings();
    if (!member || !teamSettings?.canAssignRoles || this.memberReadOnly() || this.saving()) return;
    this.saving.set(true);
    this.error.set(null);
    this.teamService.updateMemberProfile(member.username, {
      username: this.memberForm.username.trim(),
      name: this.memberForm.name.trim(),
      emailAddress: this.memberForm.emailAddress.trim(),
      temporaryPassword: this.memberForm.temporaryPassword.trim() || undefined
    }).subscribe({
      next: updatedMember => {
        this.saving.set(false);
        this.toastService.show(APP_MESSAGES.alerts.memberSettingsUpdated(updatedMember.username));
        if (updatedMember.username !== member.username && this.settings()?.username === member.username) {
          this.authService.logout();
          void this.router.navigate(['/login']);
          return;
        }
        if (updatedMember.username !== member.username) {
          this.selectedUsername.set(updatedMember.username);
        }
        this.loadSettings();
      },
      error: err => {
        this.saving.set(false);
        this.error.set(getUserFacingError(err, APP_MESSAGES.errors.updateMemberProfile));
      }
    });
  }

  saveMemberPermissions(): void {
    const member = this.selectedMember;
    if (!member || !this.canEditMemberPermissions(member) || this.memberReadOnly() || this.saving()) return;
    this.saving.set(true);
    this.error.set(null);
    this.teamService.updateRole(member.username, this.memberForm.role, this.memberForm.permissions, this.memberForm.deniedPermissions).subscribe({
      next: () => {
        this.saving.set(false);
        this.toastService.show(APP_MESSAGES.alerts.memberSettingsUpdated(member.username));
        this.loadSettings();
      },
      error: err => {
        this.saving.set(false);
        this.error.set(getUserFacingError(err, APP_MESSAGES.errors.updateMemberPermissions));
      }
    });
  }

  toggleMemberStatus(member: Member): void {
    if (!this.canDisableMember(member) || this.saving()) return;
    this.openActionMenu.set(null);
    const next = member.accountStatus === 'DISABLED' ? 'ACTIVE' : 'DISABLED';
    this.saving.set(true);
    this.teamService.updateMemberStatus(member.username, next).subscribe({
      next: () => {
        this.saving.set(false);
        this.toastService.show(APP_MESSAGES.alerts.memberStatusUpdated(member.username, next));
        this.loadSettings();
      },
      error: err => {
        this.saving.set(false);
        this.error.set(getUserFacingError(err, APP_MESSAGES.errors.updateMemberStatus));
      }
    });
  }

  deleteMember(member: Member): void {
    if (!this.canRemoveMember(member) || this.saving()) return;
    this.openActionMenu.set(null);
    this.askConfirmation('Remove team member', APP_MESSAGES.confirmations.removeTeamMember(member.username), 'Remove', () => {
      this.saving.set(true);
      this.teamService.deleteMember(member.username).subscribe({
        next: () => {
          this.saving.set(false);
          this.selectedUsername.set(null);
          this.toastService.show(APP_MESSAGES.alerts.memberRemoved(member.username));
          this.loadSettings();
        },
        error: err => {
          this.saving.set(false);
          this.error.set(getUserFacingError(err, APP_MESSAGES.errors.deleteMember));
        }
      });
    });
  }

  inviteMember(): void {
    if (!this.settings()?.canManageMembers || this.saving()) return;
    this.inviteForm.tenantId = this.authService.getCurrentUser()?.tenantId || '';
    this.saving.set(true);
    this.teamService.addMember(this.inviteForm).subscribe({
      next: member => {
        this.saving.set(false);
        this.showInvite = false;
        this.inviteForm = this.emptyInvite();
        this.toastService.show(APP_MESSAGES.alerts.teamMemberAdded(member.name || member.username));
        this.loadSettings();
      },
      error: err => {
        this.saving.set(false);
        this.error.set(getUserFacingError(err, APP_MESSAGES.errors.addMember));
      }
    });
  }

  editRole(role: WorkspaceRole): void {
    this.openActionMenu.set(null);
    this.editingRole.set(role.name);
    this.roleForm = { name: role.name, permissions: [...role.permissions], statusPermissions: [...role.statusPermissions] };
    this.showRoleForm = true;
  }

  copyRole(role: WorkspaceRole): void {
    this.openActionMenu.set(null);
    if (!this.settings()?.canManageRoles || this.saving()) return;
    this.saving.set(true);
    this.teamService.createRole({
      name: this.uniqueCopyName(role.name, this.roles().map(value => value.name), 40),
      permissions: [...role.permissions],
      statusPermissions: [...role.statusPermissions]
    }).subscribe({
      next: () => {
        this.saving.set(false);
        this.toastService.show(APP_MESSAGES.alerts.workspaceRoleCopied);
        this.loadSettings();
      },
      error: err => {
        this.saving.set(false);
        this.error.set(getUserFacingError(err, APP_MESSAGES.errors.saveWorkspaceRole));
      }
    });
  }

  toggleRolePermission(permission: Permission): void {
    this.roleForm.permissions = this.toggleValue(this.roleForm.permissions, permission);
  }

  toggleRoleStatus(status: string): void {
    this.roleForm.statusPermissions = this.toggleValue(this.roleForm.statusPermissions, status);
  }

  getPermissionLabel(permission: Permission): string {
    return permission.replace(/_/g, ' ');
  }

  getRolePermissionLabels(role: WorkspaceRole): string {
    return role.permissions.map(permission => this.getPermissionLabel(permission)).join(', ');
  }

  hasPermission(permission: Permission): boolean {
    return this.settings()?.permissions?.includes(permission) === true;
  }

  canDisableMember(member: Member): boolean {
    const teamSettings = this.settings();
    return teamSettings?.canAssignRoles === true
      && member.role !== 'OWNER'
      && member.username !== teamSettings.username;
  }

  canEditMemberPermissions(member: Member): boolean {
    const teamSettings = this.settings();
    return teamSettings?.canAssignRoles === true
      && (member.role !== 'OWNER' || teamSettings.role === 'OWNER');
  }

  canRemoveMember(member: Member): boolean {
    const teamSettings = this.settings();
    return this.hasPermission(Permission.DELETE_MEMBER)
      && member.role !== 'OWNER'
      && member.username !== teamSettings?.username;
  }

  saveRole(): void {
    if (!this.settings()?.canManageRoles || this.saving()) return;
    this.saving.set(true);
    const role = { ...this.roleForm, name: this.roleForm.name.trim().toUpperCase() };
    const request = this.editingRole()
      ? this.teamService.updateRoleDefinition(this.editingRole()!, role)
      : this.teamService.createRole(role);
    request.subscribe({
      next: () => {
        this.saving.set(false);
        this.showRoleForm = false;
        this.editingRole.set(null);
        this.roleForm = this.emptyRoleForm();
        this.toastService.show(APP_MESSAGES.alerts.workspaceRoleSaved);
        this.loadSettings();
      },
      error: err => {
        this.saving.set(false);
        this.error.set(getUserFacingError(err, APP_MESSAGES.errors.saveWorkspaceRole));
      }
    });
  }

  deleteRole(role: WorkspaceRole): void {
    this.openActionMenu.set(null);
    if (!this.settings()?.canManageRoles || role.system || this.saving()) return;
    this.askConfirmation(`Delete ${role.name} role`, APP_MESSAGES.confirmations.deleteRole(role.name), 'Delete role', () => {
      this.saving.set(true);
      this.teamService.deleteRoleDefinition(role.name).subscribe({
        next: () => {
          this.saving.set(false);
          this.toastService.show(APP_MESSAGES.alerts.workspaceRoleDeleted(role.name));
          this.loadSettings();
        },
        error: err => {
          this.saving.set(false);
          this.error.set(getUserFacingError(err, APP_MESSAGES.errors.deleteWorkspaceRole));
        }
      });
    });
  }

  editStatus(status: WorkflowStatus): void {
    this.openActionMenu.set(null);
    this.editingStatusKey.set(status.key);
    this.statusForm = { ...status };
    this.showStatusForm = true;
  }

  copyStatus(status: WorkflowStatus): void {
    this.openActionMenu.set(null);
    if (!this.settings()?.canManageStatuses || this.saving()) return;
    this.saving.set(true);
    const position = Math.max(-1, ...this.statuses().map(value => value.position)) + 1;
    this.workflowStatusService.create({
      ...status,
      key: this.uniqueCopyName(status.key, this.statuses().map(value => value.key), 40),
      label: `${status.label} (copy)`.slice(0, 60),
      position
    }).subscribe({
      next: () => {
        this.saving.set(false);
        this.toastService.show(APP_MESSAGES.alerts.ticketStatusCopied);
        this.loadSettings();
      },
      error: err => {
        this.saving.set(false);
        this.error.set(getUserFacingError(err, APP_MESSAGES.errors.saveTicketStatus));
      }
    });
  }

  saveStatus(): void {
    if (!this.settings()?.canManageStatuses || this.saving()) return;
    this.saving.set(true);
    const key = this.editingStatusKey();
    const request = key
      ? this.workflowStatusService.update(key, this.statusForm)
      : this.workflowStatusService.create(this.statusForm);
    request.subscribe({
      next: () => {
        this.saving.set(false);
        this.showStatusForm = false;
        this.editingStatusKey.set(null);
        this.statusForm = this.emptyStatusForm();
        this.toastService.show(APP_MESSAGES.alerts.ticketStatusSaved);
        this.loadSettings();
      },
      error: err => {
        this.saving.set(false);
        this.error.set(getUserFacingError(err, APP_MESSAGES.errors.saveTicketStatus));
      }
    });
  }

  deleteStatus(status: WorkflowStatus): void {
    this.openActionMenu.set(null);
    if (!this.settings()?.canManageStatuses || this.saving()) return;
    this.askConfirmation(`Delete ${status.label} status`, APP_MESSAGES.confirmations.deleteTicketStatus, 'Delete status', () => {
      this.saving.set(true);
      this.workflowStatusService.delete(status.key).subscribe({
        next: () => {
          this.saving.set(false);
          this.toastService.show(APP_MESSAGES.alerts.ticketStatusDeleted(status.label));
          this.loadSettings();
        },
        error: err => {
          this.saving.set(false);
          this.error.set(getUserFacingError(err, APP_MESSAGES.errors.deleteTicketStatus));
        }
      });
    });
  }

  askConfirmation(title: string, message: string, confirmLabel: string, action: () => void): void {
    this.confirmation.set({ title, message, confirmLabel, action });
  }

  resolveConfirmation(confirmed: boolean): void {
    const request = this.confirmation();
    this.confirmation.set(null);
    if (confirmed) request?.action();
  }

  toggleActionMenu(menuKey: string): void {
    this.openActionMenu.update(current => current === menuKey ? null : menuKey);
  }

  closeActionMenu(): void {
    this.openActionMenu.set(null);
  }

  @HostListener('document:click', ['$event'])
  closeActionMenuOnOutsideClick(event: MouseEvent): void {
    const target = event.target;
    if (target instanceof Element && target.closest('.team-action-menu')) return;
    this.closeActionMenu();
  }

  @HostListener('document:keydown.escape')
  closeActionMenuOnEscape(): void {
    this.closeActionMenu();
  }

  private uniqueCopyName(name: string, existingNames: string[], maxLength: number): string {
    let copyNumber = 1;
    while (true) {
      const suffix = copyNumber === 1 ? '_COPY' : `_COPY_${copyNumber}`;
      const candidate = `${name.slice(0, maxLength - suffix.length)}${suffix}`;
      if (!existingNames.includes(candidate)) return candidate;
      copyNumber += 1;
    }
  }

  private toggleValue<T>(values: T[], value: T): T[] {
    return values.includes(value) ? values.filter(item => item !== value) : [...values, value];
  }

  private emptyInvite(): CreateMemberRequest {
    return {
      name: '',
      emailAddress: '',
      username: '',
      tenantId: '',
      password: '',
      role: 'DEVELOPER',
      permissions: [],
      projectNames: []
    };
  }

  private emptyMemberForm(): {
    username: string;
    name: string;
    emailAddress: string;
    temporaryPassword: string;
    role: string;
    permissions: Permission[];
    deniedPermissions: Permission[];
  } {
    return {
      username: '',
      name: '',
      emailAddress: '',
      temporaryPassword: '',
      role: 'DEVELOPER',
      permissions: [],
      deniedPermissions: []
    };
  }

  private emptyRoleForm(): { name: string; permissions: Permission[]; statusPermissions: string[] } {
    return { name: '', permissions: [], statusPermissions: [] };
  }

  private emptyStatusForm(): WorkflowStatus {
    return { key: '', label: '', color: '#64748B', position: this.statuses().length, completed: false };
  }
}
