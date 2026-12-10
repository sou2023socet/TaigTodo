import { Injectable } from '@angular/core';
import { HttpErrorResponse, HttpEvent, HttpHandler, HttpInterceptor, HttpRequest } from '@angular/common/http';
import { Observable, catchError, throwError } from 'rxjs';
import { AuthService } from '../services/auth.service';
import { UnauthorizedSessionService } from '../services/unauthorized-session.service';

@Injectable({
  providedIn: 'root'
})
export class AuthInterceptor implements HttpInterceptor {
  constructor(
    private authService: AuthService,
    private unauthorizedSession: UnauthorizedSessionService
  ) {}

  intercept(req: HttpRequest<any>, next: HttpHandler): Observable<HttpEvent<any>> {
    const token = this.authService.getToken();
    const isAuthEndpoint = /\/api\/auth(?:\/|$)/.test(req.url);
    const request = token && !isAuthEndpoint
      ? req.clone({
        setHeaders: {
          Authorization: `Bearer ${token}`
        }
      })
      : req;

    return next.handle(request).pipe(catchError(error => {
      if (token && !isAuthEndpoint && error instanceof HttpErrorResponse && error.status === 401) {
        this.unauthorizedSession.beginUnauthorizedCountdown();
      }
      return throwError(() => error);
    }));
  }
}
