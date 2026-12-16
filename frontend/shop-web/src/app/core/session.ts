import { computed, inject, Injectable, signal } from '@angular/core';
import { Router } from '@angular/router';
import { LoginResponse, OidcSecurityService } from 'angular-auth-oidc-client';
import { Observable, tap } from 'rxjs';

import { APP_CONFIG } from './app-config';
import { Role, rolesOf } from './roles';

const RETURN_URL = 'shop.returnUrl';

/** Who is signed in, with which roles; and signing in, up and out. */
@Injectable({ providedIn: 'root' })
export class Session {
  private readonly oidc = inject(OidcSecurityService);
  private readonly router = inject(Router);
  private readonly config = inject(APP_CONFIG);

  private readonly payload = signal<Record<string, unknown> | null>(null);

  readonly authenticated = computed(() => this.oidc.authenticated().isAuthenticated);
  readonly roles = computed(() =>
    this.authenticated() ? rolesOf(this.payload()) : new Set<Role>(),
  );
  readonly username = computed(
    () => (this.payload()?.['preferred_username'] as string | undefined) ?? '',
  );

  /** Call once at startup: completes a login redirect, then returns to the page the user came from. */
  start(): void {
    this.check().subscribe(({ isAuthenticated }) => {
      const returnUrl = sessionStorage.getItem(RETURN_URL);
      if (isAuthenticated && returnUrl) {
        sessionStorage.removeItem(RETURN_URL);
        void this.router.navigateByUrl(returnUrl);
      }
    });
  }

  /** Whether the user is signed in; reads the roles of the current token before it answers. */
  check(): Observable<LoginResponse> {
    return this.oidc
      .checkAuth()
      .pipe(
        tap(({ isAuthenticated, accessToken }) =>
          this.payload.set(isAuthenticated ? decode(accessToken) : null),
        ),
      );
  }

  hasRole(role: Role): boolean {
    return this.roles().has(role);
  }

  login(returnUrl = this.router.url): void {
    sessionStorage.setItem(RETURN_URL, returnUrl);
    this.oidc.authorize();
  }

  /** Keycloak's registration page (OpenID Connect `prompt=create`). */
  signUp(returnUrl = this.router.url): void {
    sessionStorage.setItem(RETURN_URL, returnUrl);
    this.oidc.authorize(undefined, { customParams: { prompt: 'create' } });
  }

  logout(): void {
    this.oidc.logoffAndRevokeTokens().subscribe();
  }

  /** The identity provider's self-service page: profile, password, sessions. */
  accountUrl(): string {
    return `${this.config.issuer}/account`;
  }
}

/** The claims of a JWT; the signature is checked by the API, not here. */
export function decode(token: string | undefined): Record<string, unknown> | null {
  const body = token?.split('.')[1];
  if (!body) {
    return null;
  }
  try {
    const binary = atob(body.replace(/-/g, '+').replace(/_/g, '/'));
    const bytes = Uint8Array.from(binary, (c) => c.charCodeAt(0));
    return JSON.parse(new TextDecoder().decode(bytes)) as Record<string, unknown>;
  } catch {
    return null;
  }
}
