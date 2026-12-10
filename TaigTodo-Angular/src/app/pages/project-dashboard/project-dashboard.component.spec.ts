import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap, provideRouter, Router } from '@angular/router';
import { NEVER, of, throwError } from 'rxjs';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { Member } from '../../core/models/member.interface';
import { Permission } from '../../core/models/permission.enum';
import { Priority } from '../../core/models/priority.enum';
import { TicketType } from '../../core/models/ticket-type.enum';
import { WorkflowStatus } from '../../core/models/workflow-status.interface';
import { ProjectsService } from '../../core/services/projects.service';
import { TeamService } from '../../core/services/team.service';
import { ToastService } from '../../core/services/toast.service';
import { TodoService } from '../../core/services/todo.service';
import { WorkflowStatusService } from '../../core/services/workflow-status.service';
import { ProjectDashboardComponent } from './project-dashboard.component';

describe('ProjectDashboardComponent ticket creation', () => {
  const project = {
    name: 'Atlas',
    description: 'Project description',
    icon: 'grid',
    ticketCount: 0,
    completedCount: 0,
    canManageSettings: true,
    canArchive: true
  };
  const statuses: WorkflowStatus[] = [{
    key: 'OPEN',
    label: 'Open',
    color: '#5263df',
    position: 0,
    completed: false
  }];
  const members: Member[] = [];
  let createTodo: ReturnType<typeof vi.fn>;
  let getSettings: ReturnType<typeof vi.fn>;
  let getTeamSettings: ReturnType<typeof vi.fn>;
  let getBacklog: ReturnType<typeof vi.fn>;
  let getStatuses: ReturnType<typeof vi.fn>;

  beforeEach(async () => {
    createTodo = vi.fn(() => of(undefined));
    getSettings = vi.fn(() => of(project));
    getTeamSettings = vi.fn(() => of({ permissions: [Permission.CREATE_TICKET] }));
    getBacklog = vi.fn(() => of({ content: [], totalPages: 1 }));
    getStatuses = vi.fn(() => of(statuses));

    await TestBed.configureTestingModule({
      imports: [ProjectDashboardComponent],
      providers: [
        provideRouter([]),
        { provide: ActivatedRoute, useValue: { paramMap: of(convertToParamMap({ projectName: project.name })) } },
        { provide: ProjectsService, useValue: { getSettings, getBacklog } },
        { provide: TeamService, useValue: { getMembers: vi.fn(() => of(members)), getSettings: getTeamSettings } },
        { provide: TodoService, useValue: { createTodo } },
        { provide: WorkflowStatusService, useValue: { list: getStatuses } }
      ]
    }).compileComponents();
  });

  it('creates a ticket in the current project and refreshes the dashboard', () => {
    const component = new ProjectDashboardComponent(
      TestBed.inject(ActivatedRoute),
      TestBed.inject(Router),
      TestBed.inject(ProjectsService),
      TestBed.inject(WorkflowStatusService),
      TestBed.inject(TodoService),
      TestBed.inject(TeamService),
      TestBed.inject(ToastService)
    );
    component.projectName = project.name;
    component.project.set(project);
    component.statuses.set(statuses);
    component.effectivePermissions.set(new Set([Permission.CREATE_TICKET]));
    component.openCreateTicket();
    component.ticketForm.topic = '  Add dashboard action  ';
    component.ticketForm.summaryPoints = '  Create a ticket from this project dashboard.  ';
    component.ticketForm.status = 'OPEN';
    component.ticketForm.priority = Priority.HIGH;
    component.ticketForm.ticketType = TicketType.FEATURE;
    component.ticketForm.assigneeUsername = 'member';

    component.createTicket();

    expect(createTodo).toHaveBeenCalledWith({
      topic: 'Add dashboard action',
      summaryPoints: 'Create a ticket from this project dashboard.',
      status: 'OPEN',
      priority: Priority.HIGH,
      section: 'Atlas',
      ticketType: TicketType.FEATURE,
      assigneeUsername: 'member'
    });
    expect(component.showCreateTicketModal()).toBe(false);
    expect(TestBed.inject(ToastService).current()).toEqual({
      message: 'Ticket created successfully.',
      type: 'success'
    });
    TestBed.inject(ToastService).dismiss();
    expect(getSettings).toHaveBeenCalled();
    expect(getBacklog).toHaveBeenCalled();
  });

  it('shows both create actions when effective permissions load from team settings', () => {
    const fixture = TestBed.createComponent(ProjectDashboardComponent);
    fixture.detectChanges();

    expect(fixture.nativeElement.querySelector('.project-dashboard-create-ticket-inline')).not.toBeNull();
    expect(fixture.nativeElement.querySelector('.project-dashboard-create-ticket-fab')).not.toBeNull();
  });

  it('keeps create actions visible but disabled while dashboard data is loading', () => {
    getSettings.mockReturnValue(NEVER);
    getBacklog.mockReturnValue(NEVER);
    getStatuses.mockReturnValue(NEVER);
    const fixture = TestBed.createComponent(ProjectDashboardComponent);
    fixture.detectChanges();

    expect(fixture.componentInstance.loading()).toBe(true);
    const inlineButton = fixture.nativeElement.querySelector('.project-dashboard-create-ticket-inline');
    const floatingButton = fixture.nativeElement.querySelector('.project-dashboard-create-ticket-fab');
    expect(inlineButton).not.toBeNull();
    expect(inlineButton.disabled).toBe(true);
    expect(floatingButton).not.toBeNull();
    expect(floatingButton.disabled).toBe(true);
  });

  it('does not expose or open ticket creation when permission is denied', () => {
    getTeamSettings.mockReturnValue(of({ permissions: [] }));
    const fixture = TestBed.createComponent(ProjectDashboardComponent);
    fixture.detectChanges();

    expect(fixture.nativeElement.querySelector('.project-dashboard-create-ticket-inline')).toBeNull();
    expect(fixture.nativeElement.querySelector('.project-dashboard-create-ticket-fab')).toBeNull();
    expect(fixture.componentInstance.canCreateTicket()).toBe(false);
    fixture.componentInstance.openCreateTicket();
    expect(fixture.componentInstance.showCreateTicketModal()).toBe(false);
  });

  it('fails closed and reports an error when effective permissions cannot be loaded', () => {
    getTeamSettings.mockReturnValue(throwError(() => ({ error: { message: 'Permission service unavailable.' } })));
    const fixture = TestBed.createComponent(ProjectDashboardComponent);
    fixture.detectChanges();

    expect(fixture.nativeElement.querySelector('.project-dashboard-create-ticket-inline')).toBeNull();
    expect(fixture.nativeElement.querySelector('.project-dashboard-create-ticket-fab')).toBeNull();
    expect(fixture.nativeElement.querySelector('.alert-error').textContent).toContain('Permission service unavailable.');
  });

  it('shows field-specific validation errors without exposing backend validation details', () => {
    getTeamSettings.mockReturnValue(of({ permissions: [Permission.CREATE_TICKET] }));
    const fixture = TestBed.createComponent(ProjectDashboardComponent);
    fixture.detectChanges();

    fixture.componentInstance.ticketForm.topic = 'x'.repeat(201);
    fixture.componentInstance.ticketForm.summaryPoints = 'Ticket details';
    fixture.componentInstance.createTicket();

    expect(createTodo).not.toHaveBeenCalled();
    expect(fixture.componentInstance.ticketError()).toBe('Ticket title must be no more than 200 characters.');
  });
});
