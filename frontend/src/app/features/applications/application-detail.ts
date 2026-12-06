import { DatePipe } from '@angular/common';
import { Component, OnInit, computed, inject, input, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatDialog } from '@angular/material/dialog';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { RouterLink } from '@angular/router';
import { Observable } from 'rxjs';

import { ApplicationsApi, InterviewsApi } from '../../core/api';
import { AuthService } from '../../core/auth.service';
import { errorMessage } from '../../core/http';
import { ApplicationDetail, ApplicationStatus, Interview, labelOf } from '../../core/models';
import { Notifier } from '../../core/ui-state';
import { ConfirmData, ConfirmDialog, EmptyState, PageHeader, StatusChip } from '../../shared/ui';
import { CompleteInterviewDialog, InterviewDialog } from '../interviews/interview-dialogs';

interface TransitionAction {
  status: ApplicationStatus;
  label: string;
  icon: string;
  dialog: ConfirmData;
  style: 'flat' | 'stroked' | 'danger';
}

const ACTIONS: Record<string, Omit<TransitionAction, 'status'>> = {
  IN_REVIEW: { label: 'Start review', icon: 'rate_review', style: 'flat',
    dialog: { title: 'Start the review?', message: 'The candidate will be notified that the application is in review.' } },
  ACCEPTED: { label: 'Accept', icon: 'check_circle', style: 'flat',
    dialog: { title: 'Accept this candidate?', message: 'This decision is final and fills one position of the offer.',
      confirmLabel: 'Accept', commentLabel: 'Comment (optional)' } },
  REJECTED: { label: 'Reject', icon: 'cancel', style: 'danger',
    dialog: { title: 'Reject this application?', message: 'This decision is final. Scheduled interviews will be cancelled.',
      confirmLabel: 'Reject', danger: true, commentLabel: 'Reason (required)', commentRequired: true } },
  WITHDRAWN: { label: 'Withdraw my application', icon: 'undo', style: 'danger',
    dialog: { title: 'Withdraw your application?', message: 'This cannot be undone. Scheduled interviews will be cancelled.',
      confirmLabel: 'Withdraw', danger: true, commentLabel: 'Reason (optional)' } },
};

