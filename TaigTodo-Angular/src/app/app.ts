import { NgIf } from '@angular/common';
import { Component, inject, signal } from '@angular/core';
import { RouterOutlet } from '@angular/router';
import { UnauthorizedSessionService } from './core/services/unauthorized-session.service';
import { ToastComponent } from './shared/components/toast/toast.component';

@Component({
  selector: 'app-root',
  imports: [NgIf, RouterOutlet, ToastComponent],
  templateUrl: './app.html',
  styleUrl: './app.css'
})
export class App {
  protected readonly title = signal('Todo-List-web-dashboard');
  readonly unauthorizedSession = inject(UnauthorizedSessionService);
}
