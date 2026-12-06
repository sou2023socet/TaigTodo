import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, provideRouter, Router } from '@angular/router';
import { of } from 'rxjs';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { Member } from '../../models/member.interface';
import { Permission } from '../../models/permission.enum';
import { Priority } from '../../models/priority.enum';
import { TicketType } from '../../models/ticket-type.enum';
import { WorkflowStatus } from '../../models/workflow-status.interface';
import { ProjectsService } from '../../services/projects.service';
import { TeamService } from '../../services/team.service';
import { ToastService } from '../../services/toast.service';
import { TodoService } from '../../services/todo.service';
import { WorkflowStatusService } from '../../services/workflow-status.service';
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

  beforeEach(async () => {
    createTodo = vi.fn(() => of(undefined));
    getSettings = vi.fn(() => of(project));
    getTeamSettings = vi.fn(() => of({ permissions: [Permission.CREATE_TICKET] }));
    getBacklog = vi.fn(() => of({ content: [], totalPages: 1 }));

    await TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        { provide: ProjectsService, useValue: { getSettings, getBacklog } },
        { provide: TeamService, useValue: { getMembers: vi.fn(() => of(members)), getSettings: getTeamSettings } },
        { provide: TodoService, useValue: { createTodo } },
        { provide: WorkflowStatusService, useValue: { list: vi.fn(() => of(statuses)) } }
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

  it('only exposes ticket creation when the effective permissions allow it', () => {
    const component = new ProjectDashboardComponent(
      TestBed.inject(ActivatedRoute),
      TestBed.inject(Router),
      TestBed.inject(ProjectsService),
      TestBed.inject(WorkflowStatusService),
      TestBed.inject(TodoService),
      TestBed.inject(TeamService),
      TestBed.inject(ToastService)
    );

    expect(component.canCreateTicket()).toBe(false);
    component.permissions.set([Permission.CREATE_TICKET]);
    expect(component.canCreateTicket()).toBe(true);
  });
});
