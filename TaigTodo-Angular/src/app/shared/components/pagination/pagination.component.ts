import { Component, EventEmitter, Input, Output } from '@angular/core';
import { IconComponent } from '../icon/icon.component';

@Component({
  selector: 'app-pagination',
  standalone: true,
  imports: [IconComponent],
  template: `
    <nav class="pagination" aria-label="Pagination">
      <button type="button" class="button button-quiet"
        [disabled]="currentPage <= 0"
        (click)="previous.emit()">
        <app-icon name="arrow-left"></app-icon>
        Previous
      </button>
      <span>Page {{ currentPage + 1 }} of {{ totalPages }}</span>
      <button type="button" class="button button-quiet"
        [disabled]="currentPage >= totalPages - 1"
        (click)="next.emit()">
        Next
        <app-icon name="arrow-right"></app-icon>
      </button>
    </nav>
  `
})
export class PaginationComponent {
  @Input() currentPage = 0;
  @Input() totalPages = 1;
  @Output() previous = new EventEmitter<void>();
  @Output() next = new EventEmitter<void>();
}
