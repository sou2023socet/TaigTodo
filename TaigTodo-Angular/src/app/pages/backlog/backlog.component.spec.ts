import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap, provideRouter } from '@angular/router';
import { Subject, of } from 'rxjs';
import { describe, expect, it, vi } from 'vitest';

import { BacklogComponent } from './backlog.component';
import { ProjectsService } from '../../core/services/projects.service';
import { TodoService } from '../../core/services/todo.service';
import { WorkflowStatusService } from '../../core/services/workflow-status.service';

describe('BacklogComponent loading', () => {
  it('uses the latest backlog request and does not clear loading for a cancelled request', () => {
    const first = new Subject<any>();
    const latest = new Subject<any>();
    const getBacklog = vi.fn()
      .mockReturnValueOnce(first)
      .mockReturnValueOnce(latest);

    TestBed.configureTestingModule({
      imports: [BacklogComponent],
      providers: [
        provideRouter([]),
        {
          provide: ActivatedRoute,
          useValue: {
            paramMap: of(convertToParamMap({ projectName: 'Alpha' })),
            queryParamMap: of(convertToParamMap({}))
          }
        },
        { provide: ProjectsService, useValue: { getBacklog } },
        { provide: TodoService, useValue: { updateTodoStatus: vi.fn(() => of(undefined)) } },
        { provide: WorkflowStatusService, useValue: { list: vi.fn(() => of([])) } }
      ]
    });

    const fixture = TestBed.createComponent(BacklogComponent);
    fixture.detectChanges();
    expect(getBacklog).toHaveBeenCalledTimes(1);

    fixture.componentInstance.loadBacklog();
    expect(getBacklog).toHaveBeenCalledTimes(2);

    latest.next({ content: [{ id: 'latest' }], totalElements: 1, totalPages: 1 });
    latest.complete();
    fixture.detectChanges();

    expect(fixture.componentInstance.loading()).toBe(false);
    expect(fixture.componentInstance.tickets().map(ticket => ticket.id)).toEqual(['latest']);

    first.next({ content: [{ id: 'stale' }], totalElements: 1, totalPages: 1 });
    fixture.detectChanges();
    expect(fixture.componentInstance.tickets().map(ticket => ticket.id)).toEqual(['latest']);
  });
});
