import { Component, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';

import { AuthService } from '../../core/auth.service';
import { errorMessage, fieldErrors } from '../../core/http';

export const PASSWORD_PATTERN = /^(?=.*[A-Za-z])(?=.*\d).{8,72}$/;
export const PHONE_PATTERN = /^[+0-9 ().-]{6,30}$/;

@Component({
  selector: 'app-login',
  imports: [ReactiveFormsModule, RouterLink, MatCardModule, MatFormFieldModule, MatInputModule, MatButtonModule, MatIconModule],
  template: `
    <div class="auth-page">
      <mat-card class="auth-card">
        <div class="auth-brand"><mat-icon>hub</mat-icon> TalentMatch</div>
        <h1>Sign in</h1>
        <p class="muted">Recruitment management and application tracking</p>
        @if (info()) { <div class="info-box">{{ info() }}</div> }
        @if (error()) { <div class="error-box" role="alert">{{ error() }}</div> }
        <form [formGroup]="form" (ngSubmit)="submit()" novalidate>
          <mat-form-field class="full">
            <mat-label>Email</mat-label>
            <input matInput type="email" formControlName="email" autocomplete="username" />
            @if (form.controls.email.hasError('required')) { <mat-error>Email is required</mat-error> }
            @if (form.controls.email.hasError('email')) { <mat-error>Invalid email address</mat-error> }
          </mat-form-field>
          <mat-form-field class="full">
            <mat-label>Password</mat-label>
            <input matInput type="password" formControlName="password" autocomplete="current-password" />
            @if (form.controls.password.hasError('required')) { <mat-error>Password is required</mat-error> }
          </mat-form-field>
          <button mat-flat-button class="full" type="submit" [disabled]="loading()">
            {{ loading() ? 'Signing in...' : 'Sign in' }}
          </button>
        </form>
        <p class="auth-footer">New candidate? <a routerLink="/register">Create an account</a></p>
      </mat-card>
    </div>`,
})
export class LoginPage {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);
  protected readonly loading = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly info = signal<string | null>(
    this.route.snapshot.queryParamMap.get('expired') ? 'Your session has expired. Please sign in again.' : null);
  protected readonly form = inject(FormBuilder).nonNullable.group({
    email: ['', [Validators.required, Validators.email]],
    password: ['', Validators.required],
  });

  submit(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    this.loading.set(true);
    this.error.set(null);
    const { email, password } = this.form.getRawValue();
    this.auth.login(email, password).subscribe({
      next: () => this.router.navigateByUrl(this.route.snapshot.queryParamMap.get('returnUrl') || '/dashboard'),
      error: (e) => {
        this.error.set(errorMessage(e));
        this.loading.set(false);
      },
    });
  }
}

@Component({
  selector: 'app-register',
  imports: [ReactiveFormsModule, RouterLink, MatCardModule, MatFormFieldModule, MatInputModule, MatButtonModule, MatIconModule],
  template: `
    <div class="auth-page">
      <mat-card class="auth-card">
        <div class="auth-brand"><mat-icon>hub</mat-icon> TalentMatch</div>
        <h1>Create a candidate account</h1>
        @if (error()) { <div class="error-box" role="alert">{{ error() }}</div> }
        <form [formGroup]="form" (ngSubmit)="submit()" novalidate>
          <div class="form-row">
            <mat-form-field>
              <mat-label>First name</mat-label>
              <input matInput formControlName="firstName" maxlength="60" />
              @if (form.controls.firstName.invalid) { <mat-error>First name is required</mat-error> }
            </mat-form-field>
            <mat-form-field>
              <mat-label>Last name</mat-label>
              <input matInput formControlName="lastName" maxlength="60" />
              @if (form.controls.lastName.invalid) { <mat-error>Last name is required</mat-error> }
            </mat-form-field>
          </div>
          <mat-form-field class="full">
            <mat-label>Email</mat-label>
            <input matInput type="email" formControlName="email" autocomplete="username" maxlength="150" />
            @if (form.controls.email.hasError('server')) { <mat-error>{{ form.controls.email.getError('server') }}</mat-error> }
            @else if (form.controls.email.invalid) { <mat-error>A valid email is required</mat-error> }
          </mat-form-field>
          <mat-form-field class="full">
            <mat-label>Phone (optional)</mat-label>
            <input matInput formControlName="phone" />
            @if (form.controls.phone.invalid) { <mat-error>Invalid phone number</mat-error> }
          </mat-form-field>
          <mat-form-field class="full">
            <mat-label>Password</mat-label>
            <input matInput type="password" formControlName="password" autocomplete="new-password" />
            <mat-hint>8 to 72 characters, at least one letter and one digit</mat-hint>
            @if (form.controls.password.invalid) { <mat-error>8 to 72 characters, with a letter and a digit</mat-error> }
          </mat-form-field>
          <button mat-flat-button class="full" type="submit" [disabled]="loading()">Create account</button>
        </form>
        <p class="auth-footer">Already registered? <a routerLink="/login">Sign in</a></p>
      </mat-card>
    </div>`,
})
export class RegisterPage {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  protected readonly loading = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly form = inject(FormBuilder).nonNullable.group({
    firstName: ['', Validators.required],
    lastName: ['', Validators.required],
    email: ['', [Validators.required, Validators.email]],
    phone: ['', Validators.pattern(PHONE_PATTERN)],
    password: ['', [Validators.required, Validators.pattern(PASSWORD_PATTERN)]],
  });

  submit(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    this.loading.set(true);
    this.error.set(null);
    const v = this.form.getRawValue();
    this.auth.register({ ...v, phone: v.phone || null }).subscribe({
      next: () => this.router.navigate(['/account'], { queryParams: { welcome: 1 } }),
      error: (e) => {
        this.loading.set(false);
        applyServerErrors(this.form.controls, e);
        this.error.set(errorMessage(e));
      },
    });
  }
}

/** Shows backend field errors (400) on the matching form controls. */
export function applyServerErrors(controls: Record<string, { setErrors(e: object | null): void; markAsTouched(): void }>,
                                  error: unknown): void {
  for (const [field, message] of Object.entries(fieldErrors(error))) {
    controls[field]?.setErrors({ server: message });
    controls[field]?.markAsTouched();
  }
}
