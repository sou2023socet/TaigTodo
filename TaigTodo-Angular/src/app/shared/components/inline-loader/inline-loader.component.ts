import { Component, Input } from '@angular/core';

@Component({
  selector: 'app-inline-loader',
  standalone: true,
  template: `
    <span class="inline-loader" role="status" aria-live="polite">
      <span class="spinner spinner-dark" aria-hidden="true"></span>
      <span>{{ label }}</span>
    </span>
  `,
  styles: [`
    :host { display: inline-block; }
    .inline-loader { display: inline-flex; align-items: center; gap: var(--space-2); color: var(--muted); font-size: 13px; }
  `]
})
export class InlineLoaderComponent {
  @Input() label = 'Loading';
}
