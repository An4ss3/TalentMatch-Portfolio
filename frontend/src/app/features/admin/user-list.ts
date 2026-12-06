import { DatePipe } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MAT_DIALOG_DATA, MatDialog, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatPaginatorModule } from '@angular/material/paginator';
import { MatSelectModule } from '@angular/material/select';
import { MatSortModule } from '@angular/material/sort';
import { MatTableModule } from '@angular/material/table';
import { Observable } from 'rxjs';

import { UsersApi } from '../../core/api';
import { AuthService } from '../../core/auth.service';
import { errorMessage } from '../../core/http';
import { ROLES, Role, User, labelOf } from '../../core/models';
import { Notifier, PagedList } from '../../core/ui-state';
import { ConfirmDialog, ListStatus, PageHeader, StatusChip } from '../../shared/ui';
import { PASSWORD_PATTERN, PHONE_PATTERN, applyServerErrors } from '../auth/auth-pages';

/** Create (no data) or edit (user) an account. The role is fixed after creation (backend rule). */
@Component({
  selector: 'app-user-dialog',
  imports: [MatDialogModule, MatButtonModule, MatFormFieldModule, MatInputModule, MatSelectModule, ReactiveFormsModule],
  template: `
    <h2 mat-dialog-title>{{ user ? 'Edit account' : 'New account' }}</h2>
    <mat-dialog-content>
      @if (error()) { <div class="error-box" role="alert">{{ error() }}</div> }
      <form [formGroup]="form" class="dialog-form">
        <div class="form-row">
          <mat-form-field>
            <mat-label>First name</mat-label>
            <input matInput formControlName="firstName" maxlength="60" />
            @if (form.controls.firstName.invalid) { <mat-error>Required</mat-error> }
          </mat-form-field>
          <mat-form-field>
            <mat-label>Last name</mat-label>
            <input matInput formControlName="lastName" maxlength="60" />
            @if (form.controls.lastName.invalid) { <mat-error>Required</mat-error> }
          </mat-form-field>
        </div>
        <mat-form-field class="full">
          <mat-label>Email</mat-label>
          <input matInput type="email" formControlName="email" maxlength="150" />
          @if (form.controls.email.hasError('server')) { <mat-error>{{ form.controls.email.getError('server') }}</mat-error> }
          @else if (form.controls.email.invalid) { <mat-error>A valid email is required</mat-error> }
        </mat-form-field>
        <mat-form-field class="full">
          <mat-label>Phone (optional)</mat-label>
          <input matInput formControlName="phone" />
          @if (form.controls.phone.invalid) { <mat-error>Invalid phone number</mat-error> }
        </mat-form-field>
        @if (!user) {
          <div class="form-row">
            <mat-form-field>
              <mat-label>Role</mat-label>
              <mat-select formControlName="role">
                @for (r of roles; track r) { <mat-option [value]="r">{{ label(r) }}</mat-option> }
              </mat-select>
            </mat-form-field>
            <mat-form-field>
              <mat-label>Initial password</mat-label>
              <input matInput type="password" formControlName="password" autocomplete="new-password" />
              @if (form.controls.password.invalid) { <mat-error>8-72 chars, a letter and a digit</mat-error> }
            </mat-form-field>
          </div>
        }
      </form>
    </mat-dialog-content>
    <mat-dialog-actions align="end">
      <button mat-button mat-dialog-close>Cancel</button>
      <button mat-flat-button (click)="save()" [disabled]="saving()">{{ user ? 'Save' : 'Create' }}</button>
    </mat-dialog-actions>`,
})
export class UserDialog {
  protected readonly user = inject<User | null>(MAT_DIALOG_DATA);
  private readonly ref = inject(MatDialogRef<UserDialog>);
  private readonly api = inject(UsersApi);
  protected readonly label = labelOf;
  protected readonly roles = ROLES;
  protected readonly saving = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly form = inject(FormBuilder).nonNullable.group({
    firstName: [this.user?.firstName ?? '', Validators.required],
    lastName: [this.user?.lastName ?? '', Validators.required],
    email: [this.user?.email ?? '', [Validators.required, Validators.email]],
    phone: [this.user?.phone ?? '', Validators.pattern(PHONE_PATTERN)],
    role: ['RECRUITER' as Role],
    password: ['', this.user ? [] : [Validators.required, Validators.pattern(PASSWORD_PATTERN)]],
  });

  save(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    const v = this.form.getRawValue();
    const base = { firstName: v.firstName, lastName: v.lastName, email: v.email, phone: v.phone || null };
    const call: Observable<User> = this.user
      ? this.api.update(this.user.id, base)
      : this.api.create({ ...base, role: v.role, password: v.password });
    this.saving.set(true);
    this.error.set(null);
    call.subscribe({
      next: (u) => this.ref.close(u),
      error: (e) => {
        this.saving.set(false);
        applyServerErrors(this.form.controls, e);
        this.error.set(errorMessage(e));
      },
    });
  }
}

