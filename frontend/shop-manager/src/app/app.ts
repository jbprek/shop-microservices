import { Component, inject } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatListModule } from '@angular/material/list';
import { MatMenuModule } from '@angular/material/menu';
import { MatSidenavModule } from '@angular/material/sidenav';
import { MatToolbarModule } from '@angular/material/toolbar';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';

import { Session } from './core/session';

/** Staff layout: toolbar with the signed-in manager, navigation on the left. */
@Component({
  selector: 'app-root',
  imports: [
    RouterOutlet,
    RouterLink,
    RouterLinkActive,
    MatToolbarModule,
    MatSidenavModule,
    MatListModule,
    MatIconModule,
    MatButtonModule,
    MatMenuModule,
  ],
  template: `
    <mat-toolbar class="toolbar">
      <span class="brand"><mat-icon>insights</mat-icon> Shop · Manager</span>
      <span class="spacer"></span>
      @if (session.authenticated()) {
        <button mat-button [matMenuTriggerFor]="account">
          <mat-icon>badge</mat-icon> {{ session.username() }}
        </button>
        <mat-menu #account="matMenu" xPosition="before">
          <a mat-menu-item [href]="session.accountUrl()" target="_blank" rel="noopener">
            <mat-icon>manage_accounts</mat-icon> Account settings
          </a>
          <button mat-menu-item (click)="session.logout()">
            <mat-icon>logout</mat-icon> Sign out
          </button>
        </mat-menu>
      }
    </mat-toolbar>

    <mat-sidenav-container class="container">
      <mat-sidenav mode="side" opened class="nav">
        @if (session.hasRole('manager')) {
          <mat-nav-list>
            <a
              mat-list-item
              routerLink="/overview"
              routerLinkActive
              #v="routerLinkActive"
              [activated]="v.isActive"
            >
              <mat-icon matListItemIcon>dashboard</mat-icon> Overview
            </a>
            <a
              mat-list-item
              routerLink="/orders"
              routerLinkActive
              #o="routerLinkActive"
              [activated]="o.isActive"
            >
              <mat-icon matListItemIcon>receipt_long</mat-icon> Orders
            </a>
            <div mat-subheader>Catalog</div>
            <a
              mat-list-item
              routerLink="/products"
              routerLinkActive
              #p="routerLinkActive"
              [activated]="p.isActive"
            >
              <mat-icon matListItemIcon>sell</mat-icon> Products
            </a>
            <a
              mat-list-item
              routerLink="/categories"
              routerLinkActive
              #c="routerLinkActive"
              [activated]="c.isActive"
            >
              <mat-icon matListItemIcon>account_tree</mat-icon> Categories
            </a>
            <a
              mat-list-item
              routerLink="/stock"
              routerLinkActive
              #s="routerLinkActive"
              [activated]="s.isActive"
            >
              <mat-icon matListItemIcon>warehouse</mat-icon> Stock
            </a>
          </mat-nav-list>
        }
      </mat-sidenav>
      <mat-sidenav-content class="content">
        <router-outlet />
      </mat-sidenav-content>
    </mat-sidenav-container>
  `,
  styles: `
    :host {
      display: flex;
      flex-direction: column;
      height: 100%;
    }
    .toolbar {
      gap: 8px;
      background: var(--mat-sys-surface-container);
      border-bottom: 1px solid var(--mat-sys-outline-variant);
    }
    .brand {
      display: flex;
      align-items: center;
      gap: 8px;
      font: var(--mat-sys-title-large);
    }
    .spacer {
      flex: 1;
    }
    .container {
      flex: 1;
    }
    .nav {
      width: 220px;
      border-right: 1px solid var(--mat-sys-outline-variant);
    }
    .content {
      padding: 24px;
    }
  `,
})
export class App {
  protected readonly session = inject(Session);
}
