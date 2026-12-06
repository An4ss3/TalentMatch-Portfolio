import { DatePipe } from '@angular/common';
import { Component, OnInit, inject } from '@angular/core';
import { FormBuilder, ReactiveFormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatPaginatorModule } from '@angular/material/paginator';
import { MatSelectModule } from '@angular/material/select';
import { MatSortModule } from '@angular/material/sort';
import { MatTableModule } from '@angular/material/table';

import { AuditApi } from '../../core/api';
import { AuditLog, labelOf } from '../../core/models';
import { PagedList } from '../../core/ui-state';
import { ListStatus, PageHeader } from '../../shared/ui';

const ACTIONS = ['USER_CREATED', 'USER_UPDATED', 'USER_DEACTIVATED', 'USER_REACTIVATED', 'JOB_CREATED', 'JOB_UPDATED',
  'JOB_PUBLISHED', 'JOB_CLOSED', 'JOB_DELETED', 'INTERVIEW_SCHEDULED', 'INTERVIEW_RESCHEDULED', 'INTERVIEW_CANCELLED',
  'INTERVIEW_COMPLETED'];

@Component({
  selector: 'app-audit-list',
  imports: [
    ReactiveFormsModule, DatePipe, MatCardModule, MatFormFieldModule, MatInputModule, MatSelectModule, MatButtonModule,
    MatTableModule, MatSortModule, MatPaginatorModule, PageHeader, ListStatus,
  ],
  template: `
    <app-page-header title="Audit log"
                     subtitle="Account, job offer and interview operations. Application status changes are in each application's history." />
    <mat-card class="panel">
      <form class="filters" [formGroup]="filters" (ngSubmit)="search()">
        <mat-form-field>
          <mat-label>Action</mat-label>
          <mat-select formControlName="action">
            <mat-option [value]="null">All</mat-option>
            @for (a of actions; track a) { <mat-option [value]="a">{{ label(a) }}</mat-option> }
          </mat-select>
        </mat-form-field>
        <mat-form-field>
          <mat-label>Entity</mat-label>
          <mat-select formControlName="entityType">
            <mat-option [value]="null">All</mat-option>
            <mat-option value="User">User</mat-option>
            <mat-option value="JobOffer">Job offer</mat-option>
            <mat-option value="Interview">Interview</mat-option>
          </mat-select>
        </mat-form-field>
        <mat-form-field>
          <mat-label>From</mat-label>
          <input matInput type="date" formControlName="from" />
        </mat-form-field>
        <mat-form-field>
          <mat-label>To</mat-label>
          <input matInput type="date" formControlName="to" />
        </mat-form-field>
        <div class="filter-actions">
          <button mat-flat-button type="submit">Search</button>
          <button mat-button type="button" (click)="reset()">Reset</button>
        </div>
      </form>
      <app-list-status [loading]="list.loading()" [error]="list.error()" [empty]="list.items().length === 0"
                       emptyMessage="No audit entry matches your search." />
      @if (list.items().length) {
        <div class="table-wrap">
          <table mat-table [dataSource]="list.items()" matSort matSortActive="createdAt" matSortDirection="desc"
                 (matSortChange)="list.sortChange($event)">
            <ng-container matColumnDef="createdAt">
              <th mat-header-cell *matHeaderCellDef mat-sort-header>Date</th>
              <td mat-cell *matCellDef="let l">{{ l.createdAt | date: 'medium' }}</td>
            </ng-container>
            <ng-container matColumnDef="actor">
              <th mat-header-cell *matHeaderCellDef>Author</th>
              <td mat-cell *matCellDef="let l">{{ l.actorName }}</td>
            </ng-container>
            <ng-container matColumnDef="action">
              <th mat-header-cell *matHeaderCellDef mat-sort-header>Action</th>
              <td mat-cell *matCellDef="let l">{{ label(l.action) }}</td>
            </ng-container>
            <ng-container matColumnDef="entity">
              <th mat-header-cell *matHeaderCellDef>Entity</th>
              <td mat-cell *matCellDef="let l">{{ l.entityType }} #{{ l.entityId }}</td>
            </ng-container>
            <ng-container matColumnDef="details">
              <th mat-header-cell *matHeaderCellDef>Details</th>
              <td mat-cell *matCellDef="let l">{{ l.details || '—' }}</td>
            </ng-container>
            <tr mat-header-row *matHeaderRowDef="columns"></tr>
            <tr mat-row *matRowDef="let row; columns: columns"></tr>
          </table>
        </div>
      }
      <mat-paginator [length]="list.total()" [pageIndex]="list.page" [pageSize]="list.size" [pageSizeOptions]="[20, 50]"
                     (page)="list.pageChange($event)" />
    </mat-card>`,
})
export class AuditListPage implements OnInit {
  private readonly api = inject(AuditApi);
  protected readonly label = labelOf;
  protected readonly actions = ACTIONS;
  protected readonly columns = ['createdAt', 'actor', 'action', 'entity', 'details'];
  protected readonly list = new PagedList<AuditLog>((q) => this.api.search(q), { size: 20 });
  protected readonly filters = inject(FormBuilder).group({
    action: [null as string | null], entityType: [null as string | null], from: [''], to: [''],
  });

  ngOnInit(): void {
    this.list.load();
  }

  search(): void {
    this.list.search(this.filters.getRawValue());
  }

  reset(): void {
    this.filters.reset({ action: null, entityType: null, from: '', to: '' });
    this.search();
  }
}
