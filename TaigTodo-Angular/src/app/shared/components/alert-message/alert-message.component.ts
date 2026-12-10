import { Component, Input } from '@angular/core';

@Component({
  selector: 'app-alert-message',
  standalone: true,
  template: `
    @if (message) {
      <p class="alert" [class.alert-error]="kind === 'error'" [class.alert-success]="kind === 'success'"
        [attr.role]="kind === 'error' ? 'alert' : 'status'"
        [attr.aria-live]="kind === 'error' ? 'assertive' : 'polite'">{{ message }}</p>
    }
  `,
  styles: [':host { display: block; }']
})
export class AlertMessageComponent {
  @Input() message: string | null = null;
  @Input() kind: 'error' | 'success' = 'error';
}
