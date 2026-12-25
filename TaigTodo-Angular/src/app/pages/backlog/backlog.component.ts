import { Component, DestroyRef, OnInit, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { ProjectsService } from '../../core/services/projects.service';
import { BacklogTicket } from '../../core/models/project.interface';
import { TodoService } from '../../core/services/todo.service';
import { WorkflowStatus } from '../../core/models/workflow-status.interface';
import { WorkflowStatusService } from '../../core/services/workflow-status.service';
import { combineLatest, EMPTY, Subject } from 'rxjs';
import { catchError, startWith, switchMap, tap } from 'rxjs/operators';
import { LoadingSkeletonComponent } from '../../shared/components/loading-skeleton/loading-skeleton.component';
import { APP_MESSAGES } from '../../core/messages/app-messages';
import { getUserFacingError } from '../../core/utils/user-facing-error';
import { AlertMessageComponent } from '../../shared/components/alert-message/alert-message.component';
import { SearchFieldComponent } from '../../shared/components/search-field/search-field.component';
import { EmptyStateComponent } from '../../shared/components/empty-state/empty-state.component';
import { PaginationComponent } from '../../shared/components/pagination/pagination.component';
import { IconComponent } from '../../shared/components/icon/icon.component';

@Component({
  selector: 'app-backlog',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink, LoadingSkeletonComponent, AlertMessageComponent, SearchFieldComponent, EmptyStateComponent, PaginationComponent, IconComponent],
  templateUrl: './backlog.component.html',
  styleUrl: './backlog.component.css'
})
export class BacklogComponent implements OnInit {
  projectName = '';
  tickets = signal<BacklogTicket[]>([]);
  statuses = signal<WorkflowStatus[]>([]);
  currentPage = 0;
  totalPages = signal(1);
  totalTickets = signal(0);
  search = '';
  selectedStatus = '';
  loading = signal(true);
  error = signal<string | null>(null);
  draggingTicketId = signal<string | null>(null);
  dropTargetStatus = signal<string | null>(null);
  updatingTicketId = signal<string | null>(null);
  private readonly refreshBacklog = new Subject<void>();

  constructor(
    private route: ActivatedRoute,
    private router: Router,
    private projectsService: ProjectsService,
    private todoService: TodoService,
    private workflowStatusService: WorkflowStatusService,
    private destroyRef: DestroyRef
  ) {}

  ngOnInit(): void {
    this.workflowStatusService.list().subscribe({
      next: statuses => this.statuses.set(statuses),
      error: err => this.error.set(getUserFacingError(err, APP_MESSAGES.errors.loadTicketStatuses))
    });
    combineLatest([
      this.route.paramMap,
      this.route.queryParamMap,
      this.refreshBacklog.pipe(startWith(undefined))
    ])
      .pipe(takeUntilDestroyed(this.destroyRef))
      .pipe(switchMap(([params, query]) => {
      this.projectName = params.get('projectName') || '';
      this.search = query.get('search') || '';
      this.selectedStatus = query.get('status') || '';
      const page = Number(query.get('page') || 0);
      this.currentPage = Number.isSafeInteger(page) && page >= 0 ? page : 0;
      if (!this.projectName) return EMPTY;
      this.loading.set(true);
      return this.projectsService.getBacklog(
        this.projectName,
        this.currentPage,
        this.search,
        this.selectedStatus
      ).pipe(
        tap(result => {
          this.tickets.set(result.content);
          this.totalTickets.set(result.totalElements);
          this.totalPages.set(Math.max(result.totalPages, 1));
          this.loading.set(false);
          this.error.set(null);
        }),
        catchError(err => {
          this.tickets.set([]);
          this.loading.set(false);
          this.error.set(getUserFacingError(err, APP_MESSAGES.errors.loadBacklog));
          return EMPTY;
        })
      );
    }))
      .subscribe();
  }

  get currentReturnUrl(): string {
    return this.router.serializeUrl(this.router.createUrlTree(
      ['/projects', this.projectName, 'backlog'],
      {
        queryParams: {
          search: this.search || null,
          status: this.selectedStatus || null,
          page: this.currentPage || null
        }
      }
    ));
  }

  getTickets(status: string): BacklogTicket[] {
    return this.tickets().filter(ticket => ticket.status === status);
  }

  statusLabel(status: string): string {
    return status.replace(/_/g, ' ');
  }

  statusClass(status: string): string {
    return `status-${status.toLowerCase().replace(/_/g, '-')}`;
  }

  applyFilters(): void {
    this.currentPage = 0;
    this.syncUrlState();
  }

  openCreateTicket(): void {
    if (!this.projectName) return;
    void this.router.navigate(['/projects', this.projectName, 'dashboard'], {
      queryParams: { createTicket: '1' }
    });
  }

  loadBacklog(): void {
    this.refreshBacklog.next();
  }

  changePage(page: number): void {
    this.currentPage = page;
    this.syncUrlState();
  }

  private syncUrlState(): void {
    void this.router.navigate([], {
      relativeTo: this.route,
      queryParams: {
        search: this.search || null,
        status: this.selectedStatus || null,
        page: this.currentPage || null
      }
    });
  }

  startTicketDrag(event: DragEvent, ticket: BacklogTicket): void {
    if (this.selectedStatus || this.updatingTicketId()) {
      event.preventDefault();
      return;
    }
    this.draggingTicketId.set(ticket.id);
    event.dataTransfer?.setData('text/plain', ticket.id);
    if (event.dataTransfer) event.dataTransfer.effectAllowed = 'move';
  }

  allowTicketDrop(event: DragEvent, status: string): void {
    if (this.selectedStatus) return;
    event.preventDefault();
    if (event.dataTransfer) event.dataTransfer.dropEffect = 'move';
    this.dropTargetStatus.set(status);
  }

  finishTicketDrag(): void {
    this.draggingTicketId.set(null);
    this.dropTargetStatus.set(null);
  }

  dropTicket(event: DragEvent, status: string): void {
    event.preventDefault();
    const ticketId = event.dataTransfer?.getData('text/plain') || this.draggingTicketId();
    this.finishTicketDrag();
    if (!ticketId || this.selectedStatus || this.updatingTicketId()) return;
    const ticket = this.tickets().find(item => item.id === ticketId);
    if (!ticket || ticket.status === status) return;

    this.updatingTicketId.set(ticketId);
    this.error.set(null);
    this.todoService.updateTodoStatus(ticketId, status).subscribe({
      next: () => {
        this.updatingTicketId.set(null);
        this.loadBacklog();
      },
      error: err => {
        this.updatingTicketId.set(null);
        this.error.set(getUserFacingError(err, APP_MESSAGES.errors.updateTicketStatus));
      }
    });
  }
}
