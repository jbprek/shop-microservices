import { Component, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';

import { CatalogApi } from '../core/api';
import { Category } from '../core/models';

/** Same rules as the catalog service. */
export const SKU_PATTERN = /^[A-Za-z0-9-]{3,32}$/;
export const CURRENCY_PATTERN = /^[A-Za-z]{3}$/;

/** Registers a product. Products belong to a leaf category (one without subcategories). */
@Component({
  selector: 'app-product-dialog',
  imports: [
    MatDialogModule,
    MatButtonModule,
    MatFormFieldModule,
    MatInputModule,
    MatSelectModule,
    ReactiveFormsModule,
  ],
  template: `
    <h2 mat-dialog-title>Register product</h2>
    <mat-dialog-content>
      <form [formGroup]="form" class="dialog-form" id="product-form" (ngSubmit)="save()">
        <div class="row">
          <mat-form-field>
            <mat-label>SKU</mat-label>
            <input matInput formControlName="sku" placeholder="MUG-001" required />
            <mat-hint>3–32 letters, digits or '-'</mat-hint>
            @if (form.controls.sku.hasError('pattern')) {
              <mat-error>3–32 letters, digits or '-'</mat-error>
            }
          </mat-form-field>
          <mat-form-field>
            <mat-label>Name</mat-label>
            <input matInput formControlName="name" maxlength="200" required />
          </mat-form-field>
        </div>
        <div class="row">
          <mat-form-field>
            <mat-label>Price</mat-label>
            <input matInput type="number" min="0.01" step="0.01" formControlName="price" required />
            @if (form.controls.price.hasError('min')) {
              <mat-error>Must be more than 0</mat-error>
            }
          </mat-form-field>
          <mat-form-field>
            <mat-label>Currency</mat-label>
            <input matInput formControlName="currency" maxlength="3" required />
          </mat-form-field>
        </div>
        <mat-form-field>
          <mat-label>Category</mat-label>
          <mat-select formControlName="categoryId" required>
            @for (category of leaves; track category.id) {
              <mat-option [value]="category.id">{{ category.pathName }}</mat-option>
            }
          </mat-select>
          <mat-hint>Only categories without subcategories hold products</mat-hint>
        </mat-form-field>
        <mat-form-field>
          <mat-label>Image URL</mat-label>
          <input matInput type="url" formControlName="imageUrl" placeholder="https://…" />
        </mat-form-field>
        <mat-form-field>
          <mat-label>Description</mat-label>
          <textarea matInput rows="3" maxlength="4000" formControlName="description"></textarea>
        </mat-form-field>
      </form>
    </mat-dialog-content>
    <mat-dialog-actions align="end">
      <button mat-button mat-dialog-close>Cancel</button>
      <button
        mat-flat-button
        type="submit"
        form="product-form"
        [disabled]="form.invalid || saving()"
      >
        Register
      </button>
    </mat-dialog-actions>
  `,
})
export class ProductDialog {
  private readonly api = inject(CatalogApi);
  private readonly dialog = inject(MatDialogRef<ProductDialog>);
  private readonly categories = inject<Category[]>(MAT_DIALOG_DATA);

  protected readonly leaves = this.categories
    .filter((category) => !this.categories.some((other) => other.parentId === category.id))
    .sort((a, b) => a.pathName.localeCompare(b.pathName));
  protected readonly saving = signal(false);

  protected readonly form = inject(FormBuilder).nonNullable.group({
    sku: ['', [Validators.required, Validators.pattern(SKU_PATTERN)]],
    name: ['', [Validators.required, Validators.maxLength(200)]],
    price: [null as number | null, [Validators.required, Validators.min(0.01)]],
    currency: ['EUR', [Validators.required, Validators.pattern(CURRENCY_PATTERN)]],
    categoryId: ['', Validators.required],
    imageUrl: [''],
    description: [''],
  });

  protected save(): void {
    if (this.form.invalid) {
      return;
    }
    const value = this.form.getRawValue();
    this.saving.set(true);
    this.api
      .register({
        sku: value.sku.trim().toUpperCase(),
        name: value.name.trim(),
        price: value.price!,
        currency: value.currency.trim().toUpperCase(),
        categoryId: value.categoryId,
        imageUrl: value.imageUrl.trim() || null,
        description: value.description.trim() || null,
      })
      .subscribe({
        next: (product) => this.dialog.close(product),
        error: () => this.saving.set(false),
      });
  }
}
