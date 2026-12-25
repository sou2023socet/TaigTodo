import { Component, OnInit, signal } from '@angular/core';
import { NgFor, NgIf } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router } from '@angular/router';
import { TodoService } from '../../core/services/todo.service';
import { AuthService } from '../../core/services/auth.service';
import { Todo } from '../../core/models/todo.interface';
import { TicketComment } from '../../core/models/comment.interface';
import { WorkflowStatus } from '../../core/models/workflow-status.interface';
import { WorkflowStatusService } from '../../core/services/workflow-status.service';
import { safeInternalReturnUrl } from '../../core/utils/return-url';
import { IconComponent } from '../../shared/components/icon/icon.component';
import { ToastService } from '../../core/services/toast.service';
import { LoadingSkeletonComponent } from '../../shared/components/loading-skeleton/loading-skeleton.component';
import { APP_MESSAGES } from '../../core/messages/app-messages';
import { getUserFacingError } from '../../core/utils/user-facing-error';
import { AlertMessageComponent } from '../../shared/components/alert-message/alert-message.component';
import { BrandMarkComponent } from '../../shared/components/brand-mark/brand-mark.component';

@Component({
  selector: 'app-ticket-detail',
  standalone: true,
  imports: [NgFor, NgIf, FormsModule, IconComponent, LoadingSkeletonComponent, AlertMessageComponent, BrandMarkComponent],
  templateUrl: './ticket-detail.component.html',
  styleUrl: './ticket-detail.component.css'
})
export class TicketDetailComponent implements OnInit {
  ticket = signal<Todo | null>(null);
  comments = signal<TicketComment[]>([]);
  commentBody = '';
  loading = signal(true);
  savingComment = signal(false);
  savingStatus = signal(false);
  selectedStatus = signal<string | null>(null);
  error = signal<string | null>(null);
  statuses = signal<WorkflowStatus[]>([]);
  returnUrl = signal('/dashboard');
  returnLabel = signal('Back to dashboard');
  private hasRequestedReturnUrl = false;

  constructor(
    private route: ActivatedRoute,
    private router: Router,
    private todoService: TodoService,
    private workflowStatusService: WorkflowStatusService,
    private toastService: ToastService
  ) {}

  ngOnInit(): void {
    const requestedReturnUrl = safeInternalReturnUrl(
      this.route.snapshot.queryParamMap.get('returnUrl'),
      ''
    );
    this.hasRequestedReturnUrl = !!requestedReturnUrl;
    this.updateReturnDestination(requestedReturnUrl || '/dashboard');

    this.workflowStatusService.list().subscribe({
      next: statuses => this.statuses.set(statuses),
      error: err => this.error.set(getUserFacingError(err, APP_MESSAGES.errors.loadTicketStatuses))
    });
    const id = this.route.snapshot.paramMap.get('id');
    if (!id) {
      this.router.navigateByUrl(this.returnUrl());
      return;
    }
    this.todoService.getTodoById(id).subscribe({
      next: ticket => {
        this.ticket.set(ticket);
        if (!this.hasRequestedReturnUrl) {
          this.updateReturnDestination(this.router.serializeUrl(
            this.router.createUrlTree(['/projects', ticket.section, 'dashboard'])
          ));
        }
        this.selectedStatus.set(ticket.status);
        this.loading.set(false);
        this.loadComments(id);
      },
      error: err => {
        this.error.set(getUserFacingError(err, APP_MESSAGES.errors.loadTicket));
        this.loading.set(false);
      }
    });
  }

  loadComments(ticketId: string): void {
    this.todoService.getComments(ticketId).subscribe({
      next: comments => this.comments.set(comments),
      error: err => this.error.set(getUserFacingError(err, APP_MESSAGES.errors.loadComments))
    });
  }

  addComment(): void {
    const ticket = this.ticket();
    if (!ticket || !this.commentBody.trim()) return;
    this.savingComment.set(true);
    this.todoService.addComment(ticket.id, this.commentBody.trim()).subscribe({
      next: comment => {
        this.comments.update(comments => [...comments, comment]);
        this.commentBody = '';
        this.savingComment.set(false);
      },
      error: err => {
        this.error.set(getUserFacingError(err, APP_MESSAGES.errors.addComment));
        this.savingComment.set(false);
      }
    });
  }

  updateStatus(): void {
    const ticket = this.ticket();
    const status = this.selectedStatus();
    if (!ticket || !status || status === ticket.status || this.savingStatus()) return;

    this.savingStatus.set(true);
    this.error.set(null);
    this.todoService.updateTodoStatus(ticket.id, status).subscribe({
      next: updatedTicket => {
        this.ticket.set(updatedTicket);
        this.selectedStatus.set(updatedTicket.status);
        this.savingStatus.set(false);
        this.toastService.show(APP_MESSAGES.alerts.ticketStatusUpdated);
      },
      error: err => {
        this.savingStatus.set(false);
        this.selectedStatus.set(ticket.status);
        this.error.set(getUserFacingError(err, APP_MESSAGES.errors.updateTicketStatus));
      }
    });
  }

  formatDate(dateString: string): string {
    return new Date(dateString).toLocaleString();
  }

  goBack(): void {
    if (window.history.length > 1) {
      window.history.back();
      return;
    }

    void this.router.navigateByUrl(this.returnUrl());
  }

  getStatusLabel(value: string): string {
    return value.replace(/_/g, ' ');
  }

  private updateReturnDestination(url: string): void {
    this.returnUrl.set(url);
    const path = url.split(/[?#]/, 1)[0];
    this.returnLabel.set(
      path === '/projects'
        ? 'Back to projects'
        : path.endsWith('/backlog')
          ? 'Back to backlog'
          : path === '/dashboard'
            ? 'Back to dashboard'
            : path.startsWith('/projects/') && path.endsWith('/dashboard')
              ? 'Back to project dashboard'
              : 'Back'
    );
  }
}
