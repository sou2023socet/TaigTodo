import { Component, OnInit, computed, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router } from '@angular/router';
import { TodoService } from '../../services/todo.service';
import { AuthService } from '../../services/auth.service';
import { Todo } from '../../models/todo.interface';
import { Status } from '../../models/status.enum';
import { Priority } from '../../models/priority.enum';
import { TicketType } from '../../models/ticket-type.enum';
import { Member } from '../../models/member.interface';
import { TeamRole } from '../../models/team-role.enum';
import { Permission } from '../../models/permission.enum';
import { CreateMemberRequest } from '../../models/create-member-request.interface';
import { TeamService } from '../../services/team.service';
import { WorkflowStatus } from '../../models/workflow-status.interface';
import { WorkflowStatusService } from '../../services/workflow-status.service';
import { ConfirmDialogComponent } from '../confirm-dialog/confirm-dialog.component';
import { IconComponent } from '../icon/icon.component';
import { ToastService } from '../../services/toast.service';

@Component({
  selector: 'app-dashboard',
  standalone: true,
  imports: [CommonModule, FormsModule, ConfirmDialogComponent, IconComponent],
  templateUrl: './dashboard.component.html'
})
export class DashboardComponent implements OnInit {
  readonly permission = Permission;
  currentUser: any = null;
  sections: string[] = [];
  todos: Todo[] = [];
  currentPage = 0;
  totalPages = 1;
  selectedSection: string | null = null;
  showModal = false;
  showSectionModal = false;
  showMemberModal = false;
  mobileNavOpen = false;
  sectionName = '';
  showMenu = false;
  theme: 'light' | 'dark' = 'light';
  viewMode: 'board' | 'list' = 'board';
  members: Member[] = [];
  projectOptions: string[] = [];
  filterSearch = '';
  filterStatus = '';
  filterPriority = '';
  filterTicketType = '';
  filterAssignee = '';
  memberForm: CreateMemberRequest = this.emptyMember();
  selectedTodo: Todo | null = null;
  isEdit = false;
  readonly loading = signal(false);
  readonly error = signal<string | null>(null);
  readonly confirmation = signal<{ title: string; message: string; confirmLabel: string; action: () => void } | null>(null);
  private activeLoadKey: string | null = null;
  todoForm: any = this.emptyTodo();
  statusOptions: WorkflowStatus[] = [];
  priorityOptions = Object.values(Priority);
  ticketTypeOptions = Object.values(TicketType);
  roleOptions: string[] = Object.values(TeamRole);
  permissionOptions = Object.values(Permission);
  boardStatuses: WorkflowStatus[] = [];

  get completedCount(): number {
    const completed = new Set(this.statusOptions.filter(status => status.completed).map(status => status.key));
    return this.todos.filter(todo => completed.has(todo.status)).length;
  }

  get highPriorityCount(): number {
    return this.todos.filter(todo => todo.priority === Priority.HIGH).length;
  }

  constructor(
    private todoService: TodoService,
    private teamService: TeamService,
    private authService: AuthService,
    private workflowStatusService: WorkflowStatusService,
    private route: ActivatedRoute,
    private router: Router,
    private toastService: ToastService
  ) {}

  ngOnInit(): void {
    this.theme = (localStorage.getItem('todo-theme') as 'light' | 'dark') || 'light';
    document.documentElement.dataset['theme'] = this.theme;
    this.authService.currentUser$.subscribe(user => this.currentUser = user);
    this.loadSections();
    this.workflowStatusService.list().subscribe({
      next: statuses => {
        this.statusOptions = statuses;
        this.boardStatuses = statuses;
        if (!this.todoForm.status && statuses.length) this.todoForm.status = statuses[0].key;
      },
      error: err => this.showError(err, 'Unable to load ticket workflow.')
    });
    this.route.queryParamMap.subscribe(params => {
      this.selectedSection = params.get('section');
      const page = Number(params.get('page') || 0);
      this.currentPage = Number.isSafeInteger(page) && page >= 0 ? page : 0;
      this.filterSearch = params.get('search') || '';
      this.filterStatus = params.get('status') || '';
      this.filterPriority = params.get('priority') || '';
      this.filterTicketType = params.get('ticketType') || '';
      this.filterAssignee = params.get('assignee') || '';
      this.viewMode = params.get('view') === 'list' ? 'list' : 'board';
      this.loadTodos();
    });
    this.teamService.getMembers().subscribe({
      next: members => {
        this.members = members;
        if (this.canPermission(Permission.ADD_MEMBER)) {
          this.teamService.getProjectOptions().subscribe({
            next: projects => this.projectOptions = projects,
            error: err => this.showError(err, 'Unable to load projects for member access.')
          });
        }
        if (this.canPermission(Permission.MANAGE_TEAM)) {
          this.teamService.getRoles().subscribe({
            next: roles => this.roleOptions = roles.map(role => role.name),
            error: err => this.showError(err, 'Unable to load workspace roles.')
          });
        }
      },
      error: err => this.showError(err, 'Unable to load team members.')
    });
  }

