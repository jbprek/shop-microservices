import { CurrencyPipe } from '@angular/common';
import { Component, inject, input, signal } from '@angular/core';
import { toObservable, toSignal } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatSnackBar } from '@angular/material/snack-bar';
import { Router, RouterLink } from '@angular/router';
import { catchError, of, startWith, switchMap } from 'rxjs';

import { CartStore, MAX_QUANTITY } from '../cart/cart.store';
import { CatalogApi } from '../core/api';
import { Product } from '../core/models';

@Component({
  selector: 'app-product-page',
  imports: [
    CurrencyPipe,
    FormsModule,
    RouterLink,
    MatButtonModule,
    MatFormFieldModule,
    MatIconModule,
    MatInputModule,
    MatProgressSpinnerModule,
  ],
  template: `
    @let p = product();
    @if (p === undefined) {
      <div class="spinner-box"><mat-spinner diameter="48" /></div>
    } @else if (p === null) {
      <section class="empty">
        <mat-icon>search_off</mat-icon>
        <p>This product does not exist.</p>
        <a mat-button routerLink="/">Back to the shop</a>
      </section>
    } @else {
      <nav class="breadcrumb">
        <a routerLink="/">All products</a>
        @for (category of p.categoryPath; track category.id) {
          › <a routerLink="/" [queryParams]="{ category: category.id }">{{ category.name }}</a>
        }
      </nav>
      <div class="detail">
        <div class="image">
          @if (p.imageUrl && !imageFailed()) {
            <img [src]="p.imageUrl" [alt]="p.name" (error)="imageFailed.set(true)" />
          } @else {
            <mat-icon>inventory_2</mat-icon>
          }
        </div>
        <div class="info">
          <h1>{{ p.name }}</h1>
          <div class="sku">SKU {{ p.sku }}</div>
          <div class="price">{{ p.price | currency: p.currency }}</div>
          @if (p.description) {
            <p>{{ p.description }}</p>
          }
          @if (p.status === 'ACTIVE') {
            <div class="buy">
              <mat-form-field appearance="outline" class="quantity">
                <mat-label>Quantity</mat-label>
                <input matInput type="number" min="1" [max]="maxQuantity" [(ngModel)]="quantity" />
              </mat-form-field>
              <button mat-flat-button (click)="addToCart(p)" [disabled]="!(quantity() >= 1)">
                <mat-icon>add_shopping_cart</mat-icon> Add to cart
              </button>
            </div>
          } @else {
            <p class="unavailable">This product is no longer available.</p>
          }
        </div>
      </div>
    }
  `,
  styles: `
    .breadcrumb {
      font: var(--mat-sys-body-medium);
      color: var(--mat-sys-on-surface-variant);
      margin-bottom: 16px;
    }
    .detail {
      display: grid;
      grid-template-columns: minmax(0, 1fr) minmax(0, 1fr);
      gap: 32px;
    }
    .image {
      display: flex;
      align-items: center;
      justify-content: center;
      aspect-ratio: 4 / 3;
      border-radius: 16px;
      overflow: hidden;
      background: var(--mat-sys-surface-container);
      img {
        width: 100%;
        height: 100%;
        object-fit: cover;
      }
      mat-icon {
        font-size: 96px;
        width: 96px;
        height: 96px;
        color: var(--mat-sys-outline);
      }
    }
    .sku {
      color: var(--mat-sys-on-surface-variant);
    }
    .price {
      font: var(--mat-sys-headline-medium);
      margin: 16px 0;
    }
    .buy {
      display: flex;
      align-items: baseline;
      gap: 16px;
    }
    .quantity {
      width: 120px;
    }
    .unavailable {
      color: var(--mat-sys-error);
    }
    @media (max-width: 800px) {
      .detail {
        grid-template-columns: 1fr;
      }
    }
  `,
})
export class ProductPage {
  private readonly api = inject(CatalogApi);
  private readonly cart = inject(CartStore);
  private readonly router = inject(Router);
  private readonly snackBar = inject(MatSnackBar);

  /** From the route, `products/:id`. */
  readonly id = input.required<string>();

  protected readonly maxQuantity = MAX_QUANTITY;
  protected readonly quantity = signal(1);
  protected readonly imageFailed = signal(false);

  /** `undefined` while loading, `null` if not found. */
  protected readonly product = toSignal<Product | null | undefined>(
    toObservable(this.id).pipe(
      switchMap((id) =>
        this.api.product(id).pipe(
          startWith(undefined),
          catchError(() => of(null)),
        ),
      ),
    ),
  );

  protected addToCart(product: Product): void {
    this.cart.add(product, this.quantity());
    this.snackBar
      .open(`${product.name} added to the cart`, 'View cart', { duration: 3000 })
      .onAction()
      .subscribe(() => void this.router.navigateByUrl('/cart'));
  }
}
