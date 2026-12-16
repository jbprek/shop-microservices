import { Component, computed, inject } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { MatListModule } from '@angular/material/list';
import { MatPaginatorModule, PageEvent } from '@angular/material/paginator';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatSnackBar } from '@angular/material/snack-bar';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { catchError, map, of, startWith, switchMap } from 'rxjs';

import { CartStore } from '../cart/cart.store';
import { CatalogApi } from '../core/api';
import { Page, Product } from '../core/models';
import { flattenTree } from './category-tree';
import { ProductCard } from './product-card';

const PAGE_SIZES = [12, 24, 48];

/** The shop window: categories on the left, the products of the chosen category (and those below it) on the right. */
@Component({
  selector: 'app-catalog-page',
  imports: [MatListModule, MatPaginatorModule, MatProgressSpinnerModule, RouterLink, ProductCard],
  template: `
    <div class="layout">
      <nav class="categories" aria-label="Categories">
        <mat-nav-list>
          <a mat-list-item routerLink="/" [activated]="!categoryId()">All products</a>
          @for (node of tree(); track node.category.id) {
            <a
              mat-list-item
              routerLink="/"
              [queryParams]="{ category: node.category.id }"
              [activated]="node.category.id === categoryId()"
              [style.padding-left.px]="16 + node.depth * 16"
              >{{ node.category.name }}</a
            >
          }
        </mat-nav-list>
      </nav>

      <section class="products">
        <h1>{{ title() }}</h1>
        @let result = page();
        @if (result === undefined) {
          <div class="spinner-box"><mat-spinner diameter="48" /></div>
        } @else if (result === null) {
          <p class="empty">The catalog is not available right now.</p>
        } @else if (result.content.length === 0) {
          <p class="empty">No products here yet.</p>
        } @else {
          <div class="grid">
            @for (product of result.content; track product.id) {
              <app-product-card [product]="product" (add)="addToCart($event)" />
            }
          </div>
          <mat-paginator
            [length]="result.totalElements"
            [pageIndex]="result.page"
            [pageSize]="result.size"
            [pageSizeOptions]="pageSizes"
            (page)="changePage($event)"
          />
        }
      </section>
    </div>
  `,
  styles: `
    .layout {
      display: grid;
      grid-template-columns: 260px 1fr;
      gap: 24px;
    }
    .categories {
      position: sticky;
      top: 88px;
      align-self: start;
      max-height: calc(100vh - 112px);
      overflow: auto;
      border-right: 1px solid var(--mat-sys-outline-variant);
    }
    .grid {
      display: grid;
      grid-template-columns: repeat(auto-fill, minmax(220px, 1fr));
      gap: 16px;
      margin-bottom: 16px;
    }
    @media (max-width: 800px) {
      .layout {
        grid-template-columns: 1fr;
      }
      .categories {
        position: static;
        max-height: 240px;
        border-right: none;
        border-bottom: 1px solid var(--mat-sys-outline-variant);
      }
    }
  `,
})
export class CatalogPage {
  private readonly api = inject(CatalogApi);
  private readonly cart = inject(CartStore);
  private readonly router = inject(Router);
  private readonly snackBar = inject(MatSnackBar);
  private readonly query = inject(ActivatedRoute).queryParamMap;

  protected readonly pageSizes = PAGE_SIZES;

  private readonly categories = toSignal(this.api.categories().pipe(catchError(() => of([]))), {
    initialValue: [],
  });
  protected readonly tree = computed(() => flattenTree(this.categories()));
  protected readonly categoryId = toSignal(
    this.query.pipe(map((params) => params.get('category'))),
  );

  protected readonly title = computed(() => {
    const id = this.categoryId();
    return (
      (id && this.categories().find((category) => category.id === id)?.pathName) || 'All products'
    );
  });

  /** `undefined` while loading, `null` if it failed. */
  protected readonly page = toSignal<Page<Product> | null | undefined>(
    this.query.pipe(
      switchMap((params) =>
        this.api
          .products({
            categoryId: params.get('category'),
            page: Number(params.get('page') ?? 0),
            size: Number(params.get('size') ?? PAGE_SIZES[0]),
          })
          .pipe(
            startWith(undefined),
            catchError(() => of(null)),
          ),
      ),
    ),
  );

  protected changePage(event: PageEvent): void {
    void this.router.navigate([], {
      queryParams: {
        page: event.pageIndex || null,
        size: event.pageSize === PAGE_SIZES[0] ? null : event.pageSize,
      },
      queryParamsHandling: 'merge',
    });
  }

  protected addToCart(product: Product): void {
    this.cart.add(product);
    this.snackBar
      .open(`${product.name} added to the cart`, 'View cart', { duration: 3000 })
      .onAction()
      .subscribe(() => void this.router.navigateByUrl('/cart'));
  }
}