@Component({
  selector: 'app-application-detail',
  imports: [RouterLink, DatePipe, MatCardModule, MatButtonModule, MatIconModule, MatProgressBarModule, PageHeader,
    StatusChip, EmptyState],
  template: `
    @if (loading()) { <mat-progress-bar mode="indeterminate" /> }
    @if (error()) { <div class="error-box" role="alert">{{ error() }}</div> }
    @if (detail(); as d) {
      <app-page-header [title]="d.application.jobTitle"
                       [subtitle]="d.application.jobReference + ' · ' + d.application.candidateName">
        <a mat-button routerLink="/applications"><mat-icon>arrow_back</mat-icon> Back</a>
        @for (a of actions(); track a.status) {
          <button mat-flat-button [class.danger]="a.style === 'danger'" (click)="transition(a)" [disabled]="busy()">
            <mat-icon>{{ a.icon }}</mat-icon> {{ a.label }}
          </button>
        }
        @if (d.canScheduleInterview) {
          <button mat-stroked-button (click)="schedule()"><mat-icon>event</mat-icon> Schedule interview</button>
        }
      </app-page-header>

      <div class="detail-grid">
        <mat-card class="panel">
          <h2>Application</h2>
          <dl class="facts">
            <dt>Status</dt><dd><app-status-chip [value]="d.application.status" /></dd>
            <dt>Candidate</dt>
            <dd>{{ d.application.candidateName }}
              @if (!auth.hasRole('CANDIDATE')) { · <a [routerLink]="['/candidates', d.application.candidateId]">View profile</a> }
            </dd>
            <dt>Email</dt><dd>{{ d.application.candidateEmail }}</dd>
            <dt>Job offer</dt>
            <dd><a [routerLink]="['/jobs', d.application.jobOfferId]">{{ d.application.jobReference }}</a>
              <app-status-chip [value]="d.application.jobStatus" /></dd>
            <dt>Recruiter</dt><dd>{{ d.application.recruiterName }}</dd>
            <dt>Submitted</dt><dd>{{ d.application.submittedAt | date: 'medium' }}</dd>
          </dl>
          <h3>Cover letter</h3>
          <p class="pre-line">{{ d.coverLetter || 'No cover letter.' }}</p>
        </mat-card>

        <mat-card class="panel">
          <h2>Status history</h2>
          <ol class="timeline">
            @for (h of d.history; track $index) {
              <li>
                <app-status-chip [value]="h.toStatus" />
                <div>
                  <div class="small">{{ h.changedAt | date: 'medium' }} · {{ h.changedByName }}</div>
                  @if (h.comment) { <div class="muted small">“{{ h.comment }}”</div> }
                </div>
              </li>
            }
          </ol>
        </mat-card>
      </div>

      <mat-card class="panel">
        <h2>Interviews</h2>
        @if (d.interviews.length === 0) { <app-empty-state icon="event_busy" message="No interview scheduled yet." /> }
        @for (i of d.interviews; track i.id) {
          <div class="interview-row">
            <div>
              <strong>{{ i.scheduledAt | date: 'EEE d MMM y, HH:mm' }}</strong> · {{ i.durationMinutes }} min · {{ label(i.type) }}
              <div class="muted small">{{ i.locationOrLink || 'No location' }} · {{ i.interviewerName }}</div>
              @if (i.rating !== null) { <div class="small">Rating {{ i.rating }}/5 — {{ i.feedback }}</div> }
            </div>
            <div class="row-actions">
              <app-status-chip [value]="i.status" />
              @if (canManage() && i.status === 'SCHEDULED') {
                <button mat-button (click)="reschedule(i)">Reschedule</button>
                <button mat-button (click)="complete(i)" [disabled]="isFuture(i)"
                        [title]="isFuture(i) ? 'Available once the interview has taken place' : ''">Complete</button>
                <button mat-button class="danger-text" (click)="cancel(i)">Cancel</button>
              }
            </div>
          </div>
        }
      </mat-card>
    }`,
})
export class ApplicationDetailPage implements OnInit {
  readonly id = input.required<string>();
  protected readonly auth = inject(AuthService);
  private readonly applications = inject(ApplicationsApi);
  private readonly interviews = inject(InterviewsApi);
  private readonly dialog = inject(MatDialog);
  private readonly notifier = inject(Notifier);
  protected readonly label = labelOf;
  protected readonly detail = signal<ApplicationDetail | null>(null);
  protected readonly loading = signal(true);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);

  /** Buttons come from allowedTransitions computed by the backend for the current user. */
  protected readonly actions = computed<TransitionAction[]>(() =>
    (this.detail()?.allowedTransitions ?? []).filter((s) => ACTIONS[s]).map((s) => ({ status: s, ...ACTIONS[s] })));
  protected readonly canManage = computed(() =>
    this.auth.hasRole('RECRUITER') && this.detail()?.application.recruiterId === this.auth.user()?.id);

  ngOnInit(): void {
    this.reload();
  }

  protected isFuture(i: Interview): boolean {
    return Date.parse(i.scheduledAt) > Date.now();
  }

  transition(action: TransitionAction): void {
    this.dialog.open(ConfirmDialog, { data: action.dialog, width: '460px' }).afterClosed().subscribe((result) => {
      if (result === false || result === undefined) {
        return;
      }
      const comment = typeof result === 'string' && result ? result : null;
      this.run(this.applications.changeStatus(+this.id(), action.status, comment), `Application is now ${labelOf(action.status).toLowerCase()}`);
    });
  }

  schedule(): void {
    this.dialog.open(InterviewDialog, { data: { applicationId: +this.id() }, width: '520px' }).afterClosed()
      .subscribe((i) => i && this.done('Interview scheduled'));
  }

  reschedule(interview: Interview): void {
    this.dialog.open(InterviewDialog, { data: { applicationId: +this.id(), interview }, width: '520px' }).afterClosed()
      .subscribe((i) => i && this.done('Interview rescheduled'));
  }

  complete(interview: Interview): void {
    this.dialog.open(CompleteInterviewDialog, { data: interview, width: '480px' }).afterClosed()
      .subscribe((i) => i && this.done('Interview completed'));
  }

  cancel(interview: Interview): void {
    this.dialog.open(ConfirmDialog, {
      data: { title: 'Cancel this interview?', message: 'The candidate will be notified.', confirmLabel: 'Cancel interview', danger: true },
      width: '440px',
    }).afterClosed().subscribe((ok) => ok && this.run(this.interviews.cancel(interview.id), 'Interview cancelled'));
  }

  private run(call: Observable<unknown>, message: string): void {
    this.busy.set(true);
    call.subscribe({
      next: () => this.done(message),
      error: (e) => {
        this.busy.set(false);
        this.notifier.error(e);
      },
    });
  }

  private done(message: string): void {
    this.notifier.success(message);
    this.reload();
  }

  private reload(): void {
    this.applications.get(+this.id()).subscribe({
      next: (d) => {
        this.detail.set(d);
        this.loading.set(false);
        this.busy.set(false);
      },
      error: (e) => {
        this.error.set(errorMessage(e));
        this.loading.set(false);
        this.busy.set(false);
      },
    });
  }
}
