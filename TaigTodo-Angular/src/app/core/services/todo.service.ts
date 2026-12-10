import { Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { map } from 'rxjs/operators';
import { ApiService } from './api.service';
import { Todo } from '../models/todo.interface';
import { TodoRequest } from '../models/todo-request.interface';
import { PageResponse } from '../models/page-response.interface';
import { SectionResponse } from '../models/section-response.interface';
import { TicketComment } from '../models/comment.interface';

@Injectable({
  providedIn: 'root'
})
export class TodoService {
  constructor(private apiService: ApiService) {}

  getTodos(page: number = 0, size: number = 20, filters: Record<string, string> = {}, sort?: string, array: boolean = false): Observable<PageResponse<Todo> | Todo[]> {
    const params: any = { page, size, ...filters };
    if (sort) params.sort = sort;
    if (array) params.array = 'true';
    return this.apiService.get<PageResponse<Todo> | Todo[]>('/todo', params).pipe(
      map(response => response.data!)
    );
  }

  getTodoById(id: string): Observable<Todo> {
    return this.apiService.get<Todo>(`/todo/${id}`).pipe(
      map(response => response.data!)
    );
  }

  getComments(ticketId: string): Observable<TicketComment[]> {
    return this.apiService.get<TicketComment[]>(`/todo/${ticketId}/comments`).pipe(map(response => response.data ?? []));
  }

  addComment(ticketId: string, body: string): Observable<TicketComment> {
    return this.apiService.post<TicketComment>(`/todo/${ticketId}/comments`, { body }).pipe(map(response => response.data!));
  }

  createTodo(todoRequest: TodoRequest): Observable<Todo> {
    return this.apiService.post<Todo>('/todo', todoRequest).pipe(
      map(response => response.data!)
    );
  }

  updateTodo(id: string, todoRequest: TodoRequest): Observable<Todo> {
    return this.apiService.put<Todo>(`/todo/${id}`, todoRequest).pipe(
      map(response => response.data!)
    );
  }

  updateTodoStatus(id: string, status: Todo['status']): Observable<Todo> {
    return this.apiService.patch<Todo>(`/todo/${id}/status`, { status }).pipe(
      map(response => response.data!)
    );
  }

  deleteTodo(id: string): Observable<void> {
    return this.apiService.delete<void>(`/todo/${id}`).pipe(
      map(() => {})
    );
  }

  getSections(): Observable<string[]> {
    return this.apiService.get<SectionResponse[]>('/todo/sections').pipe(
      map(response => (response.data ?? []).map(section => section.name))
    );
  }

  createSection(name: string): Observable<SectionResponse> {
    return this.apiService.post<SectionResponse>('/todo/sections', { name }).pipe(
      map(response => response.data!)
    );
  }

  getTodosBySection(section: string, page: number = 0, size: number = 20, filters: Record<string, string> = {}): Observable<PageResponse<Todo>> {
    return this.getTodos(page, size, { ...filters, section }) as Observable<PageResponse<Todo>>;
  }
}