@Component({
  selector: 'app-user-list',
  imports: [
    ReactiveFormsModule, DatePipe, MatCardModule, MatFormFieldModule, MatInputModule, MatSelectModule, MatButtonModule,
    MatIconModule, MatTableModule, MatSortModule, MatPaginatorModule, PageHeader, StatusChip, ListStatus,
  ],
  template: `
    <app-page-header title="Users" subtitle="Create, edit, deactivate and reactivate accounts">
      <button mat-flat-button (click)="edit(null)"><mat-icon>person_add</mat-icon> New account</button>
    </app-page-header>
    <mat-card class="panel">
      <form class="filters" [formGroup]="filters" (ngSubmit)="search()">
        <mat-form-field class="grow">
          <mat-label>Name or email</mat-label>
          <input matInput formControlName="q" />
          <mat-icon matSuffix>search</mat-icon>
        </mat-form-field>
        <mat-form-field>
          <mat-label>Role</mat-label>
          <mat-select formControlName="role">
            <mat-option [value]="null">All</mat-option>
            @for (r of roles; track r) { <mat-option [value]="r">{{ label(r) }}</mat-option> }
          </mat-select>
        </mat-form-field>
        <mat-form-field>
          <mat-label>Account status</mat-label>
          <mat-select formControlName="active">
            <mat-option [value]="null">All</mat-option>
            <mat-option [value]="true">Active</mat-option>
            <mat-option [value]="false">Deactivated</mat-option>
          </mat-select>
        </mat-form-field>
        <div class="filter-actions">
          <button mat-flat-button type="submit">Search</button>
          <button mat-button type="button" (click)="reset()">Reset</button>
        </div>
      </form>
      <app-list-status [loading]="list.loading()" [error]="list.error()" [empty]="list.items().length === 0"
                       emptyMessage="No account matches your search." />
      @if (list.items().length) {
        <div class="table-wrap">
          <table mat-table [dataSource]="list.items()" matSort matSortActive="lastName" matSortDirection="asc"
                 (matSortChange)="list.sortChange($event)">
            <ng-container matColumnDef="lastName">
              <th mat-header-cell *matHeaderCellDef mat-sort-header>Name</th>
              <td mat-cell *matCellDef="let u">{{ u.firstName }} {{ u.lastName }}</td>
            </ng-container>
            <ng-container matColumnDef="email">
              <th mat-header-cell *matHeaderCellDef mat-sort-header>Email</th>
              <td mat-cell *matCellDef="let u">{{ u.email }}</td>
            </ng-container>
            <ng-container matColumnDef="role">
              <th mat-header-cell *matHeaderCellDef mat-sort-header>Role</th>
              <td mat-cell *matCellDef="let u"><app-status-chip [value]="u.role" /></td>
            </ng-container>
            <ng-container matColumnDef="active">
              <th mat-header-cell *matHeaderCellDef mat-sort-header>Status</th>
              <td mat-cell *matCellDef="let u"><app-status-chip [value]="u.active ? 'ACTIVE' : 'INACTIVE'" /></td>
            </ng-container>
            <ng-container matColumnDef="createdAt">
              <th mat-header-cell *matHeaderCellDef mat-sort-header>Created</th>
              <td mat-cell *matCellDef="let u">{{ u.createdAt | date: 'mediumDate' }}</td>
            </ng-container>
            <ng-container matColumnDef="actions">
              <th mat-header-cell *matHeaderCellDef class="actions-col">Actions</th>
              <td mat-cell *matCellDef="let u" class="actions-col">
                <!-- Flex layout lives in a wrapper so the <td> keeps its native table-cell behavior. -->
                <div class="cell-actions">
                  <button mat-button (click)="edit(u)">Edit</button>
                  <span class="action-slot">
                    @if (u.id !== auth.user()?.id) {
                      <button mat-button [class.danger-text]="u.active" (click)="toggle(u)">{{ u.active ? 'Deactivate' : 'Reactivate' }}</button>
                    }
                  </span>
                </div>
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
export class UserListPage implements OnInit {
  protected readonly auth = inject(AuthService);
  private readonly api = inject(UsersApi);
  private readonly dialog = inject(MatDialog);
  private readonly notifier = inject(Notifier);
  protected readonly label = labelOf;
  protected readonly roles = ROLES;
  protected readonly columns = ['lastName', 'email', 'role', 'active', 'createdAt', 'actions'];
  protected readonly list = new PagedList<User>((q) => this.api.search(q), { sort: 'lastName,asc' });
  protected readonly filters = inject(FormBuilder).group({
    q: [''], role: [null as string | null], active: [null as boolean | null],
  });

  ngOnInit(): void {
    this.list.load();
  }

  search(): void {
    this.list.search(this.filters.getRawValue());
  }

  reset(): void {
    this.filters.reset({ q: '', role: null, active: null });
    this.search();
  }

  edit(user: User | null): void {
    this.dialog.open(UserDialog, { data: user, width: '560px' }).afterClosed().subscribe((saved) => {
      if (saved) {
        this.notifier.success(user ? 'Account updated' : 'Account created');
        this.list.load();
      }
    });
  }

  toggle(user: User): void {
    const deactivate = user.active;
    this.dialog.open(ConfirmDialog, {
      width: '440px',
      data: {
        title: deactivate ? 'Deactivate this account?' : 'Reactivate this account?',
        message: deactivate ? `${user.email} will be signed out immediately and will not be able to log in.`
          : `${user.email} will be able to log in again.`,
        confirmLabel: deactivate ? 'Deactivate' : 'Reactivate', danger: deactivate,
      },
    }).afterClosed().subscribe((ok) => {
      if (ok) {
        this.api.setActive(user.id, !deactivate).subscribe({
          next: () => {
            this.notifier.success(deactivate ? 'Account deactivated' : 'Account reactivated');
            this.list.load();
          },
          error: (e) => this.notifier.error(e),
        });
      }
    });
  }
}
