import { BreakpointObserver } from '@angular/cdk/layout';
import { Component, OnDestroy, OnInit, computed, inject } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { MatBadgeModule } from '@angular/material/badge';
import { MatButtonModule } from '@angular/material/button';
import { MatDividerModule } from '@angular/material/divider';
import { MatIconModule } from '@angular/material/icon';
import { MatListModule } from '@angular/material/list';
import { MatMenuModule } from '@angular/material/menu';
import { MatSidenavModule } from '@angular/material/sidenav';
import { MatToolbarModule } from '@angular/material/toolbar';
import { NavigationEnd, Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { filter, map } from 'rxjs';

import { AuthService } from '../core/auth.service';
import { Role, labelOf } from '../core/models';
import { UnreadCounter } from '../core/ui-state';

interface NavItem {
  label: string;
  icon: string;
  link: string;
  roles: Role[];
}

const NAV: NavItem[] = [
  { label: 'Dashboard', icon: 'dashboard', link: '/dashboard', roles: ['ADMIN', 'RECRUITER', 'CANDIDATE'] },
  { label: 'Users', icon: 'group', link: '/users', roles: ['ADMIN'] },
  { label: 'Job offers', icon: 'work', link: '/jobs', roles: ['ADMIN'] },
  { label: 'My job offers', icon: 'work', link: '/jobs', roles: ['RECRUITER'] },
  { label: 'Browse jobs', icon: 'travel_explore', link: '/jobs', roles: ['CANDIDATE'] },
  { label: 'Applications', icon: 'assignment', link: '/applications', roles: ['ADMIN', 'RECRUITER'] },
  { label: 'My applications', icon: 'assignment', link: '/applications', roles: ['CANDIDATE'] },
  { label: 'Interviews', icon: 'event', link: '/interviews', roles: ['ADMIN', 'RECRUITER', 'CANDIDATE'] },
  { label: 'Audit log', icon: 'history', link: '/audit', roles: ['ADMIN'] },
  { label: 'Notifications', icon: 'notifications', link: '/notifications', roles: ['ADMIN', 'RECRUITER', 'CANDIDATE'] },
  { label: 'My profile', icon: 'badge', link: '/account', roles: ['CANDIDATE'] },
];

@Component({
  selector: 'app-shell',
  imports: [
    RouterOutlet, RouterLink, RouterLinkActive, MatSidenavModule, MatToolbarModule, MatListModule, MatIconModule,
    MatButtonModule, MatBadgeModule, MatMenuModule, MatDividerModule,
  ],
  template: `
    <mat-sidenav-container class="shell">
      <mat-sidenav #nav class="sidebar" [mode]="mobile() ? 'over' : 'side'" [opened]="!mobile()">
        <div class="brand"><mat-icon>hub</mat-icon> TalentMatch</div>
        <mat-nav-list>
          @for (item of items(); track item.label) {
            <a mat-list-item [routerLink]="item.link" routerLinkActive="active" (click)="mobile() && nav.close()">
              <mat-icon matListItemIcon>{{ item.icon }}</mat-icon>
              <span matListItemTitle>{{ item.label }}</span>
            </a>
          }
        </mat-nav-list>
      </mat-sidenav>
      <mat-sidenav-content>
        <mat-toolbar class="topbar">
          @if (mobile()) {
            <button mat-icon-button (click)="nav.toggle()" aria-label="Toggle navigation"><mat-icon>menu</mat-icon></button>
          }
          <span class="spacer"></span>
          <button mat-icon-button routerLink="/notifications" aria-label="Notifications"
                  [matBadge]="unread.count() || null" matBadgeColor="warn">
            <mat-icon>notifications</mat-icon>
          </button>
          <button mat-button [matMenuTriggerFor]="account" class="account-button">
            <mat-icon>account_circle</mat-icon>
            <span class="hide-mobile">{{ auth.user()?.firstName }} {{ auth.user()?.lastName }}</span>
          </button>
          <mat-menu #account="matMenu">
            <div class="menu-header">
              <strong>{{ auth.user()?.email }}</strong>
              <span class="muted">{{ roleLabel() }}</span>
            </div>
            <mat-divider />
            <button mat-menu-item routerLink="/account"><mat-icon>settings</mat-icon>Account settings</button>
            <button mat-menu-item (click)="auth.logout()"><mat-icon>logout</mat-icon>Log out</button>
          </mat-menu>
        </mat-toolbar>
        <main class="content"><router-outlet /></main>
      </mat-sidenav-content>
    </mat-sidenav-container>`,
})
export class Shell implements OnInit, OnDestroy {
  protected readonly auth = inject(AuthService);
  protected readonly unread = inject(UnreadCounter);
  private readonly router = inject(Router);
  private timer?: ReturnType<typeof setInterval>;

  protected readonly mobile = toSignal(
    inject(BreakpointObserver).observe('(max-width: 900px)').pipe(map((r) => r.matches)), { initialValue: false });
  protected readonly items = computed(() => NAV.filter((i) => this.auth.hasRole(...i.roles) && !!this.auth.role()));
  protected readonly roleLabel = computed(() => labelOf(this.auth.role()));

  ngOnInit(): void {
    this.unread.refresh();
    this.timer = setInterval(() => this.unread.refresh(), 30000);
    this.router.events.pipe(filter((e) => e instanceof NavigationEnd)).subscribe(() => this.unread.refresh());
  }

  ngOnDestroy(): void {
    clearInterval(this.timer);
  }
}
