import { Component, OnInit, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { BacklogTicket, ProjectSettings } from '../../models/project.interface';
import { Member } from '../../models/member.interface';
import { Priority } from '../../models/priority.enum';
import { Status } from '../../models/status.enum';
import { TicketType } from '../../models/ticket-type.enum';
import { TodoRequest } from '../../models/todo-request.interface';
import { WorkflowStatus } from '../../models/workflow-status.interface';
import { Permission } from '../../models/permission.enum';
import { ProjectsService } from '../../services/projects.service';
import { TeamService } from '../../services/team.service';
import { TodoService } from '../../services/todo.service';
import { WorkflowStatusService } from '../../services/workflow-status.service';
import { IconComponent } from '../icon/icon.component';
import { forkJoin, map, of, switchMap } from 'rxjs';
import { ToastService } from '../../services/toast.service';

@Component({
  selector: 'app-project-dashboard',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink, IconComponent],
  templateUrl: './project-dashboard.component.html'
})
export class ProjectDashboardComponent implements OnInit {
  projectName = '';
  project = signal<ProjectSettings | null>(null);
  permissions = signal<Permission[]>([]);
  tickets = signal<BacklogTicket[]>([]);
  statuses = signal<WorkflowStatus[]>([]);
  members = signal<Member[]>([]);
  loading = signal(true);
  error = signal<string | null>(null);
  showCreateTicketModal = signal(false);
  savingTicket = signal(false);
  ticketError = signal<string | null>(null);
  ticketForm: TodoRequest = {
    topic: '',
    summaryPoints: '',
    status: Status.CREATED,
    priority: Priority.MEDIUM,
    section: '',
    ticketType: TicketType.TASK,
    assigneeUsername: ''
  };
  readonly priorities = Object.values(Priority);
  readonly ticketTypes = Object.values(TicketType);

  constructor(
    private route: ActivatedRoute,
    private router: Router,
    private projectsService: ProjectsService,
    private workflowStatusService: WorkflowStatusService,
    private todoService: TodoService,
    private teamService: TeamService,
    private toastService: ToastService
  ) {}

  ngOnInit(): void {
    this.route.paramMap.subscribe(params => {
      this.projectName = params.get('projectName') || '';
      this.load();
    });
    this.teamService.getMembers().subscribe({
      next: members => this.members.set(members),
      error: err => this.error.set(err?.error?.message || 'Unable to load team members.')
    });
    this.teamService.getSettings().subscribe({
      next: settings => this.permissions.set(settings.permissions ?? []),
      error: err => this.error.set(err?.error?.message || 'Unable to load your permissions.')
    });
  }

  get completedCount(): number {
    const doneKeys = new Set(this.statuses().filter(status => status.completed).map(status => status.key));
    return this.tickets().filter(ticket => doneKeys.has(ticket.status)).length;
  }

  ticketsFor(status: string): BacklogTicket[] {
    return this.tickets().filter(ticket => ticket.status === status);
  }

  get inProgressCount(): number {
    const inProgress = this.statuses().find(status =>
      status.key === 'IN_PROGRESS' || status.label.toLowerCase().includes('progress'));
    return inProgress ? this.ticketsFor(inProgress.key).length : 0;
  }

  get currentReturnUrl(): string {
    return this.router.url;
  }

  canCreateTicket(): boolean {
    return this.permissions().includes(Permission.CREATE_TICKET);
  }

  openCreateTicket(): void {
    this.ticketForm = {
      topic: '',
      summaryPoints: '',
      status: this.statuses()[0]?.key || Status.CREATED,
      priority: Priority.MEDIUM,
      section: this.project()?.name || this.projectName,
      ticketType: TicketType.TASK,
      assigneeUsername: ''
    };
    this.ticketError.set(null);
    this.showCreateTicketModal.set(true);
  }

  closeCreateTicket(): void {
    if (this.savingTicket()) return;
    this.showCreateTicketModal.set(false);
    this.ticketError.set(null);
  }

  createTicket(): void {
    const topic = this.ticketForm.topic.trim();
    const summaryPoints = this.ticketForm.summaryPoints.trim();
    const section = this.project()?.name || this.projectName;
    if (!topic || !summaryPoints || !section || this.savingTicket()) return;

    this.savingTicket.set(true);
    this.ticketError.set(null);
    this.todoService.createTodo({
      ...this.ticketForm,
      topic,
      summaryPoints,
      section,
      assigneeUsername: this.ticketForm.assigneeUsername || undefined
    }).subscribe({
      next: () => {
        this.savingTicket.set(false);
        this.showCreateTicketModal.set(false);
        this.toastService.show('Ticket created successfully.');
        this.load();
      },
      error: err => {
        this.savingTicket.set(false);
        this.ticketError.set(err?.error?.message || 'Unable to create ticket.');
      }
    });
  }

  private load(): void {
    if (!this.projectName) {
      this.loading.set(false);
      this.error.set('Project was not specified.');
      return;
    }
    this.loading.set(true);
    this.error.set(null);
    let remaining = 3;
    const finish = (): void => {
      remaining -= 1;
      if (remaining === 0) this.loading.set(false);
    };
    this.projectsService.getSettings(this.projectName).subscribe({
      next: project => { this.project.set(project); finish(); },
      error: err => { this.error.set(err?.error?.message || 'Unable to load project details.'); finish(); }
    });
    this.projectsService.getBacklog(this.projectName, 0, '', '').pipe(
      switchMap(firstPage => firstPage.totalPages > 1
        ? forkJoin(Array.from({ length: firstPage.totalPages - 1 }, (_, index) =>
          this.projectsService.getBacklog(this.projectName, index + 1, '', '')))
          .pipe(map(otherPages => [firstPage, ...otherPages]))
        : of([firstPage]))
    ).subscribe({
      next: pages => { this.tickets.set(pages.flatMap(page => page.content)); finish(); },
      error: err => { this.error.set(err?.error?.message || 'Unable to load this project tickets.'); finish(); }
    });
    this.workflowStatusService.list().subscribe({
      next: statuses => {
        this.statuses.set(statuses);
        if (statuses.length && !statuses.some(status => status.key === this.ticketForm.status)) {
          this.ticketForm.status = statuses[0].key;
        }
        finish();
      },
      error: err => { this.error.set(err?.error?.message || 'Unable to load ticket statuses.'); finish(); }
    });
  }
}
