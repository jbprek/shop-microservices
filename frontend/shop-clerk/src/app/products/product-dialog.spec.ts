import { TestBed } from '@angular/core/testing';
import { MAT_DIALOG_DATA, MatDialogRef } from '@angular/material/dialog';
import { of } from 'rxjs';

import { CatalogApi } from '../core/api';
import { Category } from '../core/models';
import { ProductDialog, SKU_PATTERN } from './product-dialog';

const category = (id: string, pathName: string, parentId: string | null): Category => ({
  id,
  name: pathName,
  parentId,
  path: [],
  pathName,
});

describe('ProductDialog', () => {
  const api = { register: vi.fn() };
  const dialog = { close: vi.fn() };

  beforeEach(() => {
    vi.resetAllMocks();
    TestBed.configureTestingModule({
      imports: [ProductDialog],
      providers: [
        { provide: CatalogApi, useValue: api },
        { provide: MatDialogRef, useValue: dialog },
        {
          provide: MAT_DIALOG_DATA,
          useValue: [category('hw', 'Hardware', null), category('mouse', 'Hardware > Mouse', 'hw')],
        },
      ],
    });
  });

  it('offers only leaf categories', () => {
    const fixture = TestBed.createComponent(ProductDialog);
    const leaves = (fixture.componentInstance as unknown as { leaves: Category[] }).leaves;

    expect(leaves.map((c) => c.id)).toEqual(['mouse']);
  });

  it('normalises SKU and currency and leaves empty optional fields out', () => {
    api.register.mockReturnValue(of({ id: 'p1' }));
    const fixture = TestBed.createComponent(ProductDialog);
    const component = fixture.componentInstance as unknown as {
      form: { setValue: (v: object) => void };
      save: () => void;
    };

    component.form.setValue({
      sku: 'mug-001',
      name: ' Mug ',
      price: 4.5,
      currency: 'eur',
      categoryId: 'mouse',
      imageUrl: '',
      description: '  ',
    });
    component.save();

    expect(api.register).toHaveBeenCalledWith({
      sku: 'MUG-001',
      name: 'Mug',
      price: 4.5,
      currency: 'EUR',
      categoryId: 'mouse',
      imageUrl: null,
      description: null,
    });
    expect(dialog.close).toHaveBeenCalledWith({ id: 'p1' });
  });

  it('checks the SKU like the catalog does', () => {
    expect(SKU_PATTERN.test('MUG-001')).toBe(true);
    expect(SKU_PATTERN.test('MU')).toBe(false);
    expect(SKU_PATTERN.test('MUG 001')).toBe(false);
  });
});
