import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap, provideRouter } from '@angular/router';
import { of, Subject } from 'rxjs';
import { beforeEach, describe, expect, it } from 'vitest';
import { Member } from '../../core/models/member.interface';
import { Permission } from '../../core/models/permission.enum';
import { AuthService } from '../../core/services/auth.service';
import { TeamService } from '../../core/services/team.service';
import { TodoService } from '../../core/services/todo.service';
import { WorkflowStatusService } from '../../core/services/workflow-status.service';
import { DashboardComponent } from './dashboard.component';

describe('DashboardComponent ticket creation', () => {
  let members: Subject<Member[]>;

  beforeEach(async () => {
    members = new Subject<Member[]>();

    await TestBed.configureTestingModule({
      imports: [DashboardComponent],
      providers: [
        provideRouter([]),
        { provide: ActivatedRoute, useValue: { queryParamMap: of(convertToParamMap({})) } },
        { provide: TodoService, useValue: {
          getSections: () => of([]),
          getTodos: () => of({ content: [], totalPages: 1 })
        } },
        { provide: TeamService, useValue: {
          getMembers: () => members.asObservable()
        } },
        { provide: AuthService, useValue: { currentUser$: of({ username: 'alex', tenantId: 'tenant-a' }) } },
        { provide: WorkflowStatusService, useValue: { list: () => of([]) } }
      ]
    }).compileComponents();
  });

  it('shows the create action disabled until permissions load, then enables it when allowed', () => {
    const fixture = TestBed.createComponent(DashboardComponent);
    fixture.detectChanges();

    const nativeElement = fixture.nativeElement as HTMLElement;
    let buttons = nativeElement.querySelectorAll<HTMLButtonElement>(
      '.project-dashboard-create-ticket-inline, .project-dashboard-create-ticket-fab'
    );
    expect(buttons.length).toBe(2);
    expect(Array.from(buttons).every(button => button.disabled)).toBe(true);

    members.next([{
      username: 'alex',
      name: 'Alex',
      role: 'DEVELOPER',
      effectivePermissions: [Permission.CREATE_TICKET]
    }]);
    fixture.detectChanges();

    buttons = nativeElement.querySelectorAll<HTMLButtonElement>(
      '.project-dashboard-create-ticket-inline, .project-dashboard-create-ticket-fab'
    );
    expect(buttons.length).toBe(2);
    expect(Array.from(buttons).every(button => !button.disabled)).toBe(true);
    expect(fixture.componentInstance.permissionsLoading()).toBe(false);
  });

  it('hides the create action after permissions resolve without create access', () => {
    const fixture = TestBed.createComponent(DashboardComponent);
    fixture.detectChanges();
    members.next([]);
    fixture.detectChanges();

    expect(fixture.nativeElement.querySelector('.project-dashboard-create-ticket-inline')).toBeNull();
    expect(fixture.nativeElement.querySelector('.project-dashboard-create-ticket-fab')).toBeNull();
  });
});
