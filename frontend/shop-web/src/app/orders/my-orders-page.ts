import { CurrencyPipe, DatePipe, SlicePipe } from '@angular/common';
import { Component, inject } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatTableModule } from '@angular/material/table';
import { Router, RouterLink } from '@angular/router';
import { catchError, of } from 'rxjs';

import { OrderApi } from '../core/api';
import { Order } from '../core/models';
import { STATUS_LABEL } from './order-status';

@Component({
  selector: 'app-my-orders-page',
  imports: [
    CurrencyPipe,
    DatePipe,
    SlicePipe,
    RouterLink,
    MatButtonModule,
    MatIconModule,
    MatProgressSpinnerModule,
    MatTableModule,
  ],
  template: `
    <h1>My orders</h1>
    @let list = orders();
    @if (list === undefined) {
      <div class="spinner-box"><mat-spinner diameter="48" /></div>
    } @else if (list.length === 0) {
      <section class="empty">
        <mat-icon>receipt_long</mat-icon>
        <p>You have not ordered anything yet.</p>
        <a mat-flat-button routerLink="/">Start shopping</a>
      </section>
    } @else {
      <table mat-table [dataSource]="list" class="mat-elevation-z0">
        <ng-container matColumnDef="placedAt">
          <th mat-header-cell *matHeaderCellDef>Date</th>
          <td mat-cell *matCellDef="let o">{{ o.placedAt | date: 'medium' }}</td>
        </ng-container>
        <ng-container matColumnDef="id">
          <th mat-header-cell *matHeaderCellDef>Order</th>
          <td mat-cell *matCellDef="let o" class="mono">{{ o.id | slice: 0 : 8 }}</td>
        </ng-container>
        <ng-container matColumnDef="items">
          <th mat-header-cell *matHeaderCellDef>Items</th>
          <td mat-cell *matCellDef="let o">{{ itemsOf(o) }}</td>
        </ng-container>
        <ng-container matColumnDef="total">
          <th mat-header-cell *matHeaderCellDef class="right">Total</th>
          <td mat-cell *matCellDef="let o" class="right">{{ o.total | currency: o.currency }}</td>
        </ng-container>
        <ng-container matColumnDef="status">
          <th mat-header-cell *matHeaderCellDef>Status</th>
          <td mat-cell *matCellDef="let o">
            <span class="status" [class]="o.status">{{ labelOf(o) }}</span>
          </td>
        </ng-container>
        <tr mat-header-row *matHeaderRowDef="columns"></tr>
        <tr mat-row *matRowDef="let o; columns: columns" class="row" (click)="open(o)"></tr>
      </table>
    }
  `,
  styles: `
    .row {
      cursor: pointer;
      &:hover {
        background: var(--mat-sys-surface-container-low);
      }
    }
    .right {
      text-align: right;
    }
    .mono {
      font-family: monospace;
    }
  `,
})
export class MyOrdersPage {
  private readonly router = inject(Router);

  protected readonly columns = ['placedAt', 'id', 'items', 'total', 'status'];
  protected readonly orders = toSignal<Order[] | undefined>(
    inject(OrderApi)
      .mine()
      .pipe(catchError(() => of([]))),
  );

  protected labelOf(order: Order): string {
    return STATUS_LABEL[order.status];
  }

  protected itemsOf(order: Order): string {
    const names = order.lines.map((line) => `${line.quantity} × ${line.productName}`);
    return names.length > 2
      ? `${names.slice(0, 2).join(', ')} +${names.length - 2} more`
      : names.join(', ');
  }

  protected open(order: Order): void {
    void this.router.navigate(['/orders', order.id]);
  }
}
