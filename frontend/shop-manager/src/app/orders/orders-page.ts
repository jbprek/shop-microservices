import { CurrencyPipe, DatePipe } from '@angular/common';
import { Component, computed, DestroyRef, inject, signal } from '@angular/core';
import { takeUntilDestroyed, toSignal } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatPaginatorModule, PageEvent } from '@angular/material/paginator';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatSelectModule } from '@angular/material/select';
import { MatSidenavModule } from '@angular/material/sidenav';
import { MatTableModule } from '@angular/material/table';
import { ActivatedRoute, ParamMap, Router } from '@angular/router';
import {
  catchError,
  debounceTime,
  distinctUntilChanged,
  map,
  of,
  startWith,
  Subject,
  switchMap,
} from 'rxjs';

import { OrderApi, OrderQuery } from '../core/api';
import { Order, OrderStatus, Page } from '../core/models';
import { OrderDetail } from './order-detail';
import { STATUS_LABEL, STATUSES } from './order-status';

const PAGE_SIZES = [20, 50, 100];

/** Reads the search from the URL, so filters survive a reload and can be linked to. */
export function queryOf(params: ParamMap): OrderQuery {
  const status = params.get('status');
  return {
    status: STATUSES.includes(status as OrderStatus) ? (status as OrderStatus) : null,
    customer: params.get('customer'),
    page: Math.max(0, Number(params.get('page')) || 0),
    size: PAGE_SIZES.includes(Number(params.get('size')))
      ? Number(params.get('size'))
      : PAGE_SIZES[0],
  };
}

/** All customers' orders, newest first, with filters and a detail panel. */
@Component({
  selector: 'app-orders-page',
  imports: [
    CurrencyPipe,
    DatePipe,
    FormsModule,
    MatButtonModule,
    MatFormFieldModule,
    MatIconModule,
    MatInputModule,
    MatPaginatorModule,
    MatProgressBarModule,
    MatSelectModule,
    MatSidenavModule,
    MatTableModule,
    OrderDetail,
  ],
  template: `
    <mat-drawer-container class="container" autosize>
      <mat-drawer
        #drawer
        mode="side"
        position="end"
        class="detail"
        [opened]="!!selected()"
        (closedStart)="select(null)"
      >
        @if (selected(); as order) {
          <app-order-detail [order]="order" (changed)="changed($event)" (closed)="select(null)" />
        }
      </mat-drawer>

      <div class="page-header">
        <h1>Orders</h1>
        <span class="spacer"></span>
        <button mat-stroked-button (click)="refresh.next()">
          <mat-icon>refresh</mat-icon> Refresh
        </button>
      </div>

      <div class="filters">
        <mat-form-field appearance="outline" subscriptSizing="dynamic">
          <mat-label>Status</mat-label>
          <mat-select
            [ngModel]="query().status"
            (ngModelChange)="navigate({ status: $event, page: null })"
          >
            <mat-option [value]="null">Any status</mat-option>
            @for (status of statuses; track status) {
              <mat-option [value]="status">{{ label[status] }}</mat-option>
            }
          </mat-select>
        </mat-form-field>
        <mat-form-field appearance="outline" subscriptSizing="dynamic">
          <mat-label>Customer</mat-label>
          <mat-icon matPrefix>search</mat-icon>
          <input
            matInput
            [ngModel]="query().customer ?? ''"
            (ngModelChange)="customerInput.next($event)"
            placeholder="Part of the name"
          />
        </mat-form-field>
      </div>

      @let result = page();
      @if (result === undefined) {
        <mat-progress-bar mode="indeterminate" />
      }
      @if (result) {
        <table mat-table [dataSource]="result.content" class="full">
          <ng-container matColumnDef="placedAt">
            <th mat-header-cell *matHeaderCellDef>Placed</th>
            <td mat-cell *matCellDef="let o">{{ o.placedAt | date: 'short' }}</td>
          </ng-container>
          <ng-container matColumnDef="id">
            <th mat-header-cell *matHeaderCellDef>Order</th>
            <td mat-cell *matCellDef="let o" class="mono">{{ o.id.slice(0, 8) }}</td>
          </ng-container>
          <ng-container matColumnDef="customer">
            <th mat-header-cell *matHeaderCellDef>Customer</th>
            <td mat-cell *matCellDef="let o">{{ o.customerName ?? '–' }}</td>
          </ng-container>
          <ng-container matColumnDef="items">
            <th mat-header-cell *matHeaderCellDef class="number">Items</th>
            <td mat-cell *matCellDef="let o" class="number">{{ itemCount(o) }}</td>
          </ng-container>
          <ng-container matColumnDef="total">
            <th mat-header-cell *matHeaderCellDef class="number">Total</th>
            <td mat-cell *matCellDef="let o" class="number">
              {{ o.total | currency: o.currency }}
            </td>
          </ng-container>
          <ng-container matColumnDef="status">
            <th mat-header-cell *matHeaderCellDef>Status</th>
            <td mat-cell *matCellDef="let o">
              <span class="status" [class]="o.status">{{ labelOf(o) }}</span>
            </td>
          </ng-container>
          <tr mat-header-row *matHeaderRowDef="columns; sticky: true"></tr>
          <tr
            mat-row
            *matRowDef="let o; columns: columns"
            class="row"
            [class.selected]="o.id === selectedId()"
            (click)="select(o.id)"
          ></tr>
          <tr class="mat-row" *matNoDataRow>
            <td class="mat-cell muted" [attr.colspan]="columns.length">No orders match.</td>
          </tr>
        </table>
        <mat-paginator
          [length]="result.totalElements"
          [pageIndex]="result.page"
          [pageSize]="result.size"
          [pageSizeOptions]="pageSizes"
          (page)="changePage($event)"
        />
      }
    </mat-drawer-container>
  `,
  styles: `
    :host {
      display: block;
      margin: -24px;
    }
    .container {
      min-height: calc(100vh - 64px);
      background: transparent;
      ::ng-deep > .mat-drawer-content {
        padding: 24px;
      }
    }
    .detail {
      width: 400px;
      border-left: 1px solid var(--mat-sys-outline-variant);
    }
    .filters {
      margin-bottom: 8px;
    }
    .row {
      cursor: pointer;
      &:hover {
        background: var(--mat-sys-surface-container-low);
      }
      &.selected {
        background: var(--mat-sys-secondary-container);
      }
    }
    .mono {
      font-family: monospace;
    }
  `,
})
export class OrdersPage {
  private readonly api = inject(OrderApi);
  private readonly router = inject(Router);
  private readonly params = inject(ActivatedRoute).queryParamMap;

