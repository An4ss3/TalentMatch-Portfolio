import { HttpClient } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { Observable, firstValueFrom, tap } from 'rxjs';

import { environment } from '../../environments/environment';
import { AuthResponse, Role, User } from './models';

const TOKEN_KEY = 'tm.token';
const EXPIRES_KEY = 'tm.expiresAt';

/**
 * Holds the JWT and the current user.
 *
 * Token storage: sessionStorage (cleared when the tab is closed, not shared between tabs).
 * Limitation: like any Web Storage, it is readable by JavaScript, so an XSS flaw could steal the
 * token. Mitigations: Angular escapes all bound values, no innerHTML with user data, 2 h expiry,
 * and the backend rejects tokens of deactivated accounts on every request.
 */
@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);
  private readonly api = `${environment.apiUrl}/auth`;

  private readonly currentUser = signal<User | null>(null);
  readonly user = this.currentUser.asReadonly();
  readonly role = computed<Role | null>(() => this.currentUser()?.role ?? null);
  readonly isLoggedIn = computed(() => this.currentUser() !== null);

  get token(): string | null {
    const token = sessionStorage.getItem(TOKEN_KEY);
    const expiresAt = sessionStorage.getItem(EXPIRES_KEY);
    if (!token || !expiresAt || Date.parse(expiresAt) <= Date.now()) {
      return null;
    }
    return token;
  }

  /** Called once at startup: restores the session if a valid token is stored. */
  async init(): Promise<void> {
    if (!this.token) {
      this.clear();
      return;
    }
    try {
      this.currentUser.set(await firstValueFrom(this.http.get<User>(`${this.api}/me`)));
    } catch {
      this.clear();
    }
  }

  login(email: string, password: string): Observable<AuthResponse> {
    return this.http.post<AuthResponse>(`${this.api}/login`, { email, password }).pipe(tap((r) => this.store(r)));
  }

  register(body: { email: string; password: string; firstName: string; lastName: string; phone: string | null }):
    Observable<AuthResponse> {
    return this.http.post<AuthResponse>(`${this.api}/register`, body).pipe(tap((r) => this.store(r)));
  }

  /** Stateless logout: informs the API, then discards the token locally whatever the result. */
  logout(): void {
    if (this.token) {
      this.http.post(`${this.api}/logout`, {}).subscribe({ error: () => undefined });
    }
    this.clear();
    this.router.navigate(['/login']);
  }

  /** Session expired or revoked (HTTP 401): local cleanup and redirect, keeping the target URL. */
  sessionExpired(): void {
    const returnUrl = this.router.url.startsWith('/login') ? undefined : this.router.url;
    this.clear();
    this.router.navigate(['/login'], { queryParams: { returnUrl, expired: 1 } });
  }

  updateUser(user: User): void {
    this.currentUser.set(user);
  }

  hasRole(...roles: Role[]): boolean {
    const role = this.role();
    return role !== null && roles.includes(role);
  }

  private store(response: AuthResponse): void {
    sessionStorage.setItem(TOKEN_KEY, response.accessToken);
    sessionStorage.setItem(EXPIRES_KEY, response.expiresAt);
    this.currentUser.set(response.user);
  }

  private clear(): void {
    sessionStorage.removeItem(TOKEN_KEY);
    sessionStorage.removeItem(EXPIRES_KEY);
    this.currentUser.set(null);
  }
}
