import { CurrencyPipe } from '@angular/common';
import { Component, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { Router, RouterLink } from '@angular/router';

import { OrderApi } from '../core/api';
import { Session } from '../core/session';
import { CartStore, MAX_QUANTITY } from './cart.store';

/** The cart and checkout. Placing the order needs a customer login; the cart survives the trip to the login page. */
@Component({
  selector: 'app-cart-page',
  imports: [
    CurrencyPipe,
    RouterLink,
    MatButtonModule,
    MatCardModule,
    MatIconModule,
    MatProgressBarModule,
  ],
  template: `
    <h1>Your cart</h1>
    @if (cart.lines().length === 0) {
      <section class="empty">
        <mat-icon>remove_shopping_cart</mat-icon>
        <p>Your cart is empty.</p>
        <a mat-flat-button routerLink="/">Browse the shop</a>
      </section>
    } @else {
      <div class="layout">
        <mat-card appearance="outlined">
          @for (line of cart.lines(); track line.productId) {
            <div class="line">
              <a [routerLink]="['/products', line.productId]" class="name">
                {{ line.name }}
                <small>{{ line.sku }}</small>
              </a>
              <div class="quantity">
                <button
                  mat-icon-button
                  aria-label="One less"
                  (click)="cart.setQuantity(line.productId, line.quantity - 1)"
                >
                  <mat-icon>remove</mat-icon>
                </button>
                <span>{{ line.quantity }}</span>
                <button
                  mat-icon-button
                  aria-label="One more"
                  [disabled]="line.quantity >= maxQuantity"
                  (click)="cart.setQuantity(line.productId, line.quantity + 1)"
                >
                  <mat-icon>add</mat-icon>
                </button>
              </div>
              <span class="amount">{{
                line.unitPrice * line.quantity | currency: line.currency
              }}</span>
              <button mat-icon-button aria-label="Remove" (click)="cart.remove(line.productId)">
                <mat-icon>delete</mat-icon>
              </button>
            </div>
          }
        </mat-card>

        <mat-card appearance="outlined" class="summary">
          <mat-card-content>
            <div class="total">
              <span>Total</span>
              <strong>{{ cart.total() | currency: cart.currency() }}</strong>
            </div>
            <p class="hint">
              Prices are confirmed when the order is placed. Stock is reserved right after.
            </p>
            @if (cart.mixedCurrencies()) {
              <p class="error">An order can only contain products priced in one currency.</p>
            }
          </mat-card-content>
          @if (placing()) {
            <mat-progress-bar mode="indeterminate" />
          }
          <mat-card-actions>
            @if (session.authenticated()) {
              <button
                mat-flat-button
                class="wide"
                [disabled]="placing() || cart.mixedCurrencies() || !session.hasRole('user')"
                (click)="placeOrder()"
              >
                <mat-icon>shopping_bag</mat-icon> Place order
              </button>
            } @else {
              <button mat-flat-button class="wide" (click)="session.login('/cart')">
                Sign in to order
              </button>
              <button mat-button class="wide" (click)="session.signUp('/cart')">
                New here? Create an account
              </button>
            }
          </mat-card-actions>
        </mat-card>
      </div>
    }
  `,
  styles: `
    .layout {
      display: grid;
      grid-template-columns: 1fr 320px;
      gap: 24px;
      align-items: start;
    }
    .line {
      display: grid;
      grid-template-columns: 1fr auto 110px auto;
      align-items: center;
      gap: 12px;
      padding: 8px 16px;
      border-bottom: 1px solid var(--mat-sys-outline-variant);
      &:last-child {
        border-bottom: none;
      }
    }
    .name {
      text-decoration: none;
      font: var(--mat-sys-title-small);
      small {
        display: block;
        font: var(--mat-sys-body-small);
        color: var(--mat-sys-on-surface-variant);
      }
    }
    .quantity {
      display: flex;
      align-items: center;
      gap: 4px;
    }
    .amount {
      text-align: right;
    }
    .total {
      display: flex;
      justify-content: space-between;
      font: var(--mat-sys-title-large);
      margin-top: 8px;
    }
    .hint {
      font: var(--mat-sys-body-small);
      color: var(--mat-sys-on-surface-variant);
    }
    .error {
      color: var(--mat-sys-error);
    }
    mat-card-actions {
      flex-direction: column;
      gap: 8px;
      padding: 16px;
    }
    .wide {
      width: 100%;
    }
    @media (max-width: 800px) {
      .layout {
        grid-template-columns: 1fr;
      }
    }
  `,
})
export class CartPage {
  protected readonly cart = inject(CartStore);
  protected readonly session = inject(Session);
  private readonly orders = inject(OrderApi);
  private readonly router = inject(Router);

  protected readonly maxQuantity = MAX_QUANTITY;
  protected readonly placing = signal(false);

  protected placeOrder(): void {
    this.placing.set(true);
    const items = this.cart
      .lines()
      .map((line) => ({ productId: line.productId, quantity: line.quantity }));
    this.orders.place(items).subscribe({
      next: (order) => {
        this.cart.clear();
        void this.router.navigate(['/orders', order.id], { queryParams: { placed: true } });
      },
      error: () => this.placing.set(false),
    });
  }
}
