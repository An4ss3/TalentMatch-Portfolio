import { Injectable, inject, signal } from '@angular/core';
import { MatSnackBar } from '@angular/material/snack-bar';
import { Observable } from 'rxjs';

import { NotificationsApi } from './api';
import { errorMessage } from './http';
import { Page } from './models';

/** Success / error feedback (Material snackbar). */
@Injectable({ providedIn: 'root' })
export class Notifier {
  private readonly snackBar = inject(MatSnackBar);

  success(message: string): void {
    this.snackBar.open(message, 'OK', { duration: 3500, panelClass: 'snack-success' });
  }

  error(error: unknown): void {
    const message = typeof error === 'string' ? error : errorMessage(error);
    this.snackBar.open(message, 'Close', { duration: 6000, panelClass: 'snack-error' });
  }
}

/** Unread notification count shown in the toolbar badge; refreshed by the shell and the notifications page. */
@Injectable({ providedIn: 'root' })
export class UnreadCounter {
  private readonly api = inject(NotificationsApi);
  readonly count = signal(0);

  refresh(): void {
    this.api.unreadCount().subscribe({ next: (r) => this.count.set(r.count), error: () => undefined });
  }
}

/**
 * State of a server-side paginated list: page, size, sort, filters, loading and error.
 * Each list page creates one with its loader function.
 */
export class PagedList<T> {
  readonly items = signal<T[]>([]);
  readonly total = signal(0);
  readonly loading = signal(false);
  readonly error = signal<string | null>(null);
  page = 0;
  size: number;
  sort: string | null;
  filters: Record<string, string | number | boolean | null | undefined> = {};

  constructor(
    private readonly loader: (query: Record<string, string | number | boolean | null | undefined>) => Observable<Page<T>>,
    options: { size?: number; sort?: string | null } = {},
  ) {
    this.size = options.size ?? 10;
    this.sort = options.sort ?? null;
  }

  load(): void {
    this.loading.set(true);
    this.error.set(null);
    this.loader({ ...this.filters, page: this.page, size: this.size, sort: this.sort }).subscribe({
      next: (result) => {
        this.items.set(result.content);
        this.total.set(result.totalElements);
        this.loading.set(false);
      },
      error: (e) => {
        this.items.set([]);
        this.total.set(0);
        this.error.set(errorMessage(e));
        this.loading.set(false);
      },
    });
  }

  /** New filters: back to the first page. */
  search(filters: Record<string, string | number | boolean | null | undefined>): void {
    this.filters = filters;
    this.page = 0;
    this.load();
  }

  pageChange(event: { pageIndex: number; pageSize: number }): void {
    this.page = event.pageIndex;
    this.size = event.pageSize;
    this.load();
  }

  sortChange(event: { active: string; direction: string }): void {
    this.sort = event.direction ? `${event.active},${event.direction}` : null;
    this.page = 0;
    this.load();
  }
}
