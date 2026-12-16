import { CurrencyPipe } from '@angular/common';
import { Component, inject, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatMenuModule } from '@angular/material/menu';
import { MatPaginatorModule, PageEvent } from '@angular/material/paginator';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatSelectModule } from '@angular/material/select';
import { MatSnackBar } from '@angular/material/snack-bar';
import { MatTableModule } from '@angular/material/table';
import { catchError, filter, of, startWith, Subject, switchMap } from 'rxjs';

import { CatalogApi } from '../core/api';
import { Category, Page, Product } from '../core/models';
import { ConfirmData, ConfirmDialog } from '../shell/confirm-dialog';
import { flattenTree } from '../categories/category-tree';
import { PriceDialog } from './price-dialog';
import { ProductDialog } from './product-dialog';

interface Query {
  categoryId: string | null;
  page: number;
  size: number;
}

/** The catalog's products: register, reprice, discontinue. */
@Component({
  selector: 'app-products-page',
  imports: [
    CurrencyPipe,
    FormsModule,
    MatButtonModule,
    MatFormFieldModule,
    MatIconModule,
    MatMenuModule,
    MatPaginatorModule,
    MatProgressBarModule,
    MatSelectModule,
    MatTableModule,
  ],
  template: `
    <div class="page-header">
      <h1>Products</h1>
      <span class="spacer"></span>
      <button mat-flat-button (click)="register()">
        <mat-icon>add</mat-icon> Register product
      </button>
    </div>

    <div class="filters">
      <mat-form-field appearance="outline" subscriptSizing="dynamic">
        <mat-label>Category</mat-label>
        <mat-select [ngModel]="query().categoryId" (ngModelChange)="filterBy($event)">
          <mat-option [value]="null">All categories</mat-option>
          @for (node of tree(); track node.category.id) {
            <mat-option [value]="node.category.id">{{ node.category.pathName }}</mat-option>
          }
        </mat-select>
      </mat-form-field>
    </div>

    @let result = page();
    @if (result === undefined) {
      <mat-progress-bar mode="indeterminate" />
    }
    @if (result) {
      <table mat-table [dataSource]="result.content" class="full">
        <ng-container matColumnDef="name">
          <th mat-header-cell *matHeaderCellDef>Product</th>
          <td mat-cell *matCellDef="let p">
            {{ p.name }}
            <div class="muted">{{ p.sku }}</div>
          </td>
        </ng-container>
        <ng-container matColumnDef="category">
          <th mat-header-cell *matHeaderCellDef>Category</th>
          <td mat-cell *matCellDef="let p">{{ p.categoryPathName }}</td>
        </ng-container>
        <ng-container matColumnDef="price">
          <th mat-header-cell *matHeaderCellDef class="number">Price</th>
          <td mat-cell *matCellDef="let p" class="number">{{ p.price | currency: p.currency }}</td>
        </ng-container>
        <ng-container matColumnDef="status">
          <th mat-header-cell *matHeaderCellDef>Status</th>
          <td mat-cell *matCellDef="let p">
            <span
              class="status"
              [class.CANCELLED]="p.status === 'DISCONTINUED'"
              [class.COMPLETED]="p.status === 'ACTIVE'"
            >
              {{ p.status === 'ACTIVE' ? 'Active' : 'Discontinued' }}
            </span>
          </td>
        </ng-container>
        <ng-container matColumnDef="actions">
          <th mat-header-cell *matHeaderCellDef></th>
          <td mat-cell *matCellDef="let p" class="number">
            @if (p.status === 'ACTIVE') {
              <button mat-icon-button [matMenuTriggerFor]="menu" aria-label="Actions">
                <mat-icon>more_vert</mat-icon>
              </button>
              <mat-menu #menu="matMenu">
                <button mat-menu-item (click)="changePrice(p)">
                  <mat-icon>euro</mat-icon> Change price
                </button>
                <button mat-menu-item (click)="discontinue(p)">
                  <mat-icon>block</mat-icon> Discontinue
                </button>
              </mat-menu>
            }
          </td>
        </ng-container>
        <tr mat-header-row *matHeaderRowDef="columns"></tr>
        <tr mat-row *matRowDef="let row; columns: columns"></tr>
        <tr class="mat-row" *matNoDataRow>
          <td class="mat-cell muted" [attr.colspan]="columns.length">
            No products in this category.
          </td>
        </tr>
      </table>
      <mat-paginator
        [length]="result.totalElements"
        [pageIndex]="result.page"
        [pageSize]="result.size"
        [pageSizeOptions]="[20, 50, 100]"
        (page)="changePage($event)"
      />
    }
  `,
})
export class ProductsPage {
  private readonly api = inject(CatalogApi);
  private readonly dialog = inject(MatDialog);
  private readonly snackBar = inject(MatSnackBar);

  protected readonly columns = ['name', 'category', 'price', 'status', 'actions'];
  protected readonly query = signal<Query>({ categoryId: null, page: 0, size: 20 });

  private readonly categories = signal<Category[]>([]);
  protected readonly tree = () => flattenTree(this.categories());
  private readonly reload = new Subject<Query>();

  /** `undefined` while loading, `null` if it failed. */
  protected readonly page = toSignal<Page<Product> | null | undefined>(
    this.reload.pipe(
      startWith(this.query()),
      switchMap((query) =>
        this.api.products(query).pipe(
          startWith(undefined),
          catchError(() => of(null)),
        ),
      ),
    ),
  );

  constructor() {
    this.api.categories().subscribe((categories) => this.categories.set(categories));
  }

  protected filterBy(categoryId: string | null): void {
    this.load({ ...this.query(), categoryId, page: 0 });
  }

  protected changePage(event: PageEvent): void {
    this.load({ ...this.query(), page: event.pageIndex, size: event.pageSize });
  }

  protected register(): void {
    this.dialog
      .open(ProductDialog, { data: this.categories() })
      .afterClosed()
      .pipe(filter(Boolean))
      .subscribe((product: Product) => {
        this.snackBar.open(`${product.name} registered`, undefined, { duration: 3000 });
        this.load(this.query());
      });
  }

  protected changePrice(product: Product): void {
    this.dialog
      .open(PriceDialog, { data: product })
      .afterClosed()
      .pipe(filter(Boolean))
      .subscribe(() => {
        this.snackBar.open(`New price of ${product.name} saved`, undefined, { duration: 3000 });
        this.load(this.query());
      });
  }

  protected discontinue(product: Product): void {
    const data: ConfirmData = {
      title: 'Discontinue product?',
      message: `${product.name} (${product.sku}) can no longer be ordered. This cannot be undone.`,
      confirm: 'Discontinue',
    };
    this.dialog
      .open(ConfirmDialog, { data })
      .afterClosed()
      .pipe(
        filter(Boolean),
        switchMap(() => this.api.discontinue(product.id)),
      )
      .subscribe(() => {
        this.snackBar.open(`${product.name} discontinued`, undefined, { duration: 3000 });
        this.load(this.query());
      });
  }

  private load(query: Query): void {
    this.query.set(query);
    this.reload.next(query);
  }
}