  toggleTheme(): void {
    this.theme = this.theme === 'light' ? 'dark' : 'light';
    document.documentElement.dataset['theme'] = this.theme;
    localStorage.setItem('todo-theme', this.theme);
  }

  getTodosForStatus(status: string): Todo[] {
    return this.todos.filter(todo => todo.status === status);
  }

  getStatusLabel(status: string): string {
    return status.replace(/_/g, ' ');
  }

  canManageTeam(): boolean {
    return this.canPermission(Permission.MANAGE_TEAM);
  }

  updateMemberRole(member: Member, role: string): void {
    this.teamService.updateRole(member.username, role).subscribe({
      next: updated => member.role = updated.role,
      error: err => this.showError(err, 'Unable to update team role.')
    });
  }

  loadSections(): void {
    this.todoService.getSections().subscribe({
      next: sections => this.sections = sections,
      error: err => this.showError(err, 'Unable to load projects.')
    });
  }

  loadAllTodos(): void {
    this.mobileNavOpen = false;
    this.selectedSection = null;
    this.currentPage = 0;
    this.syncUrlState();
  }

  loadTodosBySection(section: string): void {
    this.mobileNavOpen = false;
    this.selectedSection = section;
    this.currentPage = 0;
    this.syncUrlState();
  }

  loadTodos(): void {
    const filters = this.activeFilters();
    const loadKey = JSON.stringify([this.selectedSection, this.currentPage, filters]);
    if (this.activeLoadKey === loadKey && this.loading()) return;
    this.activeLoadKey = loadKey;
    this.loading.set(true);
    const request = this.selectedSection
      ? this.todoService.getTodosBySection(this.selectedSection, this.currentPage, 20, filters)
      : this.todoService.getTodos(this.currentPage, 20, filters);
    request.subscribe({
      next: (response: any) => {
        this.todos = Array.isArray(response) ? response : response.content ?? [];
        this.totalPages = Array.isArray(response) ? 1 : Math.max(response.totalPages ?? 0, 1);
        this.loading.set(false);
        this.error.set(null);
      },
      error: err => {
        this.todos = [];
        this.totalPages = 1;
        this.loading.set(false);
        this.showError(err, 'Unable to load tickets.');
      }
    });
  }

  applyFilters(): void {
    this.currentPage = 0;
    this.syncUrlState();
  }

  clearFilters(): void {
    this.filterSearch = '';
    this.filterStatus = '';
    this.filterPriority = '';
    this.filterTicketType = '';
    this.filterAssignee = '';
    this.applyFilters();
  }

  canPermission(permission: Permission): boolean {
    const member = this.members.find(item => item.username === this.currentUser?.username);
    return member?.effectivePermissions?.includes(permission) === true;
  }

  changePage(page: number): void {
    this.currentPage = page;
    this.syncUrlState();
  }

  setViewMode(view: 'board' | 'list'): void {
    this.viewMode = view;
    this.syncUrlState();
  }

  formatDate(dateString: string): string {
    return new Date(dateString).toLocaleDateString();
  }

  getStatusClass(status: string): string {
    return `status-${String(status).toLowerCase().replace(/_/g, '-')}`;
  }

  getPriorityClass(priority: Priority): string {
    return `priority-${String(priority).toLowerCase()}`;
  }

  toggleMenu(todo: Todo): void {
    this.selectedTodo = this.selectedTodo?.id === todo.id ? null : todo;
    this.showMenu = !this.showMenu;
  }

  openTicket(todo: Todo): void {
    this.router.navigate(['/ticket', todo.id], {
      queryParams: { returnUrl: this.router.url }
    });
  }

  editTodo(todo: Todo): void {
    this.isEdit = true;
    this.todoForm = { ...todo };
    this.showModal = true;
    this.showMenu = false;
  }

  deleteTodo(todo: Todo): void {
    this.showMenu = false;
    this.askConfirmation('Delete ticket', `Delete "${todo.topic}"? This cannot be undone.`, 'Delete', () => {
      this.todoService.deleteTodo(todo.id).subscribe({
        next: () => { this.showNotice('Ticket deleted.'); this.loadTodos(); },
        error: err => this.showError(err, 'Unable to delete ticket.')
      });
    });
  }

  copyTodo(todo: Todo): void {
    const { id, createdAt, updatedAt, ...copyForm } = todo;
    this.isEdit = false;
    this.todoForm = copyForm;
    this.showModal = true;
    this.showMenu = false;
  }

  openAddTodoModal(): void {
    this.isEdit = false;
    this.todoForm = this.emptyTodo();
    this.showModal = true;
  }

