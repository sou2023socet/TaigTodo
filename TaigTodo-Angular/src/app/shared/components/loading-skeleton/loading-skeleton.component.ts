import { CommonModule } from '@angular/common';
import { Component, Input } from '@angular/core';

export type LoadingSkeletonVariant =
  | 'dashboard'
  | 'backlog'
  | 'project-dashboard'
  | 'projects'
  | 'settings'
  | 'profile'
  | 'detail'
  | 'inline';

@Component({
  selector: 'app-loading-skeleton',
  standalone: true,
  imports: [CommonModule],
  templateUrl: './loading-skeleton.component.html',
})
export class LoadingSkeletonComponent {
  @Input() variant: LoadingSkeletonVariant = 'dashboard';
  @Input() label = 'Loading content';
  @Input() viewMode: 'board' | 'list' = 'board';
  readonly placeholderItems = [1, 2, 3, 4];
}
