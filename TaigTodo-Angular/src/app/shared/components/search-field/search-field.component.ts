import { Component, EventEmitter, Input, Output } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { IconComponent } from '../icon/icon.component';

@Component({
  selector: 'app-search-field',
  standalone: true,
  imports: [FormsModule, IconComponent],
  template: `
    <label class="search-field" [class.search-field-project]="variant === 'project'"
      [class.search-field-team]="variant === 'team'" [class.search-field-filter]="variant === 'filter'">
      <app-icon name="search"></app-icon>
      <input [type]="type" [attr.name]="name || null" [attr.aria-label]="ariaLabel"
        [placeholder]="placeholder" [ngModel]="value" [ngModelOptions]="{ standalone: true }"
        (ngModelChange)="valueChange.emit($event)" (keyup.enter)="searchSubmitted.emit()">
    </label>
  `,
  styles: [`
    :host { display: block; min-width: 0; }
    :host([variant="project"]) { width: min(100%, 390px); margin-bottom: 18px; }
    :host([variant="team"]) { width: min(100%, 380px); }
    :host([variant="filter"]) { flex: 1 1 180px; }
    :host([variant="backlog"]) { flex: 1 1 220px; }
    :host([variant="backlog"]) .search-field { min-height: 42px; }
    .search-field {
      display: flex;
      width: 100%;
      min-height: 40px;
      align-items: center;
      gap: 9px;
      padding: 0 11px;
      color: var(--muted);
      background: var(--surface);
      border: 1px solid var(--line);
      border-radius: 9px;
    }
    .search-field-project { min-height: 42px; padding: 0 12px; }
    .search-field-team { min-height: 44px; padding: 0 12px; background: var(--canvas); border-radius: 10px; }
    .search-field-filter { min-height: 40px; padding: 0 10px; border-radius: 9px; }
    app-icon { flex: 0 0 auto; font-size: 16px; }
    .search-field-project app-icon { font-size: 18px; }
    input {
      width: 100%;
      min-width: 0;
      color: var(--ink);
      background: transparent;
      border: 0;
      outline: 0;
      font: inherit;
      font-size: 13px;
    }
    .search-field-team input, .search-field-filter input { font-size: 12px; }
    input:focus-visible { outline: 0; }
    @media (max-width: 540px) {
      :host([variant="team"]) { width: 100%; }
      .search-field-team { min-height: 46px; }
      .search-field-filter { min-height: 42px; }
    }
  `]
})
export class SearchFieldComponent {
  @Input() value = '';
  @Input() name = '';
  @Input() type: 'search' | 'text' = 'search';
  @Input('aria-label') ariaLabel = '';
  @Input() placeholder = '';
  @Input() variant: 'default' | 'project' | 'team' | 'filter' | 'backlog' = 'default';
  @Output() readonly valueChange = new EventEmitter<string>();
  @Output() readonly searchSubmitted = new EventEmitter<void>();
}
