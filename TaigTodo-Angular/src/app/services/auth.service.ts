import { Injectable } from '@angular/core';
import { Observable, BehaviorSubject } from 'rxjs';
import { map } from 'rxjs/operators';
import { ApiService } from './api.service';
import { AuthRequest } from '../models/auth-request.interface';
import { AuthResponse } from '../models/auth-response.interface';
import { TokenStorageService } from './token-storage.service';

@Injectable({
  providedIn: 'root'
})
export class AuthService {
  private currentUserSubject = new BehaviorSubject<AuthResponse | null>(null);
  public currentUser$ = this.currentUserSubject.asObservable();

  constructor(
    private apiService: ApiService,
    private tokenStorage: TokenStorageService
  ) {
    const storedUser = this.tokenStorage.getUser();
    if (storedUser) {
      this.currentUserSubject.next(storedUser);
    }
  }

  register(authRequest: AuthRequest): Observable<AuthResponse> {
    return this.apiService.post<AuthResponse>('/auth/register', authRequest).pipe(
      map(response => response.data!)
    );
  }

  login(authRequest: AuthRequest): Observable<AuthResponse> {
    return this.apiService.postWithCredentials<AuthResponse>('/auth/login', authRequest).pipe(
      map(response => this.saveIfAuthenticated(response.data!))
    );
  }

  verifyLoginCode(challengeId: string, code: string, trustBrowser = false): Observable<AuthResponse> {
    return this.apiService.postWithCredentials<AuthResponse>(
      '/auth/login/verify', { challengeId, code, trustBrowser })
      .pipe(map(response => this.saveIfAuthenticated(response.data!)));
  }

  verifyRegistration(token: string): Observable<void> {
    return this.apiService.post<void>('/auth/register/verify', { token }).pipe(map(() => {}));
  }

  resendVerification(usernameOrEmail: string, tenantId: string): Observable<void> {
    return this.apiService.post<void>('/auth/register/resend-verification', { usernameOrEmail, tenantId })
      .pipe(map(() => {}));
  }

  requestPasswordReset(emailAddress: string, tenantId: string): Observable<void> {
    return this.apiService.post<void>('/auth/password/forgot', { emailAddress, tenantId }).pipe(map(() => {}));
  }

  resetPassword(token: string, password: string): Observable<void> {
    return this.apiService.post<void>('/auth/password/reset', { token, password }).pipe(map(() => {}));
  }

  logout(): void {
    this.tokenStorage.clear();
    this.currentUserSubject.next(null);
  }

  getCurrentUser(): AuthResponse | null {
    return this.currentUserSubject.value;
  }

  isAuthenticated(): boolean {
    return !!this.tokenStorage.getToken();
  }

  getToken(): string | null {
    return this.tokenStorage.getToken();
  }

  private saveIfAuthenticated(user: AuthResponse): AuthResponse {
    if (user.token) {
      this.tokenStorage.saveToken(user.token);
      this.tokenStorage.saveUser(user);
      this.currentUserSubject.next(user);
    }
    return user;
  }
}