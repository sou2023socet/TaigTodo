import { Injectable } from '@angular/core';
import { Observable, BehaviorSubject } from 'rxjs';
import { map } from 'rxjs/operators';
import { ApiService } from './api.service';
import { AuthRequest } from '../models/auth-request.interface';
import { AuthResponse } from '../models/auth-response.interface';
import { SocialSignupContext, SocialSignupDetails, SocialSignupRequest } from '../models/social-signup.interface';
import { TokenStorageService } from './token-storage.service';

@Injectable({
  providedIn: 'root'
})
export class AuthService {
  private currentUserSubject = new BehaviorSubject<AuthResponse | null>(null);
  private pendingSocialSignup: SocialSignupContext | null = null;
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

  requestPasswordReset(emailAddress: string, tenantId: string, captchaToken?: string): Observable<void> {
    return this.apiService.post<void>('/auth/password/forgot', {
      emailAddress,
      tenantId,
      captchaToken
    }).pipe(map(() => {}));
  }

  resetPassword(token: string, password: string): Observable<void> {
    return this.apiService.post<void>('/auth/password/reset', { token, password }).pipe(map(() => {}));
  }

  requestAccountRecovery(emailAddress: string, captchaToken: string): Observable<void> {
    return this.apiService.post<void>(
      '/auth/account/recovery/request',
      { emailAddress, captchaToken }
    ).pipe(map(() => {}));
  }

  getCaptchaChallenge(): Observable<{ challengeId: string; question: string; expiresAt: string }> {
    return this.apiService.get<{ challengeId: string; question: string; expiresAt: string }>(
      '/auth/captcha'
    ).pipe(map(response => response.data!));
  }

  changePassword(currentPassword: string, newPassword: string): Observable<void> {
    return this.apiService.post<void>('/users/me/password', { currentPassword, newPassword })
      .pipe(map(() => {}));
  }

  loadSocialSignupDetails(signupToken: string): Observable<SocialSignupDetails> {
    return this.apiService.post<SocialSignupDetails>(
      '/auth/oauth/signup/context',
      { signupToken }
    ).pipe(map(response => response.data!));
  }

  beginSocialSignup(context: SocialSignupContext): void {
    this.pendingSocialSignup = context;
  }

  getPendingSocialSignup(): SocialSignupContext | null {
    return this.pendingSocialSignup;
  }

  clearPendingSocialSignup(): void {
    this.pendingSocialSignup = null;
  }

  completeSocialSignup(request: SocialSignupRequest): Observable<AuthResponse> {
    return this.apiService.post<AuthResponse>('/auth/oauth/signup', request).pipe(
      map(response => {
        this.clearPendingSocialSignup();
        return this.saveIfAuthenticated(response.data!);
      })
    );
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

  completeSocialLogin(username: string, tenantId: string, token: string): void {
    this.tokenStorage.saveToken(token);
    this.tokenStorage.saveUser({ username, tenantId, token });
    this.currentUserSubject.next({ username, tenantId, token });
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