import { Routes } from '@angular/router';

import { authGuard, guestGuard, roleGuard } from './core/http';
import { Shell } from './layout/shell';

export const routes: Routes = [
  { path: 'login', canActivate: [guestGuard], loadComponent: () => import('./features/auth/auth-pages').then((m) => m.LoginPage) },
  { path: 'register', canActivate: [guestGuard], loadComponent: () => import('./features/auth/auth-pages').then((m) => m.RegisterPage) },
  {
    path: '',
    component: Shell,
    canActivate: [authGuard],
    children: [
      { path: '', pathMatch: 'full', redirectTo: 'dashboard' },
      { path: 'dashboard', title: 'Dashboard', loadComponent: () => import('./features/dashboard/dashboard-page').then((m) => m.DashboardPage) },
      { path: 'jobs', title: 'Job offers', loadComponent: () => import('./features/jobs/job-list').then((m) => m.JobListPage) },
      {
        path: 'jobs/new', title: 'New job offer', canActivate: [roleGuard], data: { roles: ['RECRUITER'] },
        loadComponent: () => import('./features/jobs/job-form').then((m) => m.JobFormPage),
      },
      { path: 'jobs/:id', title: 'Job offer', loadComponent: () => import('./features/jobs/job-detail').then((m) => m.JobDetailPage) },
      {
        path: 'jobs/:id/edit', title: 'Edit job offer', canActivate: [roleGuard], data: { roles: ['RECRUITER'] },
        loadComponent: () => import('./features/jobs/job-form').then((m) => m.JobFormPage),
      },
      { path: 'applications', title: 'Applications', loadComponent: () => import('./features/applications/application-list').then((m) => m.ApplicationListPage) },
      { path: 'applications/:id', title: 'Application', loadComponent: () => import('./features/applications/application-detail').then((m) => m.ApplicationDetailPage) },
      { path: 'interviews', title: 'Interviews', loadComponent: () => import('./features/interviews/interview-list').then((m) => m.InterviewListPage) },
      {
        path: 'candidates/:id', title: 'Candidate profile', canActivate: [roleGuard], data: { roles: ['ADMIN', 'RECRUITER'] },
        loadComponent: () => import('./features/account/candidate-view').then((m) => m.CandidateViewPage),
      },
      {
        path: 'users', title: 'Users', canActivate: [roleGuard], data: { roles: ['ADMIN'] },
        loadComponent: () => import('./features/admin/user-list').then((m) => m.UserListPage),
      },
      {
        path: 'audit', title: 'Audit log', canActivate: [roleGuard], data: { roles: ['ADMIN'] },
        loadComponent: () => import('./features/admin/audit-list').then((m) => m.AuditListPage),
      },
      { path: 'notifications', title: 'Notifications', loadComponent: () => import('./features/notifications/notification-list').then((m) => m.NotificationListPage) },
      { path: 'account', title: 'Account', loadComponent: () => import('./features/account/account-page').then((m) => m.AccountPage) },
    ],
  },
  { path: '**', redirectTo: 'dashboard' },
];
