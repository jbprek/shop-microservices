import { Component, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';

import { InventoryApi } from '../core/api';

export interface ReceiveData {
  productId: string;
  label: string;
  onHand: number;
}

/** Books a goods receipt: adds the delivered quantity to the stock on hand. */
@Component({
  selector: 'app-receive-dialog',
  imports: [
    MatDialogModule,
    MatButtonModule,
    MatFormFieldModule,
    MatInputModule,
    ReactiveFormsModule,
  ],
  template: `
    <h2 mat-dialog-title>Receive goods</h2>
    <mat-dialog-content>
      <p class="muted">{{ data.label }} · {{ data.onHand }} on hand</p>
      <form [formGroup]="form" class="dialog-form" id="receive-form" (ngSubmit)="save()">
        <mat-form-field>
          <mat-label>Quantity received</mat-label>
          <input matInput type="number" min="1" max="100000" formControlName="quantity" required />
          @if (form.controls.quantity.invalid) {
            <mat-error>Between 1 and 100,000</mat-error>
          }
        </mat-form-field>
      </form>
    </mat-dialog-content>
    <mat-dialog-actions align="end">
      <button mat-button mat-dialog-close>Cancel</button>
      <button
        mat-flat-button
        type="submit"
        form="receive-form"
        [disabled]="form.invalid || saving()"
      >
        Book receipt
      </button>
    </mat-dialog-actions>
  `,
})
export class ReceiveDialog {
  private readonly api = inject(InventoryApi);
  private readonly dialog = inject(MatDialogRef<ReceiveDialog>);
  protected readonly data = inject<ReceiveData>(MAT_DIALOG_DATA);
  protected readonly saving = signal(false);

  protected readonly form = inject(FormBuilder).nonNullable.group({
    quantity: [1, [Validators.required, Validators.min(1), Validators.max(100_000)]],
  });

  protected save(): void {
    this.saving.set(true);
    this.api.receive(this.data.productId, this.form.getRawValue().quantity).subscribe({
      next: (stock) => this.dialog.close(stock),
      error: () => this.saving.set(false),
    });
  }
}
