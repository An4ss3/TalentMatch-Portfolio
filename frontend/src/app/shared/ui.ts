import { Component, inject, input } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { FormControl, ReactiveFormsModule, Validators } from '@angular/forms';

import { labelOf } from '../core/models';

/** Page title, optional subtitle and action buttons (projected). */
@Component({
  selector: 'app-page-header',
  template: `
    <header class="page-header">
      <div>
        <h1>{{ title() }}</h1>
        @if (subtitle()) { <p class="muted">{{ subtitle() }}</p> }
      </div>
      <div class="actions"><ng-content /></div>
    </header>`,
})
export class PageHeader {
  readonly title = input.required<string>();
  readonly subtitle = input<string | null>(null);
}

/** Colored badge for any status value. */
@Component({
  selector: 'app-status-chip',
  template: `<span class="chip" [class]="'chip chip-' + value().toLowerCase()">{{ label(value()) }}</span>`,
})
export class StatusChip {
  readonly value = input.required<string>();
  protected readonly label = labelOf;
}

/** Message shown when a list has no result. */
@Component({
  selector: 'app-empty-state',
  imports: [MatIconModule],
  template: `
    <div class="empty-state">
      <mat-icon>{{ icon() }}</mat-icon>
      <p>{{ message() }}</p>
      <ng-content />
    </div>`,
})
export class EmptyState {
  readonly message = input('No results match your search.');
  readonly icon = input('search_off');
}

/** Loading bar + error message + empty state around a list. */
@Component({
  selector: 'app-list-status',
  imports: [MatProgressBarModule, EmptyState],
  template: `
    @if (loading()) { <mat-progress-bar mode="indeterminate" /> }
    @if (error()) { <div class="error-box" role="alert">{{ error() }}</div> }
    @if (!loading() && !error() && empty()) { <app-empty-state [message]="emptyMessage()" /> }`,
})
export class ListStatus {
  readonly loading = input(false);
  readonly error = input<string | null>(null);
  readonly empty = input(false);
  readonly emptyMessage = input('No results match your search.');
}

export interface ConfirmData {
  title: string;
  message: string;
  confirmLabel?: string;
  danger?: boolean;
  /** When set, a comment field is shown; required if commentRequired. */
  commentLabel?: string;
  commentRequired?: boolean;
}

/** Confirmation for sensitive actions. Closes with false, or with true / the comment text. */
@Component({
  selector: 'app-confirm-dialog',
  imports: [MatDialogModule, MatButtonModule, MatFormFieldModule, MatInputModule, ReactiveFormsModule],
  template: `
    <h2 mat-dialog-title>{{ data.title }}</h2>
    <mat-dialog-content>
      <p>{{ data.message }}</p>
      @if (data.commentLabel) {
        <mat-form-field class="full">
          <mat-label>{{ data.commentLabel }}</mat-label>
          <textarea matInput rows="3" [formControl]="comment" maxlength="1000"></textarea>
          @if (comment.hasError('required')) { <mat-error>A comment is required</mat-error> }
        </mat-form-field>
      }
    </mat-dialog-content>
    <mat-dialog-actions align="end">
      <button mat-button [mat-dialog-close]="false">Cancel</button>
      <button mat-flat-button [class.danger]="data.danger" (click)="confirm()">{{ data.confirmLabel ?? 'Confirm' }}</button>
    </mat-dialog-actions>`,
})
export class ConfirmDialog {
  protected readonly data = inject<ConfirmData>(MAT_DIALOG_DATA);
  private readonly ref = inject(MatDialogRef<ConfirmDialog>);
  protected readonly comment = new FormControl('', this.data.commentRequired ? [Validators.required] : []);

  confirm(): void {
    if (!this.data.commentLabel) {
      this.ref.close(true);
      return;
    }
    if (this.comment.invalid || (this.data.commentRequired && !this.comment.value?.trim())) {
      this.comment.setErrors({ required: true });
      this.comment.markAsTouched();
      return;
    }
    this.ref.close(this.comment.value?.trim() ?? '');
  }
}

