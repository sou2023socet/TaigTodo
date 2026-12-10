import { Component, Input } from '@angular/core';

@Component({
  selector: 'app-brand-mark',
  standalone: true,
  template: '<span class="brand-mark taiga-mark" [class.brand-mark-small]="size === \'small\'"><img src="assets/logos/taigtodo-mark_1.svg" alt=""></span>',
  styles: [':host { display: inline-flex; flex: 0 0 auto; } img { display: block; width: 52%; height: 52%; }']
})
export class BrandMarkComponent {
  @Input() size: 'default' | 'small' = 'default';
}