  protected readonly columns = ['placedAt', 'id', 'customer', 'items', 'total', 'status'];
  protected readonly statuses = STATUSES;
  protected readonly label = STATUS_LABEL;
  protected readonly pageSizes = PAGE_SIZES;

  protected readonly refresh = new Subject<void>();
  protected readonly customerInput = new Subject<string>();

  protected readonly query = toSignal(this.params.pipe(map(queryOf)), { requireSync: true });
  protected readonly selectedId = toSignal(
    this.params.pipe(map((params) => params.get('selected'))),
  );

  /** `undefined` while loading, `null` if it failed. */
  protected readonly page = toSignal<Page<Order> | null | undefined>(
    this.params.pipe(
      map(queryOf),
      distinctUntilChanged((a, b) => JSON.stringify(a) === JSON.stringify(b)),
      switchMap((query) =>
        this.refresh.pipe(
          startWith(undefined),
          switchMap(() =>
            this.api.search(query).pipe(
              startWith(undefined),
              catchError(() => of(null)),
            ),
          ),
        ),
      ),
    ),
  );

  /** The selected order: from the current page, or fetched when it is not on it (a link from the overview). */
  private readonly fetched = signal<Order | null>(null);
  protected readonly selected = computed(() => {
    const id = this.selectedId();
    if (!id) {
      return null;
    }
    return (
      this.page()?.content.find((order) => order.id === id) ??
      (this.fetched()?.id === id ? this.fetched() : null)
    );
  });

  constructor() {
    this.customerInput
      .pipe(debounceTime(300), distinctUntilChanged(), takeUntilDestroyed(inject(DestroyRef)))
      .subscribe((customer) => this.navigate({ customer: customer.trim() || null, page: null }));

    this.params
      .pipe(
        map((params) => params.get('selected')),
        distinctUntilChanged(),
        switchMap((id) => (id ? this.api.get(id).pipe(catchError(() => of(null))) : of(null))),
        takeUntilDestroyed(),
      )
      .subscribe((order) => this.fetched.set(order));
  }

  protected labelOf(order: Order): string {
    return STATUS_LABEL[order.status];
  }

  protected itemCount(order: Order): number {
    return order.lines.reduce((sum, line) => sum + line.quantity, 0);
  }

  protected select(id: string | null): void {
    if (id !== this.selectedId()) {
      this.navigate({ selected: id });
    }
  }

  protected changePage(event: PageEvent): void {
    this.navigate({
      page: event.pageIndex || null,
      size: event.pageSize === PAGE_SIZES[0] ? null : event.pageSize,
    });
  }

  /** An order changed in the panel: show the new state and reload the list (it may leave the filter). */
  protected changed(order: Order): void {
    this.fetched.set(order);
    this.refresh.next();
  }

  protected navigate(queryParams: Record<string, string | number | null>): void {
    void this.router.navigate([], { queryParams, queryParamsHandling: 'merge' });
  }
}
