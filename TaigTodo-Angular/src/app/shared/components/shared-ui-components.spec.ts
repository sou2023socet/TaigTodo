import { TestBed } from '@angular/core/testing';
import { beforeEach, describe, expect, it } from 'vitest';
import { AlertMessageComponent } from './alert-message/alert-message.component';
import { SearchFieldComponent } from './search-field/search-field.component';
import { EmptyStateComponent } from './empty-state/empty-state.component';
import { InlineLoaderComponent } from './inline-loader/inline-loader.component';
import { PaginationComponent } from './pagination/pagination.component';
import { ConfirmDialogComponent } from './confirm-dialog/confirm-dialog.component';

describe('shared UI components', () => {
  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [AlertMessageComponent, SearchFieldComponent, EmptyStateComponent, InlineLoaderComponent, PaginationComponent, ConfirmDialogComponent]
    }).compileComponents();
  });

  it('renders accessible error and success alerts from shared message input', () => {
    const fixture = TestBed.createComponent(AlertMessageComponent);
    fixture.componentRef.setInput('message', 'Unable to save.');
    fixture.detectChanges();

    let alert = fixture.nativeElement.querySelector('.alert-error');
    expect(alert.getAttribute('role')).toBe('alert');
    expect(alert.textContent).toContain('Unable to save.');

    fixture.componentRef.setInput('kind', 'success');
    fixture.detectChanges();
    alert = fixture.nativeElement.querySelector('.alert-success');
    expect(alert.getAttribute('role')).toBe('status');
  });

  it('emits search changes and Enter submissions', () => {
    const fixture = TestBed.createComponent(SearchFieldComponent);
    const changedValues: string[] = [];
    let submitCount = 0;
    fixture.componentInstance.valueChange.subscribe(value => changedValues.push(value));
    fixture.componentInstance.searchSubmitted.subscribe(() => submitCount++);
    fixture.detectChanges();

    const input: HTMLInputElement = fixture.nativeElement.querySelector('input');
    input.value = 'tickets';
    input.dispatchEvent(new Event('input'));
    fixture.detectChanges();
    input.dispatchEvent(new KeyboardEvent('keyup', { key: 'Enter' }));

    expect(changedValues).toEqual(['tickets']);
    expect(submitCount).toBe(1);
  });

  it('renders an empty state and emits its action', () => {
    const fixture = TestBed.createComponent(EmptyStateComponent);
    fixture.componentRef.setInput('title', 'No projects');
    fixture.componentRef.setInput('description', 'Create a project to begin.');
    fixture.componentRef.setInput('actionLabel', 'Create project');
    let actionCount = 0;
    fixture.componentInstance.action.subscribe(() => actionCount++);
    fixture.detectChanges();

    expect(fixture.nativeElement.textContent).toContain('No projects');
    (fixture.nativeElement.querySelector('button') as HTMLButtonElement).click();
    expect(actionCount).toBe(1);
  });

  it('renders an accessible inline loader label', () => {
    const fixture = TestBed.createComponent(InlineLoaderComponent);
    fixture.componentRef.setInput('label', 'Saving');
    fixture.detectChanges();

    const loader = fixture.nativeElement.querySelector('[role="status"]');
    expect(loader.getAttribute('aria-live')).toBe('polite');
    expect(loader.textContent).toContain('Saving');
  });

  it('renders pagination boundaries and emits navigation', () => {
    const fixture = TestBed.createComponent(PaginationComponent);
    fixture.componentRef.setInput('currentPage', 0);
    fixture.componentRef.setInput('totalPages', 3);
    let previousCount = 0;
    let nextCount = 0;
    fixture.componentInstance.previous.subscribe(() => previousCount++);
    fixture.componentInstance.next.subscribe(() => nextCount++);
    fixture.detectChanges();

    const buttons = fixture.nativeElement.querySelectorAll('button') as NodeListOf<HTMLButtonElement>;
    expect(buttons[0].disabled).toBe(true);
    expect(buttons[1].disabled).toBe(false);
    buttons[1].click();
    expect(nextCount).toBe(1);
  });

  it('cancels confirm-dialog actions from backdrop and Escape and confirms explicitly', () => {
    const fixture = TestBed.createComponent(ConfirmDialogComponent);
    let cancelCount = 0;
    let confirmCount = 0;
    fixture.componentInstance.cancelled.subscribe(() => cancelCount++);
    fixture.componentInstance.confirmed.subscribe(() => confirmCount++);
    fixture.detectChanges();

    (fixture.nativeElement.querySelector('.modal-backdrop') as HTMLElement).click();
    document.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape', bubbles: true }));
    expect(cancelCount).toBe(2);

    const buttons = fixture.nativeElement.querySelectorAll('button') as NodeListOf<HTMLButtonElement>;
    buttons[1].click();
    expect(confirmCount).toBe(1);
  });
});
