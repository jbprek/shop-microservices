import { Component, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';

import { CatalogApi } from '../core/api';
import { Product } from '../core/models';
import { CURRENCY_PATTERN } from './product-dialog';

/** Changes a product's list price. Existing orders keep the price they captured. */
@Component({
  selector: 'app-price-dialog',
  imports: [
    MatDialogModule,
    MatButtonModule,
    MatFormFieldModule,
    MatInputModule,
    ReactiveFormsModule,
  ],
  template: `
    <h2 mat-dialog-title>Change price</h2>
    <mat-dialog-content>
      <p class="muted">{{ product.name }} ({{ product.sku }})</p>
      <form [formGroup]="form" class="dialog-form" id="price-form" (ngSubmit)="save()">
        <div class="row">
          <mat-form-field>
            <mat-label>New price</mat-label>
            <input matInput type="number" min="0.01" step="0.01" formControlName="price" required />
          </mat-form-field>
          <mat-form-field>
            <mat-label>Currency</mat-label>
            <input matInput formControlName="currency" maxlength="3" required />
          </mat-form-field>
        </div>
      </form>
    </mat-dialog-content>
    <mat-dialog-actions align="end">
      <button mat-button mat-dialog-close>Cancel</button>
      <button mat-flat-button type="submit" form="price-form" [disabled]="form.invalid || saving()">
        Save
      </button>
    </mat-dialog-actions>
  `,
})
export class PriceDialog {
  private readonly api = inject(CatalogApi);
  private readonly dialog = inject(MatDialogRef<PriceDialog>);
  protected readonly product = inject<Product>(MAT_DIALOG_DATA);
  protected readonly saving = signal(false);

  protected readonly form = inject(FormBuilder).nonNullable.group({
    price: [this.product.price, [Validators.required, Validators.min(0.01)]],
    currency: [this.product.currency, [Validators.required, Validators.pattern(CURRENCY_PATTERN)]],
  });

  protected save(): void {
    const { price, currency } = this.form.getRawValue();
    this.saving.set(true);
    this.api.changePrice(this.product.id, price, currency.trim().toUpperCase()).subscribe({
      next: (product) => this.dialog.close(product),
      error: () => this.saving.set(false),
    });
  }
}
