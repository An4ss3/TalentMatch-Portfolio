import { DatePipe } from '@angular/common';
import { Component, OnInit, inject } from '@angular/core';
import { FormBuilder, ReactiveFormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatPaginatorModule } from '@angular/material/paginator';
import { MatSelectModule } from '@angular/material/select';
import { MatSortModule } from '@angular/material/sort';
import { MatTableModule } from '@angular/material/table';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';

import { ApplicationsApi } from '../../core/api';
import { AuthService } from '../../core/auth.service';
import { APPLICATION_STATUSES, ApplicationSummary, labelOf } from '../../core/models';
import { PagedList } from '../../core/ui-state';
import { ListStatus, PageHeader, StatusChip } from '../../shared/ui';

@Component({
  selector: 'app-application-list',
  imports: [
    ReactiveFormsModule, RouterLink, DatePipe, MatCardModule, MatFormFieldModule, MatInputModule, MatSelectModule,
    MatButtonModule, MatIconModule, MatTableModule, MatSortModule, MatPaginatorModule, PageHeader, StatusChip, ListStatus,
  ],
  template: `
    <app-page-header [title]="auth.hasRole('CANDIDATE') ? 'My applications' : 'Applications'" [subtitle]="subtitle" />
    <mat-card class="panel">
      <form class="filters" [formGroup]="filters" (ngSubmit)="search()">
        <mat-form-field class="grow">
          <mat-label>Keyword</mat-label>
          <input matInput formControlName="q" [placeholder]="auth.hasRole('CANDIDATE') ? 'Job title or reference' : 'Candidate, email, job...'" />
          <mat-icon matSuffix>search</mat-icon>
        </mat-form-field>
        <mat-form-field>
          <mat-label>Status</mat-label>
          <mat-select formControlName="status">
            <mat-option [value]="null">All</mat-option>
            @for (s of statuses; track s) { <mat-option [value]="s">{{ label(s) }}</mat-option> }
          </mat-select>
        </mat-form-field>
        <mat-form-field>
          <mat-label>Submitted from</mat-label>
          <input matInput type="date" formControlName="from" />
        </mat-form-field>
        <mat-form-field>
          <mat-label>Submitted to</mat-label>
          <input matInput type="date" formControlName="to" />
        </mat-form-field>
        <div class="filter-actions">
          <button mat-flat-button type="submit">Search</button>
          <button mat-button type="button" (click)="reset()">Reset</button>
        </div>
      </form>
      @if (filters.value.jobId) {
        <p class="muted">Filtered on one job offer. <a routerLink="/applications" (click)="clearJob()">Show all</a></p>
      }

      <app-list-status [loading]="list.loading()" [error]="list.error()" [empty]="list.items().length === 0"
                       emptyMessage="No application matches your search." />
      @if (list.items().length) {
        <div class="table-wrap">
          <table mat-table [dataSource]="list.items()" matSort matSortActive="submittedAt" matSortDirection="desc"
                 (matSortChange)="list.sortChange($event)">
            <ng-container matColumnDef="candidateName">
              <th mat-header-cell *matHeaderCellDef mat-sort-header>Candidate</th>
              <td mat-cell *matCellDef="let a">{{ a.candidateName }}<div class="muted small">{{ a.candidateEmail }}</div></td>
            </ng-container>
            <ng-container matColumnDef="jobTitle">
              <th mat-header-cell *matHeaderCellDef mat-sort-header>Job offer</th>
              <td mat-cell *matCellDef="let a">{{ a.jobTitle }}<div class="muted small">{{ a.jobReference }}</div></td>
            </ng-container>
            <ng-container matColumnDef="status">
              <th mat-header-cell *matHeaderCellDef mat-sort-header>Status</th>
              <td mat-cell *matCellDef="let a"><app-status-chip [value]="a.status" /></td>
            </ng-container>
            <ng-container matColumnDef="submittedAt">
              <th mat-header-cell *matHeaderCellDef mat-sort-header>Submitted</th>
              <td mat-cell *matCellDef="let a">{{ a.submittedAt | date: 'mediumDate' }}</td>
            </ng-container>
            <ng-container matColumnDef="updatedAt">
              <th mat-header-cell *matHeaderCellDef mat-sort-header>Last update</th>
              <td mat-cell *matCellDef="let a">{{ a.updatedAt | date: 'medium' }}</td>
            </ng-container>
            <ng-container matColumnDef="actions">
              <th mat-header-cell *matHeaderCellDef></th>
              <td mat-cell *matCellDef="let a">
                <a mat-icon-button [routerLink]="['/applications', a.id]" aria-label="Open"><mat-icon>chevron_right</mat-icon></a>
              </td>
            </ng-container>
            <tr mat-header-row *matHeaderRowDef="columns"></tr>
            <tr mat-row *matRowDef="let row; columns: columns" class="clickable" (click)="open(row)"></tr>
          </table>
        </div>
      }
      <mat-paginator [length]="list.total()" [pageIndex]="list.page" [pageSize]="list.size" [pageSizeOptions]="[10, 20, 50]"
                     (page)="list.pageChange($event)" />
    </mat-card>`,
})
export class ApplicationListPage implements OnInit {
  protected readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);
  private readonly api = inject(ApplicationsApi);
  protected readonly label = labelOf;
  protected readonly statuses = APPLICATION_STATUSES;
  protected readonly list = new PagedList<ApplicationSummary>((q) => this.api.search(q));
  protected readonly filters = inject(FormBuilder).group({
    q: [''], status: [null as string | null], from: [''], to: [''], jobId: [null as string | null],
  });
  protected readonly columns = this.auth.hasRole('CANDIDATE')
    ? ['jobTitle', 'status', 'submittedAt', 'updatedAt', 'actions']
    : ['candidateName', 'jobTitle', 'status', 'submittedAt', 'updatedAt', 'actions'];
  protected readonly subtitle = this.auth.hasRole('CANDIDATE') ? 'Track the progress of your applications'
    : this.auth.hasRole('RECRUITER') ? 'Applications received for your offers' : 'All applications (read-only supervision)';

  ngOnInit(): void {
    const params = this.route.snapshot.queryParamMap;
    this.filters.patchValue({ q: params.get('q') ?? '', status: params.get('status'), jobId: params.get('jobId') });
    this.search();
  }

  search(): void {
    this.list.search(this.filters.getRawValue());
  }

  reset(): void {
    this.filters.reset({ q: '', status: null, from: '', to: '', jobId: this.filters.value.jobId ?? null });
    this.search();
  }

  clearJob(): void {
    this.filters.patchValue({ jobId: null });
    this.search();
  }

  open(a: ApplicationSummary): void {
    this.router.navigate(['/applications', a.id]);
  }
}
