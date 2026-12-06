import { DatePipe } from '@angular/common';
import { Component, OnInit, inject, input, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { RouterLink } from '@angular/router';

import { AccountApi } from '../../core/api';
import { errorMessage } from '../../core/http';
import { CandidateProfile, labelOf } from '../../core/models';
import { PageHeader } from '../../shared/ui';

/** Read-only candidate profile for admins and for recruiters the candidate applied to (enforced by the API). */
@Component({
  selector: 'app-candidate-view',
  imports: [DatePipe, RouterLink, MatCardModule, MatButtonModule, MatIconModule, MatProgressBarModule, PageHeader],
  template: `
    @if (loading()) { <mat-progress-bar mode="indeterminate" /> }
    @if (error()) { <div class="error-box" role="alert">{{ error() }}</div> }
    @if (profile(); as p) {
      <app-page-header [title]="p.firstName + ' ' + p.lastName" [subtitle]="p.headline">
        <a mat-button routerLink="/applications" [queryParams]="{ q: p.email }"><mat-icon>assignment</mat-icon> Applications</a>
      </app-page-header>
      <div class="detail-grid">
        <mat-card class="panel">
          <h2>Summary</h2>
          <p class="pre-line">{{ p.summary || 'No summary provided.' }}</p>
          <h3>Skills</h3>
          <div class="skills">
            @for (s of skills(); track s) { <span class="chip">{{ s }}</span> } @empty { <span class="muted">Not specified</span> }
          </div>
        </mat-card>
        <mat-card class="panel">
          <h2>Details</h2>
          <dl class="facts">
            <dt>Email</dt><dd>{{ p.email }}</dd>
            <dt>Phone</dt><dd>{{ p.phone || '—' }}</dd>
            <dt>City</dt><dd>{{ p.city || '—' }}</dd>
            <dt>Experience</dt><dd>{{ p.yearsExperience !== null ? p.yearsExperience + ' year(s)' : '—' }}</dd>
            <dt>Education</dt><dd>{{ p.educationLevel ? label(p.educationLevel) : '—' }}</dd>
            <dt>LinkedIn</dt>
            <dd>@if (p.linkedinUrl) { <a [href]="p.linkedinUrl" target="_blank" rel="noopener noreferrer">Open profile</a> } @else { — }</dd>
            <dt>Updated</dt><dd>{{ p.updatedAt | date: 'mediumDate' }}</dd>
          </dl>
        </mat-card>
      </div>
    }`,
})
export class CandidateViewPage implements OnInit {
  readonly id = input.required<string>();
  private readonly api = inject(AccountApi);
  protected readonly label = labelOf;
  protected readonly profile = signal<CandidateProfile | null>(null);
  protected readonly skills = signal<string[]>([]);
  protected readonly loading = signal(true);
  protected readonly error = signal<string | null>(null);

  ngOnInit(): void {
    this.api.candidateProfile(+this.id()).subscribe({
      next: (p) => {
        this.profile.set(p);
        this.skills.set((p.skills ?? '').split(',').map((s) => s.trim()).filter(Boolean));
        this.loading.set(false);
      },
      error: (e) => {
        this.error.set(errorMessage(e));
        this.loading.set(false);
      },
    });
  }
}
