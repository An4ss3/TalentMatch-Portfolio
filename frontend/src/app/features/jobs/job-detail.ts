import { DatePipe } from '@angular/common';
import { Component, OnInit, computed, inject, input, signal } from '@angular/core';
import { FormControl, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatDialog } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { Router, RouterLink } from '@angular/router';
import { Observable } from 'rxjs';

import { ApplicationsApi, JobsApi } from '../../core/api';
import { AuthService } from '../../core/auth.service';
import { errorMessage } from '../../core/http';
import { JobOffer, JobStatus, labelOf } from '../../core/models';
import { Notifier } from '../../core/ui-state';
import { ConfirmData, ConfirmDialog, PageHeader, StatusChip } from '../../shared/ui';

@Component({
  selector: 'app-job-detail',
  imports: [
    RouterLink, DatePipe, ReactiveFormsModule, MatCardModule, MatButtonModule, MatIconModule,
    MatFormFieldModule, MatInputModule, MatProgressBarModule, PageHeader, StatusChip,
  ],
  template: `
    @if (loading()) { <mat-progress-bar mode="indeterminate" /> }
    @if (error()) { <div class="error-box" role="alert">{{ error() }}</div> }
    @if (job(); as j) {
      <app-page-header [title]="j.title" [subtitle]="j.reference + ' · ' + j.location">
        <a mat-button routerLink="/jobs"><mat-icon>arrow_back</mat-icon> Back</a>
        @if (isOwner()) {
          @if (j.status !== 'CLOSED') { <a mat-stroked-button [routerLink]="['/jobs', j.id, 'edit']"><mat-icon>edit</mat-icon> Edit</a> }
          @if (j.status === 'DRAFT') { <button mat-flat-button (click)="changeStatus('PUBLISHED')"><mat-icon>publish</mat-icon> Publish</button> }
          <button mat-stroked-button class="danger-text" (click)="remove()"><mat-icon>delete</mat-icon> Delete</button>
        }
        @if ((isOwner() || auth.hasRole('ADMIN')) && j.status === 'PUBLISHED') {
          <button mat-stroked-button (click)="changeStatus('CLOSED')"><mat-icon>lock</mat-icon> Close</button>
        }
        @if (!auth.hasRole('CANDIDATE')) {
          <a mat-stroked-button routerLink="/applications" [queryParams]="{ jobId: j.id }"><mat-icon>assignment</mat-icon> Applications</a>
        }
      </app-page-header>

      <div class="detail-grid">
        <mat-card class="panel">
          <h2>Description</h2>
          <p class="pre-line">{{ j.description }}</p>
        </mat-card>
        <mat-card class="panel">
          <h2>Details</h2>
          <dl class="facts">
            <dt>Status</dt><dd><app-status-chip [value]="j.status" /></dd>
            <dt>Contract</dt><dd>{{ label(j.contractType) }}</dd>
            <dt>Work mode</dt><dd>{{ label(j.workMode) }}</dd>
            <dt>Department</dt><dd>{{ j.department || '—' }}</dd>
            <dt>Salary</dt>
            <dd>@if (j.salaryMin !== null || j.salaryMax !== null) {
              {{ j.salaryMin ?? '?' }} – {{ j.salaryMax ?? '?' }} MAD / month } @else { — }</dd>
            <dt>Positions</dt><dd>{{ j.positions }}</dd>
            <dt>Deadline</dt><dd>{{ j.deadline ? (j.deadline | date: 'mediumDate') : 'None' }}</dd>
            <dt>Published</dt><dd>{{ j.publishedAt ? (j.publishedAt | date: 'mediumDate') : 'Not yet' }}</dd>
            <dt>Recruiter</dt><dd>{{ j.recruiterName }}</dd>
          </dl>
        </mat-card>
      </div>

      @if (auth.hasRole('CANDIDATE')) {
        <mat-card class="panel">
          @if (myApplicationId(); as appId) {
            <p>You have already applied to this offer. <a [routerLink]="['/applications', appId]">Track your application</a></p>
          } @else if (j.openForApplications) {
            <h2>Apply to this offer</h2>
            <mat-form-field class="full">
              <mat-label>Cover letter (optional)</mat-label>
              <textarea matInput rows="5" [formControl]="coverLetter" maxlength="4000"></textarea>
              <mat-hint align="end">{{ coverLetter.value?.length ?? 0 }} / 4000</mat-hint>
            </mat-form-field>
            <button mat-flat-button (click)="apply()" [disabled]="busy()"><mat-icon>send</mat-icon> Submit my application</button>
          } @else {
            <p class="muted">This offer no longer accepts applications.</p>
          }
        </mat-card>
      }
    }`,
})
export class JobDetailPage implements OnInit {
  readonly id = input.required<string>();
  protected readonly auth = inject(AuthService);
  private readonly jobs = inject(JobsApi);
  private readonly applications = inject(ApplicationsApi);
  private readonly dialog = inject(MatDialog);
  private readonly notifier = inject(Notifier);
  private readonly router = inject(Router);
  protected readonly label = labelOf;
  protected readonly job = signal<JobOffer | null>(null);
  protected readonly loading = signal(true);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly myApplicationId = signal<number | null>(null);
  protected readonly coverLetter = new FormControl('', Validators.maxLength(4000));
  protected readonly isOwner = computed(() => this.auth.hasRole('RECRUITER') && this.job()?.recruiterId === this.auth.user()?.id);

  ngOnInit(): void {
    this.jobs.get(+this.id()).subscribe({
      next: (j) => {
        this.job.set(j);
        this.loading.set(false);
      },
      error: (e) => {
        this.error.set(errorMessage(e));
        this.loading.set(false);
      },
    });
    if (this.auth.hasRole('CANDIDATE')) {
      this.applications.search({ jobId: this.id(), size: 1 }).subscribe((p) => this.myApplicationId.set(p.content[0]?.id ?? null));
    }
  }

  changeStatus(status: JobStatus): void {
    const publish = status === 'PUBLISHED';
    this.confirm({
      title: publish ? 'Publish this offer?' : 'Close this offer?',
      message: publish ? 'Candidates will be able to see it and apply.'
        : 'No new application will be accepted. Existing applications stay processable.',
      confirmLabel: publish ? 'Publish' : 'Close offer',
    }, () => this.jobs.changeStatus(this.job()!.id, status), (j) => {
      this.job.set(j as JobOffer);
      this.notifier.success(publish ? 'Offer published' : 'Offer closed');
    });
  }

  remove(): void {
    this.confirm({ title: 'Delete this offer?', message: 'This cannot be undone. Offers with applications must be closed instead.',
      confirmLabel: 'Delete', danger: true }, () => this.jobs.delete(this.job()!.id), () => {
      this.notifier.success('Offer deleted');
      this.router.navigate(['/jobs']);
    });
  }

  apply(): void {
    this.busy.set(true);
    this.applications.apply(this.job()!.id, this.coverLetter.value?.trim() || null).subscribe({
      next: (d) => {
        this.notifier.success('Application submitted');
        this.router.navigate(['/applications', d.application.id]);
      },
      error: (e) => {
        this.busy.set(false);
        this.notifier.error(e);
      },
    });
  }

  private confirm(data: ConfirmData, action: () => Observable<unknown>, done: (result: unknown) => void): void {
    this.dialog.open(ConfirmDialog, { data, width: '440px' }).afterClosed().subscribe((ok) => {
      if (ok) {
        action().subscribe({ next: done, error: (e) => this.notifier.error(e) });
      }
    });
  }
}
