import { HttpClient } from '@angular/common/http';
import { computed, inject, Injectable, signal } from '@angular/core';
import { Router } from '@angular/router';
import { Observable, tap } from 'rxjs';

import { API_ENDPOINTS } from '@/core/config/api-endpoints';
import { AuthResponse, LoginPayload, RegisterPayload } from '@/core/models/auth.model';
import { User } from '@/core/models/user.model';

const SESSION_STORAGE_KEY = 'kobapay.session';
const SPRING_ROLE_PREFIX = 'ROLE_';

/** Normalizes a backend role name: "ROLE_ADMIN", "admin" and "ADMIN" all become "ADMIN". */
function normalizeRoleName(rawRole: unknown): string {
  return typeof rawRole === 'string'
    ? rawRole.trim().toUpperCase().replace(SPRING_ROLE_PREFIX, '')
    : '';
}

/** Reads the admin flag from either a `role` string or a `roles` array. */
function hasAdminRole(user: (User & { roles?: unknown }) | null | undefined): boolean {
  if (!user) return false;
  const rawRoles = [user.role, ...(Array.isArray(user.roles) ? user.roles : [])];
  return rawRoles.some((rawRole) => normalizeRoleName(rawRole) === 'ADMIN');
}

/** Holds the authenticated session and exposes it as signals. */
@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);

  private readonly session = signal<AuthResponse | null>(this.restoreSession());

  readonly currentUser = computed<User | null>(() => this.session()?.user ?? null);
  readonly accessToken = computed<string | null>(() => this.session()?.accessToken ?? null);
  readonly isAuthenticated = computed(() => this.session() !== null);
  readonly isAdmin = computed(() => hasAdminRole(this.session()?.user));

  /**
   * Authenticates the user.
   * @param shouldRemember keep the session after the browser is closed (localStorage) or not (sessionStorage).
   */
  login(payload: LoginPayload, shouldRemember: boolean): Observable<AuthResponse> {
    return this.http
      .post<AuthResponse>(API_ENDPOINTS.auth.login, payload)
      .pipe(tap((response) => this.startSession(response, shouldRemember)));
  }

  /** Creates a client account and signs the new user in. */
  register(payload: RegisterPayload): Observable<AuthResponse> {
    return this.http
      .post<AuthResponse>(API_ENDPOINTS.auth.register, payload)
      .pipe(tap((response) => this.startSession(response, false)));
  }

  logout(): void {
    this.session.set(null);
    localStorage.removeItem(SESSION_STORAGE_KEY);
    sessionStorage.removeItem(SESSION_STORAGE_KEY);
    void this.router.navigate(['/login']);
  }

  /** Default landing route of the signed-in user, depending on the role. */
  homeRoute(): string {
    return this.isAdmin() ? '/admin' : '/wallet';
  }

  private startSession(response: AuthResponse, shouldRemember: boolean): void {
    this.session.set(response);
    const targetStorage = shouldRemember ? localStorage : sessionStorage;
    targetStorage.setItem(SESSION_STORAGE_KEY, JSON.stringify(response));
  }

  private restoreSession(): AuthResponse | null {
    const storedSession =
      localStorage.getItem(SESSION_STORAGE_KEY) ?? sessionStorage.getItem(SESSION_STORAGE_KEY);
    if (!storedSession) return null;
    try {
      return JSON.parse(storedSession) as AuthResponse;
    } catch {
      return null; // corrupted storage: behave as signed out
    }
  }
}
