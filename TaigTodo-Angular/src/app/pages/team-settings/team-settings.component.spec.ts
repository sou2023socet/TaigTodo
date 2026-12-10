import { TestBed } from '@angular/core/testing';
import { Router } from '@angular/router';
import { of } from 'rxjs';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { CreateMemberRequest } from '../../core/models/create-member-request.interface';
import { Member } from '../../core/models/member.interface';
import { Permission } from '../../core/models/permission.enum';
import { TeamSettings } from '../../core/models/team-settings.interface';
import { AuthService } from '../../core/services/auth.service';
import { TeamService } from '../../core/services/team.service';
import { ToastService } from '../../core/services/toast.service';
import { WorkflowStatusService } from '../../core/services/workflow-status.service';
import { WorkflowStatus } from '../../core/models/workflow-status.interface';
import { WorkspaceRole } from '../../core/models/workspace-role.interface';
import { TeamSettingsComponent } from './team-settings.component';

describe('TeamSettingsComponent project access', () => {
  const member: Member = {
    username: 'developer',
    name: 'Project Developer',
    role: 'DEVELOPER'
  };
  const settings: TeamSettings = {
    username: 'owner',
    role: 'OWNER',
    permissions: [],
    basePermissions: [],
    canManageMembers: true,
    canAssignRoles: false,
    canManageRoles: false,
    canManageStatuses: false,
    members: [member]
  };
  let teamApi: {
    getSettings: ReturnType<typeof vi.fn>;
    getProjectOptions: ReturnType<typeof vi.fn>;
    getMemberProjects: ReturnType<typeof vi.fn>;
    updateMemberProjects: ReturnType<typeof vi.fn>;
    updateRole: ReturnType<typeof vi.fn>;
    updateMemberProfile: ReturnType<typeof vi.fn>;
    addMember: ReturnType<typeof vi.fn>;
    createRole: ReturnType<typeof vi.fn>;
  };
  let workflowApi: {
    list: ReturnType<typeof vi.fn>;
    create: ReturnType<typeof vi.fn>;
  };
  let component: TeamSettingsComponent;

  beforeEach(() => {
    teamApi = {
      getSettings: vi.fn(() => of(settings)),
      getProjectOptions: vi.fn(() => of(['Atlas', 'Roadmap'])),
      getMemberProjects: vi.fn((username: string) => of({ username, projectNames: ['Atlas'] })),
      updateMemberProjects: vi.fn((username: string, projectNames: string[]) => of({ username, projectNames })),
      updateRole: vi.fn(() => of(member)),
      updateMemberProfile: vi.fn(() => of(member)),
      addMember: vi.fn((request: CreateMemberRequest) => of({ ...member, username: request.username })),
      createRole: vi.fn((role: Omit<WorkspaceRole, 'system'>) => of({ ...role, system: false }))
    };
    workflowApi = {
      list: vi.fn(() => of([])),
      create: vi.fn((status: WorkflowStatus) => of(status))
    };

    TestBed.configureTestingModule({
      providers: [
        { provide: TeamService, useValue: teamApi },
        { provide: AuthService, useValue: { getCurrentUser: () => ({ tenantId: 'tenant-a' }), logout: vi.fn() } },
        { provide: WorkflowStatusService, useValue: workflowApi },
        { provide: Router, useValue: { navigate: vi.fn() } }
      ]
    });
    component = new TeamSettingsComponent(
      TestBed.inject(TeamService),
      TestBed.inject(AuthService),
      TestBed.inject(WorkflowStatusService),
      TestBed.inject(ToastService),
      TestBed.inject(Router)
    );
  });

  it('sends selected projects when inviting a member', () => {
    component.settings.set(settings);
    component.inviteForm = {
      name: member.name,
      emailAddress: 'developer@example.com',
      username: member.username,
      tenantId: '',
      password: 'temporary-password',
      role: member.role,
      permissions: [],
      projectNames: ['Atlas', 'Roadmap']
    };

    component.inviteMember();

    expect(teamApi.addMember).toHaveBeenCalledWith(expect.objectContaining({
      tenantId: 'tenant-a',
      projectNames: ['Atlas', 'Roadmap']
    }));
  });

  it('sends a changed username and temporary password for the selected member', () => {
    component.settings.set({ ...settings, canAssignRoles: true });
    component.selectMember(member);
    component.memberForm.username = 'updated-developer';
    component.memberForm.temporaryPassword = 'temporary-password';

    component.saveMember();

    expect(teamApi.updateMemberProfile).toHaveBeenCalledWith(member.username, {
      username: 'updated-developer',
      name: member.name,
      emailAddress: '',
      temporaryPassword: 'temporary-password'
    });
  });

  it('offers member actions and keeps the view action read-only', () => {
    const fixture = TestBed.createComponent(TeamSettingsComponent);
    fixture.detectChanges();
    const fixtureComponent = fixture.componentInstance;
    fixtureComponent.settings.set({
      ...settings,
      canAssignRoles: true,
      permissions: [Permission.DELETE_MEMBER]
    });
    fixture.detectChanges();

    const root = fixture.nativeElement as HTMLElement;
    const trigger = root.querySelector<HTMLButtonElement>('[aria-label="Actions for Project Developer"]');
    trigger?.click();
    fixture.detectChanges();

    const menuItems = Array.from(root.querySelectorAll<HTMLButtonElement>('[role="menuitem"]'));
    expect(menuItems.map(item => item.textContent?.trim())).toEqual([
      'Edit',
      'View (read only)',
      'Project Access',
      'Permissions',
      'Disable Member',
      'Remove Member'
    ]);

    menuItems[1].click();
    fixture.detectChanges();

    expect(fixtureComponent.memberReadOnly()).toBe(true);
    expect(root.querySelector<HTMLInputElement>('[name="memberName"]')?.readOnly).toBe(true);
    expect(root.querySelector('[name="memberTemporaryPassword"]')).toBeNull();
    expect(root.querySelector('button[type="submit"]')).toBeNull();
    expect(root.querySelector<HTMLInputElement>('.project-access-option input')?.disabled).toBe(true);
    expect(root.querySelector<HTMLInputElement>('.member-permission-toggle')?.matches(':disabled')).toBe(true);

    trigger?.click();
    fixture.detectChanges();
    root.querySelector<HTMLButtonElement>('[role="menuitem"]')?.click();
    fixture.detectChanges();

    expect(fixtureComponent.memberReadOnly()).toBe(false);
    expect(fixtureComponent.memberPanelSection()).toBe('details');
    expect(Array.from(root.querySelectorAll('.member-detail-panel .settings-actions button')).map(button => button.textContent?.trim()))
      .toEqual(['Save member details']);
  });

  it('opens project access and permissions as separate member actions', () => {
    const fixture = TestBed.createComponent(TeamSettingsComponent);
    fixture.detectChanges();
    const fixtureComponent = fixture.componentInstance;
    fixtureComponent.settings.set({ ...settings, canAssignRoles: true });
    fixture.detectChanges();

    const root = fixture.nativeElement as HTMLElement;
    const trigger = root.querySelector<HTMLButtonElement>('[aria-label="Actions for Project Developer"]')!;
    trigger.click();
    fixture.detectChanges();
    root.querySelector<HTMLButtonElement>('[role="menuitem"]:nth-child(3)')?.click();
    fixture.detectChanges();

    expect(fixtureComponent.memberPanelSection()).toBe('projects');
    expect(root.querySelector('.project-access-editor')).not.toBeNull();
    expect(root.querySelector('.member-permission-toggle')).toBeNull();
    expect(root.querySelector('[name="memberName"]')).toBeNull();

    trigger.click();
    fixture.detectChanges();
    root.querySelector<HTMLButtonElement>('[role="menuitem"]:nth-child(4)')?.click();
    fixture.detectChanges();

    expect(fixtureComponent.memberPanelSection()).toBe('permissions');
    expect(root.querySelector('.project-access-editor')).toBeNull();
    expect(root.querySelector('.member-permission-toggle')).not.toBeNull();
    expect(root.querySelector('[name="memberName"]')).toBeNull();
    expect(Array.from(root.querySelectorAll('.member-detail-panel .settings-actions button')).map(button => button.textContent?.trim()))
      .toEqual(['Save permissions']);
  });

  it('shows one mobile add action for the active team settings section', () => {
    const fixture = TestBed.createComponent(TeamSettingsComponent);
    fixture.detectChanges();
    const fixtureComponent = fixture.componentInstance;
    fixtureComponent.settings.set({
      ...settings,
      canManageRoles: true,
      canManageStatuses: true
    });
    const root = fixture.nativeElement as HTMLElement;
    fixture.detectChanges();

    let mobileAdd = root.querySelector<HTMLButtonElement>('.team-settings-mobile-add');
    expect(root.querySelectorAll('.team-settings-mobile-add').length).toBe(1);
    expect(mobileAdd?.textContent?.trim()).toBe('Add member');
    mobileAdd?.click();
    fixture.detectChanges();
    expect(fixtureComponent.showInvite).toBe(true);
    expect(mobileAdd?.getAttribute('aria-expanded')).toBe('true');
    expect(mobileAdd?.getAttribute('aria-controls')).toBe('invite-form');

    fixtureComponent.activeSection.set('roles');
    fixture.detectChanges();
    mobileAdd = root.querySelector<HTMLButtonElement>('.team-settings-mobile-add');
    expect(root.querySelectorAll('.team-settings-mobile-add').length).toBe(1);
    expect(mobileAdd?.textContent?.trim()).toBe('Add role');
    mobileAdd?.click();
    fixture.detectChanges();
    expect(fixtureComponent.showRoleForm).toBe(true);
    expect(mobileAdd?.getAttribute('aria-controls')).toBe('role-form');

    fixtureComponent.activeSection.set('workflow');
    fixture.detectChanges();
    mobileAdd = root.querySelector<HTMLButtonElement>('.team-settings-mobile-add');
    expect(root.querySelectorAll('.team-settings-mobile-add').length).toBe(1);
    expect(mobileAdd?.textContent?.trim()).toBe('Add status');
    mobileAdd?.click();
    fixture.detectChanges();
    expect(fixtureComponent.showStatusForm).toBe(true);
    expect(mobileAdd?.getAttribute('aria-controls')).toBe('status-form');
  });

  it('does not offer disable or remove for owners or the current member', () => {
    component.settings.set({
      ...settings,
      canAssignRoles: true,
      permissions: [Permission.DELETE_MEMBER]
    });
    const owner: Member = { username: 'owner', name: 'Owner', role: 'OWNER' };

    expect(component.canDisableMember(member)).toBe(true);
    expect(component.canRemoveMember(member)).toBe(true);
    expect(component.canDisableMember(owner)).toBe(false);
    expect(component.canRemoveMember(owner)).toBe(false);
    expect(component.canDisableMember({ ...member, username: settings.username })).toBe(false);
    expect(component.canRemoveMember({ ...member, username: settings.username })).toBe(false);
  });

  it('lets a manager update owner credentials without submitting protected role fields', () => {
    const owner: Member = { username: 'owner', name: 'Workspace Owner', role: 'OWNER' };
    component.settings.set({
      ...settings,
      username: 'manager',
      role: 'ADMIN',
      canAssignRoles: true,
      members: [owner]
    });
    component.selectMember(owner);
    component.memberForm.username = 'new-owner';
    component.memberForm.temporaryPassword = 'temporary-password';

    component.saveMember();

    expect(teamApi.updateRole).not.toHaveBeenCalled();
    expect(teamApi.updateMemberProfile).toHaveBeenCalledWith('owner', expect.objectContaining({
      username: 'new-owner',
      temporaryPassword: 'temporary-password'
    }));
  });

  it('loads and saves multiple grants for an existing member', () => {
    component.settings.set(settings);
    component.selectMember(member);
    component.toggleMemberProject('Roadmap');

    component.saveMemberProjects();

    expect(teamApi.getMemberProjects).toHaveBeenCalledWith(member.username);
    expect(teamApi.updateMemberProjects).toHaveBeenCalledWith(member.username, ['Atlas', 'Roadmap']);
    expect(component.memberProjects()).toEqual(['Atlas', 'Roadmap']);
  });

  it('sets a member permission to allowed when on and denied when off', () => {
    const memberWithPermission: Member = {
      ...member,
      basePermissions: [Permission.ADD_SECTION],
      effectivePermissions: [Permission.ADD_SECTION]
    };
    component.settings.set({ ...settings, members: [memberWithPermission] });
    component.selectMember(memberWithPermission);

    expect(component.isMemberPermissionAllowed(Permission.ADD_SECTION)).toBe(true);
    expect(component.memberForm.permissions).toEqual([]);
    expect(component.memberForm.deniedPermissions).toEqual([]);
    component.setMemberPermission(Permission.ADD_SECTION, false);
    expect(component.isMemberPermissionAllowed(Permission.ADD_SECTION)).toBe(false);
    expect(component.memberForm.deniedPermissions).toContain(Permission.ADD_SECTION);
    expect(component.memberForm.permissions).not.toContain(Permission.ADD_SECTION);

    component.setMemberPermission(Permission.ADD_SECTION, true);
    expect(component.isMemberPermissionAllowed(Permission.ADD_SECTION)).toBe(true);
    expect(component.memberForm.permissions).toContain(Permission.ADD_SECTION);
    expect(component.memberForm.deniedPermissions).not.toContain(Permission.ADD_SECTION);
  });

  it('preserves an explicit denial of ticket creation without converting inherited rights into overrides', () => {
    const memberWithOverrides: Member = {
      ...member,
      basePermissions: [Permission.CREATE_TICKET, Permission.EDIT_TICKET],
      permissions: [],
      deniedPermissions: [Permission.CREATE_TICKET],
      effectivePermissions: [Permission.EDIT_TICKET]
    };
    component.settings.set({ ...settings, members: [memberWithOverrides] });
    component.selectMember(memberWithOverrides);

    expect(component.isMemberPermissionAllowed(Permission.CREATE_TICKET)).toBe(false);
    expect(component.isMemberPermissionAllowed(Permission.EDIT_TICKET)).toBe(true);
    expect(component.memberForm.permissions).toEqual([]);
    expect(component.memberForm.deniedPermissions).toEqual([Permission.CREATE_TICKET]);
  });

  it('updates inherited permission state when the selected role changes', () => {
    const memberWithOverrides: Member = {
      ...member,
      basePermissions: [Permission.CREATE_TICKET],
      effectivePermissions: [Permission.CREATE_TICKET]
    };
    component.settings.set({ ...settings, members: [memberWithOverrides] });
    component.roles.set([
      { name: 'DEVELOPER', permissions: [Permission.CREATE_TICKET], statusPermissions: [], system: true },
      { name: 'READER', permissions: [], statusPermissions: [], system: false }
    ]);
    component.selectMember(memberWithOverrides);

    expect(component.isMemberPermissionAllowed(Permission.CREATE_TICKET)).toBe(true);
    component.memberForm.role = 'READER';
    expect(component.isMemberPermissionAllowed(Permission.CREATE_TICKET)).toBe(false);
  });

  it('sends explicit permission overrides as backend enum tokens', () => {
    const memberWithOverrides: Member = {
      ...member,
      basePermissions: [Permission.CREATE_TICKET, Permission.EDIT_TICKET],
      permissions: [],
      deniedPermissions: [Permission.CREATE_TICKET],
      effectivePermissions: [Permission.EDIT_TICKET]
    };
    component.settings.set({
      ...settings,
      canAssignRoles: true,
      members: [memberWithOverrides]
    });
    component.selectMember(memberWithOverrides);

    component.saveMemberPermissions();

    expect(teamApi.updateRole).toHaveBeenCalledWith(
      member.username,
      member.role,
      [],
      [Permission.CREATE_TICKET]
    );
    expect(Permission.CREATE_TICKET).toBe('CREATE_TICKET');
  });

  it('uses backend permission tokens while rendering readable labels', () => {
    expect(Permission.CREATE_TICKET).toBe('CREATE_TICKET');
    expect(component.getPermissionLabel(Permission.CREATE_TICKET)).toBe('CREATE TICKET');
  });

  it('renders role permissions and statuses as accessible toggle switches', () => {
    const fixture = TestBed.createComponent(TeamSettingsComponent);
    fixture.detectChanges();
    fixture.componentInstance.settings.set({ ...settings, canManageRoles: true });
    fixture.componentInstance.activeSection.set('roles');
    fixture.componentInstance.showRoleForm = true;
    fixture.componentInstance.statuses.set([{
      key: 'OPEN',
      label: 'Open',
      color: '#5263df',
      position: 0,
      completed: false
    }]);
    fixture.detectChanges();

    const root = fixture.nativeElement as HTMLElement;
    const fixtureComponent = fixture.componentInstance;
    const permissionToggle = root.querySelector<HTMLButtonElement>('[role="switch"]');
    expect(permissionToggle?.getAttribute('aria-checked')).toBe('false');
    permissionToggle?.click();
    fixture.detectChanges();

    expect(permissionToggle?.getAttribute('aria-checked')).toBe('true');
    expect(fixtureComponent.roleForm.permissions).toContain(Permission.ADD_SECTION);
    expect(root.querySelectorAll('[role="switch"]').length).toBe(fixtureComponent.permissionOptions.length + 1);
  });

  it('raises the active role row while its action menu is open', () => {
    const fixture = TestBed.createComponent(TeamSettingsComponent);
    fixture.detectChanges();
    const fixtureComponent = fixture.componentInstance;
    fixtureComponent.settings.set({ ...settings, canManageRoles: true });
    fixtureComponent.activeSection.set('roles');
    fixtureComponent.roles.set([
      { name: 'ADMIN', permissions: [], statusPermissions: [], system: true },
      { name: 'DEVELOPER', permissions: [], statusPermissions: [], system: true }
    ]);
    fixture.detectChanges();

    const root = fixture.nativeElement as HTMLElement;
    const trigger = root.querySelector<HTMLButtonElement>('[aria-label="Actions for ADMIN"]');
    trigger?.click();
    fixture.detectChanges();

    expect(root.querySelector('.role-definition-row.menu-open strong')?.textContent?.trim()).toBe('ADMIN');
    expect(root.querySelectorAll('.action-menu-popover').length).toBe(1);
  });

  it('closes action menus on repeat click, outside click, Escape, and option selection', () => {
    const fixture = TestBed.createComponent(TeamSettingsComponent);
    fixture.detectChanges();
    const fixtureComponent = fixture.componentInstance;
    fixtureComponent.settings.set({ ...settings, canManageRoles: true });
    fixtureComponent.activeSection.set('roles');
    fixtureComponent.roles.set([
      { name: 'ADMIN', permissions: [], statusPermissions: [], system: true }
    ]);
    fixture.detectChanges();

    const root = fixture.nativeElement as HTMLElement;
    const trigger = root.querySelector<HTMLButtonElement>('[aria-label="Actions for ADMIN"]')!;

    trigger.click();
    fixture.detectChanges();
    expect(root.querySelector('.action-menu-popover')).not.toBeNull();

    trigger.click();
    fixture.detectChanges();
    expect(root.querySelector('.action-menu-popover')).toBeNull();

    trigger.click();
    fixture.detectChanges();
    document.body.dispatchEvent(new MouseEvent('click', { bubbles: true }));
    fixture.detectChanges();
    expect(root.querySelector('.action-menu-popover')).toBeNull();

    trigger.click();
    fixture.detectChanges();
    document.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape', bubbles: true }));
    fixture.detectChanges();
    expect(root.querySelector('.action-menu-popover')).toBeNull();

    trigger.click();
    fixture.detectChanges();
    root.querySelector<HTMLButtonElement>('[role="menuitem"]')?.click();
    fixture.detectChanges();
    expect(root.querySelector('.action-menu-popover')).toBeNull();
    expect(fixtureComponent.showRoleForm).toBe(true);
  });

  it('copies a role with a unique name and preserves its permissions', () => {
    const role: WorkspaceRole = {
      name: 'DEVELOPER',
      permissions: [Permission.CREATE_TICKET],
      statusPermissions: ['OPEN'],
      system: true
    };
    component.settings.set({ ...settings, canManageRoles: true });
    component.roles.set([
      role,
      { ...role, name: 'DEVELOPER_COPY', system: false }
    ]);

    component.copyRole(role);

    expect(teamApi.createRole).toHaveBeenCalledWith({
      name: 'DEVELOPER_COPY_2',
      permissions: [Permission.CREATE_TICKET],
      statusPermissions: ['OPEN']
    });
  });

  it('copies a workflow status with a unique key and a new position', () => {
    const status: WorkflowStatus = {
      key: 'OPEN',
      label: 'Open',
      color: '#5263df',
      position: 0,
      completed: false
    };
    component.settings.set({ ...settings, canManageStatuses: true });
    component.statuses.set([
      status,
      { ...status, key: 'OPEN_COPY', label: 'Open copy', position: 1 }
    ]);

    component.copyStatus(status);

    expect(workflowApi.create).toHaveBeenCalledWith({
      ...status,
      key: 'OPEN_COPY_2',
      label: 'Open (copy)',
      position: 2
    });
  });

  it('uses a label-free switch to allow or deny each member permission', () => {
    const fixture = TestBed.createComponent(TeamSettingsComponent);
    fixture.detectChanges();
    const fixtureComponent = fixture.componentInstance;
    const memberWithPermission = {
      ...member,
      basePermissions: [Permission.ADD_SECTION],
      effectivePermissions: [Permission.ADD_SECTION]
    };
    fixtureComponent.settings.set({
      ...settings,
      canAssignRoles: true,
      members: [memberWithPermission]
    });
    fixtureComponent.selectMember(memberWithPermission);
    fixtureComponent.memberPanelSection.set('permissions');
    expect(fixtureComponent.isMemberPermissionAllowed(Permission.ADD_SECTION)).toBe(true);
    fixture.detectChanges();

    const root = fixture.nativeElement as HTMLElement;
    const permissionToggle = root.querySelector<HTMLInputElement>('.member-permission-toggle[aria-label^="ADD_SECTION:"]');
    expect(permissionToggle?.textContent?.trim() ?? '').toBe('');
    expect(permissionToggle?.type).toBe('checkbox');
    expect(permissionToggle?.checked).toBe(true);

    permissionToggle?.click();
    fixture.detectChanges();

    expect(permissionToggle?.checked).toBe(false);
    expect(permissionToggle?.getAttribute('aria-label')).toBe('ADD_SECTION: Denied');
  });
});
