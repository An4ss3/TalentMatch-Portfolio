import { DatePipe } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatButtonToggleModule } from '@angular/material/button-toggle';
import { MatCardModule } from '@angular/material/card';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatPaginatorModule } from '@angular/material/paginator';
import { MatSelectModule } from '@angular/material/select';
import { MatTableModule } from '@angular/material/table';
import { ActivatedRoute, RouterLink } from '@angular/router';

import { InterviewsApi } from '../../core/api';
import { AuthService } from '../../core/auth.service';
import { INTERVIEW_STATUSES, Interview, labelOf } from '../../core/models';
import { PagedList } from '../../core/ui-state';
import { ListStatus, PageHeader, StatusChip } from '../../shared/ui';

type Period = 'upcoming' | 'past' | 'all';

function isoDate(d: Date): string {
  return d.toISOString().slice(0, 10);
}

@Component({
  selector: 'app-interview-list',
  imports: [
    ReactiveFormsModule, RouterLink, DatePipe, MatCardModule, MatFormFieldModule, MatSelectModule, MatButtonModule,
    MatButtonToggleModule, MatIconModule, MatTableModule, MatPaginatorModule, PageHeader, StatusChip, ListStatus,
  ],
  template: `
    <app-page-header [title]="auth.hasRole('CANDIDATE') ? 'My interviews' : 'Interviews'" [subtitle]="subtitle" />
    <mat-card class="panel">
      <form class="filters" [formGroup]="filters">
        <mat-button-toggle-group [value]="period()" (change)="setPeriod($event.value)" aria-label="Period">
          <mat-button-toggle value="upcoming">Upcoming</mat-button-toggle>
          <mat-button-toggle value="past">Past</mat-button-toggle>
          <mat-button-toggle value="all">All</mat-button-toggle>
        </mat-button-toggle-group>
        <mat-form-field>
          <mat-label>Status</mat-label>
          <mat-select formControlName="status" (selectionChange)="search()">
            <mat-option [value]="null">All</mat-option>
            @for (s of statuses; track s) { <mat-option [value]="s">{{ label(s) }}</mat-option> }
          </mat-select>
        </mat-form-field>
      </form>

      <app-list-status [loading]="list.loading()" [error]="list.error()" [empty]="list.items().length === 0"
                       emptyMessage="No interview for this period." />
      @if (list.items().length) {
        <div class="table-wrap">
          <table mat-table [dataSource]="list.items()">
            <ng-container matColumnDef="when">
              <th mat-header-cell *matHeaderCellDef>Date</th>
              <td mat-cell *matCellDef="let i"><strong>{{ i.scheduledAt | date: 'EEE d MMM y, HH:mm' }}</strong>
                <div class="muted small">{{ i.durationMinutes }} min · {{ label(i.type) }}</div></td>
            </ng-container>
            <ng-container matColumnDef="candidate">
              <th mat-header-cell *matHeaderCellDef>Candidate</th>
              <td mat-cell *matCellDef="let i">{{ i.candidateName }}</td>
            </ng-container>
            <ng-container matColumnDef="job">
              <th mat-header-cell *matHeaderCellDef>Job offer</th>
              <td mat-cell *matCellDef="let i">{{ i.jobTitle }}<div class="muted small">{{ i.jobReference }}</div></td>
            </ng-container>
            <ng-container matColumnDef="where">
              <th mat-header-cell *matHeaderCellDef>Location / link</th>
              <td mat-cell *matCellDef="let i">{{ i.locationOrLink || '—' }}<div class="muted small">{{ i.interviewerName }}</div></td>
            </ng-container>
            <ng-container matColumnDef="status">
              <th mat-header-cell *matHeaderCellDef>Status</th>
              <td mat-cell *matCellDef="let i"><app-status-chip [value]="i.status" /></td>
            </ng-container>
            <ng-container matColumnDef="rating">
              <th mat-header-cell *matHeaderCellDef>Rating</th>
              <td mat-cell *matCellDef="let i">{{ i.rating !== null ? i.rating + '/5' : '—' }}</td>
            </ng-container>
            <ng-container matColumnDef="actions">
              <th mat-header-cell *matHeaderCellDef></th>
              <td mat-cell *matCellDef="let i">
                <a mat-button [routerLink]="['/applications', i.applicationId]">Application</a>
              </td>
            </ng-container>
            <tr mat-header-row *matHeaderRowDef="columns"></tr>
            <tr mat-row *matRowDef="let row; columns: columns"></tr>
          </table>
        </div>
      }
      <mat-paginator [length]="list.total()" [pageIndex]="list.page" [pageSize]="list.size" [pageSizeOptions]="[10, 20, 50]"
                     (page)="list.pageChange($event)" />
    </mat-card>`,
})
export class InterviewListPage implements OnInit {
  protected readonly auth = inject(AuthService);
  private readonly api = inject(InterviewsApi);
  private readonly route = inject(ActivatedRoute);
  protected readonly label = labelOf;
  protected readonly statuses = INTERVIEW_STATUSES;
  protected readonly period = signal<Period>('upcoming');
  protected readonly list = new PagedList<Interview>((q) => this.api.search(q));
  protected readonly filters = inject(FormBuilder).group({ status: [null as string | null] });
  protected readonly columns = this.auth.hasRole('CANDIDATE')
    ? ['when', 'job', 'where', 'status', 'actions']
    : ['when', 'candidate', 'job', 'where', 'status', 'rating', 'actions'];
  protected readonly subtitle = this.auth.hasRole('CANDIDATE') ? 'Your upcoming and past interviews'
    : this.auth.hasRole('RECRUITER') ? 'Interviews for your offers' : 'All interviews (read-only supervision)';

  ngOnInit(): void {
    this.filters.patchValue({ status: this.route.snapshot.queryParamMap.get('status') });
    this.search();
  }

  setPeriod(period: Period): void {
    this.period.set(period);
    this.search();
  }

  search(): void {
    const today = new Date();
    const period = this.period();
    this.list.sort = period === 'past' ? 'scheduledAt,desc' : 'scheduledAt,asc';
    this.list.search({
      status: this.filters.value.status,
      from: period === 'upcoming' ? isoDate(today) : null,
      to: period === 'past' ? isoDate(today) : null, // day filters: today's interviews appear in both views
    });
  }
}
