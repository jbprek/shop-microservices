import { Component, inject } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { RouterLink } from '@angular/router';

import { Session } from '../core/session';

@Component({
  selector: 'app-no-access-page',
  imports: [MatButtonModule, MatIconModule, RouterLink],
  template: `
    <section class="empty">
      <mat-icon>lock</mat-icon>
      <h1>No access</h1>
      <p>
        You are signed in as <strong>{{ session.username() }}</strong>, but this page is for
        customer accounts.
      </p>
      <div class="actions">
        <a mat-button routerLink="/">Back to the shop</a>
        <button mat-flat-button (click)="session.logout()">Sign in as someone else</button>
      </div>
    </section>
  `,
})
export class NoAccessPage {
  protected readonly session = inject(Session);
}
