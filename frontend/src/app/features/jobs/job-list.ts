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
import { Router, RouterLink } from '@angular/router';

import { JobsApi } from '../../core/api';
import { AuthService } from '../../core/auth.service';
import { CONTRACT_TYPES, JOB_STATUSES, JobOffer, WORK_MODES, labelOf } from '../../core/models';
import { PagedList } from '../../core/ui-state';
import { ListStatus, PageHeader, StatusChip } from '../../shared/ui';

@Component({
  selector: 'app-job-list',
  imports: [
    ReactiveFormsModule, RouterLink, DatePipe, MatCardModule, MatFormFieldModule, MatInputModule, MatSelectModule,
    MatButtonModule, MatIconModule, MatTableModule, MatSortModule, MatPaginatorModule, PageHeader, StatusChip, ListStatus,
  ],
  template: `
    <app-page-header [title]="title" [subtitle]="subtitle">
      @if (auth.hasRole('RECRUITER')) {
        <a mat-flat-button routerLink="/jobs/new"><mat-icon>add</mat-icon> New job offer</a>
      }
    </app-page-header>
    <mat-card class="panel">
      <form class="filters" [formGroup]="filters" (ngSubmit)="search()">
        <mat-form-field class="grow">
          <mat-label>Keyword</mat-label>
          <input matInput formControlName="q" placeholder="Title, reference, description..." />
          <mat-icon matSuffix>search</mat-icon>
        </mat-form-field>
        @if (!auth.hasRole('CANDIDATE')) {
          <mat-form-field>
            <mat-label>Status</mat-label>
            <mat-select formControlName="status">
              <mat-option [value]="null">All</mat-option>
              @for (s of statuses; track s) { <mat-option [value]="s">{{ label(s) }}</mat-option> }
            </mat-select>
          </mat-form-field>
        }
        <mat-form-field>
          <mat-label>Contract</mat-label>
          <mat-select formControlName="contractType">
            <mat-option [value]="null">All</mat-option>
            @for (c of contracts; track c) { <mat-option [value]="c">{{ label(c) }}</mat-option> }
          </mat-select>
        </mat-form-field>
        <mat-form-field>
          <mat-label>Work mode</mat-label>
          <mat-select formControlName="workMode">
            <mat-option [value]="null">All</mat-option>
            @for (w of modes; track w) { <mat-option [value]="w">{{ label(w) }}</mat-option> }
          </mat-select>
        </mat-form-field>
        <mat-form-field>
          <mat-label>Location</mat-label>
          <input matInput formControlName="location" />
        </mat-form-field>
        <div class="filter-actions">
          <button mat-flat-button type="submit">Search</button>
          <button mat-button type="button" (click)="reset()">Reset</button>
        </div>
      </form>

      <app-list-status [loading]="list.loading()" [error]="list.error()" [empty]="list.items().length === 0"
                       emptyMessage="No job offer matches your search." />
      @if (list.items().length) {
        <div class="table-wrap">
          <table mat-table [dataSource]="list.items()" matSort (matSortChange)="list.sortChange($event)">
            <ng-container matColumnDef="reference">
              <th mat-header-cell *matHeaderCellDef mat-sort-header>Reference</th>
              <td mat-cell *matCellDef="let j">{{ j.reference }}</td>
            </ng-container>
            <ng-container matColumnDef="title">
              <th mat-header-cell *matHeaderCellDef mat-sort-header>Title</th>
              <td mat-cell *matCellDef="let j"><a [routerLink]="['/jobs', j.id]" class="strong-link">{{ j.title }}</a>
                <div class="muted small">{{ j.department }}</div></td>
            </ng-container>
            <ng-container matColumnDef="location">
              <th mat-header-cell *matHeaderCellDef mat-sort-header>Location</th>
              <td mat-cell *matCellDef="let j">{{ j.location }}</td>
            </ng-container>
            <ng-container matColumnDef="contract">
              <th mat-header-cell *matHeaderCellDef>Contract</th>
              <td mat-cell *matCellDef="let j">{{ label(j.contractType) }} · {{ label(j.workMode) }}</td>
            </ng-container>
            <ng-container matColumnDef="deadline">
              <th mat-header-cell *matHeaderCellDef mat-sort-header>Deadline</th>
              <td mat-cell *matCellDef="let j">{{ j.deadline ? (j.deadline | date: 'mediumDate') : '—' }}</td>
            </ng-container>
            <ng-container matColumnDef="status">
              <th mat-header-cell *matHeaderCellDef mat-sort-header>Status</th>
              <td mat-cell *matCellDef="let j">
                <app-status-chip [value]="j.status" />
                @if (j.status === 'PUBLISHED' && !j.openForApplications) { <span class="muted small"> deadline passed</span> }
              </td>
            </ng-container>
            <ng-container matColumnDef="recruiter">
              <th mat-header-cell *matHeaderCellDef>Recruiter</th>
              <td mat-cell *matCellDef="let j">{{ j.recruiterName }}</td>
            </ng-container>
            <ng-container matColumnDef="actions">
              <th mat-header-cell *matHeaderCellDef></th>
              <td mat-cell *matCellDef="let j">
                <a mat-icon-button [routerLink]="['/jobs', j.id]" aria-label="Open"><mat-icon>chevron_right</mat-icon></a>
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
export class JobListPage implements OnInit {
  protected readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  private readonly api = inject(JobsApi);
  protected readonly label = labelOf;
  protected readonly statuses = JOB_STATUSES;
  protected readonly contracts = CONTRACT_TYPES;
  protected readonly modes = WORK_MODES;
  protected readonly list = new PagedList<JobOffer>((q) => this.api.search(q));
  protected readonly filters = inject(FormBuilder).group({
    q: [''], status: [null as string | null], contractType: [null as string | null], workMode: [null as string | null],
    location: [''],
  });
  protected readonly columns = this.auth.hasRole('ADMIN')
    ? ['reference', 'title', 'recruiter', 'location', 'contract', 'deadline', 'status', 'actions']
    : ['reference', 'title', 'location', 'contract', 'deadline', 'status', 'actions'];
  protected readonly title = this.auth.hasRole('CANDIDATE') ? 'Browse jobs' : this.auth.hasRole('RECRUITER')
    ? 'My job offers' : 'Job offers';
  protected readonly subtitle = this.auth.hasRole('CANDIDATE') ? 'Published offers you can apply to'
    : this.auth.hasRole('RECRUITER') ? 'Offers you created' : 'All offers on the platform (supervision)';

  ngOnInit(): void {
    this.list.load();
  }

  search(): void {
    this.list.search(this.filters.getRawValue());
  }

  reset(): void {
    this.filters.reset({ q: '', status: null, contractType: null, workMode: null, location: '' });
    this.search();
  }

  open(job: JobOffer): void {
    this.router.navigate(['/jobs', job.id]);
  }
}
