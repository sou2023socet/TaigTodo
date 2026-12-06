import { Component, Input } from '@angular/core';
import { CommonModule } from '@angular/common';

@Component({
  selector: 'app-icon',
  standalone: true,
  imports: [CommonModule],
  template: `
    <svg viewBox="0 0 24 24" aria-hidden="true" focusable="false">
      <path *ngFor="let path of paths" [attr.d]="path"></path>
    </svg>
  `,
  styles: [`
    :host { display: inline-flex; width: 1em; height: 1em; line-height: 1; vertical-align: middle; }
    svg { width: 100%; height: 100%; fill: none; stroke: currentColor; stroke-width: 1.8; stroke-linecap: round; stroke-linejoin: round; }
  `]
})
export class IconComponent {
  @Input() name = 'grid';

  private readonly iconPaths: Record<string, string[]> = {
    grid: ['M3 3h7v7H3z', 'M14 3h7v7h-7z', 'M3 14h7v7H3z', 'M14 14h7v7h-7z'],
    rocket: ['M5 19c2-1 3-2 4-4', 'M10 14l-2-2', 'M12 12l5-5c1.2-1.2 3.2-1.5 4-1.5 0 .8-.3 2.8-1.5 4l-5 5', 'M14 14l3 3', 'M5 19l-1 1 4-1 1-1', 'M9 10l5 5'],
    book: ['M4 5.5A2.5 2.5 0 0 1 6.5 3H20v17H6.5A2.5 2.5 0 0 0 4 22z', 'M4 5.5v14A2.5 2.5 0 0 1 6.5 17H20', 'M8 7h8', 'M8 10h7'],
    compass: ['M12 22a10 10 0 1 0 0-20 10 10 0 0 0 0 20z', 'M15.5 8.5l-2.2 4.8-4.8 2.2 2.2-4.8z'],
    code: ['M8 8l-4 4 4 4', 'M16 8l4 4-4 4', 'M14 5l-4 14'],
    leaf: ['M20 4c-8 0-14 3-14 10a6 6 0 0 0 6 6c7 0 10-6 8-16z', 'M4 21c3-5 7-8 12-11'],
    star: ['m12 3 2.8 5.7 6.2.9-4.5 4.4 1.1 6.2-5.6-3-5.6 3 1.1-6.2L3 9.6l6.2-.9z'],
    chart: ['M4 19V5', 'M4 19h17', 'm7 15 4-4 3 2 6-7'],
    heart: ['M20.8 8.8c0 5.1-8.8 11-8.8 11s-8.8-5.9-8.8-11A4.8 4.8 0 0 1 12 6.1a4.8 4.8 0 0 1 8.8 2.7z'],
    briefcase: ['M3 8h18v12H3z', 'M8 8V5h8v3', 'M3 12h18', 'M10 12v2h4v-2'],
    check: ['m5 12 4 4L19 6'],
    trend: ['M4 17l6-6 4 4 6-8', 'M14 7h6v6'],
    alert: ['M12 9v4', 'M12 17h.01', 'M10.3 3.9 2.6 17.2A2 2 0 0 0 4.3 20h15.4a2 2 0 0 0 1.7-2.8L13.7 3.9a2 2 0 0 0-3.4 0z'],
    more: ['M5 12h.01', 'M12 12h.01', 'M19 12h.01'],
    close: ['M6 6l12 12', 'M18 6 6 18'],
    search: ['M11 19a8 8 0 1 0 0-16 8 8 0 0 0 0 16z', 'm21 21-4.3-4.3'],
    folder: ['M3 7a2 2 0 0 1 2-2h5l2 2h7a2 2 0 0 1 2 2v9a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z', 'M3 10h18'],
    'arrow-left': ['m15 18-6-6 6-6', 'M9 12h12'],
    'arrow-right': ['M3 12h12', 'm9 6 6 6-6 6'],
    plus: ['M12 5v14', 'M5 12h14'],
    users: ['M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2', 'M9 11a4 4 0 1 0 0-8 4 4 0 0 0 0 8', 'M20 8v6', 'M23 11h-6'],
    shield: ['M12 22s8-4 8-11V5l-8-3-8 3v6c0 7 8 11 8 11z'],
    columns: ['M3 4h7v16H3z', 'M14 4h7v16h-7z'],
    edit: ['M12 20h9', 'M16.5 3.5a2.1 2.1 0 0 1 3 3L8 18l-4 1 1-4Z'],
    trash: ['M3 6h18', 'M8 6V4h8v2', 'M19 6l-1 14H6L5 6', 'M10 11v6', 'M14 11v6'],
    warning: ['M12 9v4', 'M12 17h.01', 'M10.3 3.9 2.6 17.2A2 2 0 0 0 4.3 20h15.4a2 2 0 0 0 1.7-2.8L13.7 3.9a2 2 0 0 0-3.4 0z']
  };

  get paths(): string[] {
    return this.iconPaths[this.name] || this.iconPaths['grid'];
  }
}
