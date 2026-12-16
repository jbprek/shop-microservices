import { CurrencyPipe, DatePipe } from '@angular/common';
import { Component, inject } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatIconModule } from '@angular/material/icon';
import { RouterLink } from '@angular/router';
import { catchError, forkJoin, map, of } from 'rxjs';

import { OrderApi } from '../core/api';
import { Order, OrderStatus } from '../core/models';
import { STATUS_HINT, STATUS_ICON, STATUS_LABEL, STATUSES } from '../orders/order-status';

/** Orders per status at a glance, and the latest orders. */
@Component({
  selector: 'app-overview-page',
  imports: [CurrencyPipe, DatePipe, RouterLink, MatButtonModule, MatCardModule, MatIconModule],
  template: `
    <div class="page-header"><h1>Overview</h1></div>

    <div class="tiles">
      @for (status of statuses; track status) {
        <a class="tile" [routerLink]="['/orders']" [queryParams]="{ status }">
          <mat-card appearance="outlined" [class]="status">
            <mat-card-content>
              <div class="tile-head">
                <mat-icon>{{ icon[status] }}</mat-icon>
                <span>{{ label[status] }}</span>
              </div>
              <div class="count">{{ counts()?.[status] ?? '–' }}</div>
              <div class="muted">{{ hint[status] }}</div>
            </mat-card-content>
          </mat-card>
        </a>
      }
    </div>

    <div class="page-header latest">
      <h2>Latest orders</h2>
      <span class="spacer"></span>
      <a mat-button routerLink="/orders"
        >All orders <mat-icon iconPositionEnd>arrow_forward</mat-icon></a
      >
    </div>
    <mat-card appearance="outlined">
      @for (order of latest(); track order.id) {
        <a class="order" [routerLink]="['/orders']" [queryParams]="{ selected: order.id }">
          <span class="status" [class]="order.status">{{ label[order.status] }}</span>
          <span class="who">{{ order.customerName ?? order.customerId }}</span>
          <span class="muted">{{ order.placedAt | date: 'short' }}</span>
          <span class="total">{{ order.total | currency: order.currency }}</span>
        </a>
      } @empty {
        <p class="empty">No orders yet.</p>
      }
    </mat-card>
  `,
  styles: `
    .tiles {
      display: grid;
      grid-template-columns: repeat(auto-fill, minmax(190px, 1fr));
      gap: 16px;
    }
    .tile {
      text-decoration: none;
      color: inherit;
      mat-card {
        height: 100%;
        transition: box-shadow 0.15s;
      }
      &:hover mat-card {
        box-shadow: var(--mat-sys-level2);
      }
    }
    .tile-head {
      display: flex;
      align-items: center;
      gap: 8px;
      font: var(--mat-sys-title-small);
    }
    .count {
      font: var(--mat-sys-display-small);
      margin: 8px 0;
    }
    .CONFIRMED .tile-head mat-icon {
      color: #1565c0;
    }
    .COMPLETED .tile-head mat-icon {
      color: #2e7d32;
    }
    .REJECTED .tile-head mat-icon,
    .CANCELLED .tile-head mat-icon {
      color: var(--mat-sys-error);
    }
    .latest {
      margin-top: 32px;
      h2 {
        margin: 0;
      }
    }
    .order {
      display: grid;
      grid-template-columns: 120px 1fr 160px 110px;
      align-items: center;
      gap: 12px;
      padding: 10px 16px;
      text-decoration: none;
      color: inherit;
      border-bottom: 1px solid var(--mat-sys-outline-variant);
      &:last-child {
        border-bottom: none;
      }
      &:hover {
        background: var(--mat-sys-surface-container-low);
      }
    }
    .total {
      text-align: right;
    }
  `,
})
export class OverviewPage {
  private readonly orders = inject(OrderApi);

  protected readonly statuses = STATUSES;
  protected readonly label = STATUS_LABEL;
  protected readonly hint = STATUS_HINT;
  protected readonly icon = STATUS_ICON;

  protected readonly counts = toSignal(
    forkJoin(
      Object.fromEntries(STATUSES.map((status) => [status, this.orders.count(status)])) as Record<
        OrderStatus,
        ReturnType<OrderApi['count']>
      >,
    ).pipe(catchError(() => of(null))),
  );

  protected readonly latest = toSignal(
    this.orders.search({ size: 8 }).pipe(
      map((page) => page.content),
      catchError(() => of([] as Order[])),
    ),
    { initialValue: [] as Order[] },
  );
}
