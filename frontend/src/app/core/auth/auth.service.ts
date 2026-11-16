import { HttpClient, HttpErrorResponse, HttpHeaders, HttpParams } from '@angular/common/http';
import { computed, inject, Injectable, signal } from '@angular/core';
import { Router } from '@angular/router';
import {
  catchError,
  finalize,
  map,
  Observable,
  of,
  shareReplay,
  switchMap,
  tap,
  throwError,
} from 'rxjs';

import { API_ENDPOINTS } from '@/core/config/api-endpoints';
import { AppConfigService } from '@/core/config/app-config.service';
import { AuthResponse, LoginPayload, RegisterPayload } from '@/core/models/auth.model';
import { User } from '@/core/models/user.model';

const SESSION_STORAGE_KEY = 'kobapay.session';
const SPRING_ROLE_PREFIX = 'ROLE_';
/** The access token is renewed when it expires in less than this delay (leaves time for requests in flight). */
const TOKEN_REFRESH_MARGIN_MS = 10_000;

/** Token response of the Keycloak token endpoint (snake_case, as defined by OAuth 2.0). */
interface KeycloakTokenResponse {
  access_token: unknown;
  refresh_token: unknown;
  token_type: unknown;
  expires_in: unknown;
}

/** Session credentials, without the user profile (Keycloak does not return it). */
type SessionTokens = Omit<AuthResponse, 'user'>;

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

/** Converts a Keycloak token response to session credentials, and rejects a malformed answer. */
function toSessionTokens(response: KeycloakTokenResponse): SessionTokens {
  if (
    response === null ||
    typeof response !== 'object' ||
    typeof response.access_token !== 'string' ||
    typeof response.refresh_token !== 'string' ||
    typeof response.token_type !== 'string' ||
    typeof response.expires_in !== 'number' ||
    !(response.expires_in > 0)
  ) {
    throw new Error('Keycloak returned an invalid token response.');
  }
  return {
    accessToken: response.access_token,
    refreshToken: response.refresh_token,
    tokenType: response.token_type,
    expiresIn: response.expires_in,
    expiresAt: Date.now() + response.expires_in * 1000,
  };
}

