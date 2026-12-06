import { Component, OnInit, inject, input, signal } from '@angular/core';
import { AbstractControl, FormBuilder, ReactiveFormsModule, ValidationErrors, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatSelectModule } from '@angular/material/select';
import { Router, RouterLink } from '@angular/router';

import { JobsApi } from '../../core/api';
import { errorMessage } from '../../core/http';
import { CONTRACT_TYPES, ContractType, JobOfferRequest, WORK_MODES, WorkMode, labelOf } from '../../core/models';
import { Notifier } from '../../core/ui-state';
import { PageHeader } from '../../shared/ui';
import { applyServerErrors } from '../auth/auth-pages';

function salaryRange(group: AbstractControl): ValidationErrors | null {
  const min = group.get('salaryMin')?.value;
  const max = group.get('salaryMax')?.value;
  return min !== null && max !== null && min !== '' && max !== '' && +min > +max ? { salaryRange: true } : null;
}

/** Create (/jobs/new) or edit (/jobs/:id/edit) a job offer. New offers are saved as DRAFT. */
@Component({
  selector: 'app-job-form',
  imports: [
    ReactiveFormsModule, RouterLink, MatCardModule, MatFormFieldModule, MatInputModule, MatSelectModule, MatButtonModule,
    MatIconModule, MatProgressBarModule, PageHeader,
  ],
  template: `
    <app-page-header [title]="id() ? 'Edit job offer' : 'New job offer'"
                     [subtitle]="id() ? null : 'The offer is saved as a draft; publish it from its page.'" />
    @if (loading()) { <mat-progress-bar mode="indeterminate" /> }
    @if (error()) { <div class="error-box" role="alert">{{ error() }}</div> }
    <mat-card class="panel form-panel">
      <form [formGroup]="form" (ngSubmit)="save()" novalidate>
        <mat-form-field class="full">
          <mat-label>Title</mat-label>
          <input matInput formControlName="title" maxlength="150" />
          @if (form.controls.title.invalid) { <mat-error>{{ err('title', 'Title is required') }}</mat-error> }
        </mat-form-field>
        <mat-form-field class="full">
          <mat-label>Description</mat-label>
          <textarea matInput rows="6" formControlName="description" maxlength="4000"></textarea>
          @if (form.controls.description.invalid) { <mat-error>{{ err('description', 'Description is required') }}</mat-error> }
        </mat-form-field>
        <div class="form-row">
          <mat-form-field>
            <mat-label>Department</mat-label>
            <input matInput formControlName="department" maxlength="80" />
          </mat-form-field>
          <mat-form-field>
            <mat-label>Location</mat-label>
            <input matInput formControlName="location" maxlength="80" />
            @if (form.controls.location.invalid) { <mat-error>{{ err('location', 'Location is required') }}</mat-error> }
          </mat-form-field>
        </div>
        <div class="form-row">
          <mat-form-field>
            <mat-label>Contract type</mat-label>
            <mat-select formControlName="contractType">
              @for (c of contracts; track c) { <mat-option [value]="c">{{ label(c) }}</mat-option> }
            </mat-select>
            @if (form.controls.contractType.invalid) { <mat-error>Required</mat-error> }
          </mat-form-field>
          <mat-form-field>
            <mat-label>Work mode</mat-label>
            <mat-select formControlName="workMode">
              @for (w of modes; track w) { <mat-option [value]="w">{{ label(w) }}</mat-option> }
            </mat-select>
            @if (form.controls.workMode.invalid) { <mat-error>Required</mat-error> }
          </mat-form-field>
        </div>
        <div class="form-row">
          <mat-form-field>
            <mat-label>Minimum salary (MAD / month)</mat-label>
            <input matInput type="number" min="0" formControlName="salaryMin" />
            @if (form.controls.salaryMin.invalid) { <mat-error>Must be 0 or more</mat-error> }
          </mat-form-field>
          <mat-form-field>
            <mat-label>Maximum salary (MAD / month)</mat-label>
            <input matInput type="number" min="0" formControlName="salaryMax" />
            @if (form.controls.salaryMax.invalid) { <mat-error>Must be 0 or more</mat-error> }
          </mat-form-field>
        </div>
        @if (form.hasError('salaryRange')) { <div class="error-box">The minimum salary must not exceed the maximum.</div> }
        <div class="form-row">
          <mat-form-field>
            <mat-label>Positions</mat-label>
            <input matInput type="number" min="1" max="100" formControlName="positions" />
            @if (form.controls.positions.invalid) { <mat-error>{{ err('positions', 'Between 1 and 100') }}</mat-error> }
          </mat-form-field>
          <mat-form-field>
            <mat-label>Application deadline (optional)</mat-label>
            <input matInput type="date" formControlName="deadline" />
            @if (form.controls.deadline.invalid) { <mat-error>{{ err('deadline', 'Invalid date') }}</mat-error> }
          </mat-form-field>
        </div>
        <div class="form-actions">
          <a mat-button [routerLink]="id() ? ['/jobs', id()] : ['/jobs']">Cancel</a>
          <button mat-flat-button type="submit" [disabled]="saving()">{{ id() ? 'Save changes' : 'Create draft' }}</button>
        </div>
      </form>
    </mat-card>`,
})
export class JobFormPage implements OnInit {
  readonly id = input<string>();
  private readonly api = inject(JobsApi);
  private readonly router = inject(Router);
  private readonly notifier = inject(Notifier);
  protected readonly label = labelOf;
  protected readonly contracts = CONTRACT_TYPES;
  protected readonly modes = WORK_MODES;
  protected readonly loading = signal(false);
  protected readonly saving = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly form = inject(FormBuilder).group({
    title: ['', Validators.required],
    description: ['', Validators.required],
    department: [''],
    location: ['', Validators.required],
    contractType: [null as ContractType | null, Validators.required],
    workMode: [null as WorkMode | null, Validators.required],
    salaryMin: [null as number | null, Validators.min(0)],
    salaryMax: [null as number | null, Validators.min(0)],
    positions: [1 as number | null, [Validators.required, Validators.min(1), Validators.max(100)]],
    deadline: [''],
  }, { validators: salaryRange });

  ngOnInit(): void {
    const id = this.id();
    if (!id) {
      return;
    }
    this.loading.set(true);
    this.api.get(+id).subscribe({
      next: (j) => {
        this.form.patchValue({ ...j, department: j.department ?? '', deadline: j.deadline ?? '' });
        this.loading.set(false);
      },
      error: (e) => {
        this.error.set(errorMessage(e));
        this.loading.set(false);
      },
    });
  }

  protected err(field: string, fallback: string): string {
    return this.form.get(field)?.getError('server') ?? fallback;
  }

  save(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    const v = this.form.getRawValue();
    const body: JobOfferRequest = {
      title: v.title!.trim(), description: v.description!.trim(), department: v.department?.trim() || null,
      location: v.location!.trim(), contractType: v.contractType!, workMode: v.workMode!,
      salaryMin: v.salaryMin ?? null, salaryMax: v.salaryMax ?? null, positions: v.positions!, deadline: v.deadline || null,
    };
    this.saving.set(true);
    this.error.set(null);
    const id = this.id();
    (id ? this.api.update(+id, body) : this.api.create(body)).subscribe({
      next: (j) => {
        this.notifier.success(id ? 'Offer updated' : 'Draft offer created');
        this.router.navigate(['/jobs', j.id]);
      },
      error: (e) => {
        this.saving.set(false);
        applyServerErrors(this.form.controls, e);
        this.error.set(errorMessage(e));
      },
    });
  }
}
