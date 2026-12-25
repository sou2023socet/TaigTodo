import { Component, EventEmitter, Input, Output } from '@angular/core';
import { NgIf } from '@angular/common';
import { IconComponent } from '../icon/icon.component';

@Component({
  selector: 'app-empty-state',
  standalone: true,
  imports: [NgIf, IconComponent],
  template: `
    <section class="empty-state" [attr.aria-labelledby]="titleId">
      <span class="empty-icon" aria-hidden="true"><app-icon [name]="icon"></app-icon></span>
      <h2 [id]="titleId">{{ title }}</h2>
      <p *ngIf="description">{{ description }}</p>
      <button *ngIf="actionLabel" type="button" class="button button-secondary" (click)="action.emit()">
        {{ actionLabel }}
      </button>
    </section>
  `,
  styles: [':host { display: block; }']
})
export class EmptyStateComponent {
  @Input() title = 'Nothing here yet';
  @Input() description = '';
  @Input() icon = 'check';
  @Input() actionLabel = '';
  @Input() titleId = 'empty-state-title';
  @Output() action = new EventEmitter<void>();
}
