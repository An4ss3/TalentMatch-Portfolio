import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';

import { environment } from '../../../environments/environment';
import { AuthService } from '../../core/auth.service';
import { ApplicationDetail, Role } from '../../core/models';
import { ApplicationDetailPage } from './application-detail';

function detail(overrides: Partial<ApplicationDetail>): ApplicationDetail {
  return {
    application: {
      id: 12, status: 'INTERVIEW', submittedAt: '2026-11-01T10:00:00Z', updatedAt: '2026-11-02T10:00:00Z', candidateId: 7,
      candidateName: 'Omar Tazi', candidateEmail: 'omar@x.local', jobOfferId: 1, jobReference: 'JOB-1', jobTitle: 'Java Dev',
      jobStatus: 'PUBLISHED', recruiterId: 2, recruiterName: 'Sara Benali',
    },
    coverLetter: null,
    history: [{ fromStatus: null, toStatus: 'SUBMITTED', comment: null, changedById: 7, changedByName: 'Omar Tazi', changedAt: '' }],
    interviews: [],
    allowedTransitions: [],
    canScheduleInterview: false,
    ...overrides,
  };
}

async function render(role: Role, userId: number, data: ApplicationDetail): Promise<ComponentFixture<ApplicationDetailPage>> {
  TestBed.configureTestingModule({
    imports: [ApplicationDetailPage],
    providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
  });
  const auth = TestBed.inject(AuthService);
  auth.updateUser({ id: userId, email: 'u@x.local', firstName: 'U', lastName: 'X', phone: null, role, active: true, createdAt: '' });
  const fixture = TestBed.createComponent(ApplicationDetailPage);
  fixture.componentRef.setInput('id', '12');
  fixture.detectChanges();
  TestBed.inject(HttpTestingController).expectOne(`${environment.apiUrl}/applications/12`).flush(data);
  await fixture.whenStable();
  fixture.detectChanges();
  return fixture;
}

function buttons(fixture: ComponentFixture<unknown>): string[] {
  return Array.from((fixture.nativeElement as HTMLElement).querySelectorAll('button')).map((b) => b.textContent?.trim() ?? '');
}

describe('ApplicationDetailPage actions', () => {
  it('shows only the transitions allowed by the backend for a recruiter', async () => {
    const fixture = await render('RECRUITER', 2, detail({ allowedTransitions: ['ACCEPTED', 'REJECTED'], canScheduleInterview: true }));
    const labels = buttons(fixture).join('|');
    expect(labels).toContain('Accept');
    expect(labels).toContain('Reject');
    expect(labels).toContain('Schedule interview');
    expect(labels).not.toContain('Withdraw');
  });

  it('offers only withdrawal to a candidate and no candidate profile link', async () => {
    const fixture = await render('CANDIDATE', 7, detail({ allowedTransitions: ['WITHDRAWN'] }));
    const labels = buttons(fixture).join('|');
    expect(labels).toContain('Withdraw my application');
    expect(labels).not.toContain('Accept');
    expect(labels).not.toContain('Schedule interview');
    expect((fixture.nativeElement as HTMLElement).textContent).not.toContain('View profile');
  });

  it('gives an administrator a read-only view', async () => {
    const fixture = await render('ADMIN', 1, detail({ allowedTransitions: [] }));
    const labels = buttons(fixture).filter((l) => l !== '');
    expect(labels).toEqual([]);
  });
});
