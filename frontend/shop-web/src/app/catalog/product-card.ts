import { CurrencyPipe } from '@angular/common';
import { Component, input, output, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatIconModule } from '@angular/material/icon';
import { RouterLink } from '@angular/router';

import { Product } from '../core/models';

@Component({
  selector: 'app-product-card',
  imports: [MatCardModule, MatButtonModule, MatIconModule, RouterLink, CurrencyPipe],
  template: `
    @let p = product();
    <mat-card appearance="outlined" class="card">
      <a [routerLink]="['/products', p.id]" class="image">
        @if (p.imageUrl && !imageFailed()) {
          <img [src]="p.imageUrl" [alt]="p.name" loading="lazy" (error)="imageFailed.set(true)" />
        } @else {
          <mat-icon>inventory_2</mat-icon>
        }
      </a>
      <mat-card-content>
        <a [routerLink]="['/products', p.id]" class="name">{{ p.name }}</a>
        <div class="category">{{ p.categoryPathName }}</div>
      </mat-card-content>
      <mat-card-actions>
        <span class="price">{{ p.price | currency: p.currency }}</span>
        @if (p.status === 'ACTIVE') {
          <button mat-flat-button (click)="add.emit(p)">
            <mat-icon>add_shopping_cart</mat-icon> Add
          </button>
        } @else {
          <span class="unavailable">No longer available</span>
        }
      </mat-card-actions>
    </mat-card>
  `,
  styles: `
    .card {
      height: 100%;
      display: flex;
      flex-direction: column;
    }
    .image {
      display: flex;
      align-items: center;
      justify-content: center;
      aspect-ratio: 4 / 3;
      background: var(--mat-sys-surface-container);
      border-radius: 12px 12px 0 0;
      overflow: hidden;
      img {
        width: 100%;
        height: 100%;
        object-fit: cover;
      }
      mat-icon {
        font-size: 56px;
        width: 56px;
        height: 56px;
        color: var(--mat-sys-outline);
      }
    }
    mat-card-content {
      flex: 1;
      padding-top: 12px;
    }
    .name {
      font: var(--mat-sys-title-medium);
      text-decoration: none;
    }
    .category {
      font: var(--mat-sys-body-small);
      color: var(--mat-sys-on-surface-variant);
      margin-top: 4px;
    }
    mat-card-actions {
      justify-content: space-between;
      padding: 8px 16px 16px;
    }
    .price {
      font: var(--mat-sys-title-medium);
    }
    .unavailable {
      font: var(--mat-sys-label-medium);
      color: var(--mat-sys-error);
    }
  `,
})
export class ProductCard {
  readonly product = input.required<Product>();
  readonly add = output<Product>();
  protected readonly imageFailed = signal(false);
}