/** Holds the authenticated session and exposes it as signals. */
@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);
  private readonly appConfig = inject(AppConfigService);

  private readonly session = signal<AuthResponse | null>(this.restoreSession());
  /** The refresh request in progress, shared so that parallel API calls never refresh twice. */
  private refreshInFlight$: Observable<string> | null = null;

  readonly currentUser = computed<User | null>(() => this.session()?.user ?? null);
  readonly accessToken = computed<string | null>(() => this.session()?.accessToken ?? null);
  readonly isAuthenticated = computed(() => this.session() !== null);
  readonly isAdmin = computed(() => hasAdminRole(this.session()?.user));

  /**
   * Authenticates the user with Keycloak (password grant), then loads the profile.
   * @param shouldRemember keep the session after the browser is closed (localStorage) or not (sessionStorage).
   */
  login(payload: LoginPayload, shouldRemember: boolean): Observable<AuthResponse> {
    // Previous call, through User Wallet Service:
    // return this.http
    //   .post<AuthResponse>(API_ENDPOINTS.auth.login, payload)
    //   .pipe(tap((response) => this.startSession(response, shouldRemember)));
    const passwordGrant = new HttpParams()
      .set('grant_type', 'password')
      .set('username', payload.identifier)
      .set('password', payload.password);

    return this.requestTokens(API_ENDPOINTS.auth.login, passwordGrant).pipe(
      // Keycloak only returns tokens: the profile (role, wallet...) comes from the API.
      switchMap((tokens) =>
        this.http
          .get<User>(API_ENDPOINTS.auth.me, {
            headers: new HttpHeaders({ Authorization: `Bearer ${tokens.accessToken}` }),
          })
          .pipe(map((user): AuthResponse => ({ ...tokens, user }))),
      ),
      tap((response) => this.startSession(response, shouldRemember)),
    );
  }

  /** Creates a client account and signs the new user in. */
  register(payload: RegisterPayload): Observable<AuthResponse> {
    return this.http
      .post<AuthResponse>(API_ENDPOINTS.auth.register, payload)
      .pipe(tap((response) => this.startSession(response, false)));
  }

  /** Ends the session on the client side. */
  logout(): void {
    this.clearSession();
    void this.router.navigate(['/login']);
  }

  /**
   * Returns an access token that is still valid for at least the refresh margin:
   * the current one, or a new one obtained with the refresh token.
   * Emits `null` when nobody is signed in.
   */
  getValidAccessToken(): Observable<string | null> {
    const session = this.session();
    if (!session) return of(null);

    const expiresAt = session.expiresAt ?? 0;
    return expiresAt > Date.now() + TOKEN_REFRESH_MARGIN_MS
      ? of(session.accessToken)
      : this.refreshAccessToken();
  }

  /**
   * Exchanges the refresh token for a new access token and a new refresh token (Keycloak rotates it),
   * and stores both. The user is signed out only if Keycloak rejects the refresh token.
   */
  refreshAccessToken(): Observable<string> {
    if (this.refreshInFlight$) return this.refreshInFlight$;

    const session = this.session();
    if (!session) return throwError(() => new Error('Cannot refresh without an active session.'));

    const refreshGrant = new HttpParams()
      .set('grant_type', 'refresh_token')
      .set('refresh_token', session.refreshToken);

    const refreshRequest$ = this.requestTokens(API_ENDPOINTS.auth.refresh, refreshGrant).pipe(
      map((tokens): AuthResponse => ({ ...tokens, user: session.user })),
      tap((renewedSession) => this.updateStoredSession(renewedSession)),
      map((renewedSession) => renewedSession.accessToken),
      catchError((error: unknown) => {
        // 400 / 401: the refresh token is expired or revoked, signing in again is the only way out.
        // Anything else (network, server down) is temporary: the session is kept.
        if (error instanceof HttpErrorResponse && (error.status === 400 || error.status === 401)) {
          this.logout();
        }
        return throwError(() => error);
      }),
      finalize(() => {
        this.refreshInFlight$ = null;
      }),
      shareReplay({ bufferSize: 1, refCount: false }),
    );
    this.refreshInFlight$ = refreshRequest$;
    return refreshRequest$;
  }

  /** Default landing route of the signed-in user, depending on the role. */
  homeRoute(): string {
    return this.isAdmin() ? '/admin' : '/wallet';
  }

  private startSession(response: AuthResponse, shouldRemember: boolean): void {
    const session = this.withExpiry(response);
    this.session.set(session);
    const targetStorage = shouldRemember ? localStorage : sessionStorage;
    targetStorage.setItem(SESSION_STORAGE_KEY, JSON.stringify(session));
  }

  /** Replaces the tokens of the current session, in the storage that already holds it. */
  private updateStoredSession(response: AuthResponse): void {
    const session = this.withExpiry(response);
    this.session.set(session);
    const targetStorage = localStorage.getItem(SESSION_STORAGE_KEY) ? localStorage : sessionStorage;
    targetStorage.setItem(SESSION_STORAGE_KEY, JSON.stringify(session));
  }

  /** Adds the expiry moment when the response only carries a lifetime (e.g. the register response). */
  private withExpiry(response: AuthResponse): AuthResponse {
    return { ...response, expiresAt: response.expiresAt ?? Date.now() + response.expiresIn * 1000 };
  }

  private clearSession(): void {
    this.session.set(null);
    localStorage.removeItem(SESSION_STORAGE_KEY);
    sessionStorage.removeItem(SESSION_STORAGE_KEY);
  }

  /** Posts a grant to the Keycloak token endpoint exposed by the gateway. */
  private requestTokens(endpoint: string, grant: HttpParams): Observable<SessionTokens> {
    return this.http
      .post<KeycloakTokenResponse>(`${this.appConfig.gatewayUrl}${endpoint}`, grant)
      .pipe(map(toSessionTokens));
  }

  private restoreSession(): AuthResponse | null {
    const storedSession =
      localStorage.getItem(SESSION_STORAGE_KEY) ?? sessionStorage.getItem(SESSION_STORAGE_KEY);
    if (!storedSession) return null;
    try {
      const restoredSession = JSON.parse(storedSession) as AuthResponse;
      // A session saved without expiry is treated as expired: its token is refreshed on first use.
      return { ...restoredSession, expiresAt: restoredSession.expiresAt ?? 0 };
    } catch {
      return null; // corrupted storage: behave as signed out
    }
  }
}
