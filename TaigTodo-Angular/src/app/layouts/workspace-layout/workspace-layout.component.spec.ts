import { Component } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { of } from 'rxjs';
import { beforeEach, describe, expect, it } from 'vitest';
import { AuthService } from '../../core/services/auth.service';
import { TodoService } from '../../core/services/todo.service';
import { UserProfileService } from '../../core/services/user-profile.service';
import { WorkspaceLayoutComponent } from './workspace-layout.component';

@Component({
  standalone: true,
  template: ''
})
class TestPageComponent {}

describe('WorkspaceLayoutComponent project navigation', () => {
  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [WorkspaceLayoutComponent],
      providers: [
        provideRouter([{
          path: '',
          component: WorkspaceLayoutComponent,
          children: [
            { path: 'projects/:projectName/backlog', component: TestPageComponent },
            { path: 'projects/:projectName/settings', component: TestPageComponent }
          ]
        }]),
        { provide: AuthService, useValue: { currentUser$: of(null) } },
        { provide: TodoService, useValue: { getSections: () => of(['Atlas']) } },
        { provide: UserProfileService, useValue: { getProfile: () => of({}) } }
      ]
    }).compileComponents();
  });

  it('keeps the project highlighted on its backlog and settings routes', async () => {
    const harness = await RouterTestingHarness.create('/projects/Atlas/backlog');
    let projectLink = harness.fixture.nativeElement.querySelector('.project-nav-link');
    expect(projectLink.classList.contains('active')).toBe(true);

    await harness.navigateByUrl('/projects/Atlas/settings');
    harness.fixture.detectChanges();
    projectLink = harness.fixture.nativeElement.querySelector('.project-nav-link');
    expect(projectLink.classList.contains('active')).toBe(true);
  });
});
