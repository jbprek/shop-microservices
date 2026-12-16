import { Component, computed, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatDialog } from '@angular/material/dialog';
import { MatIconModule } from '@angular/material/icon';
import { MatSnackBar } from '@angular/material/snack-bar';
import { MatTooltipModule } from '@angular/material/tooltip';
import { filter } from 'rxjs';

import { CatalogApi } from '../core/api';
import { Category } from '../core/models';
import { CategoryDialog } from './category-dialog';
import { flattenTree } from './category-tree';

/**
 * The category tree. Products go into leaf categories; a category that already holds products cannot get
 * subcategories (the catalog service answers with an explanation).
 */
@Component({
  selector: 'app-categories-page',
  imports: [MatButtonModule, MatCardModule, MatIconModule, MatTooltipModule],
  template: `
    <div class="page-header">
      <h1>Categories</h1>
      <span class="spacer"></span>
      <button mat-flat-button (click)="add(null)">
        <mat-icon>add</mat-icon> Top-level category
      </button>
    </div>

    <mat-card appearance="outlined">
      @for (node of tree(); track node.category.id) {
        <div class="node" [style.padding-left.px]="16 + node.depth * 28">
          <mat-icon class="icon">{{ hasChildren(node.category) ? 'folder' : 'label' }}</mat-icon>
          <span class="name">{{ node.category.name }}</span>
          <button
            mat-icon-button
            matTooltip="Add subcategory"
            [attr.aria-label]="'Add subcategory to ' + node.category.name"
            (click)="add(node.category)"
          >
            <mat-icon>add</mat-icon>
          </button>
        </div>
      } @empty {
        <p class="empty">No categories yet. Start with a top-level category.</p>
      }
    </mat-card>
  `,
  styles: `
    .node {
      display: flex;
      align-items: center;
      gap: 8px;
      padding: 4px 16px;
      border-bottom: 1px solid var(--mat-sys-outline-variant);
      &:last-child {
        border-bottom: none;
      }
    }
    .icon {
      color: var(--mat-sys-primary);
    }
    .name {
      flex: 1;
    }
  `,
})
export class CategoriesPage {
  private readonly api = inject(CatalogApi);
  private readonly dialog = inject(MatDialog);
  private readonly snackBar = inject(MatSnackBar);

  private readonly categories = signal<Category[]>([]);
  protected readonly tree = computed(() => flattenTree(this.categories()));

  constructor() {
    this.load();
  }

  protected hasChildren(category: Category): boolean {
    return this.categories().some((other) => other.parentId === category.id);
  }

  protected add(parent: Category | null): void {
    this.dialog
      .open(CategoryDialog, { data: parent })
      .afterClosed()
      .pipe(filter(Boolean))
      .subscribe((category: Category) => {
        this.snackBar.open(`${category.pathName} added`, undefined, { duration: 3000 });
        this.load();
      });
  }

  private load(): void {
    this.api.categories().subscribe((categories) => this.categories.set(categories));
  }
}
