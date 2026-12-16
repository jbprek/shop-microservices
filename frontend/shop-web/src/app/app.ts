import { Component, inject } from '@angular/core';
import { MatBadgeModule } from '@angular/material/badge';
import { MatButtonModule } from '@angular/material/button';
import { MatDividerModule } from '@angular/material/divider';
import { MatIconModule } from '@angular/material/icon';
import { MatMenuModule } from '@angular/material/menu';
import { MatToolbarModule } from '@angular/material/toolbar';
import { RouterLink, RouterOutlet } from '@angular/router';

import { CartStore } from './cart/cart.store';
import { Session } from './core/session';

@Component({
  selector: 'app-root',
  imports: [
    RouterOutlet,
    RouterLink,
    MatToolbarModule,
    MatButtonModule,
    MatIconModule,
    MatBadgeModule,
    MatMenuModule,
    MatDividerModule,
  ],
  template: `
    <mat-toolbar class="toolbar">
      <a mat-button routerLink="/" class="brand"><mat-icon>storefront</mat-icon> Shop</a>
      <span class="spacer"></span>

      <a mat-icon-button routerLink="/cart" aria-label="Cart">
        <mat-icon [matBadge]="cart.count() || null" matBadgeColor="accent" matBadgeSize="small"
          >shopping_cart</mat-icon
        >
      </a>

      @if (session.authenticated()) {
        <button mat-button [matMenuTriggerFor]="account">
          <mat-icon>account_circle</mat-icon> {{ session.username() }}
        </button>
        <mat-menu #account="matMenu" xPosition="before">
          <a mat-menu-item routerLink="/orders"><mat-icon>receipt_long</mat-icon> My orders</a>
          <a mat-menu-item [href]="session.accountUrl()" target="_blank" rel="noopener">
            <mat-icon>manage_accounts</mat-icon> Account settings
          </a>
          <mat-divider />
          <button mat-menu-item (click)="session.logout()">
            <mat-icon>logout</mat-icon> Sign out
          </button>
        </mat-menu>
      } @else {
        <button mat-button (click)="session.login()">Sign in</button>
        <button mat-flat-button (click)="session.signUp()">Sign up</button>
      }
    </mat-toolbar>

    <main>
      <router-outlet />
    </main>
  `,
  styles: `
    .toolbar {
      position: sticky;
      top: 0;
      z-index: 10;
      gap: 8px;
      background: var(--mat-sys-surface-container);
      border-bottom: 1px solid var(--mat-sys-outline-variant);
    }
    .brand {
      font: var(--mat-sys-title-large);
    }
    .spacer {
      flex: 1;
    }
    main {
      max-width: 1280px;
      margin: 0 auto;
      padding: 24px 16px 48px;
    }
  `,
})
export class App {
  protected readonly session = inject(Session);
  protected readonly cart = inject(CartStore);
}