  onSectionChange(section: string): void {
    if (section !== 'new') return;
    this.showSectionModal = true;
    this.sectionName = '';
    this.todoForm.section = this.sections[0] || '';
  }

  saveTodo(): void {
    const request = this.isEdit
      ? this.todoService.updateTodo(this.todoForm.id, this.todoForm)
      : this.todoService.createTodo(this.todoForm);
    request.subscribe({
      next: () => {
        this.closeModal();
        this.loadSections();
        this.loadTodos();
        this.showNotice(this.isEdit ? 'Ticket updated successfully.' : 'Ticket created successfully.');
      },
      error: err => this.showError(err, 'Unable to save ticket.')
    });
  }

  closeModal(): void {
    this.showModal = false;
    this.selectedTodo = null;
  }

  addSection(): void {
    this.mobileNavOpen = false;
    this.showSectionModal = true;
    this.sectionName = '';
  }

  closeSectionModal(): void {
    this.showSectionModal = false;
    this.sectionName = '';
  }

  saveSection(): void {
    const name = this.sectionName.trim();
    if (!name) return;
    this.todoService.createSection(name).subscribe({
      next: () => {
        this.sections = [...this.sections, name];
        this.closeSectionModal();
        this.showNotice(`Project "${name}" created.`);
        this.router.navigate(['/projects', name, 'dashboard']);
      },
      error: err => this.showError(err, 'Unable to create project.')
    });
  }

  openMemberModal(): void {
    this.mobileNavOpen = false;
    this.memberForm = this.emptyMember();
    this.memberForm.tenantId = this.currentUser?.tenantId || '';
    this.showMemberModal = true;
  }

  closeMemberModal(): void {
    this.showMemberModal = false;
  }

  saveMember(): void {
    this.teamService.addMember(this.memberForm).subscribe({
      next: member => {
        this.members = [...this.members, member];
        this.closeMemberModal();
        this.showNotice(`${member.name || member.username} added to the team.`);
      },
      error: err => this.showError(err, 'Unable to add team member.')
    });
  }

  removeMember(member: Member): void {
    this.askConfirmation('Remove team member', `Remove ${member.name || member.username} from this workspace?`, 'Remove', () => {
      this.teamService.deleteMember(member.username).subscribe({
        next: () => {
          this.members = this.members.filter(item => item.username !== member.username);
          this.showNotice('Team member removed.');
        },
        error: err => this.showError(err, 'Unable to remove team member.')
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

  private showNotice(message: string): void {
    this.error.set(null);
    this.toastService.show(message);
  }

  private showError(error: any, fallback: string): void {
    this.toastService.dismiss();
    this.error.set(error?.error?.message || fallback);
  }

  togglePermission(permission: Permission): void {
    const permissions = this.memberForm.permissions;
    this.memberForm.permissions = permissions.includes(permission)
      ? permissions.filter(item => item !== permission)
      : [...permissions, permission];
  }

  toggleMemberProject(projectName: string): void {
    const projectNames = this.memberForm.projectNames;
    this.memberForm.projectNames = projectNames.includes(projectName)
      ? projectNames.filter(name => name !== projectName)
      : [...projectNames, projectName];
  }

  canAssignProjects(): boolean {
    return this.canPermission(Permission.ADD_MEMBER);
  }

  private activeFilters(): Record<string, string> {
    return Object.fromEntries(Object.entries({
      search: this.filterSearch.trim(),
      status: this.filterStatus,
      priority: this.filterPriority,
      ticketType: this.filterTicketType,
      assignee: this.filterAssignee
    }).filter(([, value]) => value));
  }

  private syncUrlState(): void {
    void this.router.navigate([], {
      relativeTo: this.route,
      queryParams: {
        section: this.selectedSection || null,
        page: this.currentPage || null,
        search: this.filterSearch.trim() || null,
        status: this.filterStatus || null,
        priority: this.filterPriority || null,
        ticketType: this.filterTicketType || null,
        assignee: this.filterAssignee || null,
        view: this.viewMode === 'board' ? null : this.viewMode
      },
      queryParamsHandling: 'merge'
    });
  }

  logout(): void {
    this.authService.logout();
    this.router.navigate(['/login']);
  }

  private static emptyTodo() {
    return { topic: '', summaryPoints: '', section: '', status: Status.CREATED, priority: Priority.MEDIUM, ticketType: TicketType.TASK, assigneeUsername: '' };
  }

  private emptyTodo() {
    return DashboardComponent.emptyTodo();
  }

  private static emptyMember(): CreateMemberRequest {
    return {
      name: '',
      emailAddress: '',
      username: '',
      tenantId: '',
      password: '',
      role: TeamRole.DEVELOPER,
      permissions: [],
      projectNames: []
    };
  }

  private emptyMember(): CreateMemberRequest {
    return DashboardComponent.emptyMember();
  }
}
