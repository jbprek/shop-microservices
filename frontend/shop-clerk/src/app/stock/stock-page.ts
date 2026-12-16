import { Component, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatSlideToggleModule } from '@angular/material/slide-toggle';
import { MatSnackBar } from '@angular/material/snack-bar';
import { MatTableModule } from '@angular/material/table';
import { filter, forkJoin } from 'rxjs';

import { CatalogApi, InventoryApi } from '../core/api';
import { Stock } from '../core/models';
import { ReceiveData, ReceiveDialog } from './receive-dialog';

/** At or below this many available units a product counts as running low. */
export const LOW_STOCK = 5;

export interface StockRow extends Stock {
  name: string;
}

export function level(available: number): 'out' | 'low' | '' {
  return available <= 0 ? 'out' : available <= LOW_STOCK ? 'low' : '';
}

/** Stock per product, from inventory, named from the catalog. */
@Component({
  selector: 'app-stock-page',
  imports: [
    FormsModule,
    MatButtonModule,
    MatFormFieldModule,
    MatIconModule,
    MatInputModule,
    MatProgressBarModule,
    MatSlideToggleModule,
    MatTableModule,
  ],
  template: `
    <div class="page-header">
      <h1>Stock</h1>
      <span class="spacer"></span>
      <button mat-stroked-button (click)="load()"><mat-icon>refresh</mat-icon> Refresh</button>
    </div>

    <div class="filters">
      <mat-form-field appearance="outline" subscriptSizing="dynamic">
        <mat-label>Search</mat-label>
        <mat-icon matPrefix>search</mat-icon>
        <input matInput [(ngModel)]="search" placeholder="Name or SKU" />
      </mat-form-field>
      <mat-slide-toggle [(ngModel)]="lowOnly"
        >Only {{ lowStock }} or fewer available</mat-slide-toggle
      >
    </div>

    @if (loading()) {
      <mat-progress-bar mode="indeterminate" />
    }
    <table mat-table [dataSource]="visible()" class="full">
      <ng-container matColumnDef="product">
        <th mat-header-cell *matHeaderCellDef>Product</th>
        <td mat-cell *matCellDef="let s">
          {{ s.name }}
          <div class="muted">{{ s.sku }}</div>
        </td>
      </ng-container>
      <ng-container matColumnDef="onHand">
        <th mat-header-cell *matHeaderCellDef class="number">On hand</th>
        <td mat-cell *matCellDef="let s" class="number">{{ s.onHand }}</td>
      </ng-container>
      <ng-container matColumnDef="reserved">
        <th mat-header-cell *matHeaderCellDef class="number">Reserved</th>
        <td mat-cell *matCellDef="let s" class="number">{{ s.reserved }}</td>
      </ng-container>
      <ng-container matColumnDef="available">
        <th mat-header-cell *matHeaderCellDef class="number">Available</th>
        <td mat-cell *matCellDef="let s" class="number">
          <span class="level" [class]="levelOf(s)">{{ s.available }}</span>
        </td>
      </ng-container>
      <ng-container matColumnDef="actions">
        <th mat-header-cell *matHeaderCellDef></th>
        <td mat-cell *matCellDef="let s" class="number">
          <button mat-stroked-button (click)="receive(s)">
            <mat-icon>local_shipping</mat-icon> Receive
          </button>
        </td>
      </ng-container>
      <tr mat-header-row *matHeaderRowDef="columns"></tr>
      <tr mat-row *matRowDef="let row; columns: columns"></tr>
      <tr class="mat-row" *matNoDataRow>
        <td class="mat-cell muted" [attr.colspan]="columns.length">
          {{ loading() ? 'Loading…' : 'No stock matches.' }}
        </td>
      </tr>
    </table>
  `,
})
export class StockPage {
  private readonly inventory = inject(InventoryApi);
  private readonly catalog = inject(CatalogApi);
  private readonly dialog = inject(MatDialog);
  private readonly snackBar = inject(MatSnackBar);

  protected readonly columns = ['product', 'onHand', 'reserved', 'available', 'actions'];
  protected readonly lowStock = LOW_STOCK;
  protected readonly search = signal('');
  protected readonly lowOnly = signal(false);
  protected readonly loading = signal(true);
  private readonly rows = signal<StockRow[]>([]);

  protected readonly visible = computed(() => {
    const term = this.search().trim().toLowerCase();
    return this.rows().filter(
      (row) =>
        (!term || row.name.toLowerCase().includes(term) || row.sku.toLowerCase().includes(term)) &&
        (!this.lowOnly() || row.available <= LOW_STOCK),
    );
  });

  constructor() {
    this.load();
  }

  protected levelOf(row: StockRow): string {
    return level(row.available);
  }

  protected load(): void {
    this.loading.set(true);
    forkJoin([this.inventory.all(), this.catalog.allProducts()]).subscribe({
      next: ([stock, products]) => {
        const names = new Map(products.map((product) => [product.id, product.name]));
        this.rows.set(
          stock
            .map((item) => ({ ...item, name: names.get(item.productId) ?? '(unknown product)' }))
            .sort((a, b) => a.name.localeCompare(b.name)),
        );
        this.loading.set(false);
      },
      error: () => this.loading.set(false),
    });
  }

  protected receive(row: StockRow): void {
    const data: ReceiveData = {
      productId: row.productId,
      label: `${row.name} (${row.sku})`,
      onHand: row.onHand,
    };
    this.dialog
      .open(ReceiveDialog, { data })
      .afterClosed()
      .pipe(filter(Boolean))
      .subscribe((stock: Stock) => {
        this.rows.update((rows) =>
          rows.map((r) => (r.productId === stock.productId ? { ...r, ...stock } : r)),
        );
        this.snackBar.open(`${row.name}: ${stock.onHand} on hand`, undefined, { duration: 3000 });
      });
  }
}
