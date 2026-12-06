import { Component, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { Observable } from 'rxjs';

import { InterviewsApi } from '../../core/api';
import { errorMessage } from '../../core/http';
import { INTERVIEW_TYPES, Interview, InterviewType, labelOf } from '../../core/models';

/** datetime-local value (local time) for an ISO instant, and back. */
export function toLocalInput(iso: string): string {
  const d = new Date(iso);
  const pad = (n: number) => String(n).padStart(2, '0');
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}T${pad(d.getHours())}:${pad(d.getMinutes())}`;
}

export interface InterviewDialogData {
  applicationId: number;
  interview?: Interview;
}

/** Schedule (new) or reschedule (existing) an interview. Overlaps and dates are checked by the backend. */
@Component({
  selector: 'app-interview-dialog',
  imports: [MatDialogModule, MatButtonModule, MatFormFieldModule, MatInputModule, MatSelectModule, ReactiveFormsModule],
  template: `
    <h2 mat-dialog-title>{{ data.interview ? 'Reschedule interview' : 'Schedule an interview' }}</h2>
    <mat-dialog-content>
      @if (error()) { <div class="error-box" role="alert">{{ error() }}</div> }
      <form [formGroup]="form" class="dialog-form">
        <mat-form-field class="full">
          <mat-label>Date and time</mat-label>
          <input matInput type="datetime-local" formControlName="scheduledAt" />
          @if (form.controls.scheduledAt.invalid) { <mat-error>Date and time are required</mat-error> }
        </mat-form-field>
        <div class="form-row">
          <mat-form-field>
            <mat-label>Duration (minutes)</mat-label>
            <input matInput type="number" min="15" max="240" step="15" formControlName="durationMinutes" />
            @if (form.controls.durationMinutes.invalid) { <mat-error>Between 15 and 240</mat-error> }
          </mat-form-field>
          <mat-form-field>
            <mat-label>Type</mat-label>
            <mat-select formControlName="type">
              @for (t of types; track t) { <mat-option [value]="t">{{ label(t) }}</mat-option> }
            </mat-select>
          </mat-form-field>
        </div>
        <mat-form-field class="full">
          <mat-label>Location or meeting link</mat-label>
          <input matInput formControlName="locationOrLink" maxlength="255" />
        </mat-form-field>
      </form>
    </mat-dialog-content>
    <mat-dialog-actions align="end">
      <button mat-button mat-dialog-close>Cancel</button>
      <button mat-flat-button (click)="save()" [disabled]="saving()">{{ data.interview ? 'Reschedule' : 'Schedule' }}</button>
    </mat-dialog-actions>`,
})
export class InterviewDialog {
  protected readonly data = inject<InterviewDialogData>(MAT_DIALOG_DATA);
  private readonly ref = inject(MatDialogRef<InterviewDialog>);
  private readonly api = inject(InterviewsApi);
  protected readonly label = labelOf;
  protected readonly types = INTERVIEW_TYPES;
  protected readonly saving = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly form = inject(FormBuilder).nonNullable.group({
    scheduledAt: [this.data.interview ? toLocalInput(this.data.interview.scheduledAt) : '', Validators.required],
    durationMinutes: [this.data.interview?.durationMinutes ?? 60, [Validators.required, Validators.min(15), Validators.max(240)]],
    type: [(this.data.interview?.type ?? 'VIDEO') as InterviewType, Validators.required],
    locationOrLink: [this.data.interview?.locationOrLink ?? ''],
  });

  save(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    const v = this.form.getRawValue();
    const body = { ...v, scheduledAt: new Date(v.scheduledAt).toISOString(), locationOrLink: v.locationOrLink.trim() || null };
    const call: Observable<Interview> = this.data.interview
      ? this.api.reschedule(this.data.interview.id, body)
      : this.api.schedule(this.data.applicationId, body);
    this.saving.set(true);
    this.error.set(null);
    call.subscribe({
      next: (i) => this.ref.close(i),
      error: (e) => {
        this.saving.set(false);
        this.error.set(errorMessage(e));
      },
    });
  }
}

/** Complete a past interview with a rating (1-5) and feedback, both required by the backend. */
@Component({
  selector: 'app-complete-interview-dialog',
  imports: [MatDialogModule, MatButtonModule, MatFormFieldModule, MatInputModule, MatSelectModule, ReactiveFormsModule],
  template: `
    <h2 mat-dialog-title>Complete the interview</h2>
    <mat-dialog-content>
      <p class="muted">Rating and feedback are internal and never shown to the candidate.</p>
      @if (error()) { <div class="error-box" role="alert">{{ error() }}</div> }
      <form [formGroup]="form" class="dialog-form">
        <mat-form-field class="full">
          <mat-label>Rating</mat-label>
          <mat-select formControlName="rating">
            @for (r of [5, 4, 3, 2, 1]; track r) { <mat-option [value]="r">{{ r }} / 5</mat-option> }
          </mat-select>
          @if (form.controls.rating.invalid) { <mat-error>Rating is required</mat-error> }
        </mat-form-field>
        <mat-form-field class="full">
          <mat-label>Feedback</mat-label>
          <textarea matInput rows="4" formControlName="feedback" maxlength="2000"></textarea>
          @if (form.controls.feedback.invalid) { <mat-error>Feedback is required</mat-error> }
        </mat-form-field>
      </form>
    </mat-dialog-content>
    <mat-dialog-actions align="end">
      <button mat-button mat-dialog-close>Cancel</button>
      <button mat-flat-button (click)="save()" [disabled]="saving()">Mark as completed</button>
    </mat-dialog-actions>`,
})
export class CompleteInterviewDialog {
  private readonly interview = inject<Interview>(MAT_DIALOG_DATA);
  private readonly ref = inject(MatDialogRef<CompleteInterviewDialog>);
  private readonly api = inject(InterviewsApi);
  protected readonly saving = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly form = inject(FormBuilder).group({
    rating: [null as number | null, Validators.required],
    feedback: ['', [Validators.required, Validators.pattern(/\S/)]],
  });

  save(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    this.saving.set(true);
    this.api.complete(this.interview.id, this.form.value.rating!, this.form.value.feedback!.trim()).subscribe({
      next: (i) => this.ref.close(i),
      error: (e) => {
        this.saving.set(false);
        this.error.set(errorMessage(e));
      },
    });
  }
}
