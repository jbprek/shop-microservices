import { Component, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';

import { CatalogApi } from '../core/api';
import { Category } from '../core/models';

/** Adds a category at the top or below `parent`. */
@Component({
  selector: 'app-category-dialog',
  imports: [
    MatDialogModule,
    MatButtonModule,
    MatFormFieldModule,
    MatInputModule,
    ReactiveFormsModule,
  ],
  template: `
    <h2 mat-dialog-title>{{ parent ? 'New subcategory' : 'New top-level category' }}</h2>
    <mat-dialog-content>
      @if (parent) {
        <p class="muted">Below {{ parent.pathName }}</p>
      }
      <form [formGroup]="form" class="dialog-form" id="category-form" (ngSubmit)="save()">
        <mat-form-field>
          <mat-label>Name</mat-label>
          <input matInput formControlName="name" maxlength="100" required cdkFocusInitial />
          <mat-hint>Must be unique among its siblings</mat-hint>
        </mat-form-field>
      </form>
    </mat-dialog-content>
    <mat-dialog-actions align="end">
      <button mat-button mat-dialog-close>Cancel</button>
      <button
        mat-flat-button
        type="submit"
        form="category-form"
        [disabled]="form.invalid || saving()"
      >
        Add
      </button>
    </mat-dialog-actions>
  `,
})
export class CategoryDialog {
  private readonly api = inject(CatalogApi);
  private readonly dialog = inject(MatDialogRef<CategoryDialog>);
  protected readonly parent = inject<Category | null>(MAT_DIALOG_DATA);
  protected readonly saving = signal(false);

  protected readonly form = inject(FormBuilder).nonNullable.group({
    name: ['', [Validators.required, Validators.maxLength(100)]],
  });

  protected save(): void {
    this.saving.set(true);
    this.api
      .createCategory(this.form.getRawValue().name.trim(), this.parent?.id ?? null)
      .subscribe({
        next: (category) => this.dialog.close(category),
        error: () => this.saving.set(false),
      });
  }
}
