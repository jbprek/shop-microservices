import { CurrencyPipe, DatePipe } from '@angular/common';
import { Component, DestroyRef, effect, inject, input, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { RouterLink } from '@angular/router';
import { Subscription, takeWhile, timer, switchMap } from 'rxjs';

import { OrderApi } from '../core/api';
import { Order } from '../core/models';
import { CANCELLABLE, STATUS_LABEL } from './order-status';

const POLL_MS = 1500;
const POLL_MAX = 40;

/**
 * One of the customer's orders. A new order is PLACED until inventory has tried to reserve the stock; the page asks
 * again every 1.5 s until it is confirmed or rejected.
 */
@Component({
  selector: 'app-order-page',
  imports: [
    CurrencyPipe,
    DatePipe,
    FormsModule,
    RouterLink,
    MatButtonModule,
    MatCardModule,
    MatFormFieldModule,
    MatIconModule,
    MatInputModule,
    MatProgressBarModule,
    MatProgressSpinnerModule,
  ],
  template: `
    <a mat-button routerLink="/orders"><mat-icon>arrow_back</mat-icon> My orders</a>
    @let o = order();
    @if (o === undefined) {
      <div class="spinner-box"><mat-spinner diameter="48" /></div>
    } @else if (o === null) {
      <section class="empty">
        <mat-icon>search_off</mat-icon>
        <p>This order does not exist.</p>
      </section>
    } @else {
      @if (placed() && o.status !== 'REJECTED') {
        <div class="banner success">
          <mat-icon>check_circle</mat-icon> Thank you! Your order has been placed.
        </div>
      }
      <div class="header">
        <h1>Order {{ o.id.slice(0, 8) }}</h1>
        <span class="status" [class]="o.status">{{ label[o.status] }}</span>
      </div>
      @if (o.status === 'PLACED') {
        <mat-progress-bar mode="indeterminate" />
      }
      @if (o.closingReason) {
        <div class="banner" [class.error]="o.status === 'REJECTED'">
          <mat-icon>info</mat-icon> {{ o.closingReason }}
        </div>
      }

      <mat-card appearance="outlined">
        <mat-card-content>
          <table class="lines">
            <thead>
              <tr>
                <th>Product</th>
                <th class="right">Quantity</th>
                <th class="right">Price</th>
                <th class="right">Amount</th>
              </tr>
            </thead>
            <tbody>
              @for (line of o.lines; track line.productId) {
                <tr>
                  <td>
                    <a [routerLink]="['/products', line.productId]">{{ line.productName }}</a>
                  </td>
                  <td class="right">{{ line.quantity }}</td>
                  <td class="right">{{ line.unitPrice | currency: o.currency }}</td>
                  <td class="right">{{ line.lineTotal | currency: o.currency }}</td>
                </tr>
              }
            </tbody>
            <tfoot>
              <tr>
                <td colspan="3">Total</td>
                <td class="right">{{ o.total | currency: o.currency }}</td>
              </tr>
            </tfoot>
          </table>
          <p class="meta">
            Placed {{ o.placedAt | date: 'medium' }}
            @if (o.closedAt) {
              · closed {{ o.closedAt | date: 'medium' }}
            }
          </p>
        </mat-card-content>
      </mat-card>

      @if (cancellable(o)) {
        <mat-card appearance="outlined" class="cancel">
          <mat-card-content>
            @if (!confirmingCancel()) {
              <button mat-stroked-button (click)="confirmingCancel.set(true)">
                <mat-icon>cancel</mat-icon> Cancel order
              </button>
            } @else {
              <mat-form-field appearance="outline" class="reason">
                <mat-label>Why are you cancelling? (optional)</mat-label>
                <input matInput [(ngModel)]="reason" maxlength="200" />
              </mat-form-field>
              <div class="actions">
                <button mat-button (click)="confirmingCancel.set(false)">Keep the order</button>
                <button mat-flat-button class="danger" [disabled]="busy()" (click)="cancel(o)">
                  Cancel order
                </button>
              </div>
            }
          </mat-card-content>
        </mat-card>
      }
    }
  `,
  styles: `
    .header {
      display: flex;
      align-items: center;
      gap: 16px;
      margin-top: 8px;
      h1 {
        margin: 0;
      }
    }
    .banner {
      display: flex;
      align-items: center;
      gap: 8px;
      padding: 12px 16px;
      margin: 16px 0;
      border-radius: 12px;
      background: var(--mat-sys-surface-container-high);
      &.success {
        background: #d1e7dd;
        color: #0f5132;
      }
      &.error {
        background: #f8d7da;
        color: #842029;
      }
    }
    mat-card {
      margin-top: 16px;
    }
    .lines {
      width: 100%;
      border-collapse: collapse;
      th,
      td {
        padding: 8px;
        border-bottom: 1px solid var(--mat-sys-outline-variant);
        text-align: left;
      }
      tfoot td {
        font: var(--mat-sys-title-medium);
        border-bottom: none;
      }
    }
    .right {
      text-align: right !important;
    }
    .meta {
      color: var(--mat-sys-on-surface-variant);
      margin-top: 12px;
    }
    .reason {
      width: 100%;
    }
    .actions {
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
export class OrderPage {
  private readonly api = inject(OrderApi);

  /** From the route: `orders/:id`, and `?placed=true` right after checkout. */
  readonly id = input.required<string>();
  readonly placedParam = input<string | undefined>(undefined, { alias: 'placed' });

  protected readonly label = STATUS_LABEL;
  /** `undefined` while loading, `null` if not found. */
  protected readonly order = signal<Order | null | undefined>(undefined);
  protected readonly placed = () => this.placedParam() === 'true';
  protected readonly confirmingCancel = signal(false);
  protected readonly busy = signal(false);
  protected readonly reason = signal('');

  private polling?: Subscription;

  constructor() {
    effect(() => this.load(this.id()));
    inject(DestroyRef).onDestroy(() => this.polling?.unsubscribe());
  }

  protected cancellable(order: Order): boolean {
    return CANCELLABLE.has(order.status);
  }

  protected cancel(order: Order): void {
    this.busy.set(true);
    this.api.cancel(order.id, this.reason().trim() || null).subscribe({
      next: (cancelled) => {
        this.order.set(cancelled);
        this.confirmingCancel.set(false);
        this.busy.set(false);
      },
      error: () => this.busy.set(false),
    });
  }

  /** Loads the order, then asks again while it is PLACED (at most {@link POLL_MAX} times). */
  private load(id: string): void {
    this.polling?.unsubscribe();
    this.order.set(undefined);
    this.polling = timer(0, POLL_MS)
      .pipe(
        switchMap(() => this.api.get(id, true)),
        takeWhile((order, attempt) => order.status === 'PLACED' && attempt < POLL_MAX, true),
      )
      .subscribe({
        next: (order) => this.order.set(order),
        error: () => this.order.set(null),
      });
  }
}
