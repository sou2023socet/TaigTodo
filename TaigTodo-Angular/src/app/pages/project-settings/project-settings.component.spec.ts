import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap, provideRouter } from '@angular/router';
import { BehaviorSubject, of } from 'rxjs';
import { describe, expect, it, vi } from 'vitest';

import { ProjectSettingsComponent } from './project-settings.component';
import { ProjectsService } from '../../core/services/projects.service';
import { ToastService } from '../../core/services/toast.service';

describe('ProjectSettingsComponent route loading', () => {
  it('cancels stale settings responses when the route project changes', () => {
    const params = new BehaviorSubject(convertToParamMap({ projectName: 'Alpha' }));
    const alpha = new BehaviorSubject<any>(null);
    const beta = of({
      name: 'Beta',
      description: 'Beta description',
      icon: 'grid',
      ticketCount: 0,
      completedCount: 0,
      canManageSettings: true,
      canArchive: true
    });
    const getSettings = vi.fn((name: string) => name === 'Alpha' ? alpha : beta);

    TestBed.configureTestingModule({
      imports: [ProjectSettingsComponent],
      providers: [
        provideRouter([]),
        { provide: ActivatedRoute, useValue: { paramMap: params } },
        { provide: ProjectsService, useValue: {
          getSettings,
          updateSettings: vi.fn(),
          archiveProject: vi.fn()
        } },
        { provide: ToastService, useValue: { show: vi.fn() } }
      ]
    });

    const fixture = TestBed.createComponent(ProjectSettingsComponent);
    fixture.detectChanges();
    params.next(convertToParamMap({ projectName: 'Beta' }));
    fixture.detectChanges();

    expect(fixture.componentInstance.loading()).toBe(false);
    expect(fixture.componentInstance.settings()?.name).toBe('Beta');

    alpha.next({
      name: 'Alpha',
      description: 'Stale',
      icon: 'grid',
      ticketCount: 0,
      completedCount: 0,
      canManageSettings: true,
      canArchive: true
    });
    fixture.detectChanges();
    expect(fixture.componentInstance.settings()?.name).toBe('Beta');
  });
});
