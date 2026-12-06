import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { ActivatedRoute, RouterLink } from '@angular/router';

import { DashboardApi } from '../../core/api';
import { AuthService } from '../../core/auth.service';
import { errorMessage } from '../../core/http';
import { Dashboard, Role } from '../../core/models';
import { ChartView } from '../../shared/chart';
import { PageHeader } from '../../shared/ui';

interface Shortcut {
  label: string;
  icon: string;
  link: string;
  query?: Record<string, string>;
}

const SHORTCUTS: Record<Role, Shortcut[]> = {
  ADMIN: [
    { label: 'Manage users', icon: 'group', link: '/users' },
    { label: 'Supervise job offers', icon: 'work', link: '/jobs' },
    { label: 'Supervise applications', icon: 'assignment', link: '/applications' },
    { label: 'Audit log', icon: 'history', link: '/audit' },
  ],
  RECRUITER: [
    { label: 'New job offer', icon: 'add_circle', link: '/jobs/new' },
    { label: 'Applications to review', icon: 'inbox', link: '/applications', query: { status: 'SUBMITTED' } },
    { label: 'Upcoming interviews', icon: 'event', link: '/interviews', query: { status: 'SCHEDULED' } },
    { label: 'My job offers', icon: 'work', link: '/jobs' },
  ],
  CANDIDATE: [
    { label: 'Browse jobs', icon: 'travel_explore', link: '/jobs' },
    { label: 'My applications', icon: 'assignment', link: '/applications' },
    { label: 'My interviews', icon: 'event', link: '/interviews', query: { status: 'SCHEDULED' } },
    { label: 'Update my profile', icon: 'badge', link: '/account' },
  ],
};

const ICONS: Record<string, string> = {
  activeUsers: 'group', publishedOffers: 'work', totalApplications: 'assignment', acceptedApplications: 'verified',
  upcomingInterviews: 'event', activeOffers: 'work', receivedApplications: 'inbox', pendingReview: 'hourglass_top',
  submittedApplications: 'send', inProgress: 'sync', unreadNotifications: 'notifications',
};

@Component({
  selector: 'app-dashboard',
  imports: [RouterLink, MatCardModule, MatIconModule, MatButtonModule, MatProgressBarModule, PageHeader, ChartView],
  template: `
    <app-page-header [title]="'Welcome, ' + (auth.user()?.firstName ?? '')" [subtitle]="subtitle()" />
    @if (denied) { <div class="error-box" role="alert">You do not have access to that page.</div> }
    @if (loading()) { <mat-progress-bar mode="indeterminate" /> }
    @if (error()) { <div class="error-box" role="alert">{{ error() }}</div> }
    @if (data(); as d) {
      <section class="kpi-grid">
        @for (kpi of d.indicators; track kpi.key) {
          <mat-card class="kpi">
            <mat-icon>{{ icon(kpi.key) }}</mat-icon>
            <div>
              <div class="kpi-value">{{ kpi.value }}</div>
              <div class="kpi-label">{{ kpi.label }}</div>
            </div>
          </mat-card>
        }
      </section>
      <section class="chart-grid">
        @for (chart of d.charts; track chart.key) {
          <mat-card class="panel">
            <h2>{{ chart.label }}</h2>
            <app-chart [type]="chart.type" [label]="chart.label" [points]="chart.points" />
          </mat-card>
        }
      </section>
    }
    <h2 class="section-title">Shortcuts</h2>
    <section class="shortcut-grid">
      @for (s of shortcuts(); track s.label) {
        <a mat-stroked-button class="shortcut" [routerLink]="s.link" [queryParams]="s.query">
          <mat-icon>{{ s.icon }}</mat-icon> {{ s.label }}
        </a>
      }
    </section>`,
})
export class DashboardPage implements OnInit {
  protected readonly auth = inject(AuthService);
  private readonly api = inject(DashboardApi);
  protected readonly denied = !!inject(ActivatedRoute).snapshot.queryParamMap.get('denied');
  protected readonly data = signal<Dashboard | null>(null);
  protected readonly loading = signal(true);
  protected readonly error = signal<string | null>(null);
  protected readonly shortcuts = computed(() => SHORTCUTS[this.auth.role() ?? 'CANDIDATE']);
  protected readonly subtitle = computed(() => ({
    ADMIN: 'Platform overview',
    RECRUITER: 'Your recruitment activity',
    CANDIDATE: 'Your applications at a glance',
  })[this.auth.role() ?? 'CANDIDATE']);

  ngOnInit(): void {
    this.api.get().subscribe({
      next: (d) => {
        this.data.set(d);
        this.loading.set(false);
      },
      error: (e) => {
        this.error.set(errorMessage(e));
        this.loading.set(false);
      },
    });
  }

  protected icon(key: string): string {
    return ICONS[key] ?? 'insights';
  }
}
