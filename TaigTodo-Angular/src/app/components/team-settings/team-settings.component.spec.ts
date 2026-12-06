import { TestBed } from '@angular/core/testing';
import { of } from 'rxjs';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { CreateMemberRequest } from '../../models/create-member-request.interface';
import { Member } from '../../models/member.interface';
import { Permission } from '../../models/permission.enum';
import { TeamSettings } from '../../models/team-settings.interface';
import { AuthService } from '../../services/auth.service';
import { TeamService } from '../../services/team.service';
import { ToastService } from '../../services/toast.service';
import { WorkflowStatusService } from '../../services/workflow-status.service';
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
      addMember: vi.fn((request: CreateMemberRequest) => of({ ...member, username: request.username }))
    };

    TestBed.configureTestingModule({
      providers: [
        { provide: TeamService, useValue: teamApi },
        { provide: AuthService, useValue: { getCurrentUser: () => ({ tenantId: 'tenant-a' }) } },
        { provide: WorkflowStatusService, useValue: { list: () => of([]) } }
      ]
    });
    component = new TeamSettingsComponent(
      TestBed.inject(TeamService),
      TestBed.inject(AuthService),
      TestBed.inject(WorkflowStatusService),
      TestBed.inject(ToastService)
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

    component.saveMember();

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
