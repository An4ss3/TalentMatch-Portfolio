import { Component, OnInit, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { ActivatedRoute } from '@angular/router';

import { AccountApi } from '../../core/api';
import { AuthService } from '../../core/auth.service';
import { EDUCATION_LEVELS, EducationLevel, labelOf } from '../../core/models';
import { Notifier } from '../../core/ui-state';
import { PageHeader, StatusChip } from '../../shared/ui';
import { PASSWORD_PATTERN, PHONE_PATTERN, applyServerErrors } from '../auth/auth-pages';

@Component({
  selector: 'app-account',
  imports: [ReactiveFormsModule, MatCardModule, MatFormFieldModule, MatInputModule, MatSelectModule, MatButtonModule,
    PageHeader, StatusChip],
  template: `
    <app-page-header [title]="auth.hasRole('CANDIDATE') ? 'My profile and account' : 'Account settings'"
                     [subtitle]="auth.user()?.email ?? null" />
    @if (welcome) { <div class="info-box">Welcome to TalentMatch! Complete your profile to help recruiters know you.</div> }

    @if (auth.hasRole('CANDIDATE')) {
      <mat-card class="panel">
        <h2>Professional profile</h2>
        <p class="muted">Visible to administrators and to recruiters of the offers you apply to.</p>
        <form [formGroup]="profile" (ngSubmit)="saveProfile()" novalidate>
          <mat-form-field class="full">
            <mat-label>Headline</mat-label>
            <input matInput formControlName="headline" maxlength="150" placeholder="e.g. Full-stack Java developer" />
          </mat-form-field>
          <mat-form-field class="full">
            <mat-label>Summary</mat-label>
            <textarea matInput rows="4" formControlName="summary" maxlength="2000"></textarea>
          </mat-form-field>
          <mat-form-field class="full">
            <mat-label>Skills (comma-separated)</mat-label>
            <input matInput formControlName="skills" maxlength="500" />
          </mat-form-field>
          <div class="form-row">
            <mat-form-field>
              <mat-label>Years of experience</mat-label>
              <input matInput type="number" min="0" max="60" formControlName="yearsExperience" />
              @if (profile.controls.yearsExperience.invalid) { <mat-error>Between 0 and 60</mat-error> }
            </mat-form-field>
            <mat-form-field>
              <mat-label>Education level</mat-label>
              <mat-select formControlName="educationLevel">
                <mat-option [value]="null">Not specified</mat-option>
                @for (e of levels; track e) { <mat-option [value]="e">{{ label(e) }}</mat-option> }
              </mat-select>
            </mat-form-field>
          </div>
          <div class="form-row">
            <mat-form-field>
              <mat-label>City</mat-label>
              <input matInput formControlName="city" maxlength="80" />
            </mat-form-field>
            <mat-form-field>
              <mat-label>LinkedIn URL</mat-label>
              <input matInput formControlName="linkedinUrl" maxlength="255" />
              @if (profile.controls.linkedinUrl.invalid) { <mat-error>Must start with http:// or https://</mat-error> }
            </mat-form-field>
          </div>
          <div class="form-actions"><button mat-flat-button type="submit">Save profile</button></div>
        </form>
      </mat-card>
    }

    <div class="detail-grid">
      <mat-card class="panel">
        <h2>Personal information</h2>
        <p>Role: <app-status-chip [value]="auth.role() ?? ''" /></p>
        <form [formGroup]="info" (ngSubmit)="saveInfo()" novalidate>
          <mat-form-field class="full">
            <mat-label>First name</mat-label>
            <input matInput formControlName="firstName" maxlength="60" />
            @if (info.controls.firstName.invalid) { <mat-error>Required</mat-error> }
          </mat-form-field>
          <mat-form-field class="full">
            <mat-label>Last name</mat-label>
            <input matInput formControlName="lastName" maxlength="60" />
            @if (info.controls.lastName.invalid) { <mat-error>Required</mat-error> }
          </mat-form-field>
          <mat-form-field class="full">
            <mat-label>Phone</mat-label>
            <input matInput formControlName="phone" />
            @if (info.controls.phone.invalid) { <mat-error>Invalid phone number</mat-error> }
          </mat-form-field>
          <div class="form-actions"><button mat-flat-button type="submit">Save</button></div>
        </form>
      </mat-card>

      <mat-card class="panel">
        <h2>Change password</h2>
        <form [formGroup]="password" (ngSubmit)="changePassword()" novalidate>
          <mat-form-field class="full">
            <mat-label>Current password</mat-label>
            <input matInput type="password" formControlName="currentPassword" autocomplete="current-password" />
            @if (password.controls.currentPassword.invalid) { <mat-error>Required</mat-error> }
          </mat-form-field>
          <mat-form-field class="full">
            <mat-label>New password</mat-label>
            <input matInput type="password" formControlName="newPassword" autocomplete="new-password" />
            @if (password.controls.newPassword.invalid) { <mat-error>8-72 characters, a letter and a digit</mat-error> }
          </mat-form-field>
          <mat-form-field class="full">
            <mat-label>Confirm new password</mat-label>
            <input matInput type="password" formControlName="confirm" autocomplete="new-password" />
          </mat-form-field>
          @if (mismatch()) { <div class="error-box">The new passwords do not match.</div> }
          <div class="form-actions"><button mat-flat-button type="submit">Change password</button></div>
        </form>
      </mat-card>
    </div>`,
})
export class AccountPage implements OnInit {
  protected readonly auth = inject(AuthService);
  private readonly api = inject(AccountApi);
  private readonly notifier = inject(Notifier);
  private readonly fb = inject(FormBuilder);
  protected readonly welcome = !!inject(ActivatedRoute).snapshot.queryParamMap.get('welcome');
  protected readonly label = labelOf;
  protected readonly levels = EDUCATION_LEVELS;
  protected readonly mismatch = signal(false);

  protected readonly info = this.fb.nonNullable.group({
    firstName: [this.auth.user()?.firstName ?? '', Validators.required],
    lastName: [this.auth.user()?.lastName ?? '', Validators.required],
    phone: [this.auth.user()?.phone ?? '', Validators.pattern(PHONE_PATTERN)],
  });
  protected readonly password = this.fb.nonNullable.group({
    currentPassword: ['', Validators.required],
    newPassword: ['', [Validators.required, Validators.pattern(PASSWORD_PATTERN)]],
    confirm: [''],
  });
  protected readonly profile = this.fb.group({
    headline: [''], summary: [''], skills: [''],
    yearsExperience: [null as number | null, [Validators.min(0), Validators.max(60)]],
    educationLevel: [null as EducationLevel | null], city: [''],
    linkedinUrl: ['', Validators.pattern(/^(https?:\/\/.+)?$/)],
  });

  ngOnInit(): void {
    if (this.auth.hasRole('CANDIDATE')) {
      this.api.myProfile().subscribe({
        next: (p) => this.profile.patchValue({
          headline: p.headline ?? '', summary: p.summary ?? '', skills: p.skills ?? '', yearsExperience: p.yearsExperience,
          educationLevel: p.educationLevel, city: p.city ?? '', linkedinUrl: p.linkedinUrl ?? '',
        }),
        error: (e) => this.notifier.error(e),
      });
    }
  }

  saveInfo(): void {
    if (this.info.invalid) {
      this.info.markAllAsTouched();
      return;
    }
    const v = this.info.getRawValue();
    this.api.update({ ...v, phone: v.phone || null }).subscribe({
      next: (u) => {
        this.auth.updateUser(u);
        this.notifier.success('Personal information saved');
      },
      error: (e) => {
        applyServerErrors(this.info.controls, e);
        this.notifier.error(e);
      },
    });
  }

  changePassword(): void {
    const v = this.password.getRawValue();
    this.mismatch.set(v.newPassword !== v.confirm);
    if (this.password.invalid || this.mismatch()) {
      this.password.markAllAsTouched();
      return;
    }
    this.api.changePassword(v.currentPassword, v.newPassword).subscribe({
      next: () => {
        this.password.reset();
        this.notifier.success('Password changed');
      },
      error: (e) => this.notifier.error(e),
    });
  }

  saveProfile(): void {
    if (this.profile.invalid) {
      this.profile.markAllAsTouched();
      return;
    }
    this.api.updateMyProfile(this.profile.getRawValue() as never).subscribe({
      next: () => this.notifier.success('Profile saved'),
      error: (e) => {
        applyServerErrors(this.profile.controls, e);
        this.notifier.error(e);
      },
    });
  }
}
