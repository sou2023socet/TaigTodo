import { TestBed } from '@angular/core/testing';
import { beforeEach, describe, expect, it } from 'vitest';
import { AlertMessageComponent } from './alert-message/alert-message.component';
import { SearchFieldComponent } from './search-field/search-field.component';

describe('shared UI components', () => {
  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [AlertMessageComponent, SearchFieldComponent]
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
});
