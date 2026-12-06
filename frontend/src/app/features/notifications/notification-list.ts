import { DatePipe } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatButtonToggleModule } from '@angular/material/button-toggle';
import { MatCardModule } from '@angular/material/card';
import { MatIconModule } from '@angular/material/icon';
import { MatPaginatorModule } from '@angular/material/paginator';
import { Router } from '@angular/router';

import { NotificationsApi } from '../../core/api';
import { AppNotification } from '../../core/models';
import { Notifier, PagedList, UnreadCounter } from '../../core/ui-state';
import { ListStatus, PageHeader } from '../../shared/ui';

const ICONS: Record<string, string> = {
  APPLICATION_SUBMITTED: 'inbox', APPLICATION_STATUS_CHANGED: 'published_with_changes', INTERVIEW_SCHEDULED: 'event',
  INTERVIEW_RESCHEDULED: 'update', INTERVIEW_CANCELLED: 'event_busy',
};

@Component({
  selector: 'app-notification-list',
  imports: [DatePipe, MatCardModule, MatButtonModule, MatButtonToggleModule, MatIconModule, MatPaginatorModule, PageHeader, ListStatus],
  template: `
    <app-page-header title="Notifications" subtitle="Important events about your applications, offers and interviews">
      <button mat-stroked-button (click)="markAllRead()" [disabled]="unread.count() === 0"><mat-icon>done_all</mat-icon> Mark all as read</button>
    </app-page-header>
    <mat-card class="panel">
      <mat-button-toggle-group [value]="unreadOnly() ? 'unread' : 'all'" (change)="filter($event.value === 'unread')">
        <mat-button-toggle value="all">All</mat-button-toggle>
        <mat-button-toggle value="unread">Unread ({{ unread.count() }})</mat-button-toggle>
      </mat-button-toggle-group>
      <app-list-status [loading]="list.loading()" [error]="list.error()" [empty]="list.items().length === 0"
                       emptyMessage="No notification." />
      <ul class="notification-list">
        @for (n of list.items(); track n.id) {
          <li [class.unread]="!n.read">
            <mat-icon>{{ icon(n.type) }}</mat-icon>
            <button class="notification-body" type="button" (click)="open(n)">
              <span>{{ n.message }}</span>
              <span class="muted small">{{ n.createdAt | date: 'medium' }}</span>
            </button>
            @if (!n.read) { <button mat-icon-button (click)="markRead(n)" aria-label="Mark as read" title="Mark as read"><mat-icon>check</mat-icon></button> }
            <button mat-icon-button (click)="remove(n)" aria-label="Delete" title="Delete"><mat-icon>delete_outline</mat-icon></button>
          </li>
        }
      </ul>
      <mat-paginator [length]="list.total()" [pageIndex]="list.page" [pageSize]="list.size" [pageSizeOptions]="[10, 20, 50]"
                     (page)="list.pageChange($event)" />
    </mat-card>`,
})
export class NotificationListPage implements OnInit {
  private readonly api = inject(NotificationsApi);
  private readonly router = inject(Router);
  private readonly notifier = inject(Notifier);
  protected readonly unread = inject(UnreadCounter);
  protected readonly unreadOnly = signal(false);
  protected readonly list = new PagedList<AppNotification>((q) => this.api.list(q));

  ngOnInit(): void {
    this.list.load();
  }

  protected icon(type: string): string {
    return ICONS[type] ?? 'notifications';
  }

  filter(unreadOnly: boolean): void {
    this.unreadOnly.set(unreadOnly);
    this.list.search({ unreadOnly });
  }

  open(n: AppNotification): void {
    const go = () => n.link && this.router.navigateByUrl(n.link);
    if (n.read) {
      go();
      return;
    }
    this.api.markRead(n.id).subscribe({ next: () => { this.unread.refresh(); go(); }, error: () => go() });
  }

  markRead(n: AppNotification): void {
    this.api.markRead(n.id).subscribe({ next: () => this.refresh(), error: (e) => this.notifier.error(e) });
  }

  markAllRead(): void {
    this.api.markAllRead().subscribe({
      next: (r) => {
        this.notifier.success(`${r.updated} notification(s) marked as read`);
        this.refresh();
      },
      error: (e) => this.notifier.error(e),
    });
  }

  remove(n: AppNotification): void {
    this.api.delete(n.id).subscribe({
      next: () => {
        this.notifier.success('Notification deleted');
        this.refresh();
      },
      error: (e) => this.notifier.error(e),
    });
  }

  private refresh(): void {
    this.list.load();
    this.unread.refresh();
  }
}
