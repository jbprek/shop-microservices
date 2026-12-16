import { CurrencyPipe, DatePipe } from '@angular/common';
import { Component, inject, input, output, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { MatDividerModule } from '@angular/material/divider';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { filter, switchMap } from 'rxjs';

import { OrderApi } from '../core/api';
import { Order } from '../core/models';
import { ConfirmData, ConfirmDialog } from '../shell/confirm-dialog';
import { STATUS_HINT, STATUS_LABEL } from './order-status';

/** One order with its lines, and what a manager can do with it. Emits the order after each change. */
@Component({
  selector: 'app-order-detail',
  imports: [
    CurrencyPipe,
    DatePipe,
    FormsModule,
    MatButtonModule,
    MatDividerModule,
    MatFormFieldModule,
    MatIconModule,
    MatInputModule,
  ],
  template: `
    @let o = order();
    <div class="head">
      <div>
        <h2>Order {{ o.id.slice(0, 8) }}</h2>
        <div class="muted mono">{{ o.id }}</div>
      </div>
      <button mat-icon-button aria-label="Close" (click)="closed.emit()">
        <mat-icon>close</mat-icon>
      </button>
    </div>

    <div class="status-line">
      <span class="status" [class]="o.status">{{ label[o.status] }}</span>
      <span class="muted">{{ hint[o.status] }}</span>
    </div>

    <dl>
      <dt>Customer</dt>
      <dd>
        {{ o.customerName ?? '(name not recorded)' }}
        <div class="muted mono">{{ o.customerId }}</div>
      </dd>
      <dt>Placed</dt>
      <dd>{{ o.placedAt | date: 'medium' }}</dd>
      @if (o.closedAt) {
        <dt>Closed</dt>
        <dd>{{ o.closedAt | date: 'medium' }}</dd>
      }
      @if (o.closingReason) {
        <dt>Reason</dt>
        <dd>{{ o.closingReason }}</dd>
      }
    </dl>

    <mat-divider />
    <table class="lines">
      @for (line of o.lines; track line.productId) {
        <tr>
          <td>
            {{ line.productName }}
            <div class="muted">
              {{ line.quantity }} × {{ line.unitPrice | currency: o.currency }}
            </div>
          </td>
          <td class="number">{{ line.lineTotal | currency: o.currency }}</td>
        </tr>
      }
      <tr class="sum">
        <td>Total</td>
        <td class="number">{{ o.total | currency: o.currency }}</td>
      </tr>
    </table>

    @if (o.status === 'CONFIRMED' || o.status === 'PLACED') {
      <mat-divider />
      <div class="actions">
        @if (o.status === 'CONFIRMED') {
          <button mat-flat-button [disabled]="busy()" (click)="complete(o)">
            <mat-icon>done_all</mat-icon> Mark as completed
          </button>
        }
        @if (!cancelling()) {
          <button mat-stroked-button [disabled]="busy()" (click)="cancelling.set(true)">
            <mat-icon>cancel</mat-icon> Cancel order
          </button>
        } @else {
          <mat-form-field appearance="outline" subscriptSizing="dynamic">
            <mat-label>Reason for the customer</mat-label>
            <input matInput [(ngModel)]="reason" maxlength="200" />
          </mat-form-field>
          <div class="row">
            <button mat-button (click)="cancelling.set(false)">Back</button>
            <button
              mat-flat-button
              class="danger"
              [disabled]="busy() || !reason().trim()"
              (click)="cancel(o)"
            >
              Cancel order
            </button>
          </div>
        }
      </div>
    }
  `,
  styles: `
    :host {
      display: block;
      padding: 16px 20px;
    }
    .head {
      display: flex;
      justify-content: space-between;
      align-items: start;
      h2 {
        margin: 0;
      }
    }
    .mono {
      font-family: monospace;
    }
    .status-line {
      display: flex;
      align-items: center;
      gap: 12px;
      margin: 16px 0;
    }
    dl {
      display: grid;
      grid-template-columns: 90px 1fr;
      gap: 8px 12px;
      margin: 0 0 16px;
      dt {
        color: var(--mat-sys-on-surface-variant);
      }
      dd {
        margin: 0;
      }
    }
    .lines {
      width: 100%;
      margin: 8px 0;
      border-collapse: collapse;
      td {
        padding: 8px 0;
        vertical-align: top;
      }
      .sum td {
        font: var(--mat-sys-title-medium);
        border-top: 1px solid var(--mat-sys-outline-variant);
      }
    }
    .number {
      text-align: right;
    }
    .actions {
      display: flex;
      flex-direction: column;
      gap: 12px;
      margin-top: 16px;
    }
    .row {
      display: flex;
      justify-content: flex-end;
      gap: 8px;
    }
    .danger {
      --mat-button-filled-container-color: var(--mat-sys-error);
      --mat-button-filled-label-text-color: var(--mat-sys-on-error);
    }
  `,
})
export class OrderDetail {
  private readonly api = inject(OrderApi);
  private readonly dialog = inject(MatDialog);

  readonly order = input.required<Order>();
  readonly changed = output<Order>();
  readonly closed = output<void>();

  protected readonly label = STATUS_LABEL;
  protected readonly hint = STATUS_HINT;
  protected readonly busy = signal(false);
  protected readonly cancelling = signal(false);
  protected readonly reason = signal('');

  protected complete(order: Order): void {
    const data: ConfirmData = {
      title: 'Complete order?',
      message: 'Confirms that the order has been delivered to the customer. This cannot be undone.',
      confirm: 'Complete',
    };
    this.dialog
      .open(ConfirmDialog, { data })
      .afterClosed()
      .pipe(
        filter(Boolean),
        switchMap(() => {
          this.busy.set(true);
          return this.api.complete(order.id);
        }),
      )
      .subscribe({ next: (done) => this.done(done), error: () => this.busy.set(false) });
  }

  protected cancel(order: Order): void {
    this.busy.set(true);
    this.api.cancel(order.id, this.reason().trim()).subscribe({
      next: (cancelled) => this.done(cancelled),
      error: () => this.busy.set(false),
    });
  }

  private done(order: Order): void {
    this.busy.set(false);
    this.cancelling.set(false);
    this.reason.set('');
    this.changed.emit(order);
  }
}
