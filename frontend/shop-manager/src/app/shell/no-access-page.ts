import { Component, inject } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';

import { Session } from '../core/session';

@Component({
  selector: 'app-no-access-page',
  imports: [MatButtonModule, MatIconModule],
  template: `
    <section class="empty">
      <mat-icon>lock</mat-icon>
      <h1>No access</h1>
      <p>
        You are signed in as <strong>{{ session.username() }}</strong>, but this app is for staff
        with the <strong>manager</strong> role.
      </p>
      <button mat-flat-button (click)="session.logout()">Sign in as someone else</button>
    </section>
  `,
})
export class NoAccessPage {
  protected readonly session = inject(Session);
}
