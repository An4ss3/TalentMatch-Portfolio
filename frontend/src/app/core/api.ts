import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

import { environment } from '../../environments/environment';
import { toParams } from './http';
import {
  AppNotification, ApplicationDetail, ApplicationStatus, ApplicationSummary, AuditLog, CandidateProfile, Dashboard,
  Interview, InterviewRequest, JobOffer, JobOfferRequest, JobStatus, Page, Role, User,
} from './models';

/** Query parameters accepted by the paginated list endpoints. */
export type Query = Record<string, string | number | boolean | null | undefined>;

const API = environment.apiUrl;

// One small service per REST resource. All HTTP calls of the application live in this file.

@Injectable({ providedIn: 'root' })
export class AccountApi {
  private readonly http = inject(HttpClient);

  update(body: { firstName: string; lastName: string; phone: string | null }): Observable<User> {
    return this.http.put<User>(`${API}/me`, body);
  }

  changePassword(currentPassword: string, newPassword: string): Observable<void> {
    return this.http.patch<void>(`${API}/me/password`, { currentPassword, newPassword });
  }

  myProfile(): Observable<CandidateProfile> {
    return this.http.get<CandidateProfile>(`${API}/me/candidate-profile`);
  }

  updateMyProfile(body: Partial<CandidateProfile>): Observable<CandidateProfile> {
    return this.http.put<CandidateProfile>(`${API}/me/candidate-profile`, body);
  }

  candidateProfile(userId: number): Observable<CandidateProfile> {
    return this.http.get<CandidateProfile>(`${API}/candidates/${userId}/profile`);
  }
}

@Injectable({ providedIn: 'root' })
export class UsersApi {
  private readonly http = inject(HttpClient);

  search(query: Query): Observable<Page<User>> {
    return this.http.get<Page<User>>(`${API}/users`, { params: toParams(query) });
  }

  create(body: { email: string; password: string; firstName: string; lastName: string; phone: string | null; role: Role }):
    Observable<User> {
    return this.http.post<User>(`${API}/users`, body);
  }

  update(id: number, body: { email: string; firstName: string; lastName: string; phone: string | null }): Observable<User> {
    return this.http.put<User>(`${API}/users/${id}`, body);
  }

  setActive(id: number, active: boolean): Observable<User> {
    return this.http.patch<User>(`${API}/users/${id}/active`, { active });
  }
}

@Injectable({ providedIn: 'root' })
export class JobsApi {
  private readonly http = inject(HttpClient);

  search(query: Query): Observable<Page<JobOffer>> {
    return this.http.get<Page<JobOffer>>(`${API}/jobs`, { params: toParams(query) });
  }

  get(id: number): Observable<JobOffer> {
    return this.http.get<JobOffer>(`${API}/jobs/${id}`);
  }

  create(body: JobOfferRequest): Observable<JobOffer> {
    return this.http.post<JobOffer>(`${API}/jobs`, body);
  }

  update(id: number, body: JobOfferRequest): Observable<JobOffer> {
    return this.http.put<JobOffer>(`${API}/jobs/${id}`, body);
  }

  changeStatus(id: number, status: JobStatus): Observable<JobOffer> {
    return this.http.patch<JobOffer>(`${API}/jobs/${id}/status`, { status });
  }

  delete(id: number): Observable<void> {
    return this.http.delete<void>(`${API}/jobs/${id}`);
  }
}

@Injectable({ providedIn: 'root' })
export class ApplicationsApi {
  private readonly http = inject(HttpClient);

  apply(jobOfferId: number, coverLetter: string | null): Observable<ApplicationDetail> {
    return this.http.post<ApplicationDetail>(`${API}/applications`, { jobOfferId, coverLetter });
  }

  search(query: Query): Observable<Page<ApplicationSummary>> {
    return this.http.get<Page<ApplicationSummary>>(`${API}/applications`, { params: toParams(query) });
  }

  get(id: number): Observable<ApplicationDetail> {
    return this.http.get<ApplicationDetail>(`${API}/applications/${id}`);
  }

  changeStatus(id: number, status: ApplicationStatus, comment: string | null): Observable<ApplicationDetail> {
    return this.http.patch<ApplicationDetail>(`${API}/applications/${id}/status`, { status, comment });
  }
}

@Injectable({ providedIn: 'root' })
export class InterviewsApi {
  private readonly http = inject(HttpClient);

  search(query: Query): Observable<Page<Interview>> {
    return this.http.get<Page<Interview>>(`${API}/interviews`, { params: toParams(query) });
  }

  schedule(applicationId: number, body: InterviewRequest): Observable<Interview> {
    return this.http.post<Interview>(`${API}/applications/${applicationId}/interviews`, body);
  }

  reschedule(id: number, body: InterviewRequest): Observable<Interview> {
    return this.http.put<Interview>(`${API}/interviews/${id}`, body);
  }

  complete(id: number, rating: number, feedback: string): Observable<Interview> {
    return this.http.patch<Interview>(`${API}/interviews/${id}/complete`, { rating, feedback });
  }

  cancel(id: number): Observable<Interview> {
    return this.http.patch<Interview>(`${API}/interviews/${id}/cancel`, {});
  }
}

@Injectable({ providedIn: 'root' })
export class NotificationsApi {
  private readonly http = inject(HttpClient);

  list(query: Query): Observable<Page<AppNotification>> {
    return this.http.get<Page<AppNotification>>(`${API}/notifications`, { params: toParams(query) });
  }

  unreadCount(): Observable<{ count: number }> {
    return this.http.get<{ count: number }>(`${API}/notifications/unread-count`);
  }

  markRead(id: number): Observable<AppNotification> {
    return this.http.patch<AppNotification>(`${API}/notifications/${id}/read`, {});
  }

  markAllRead(): Observable<{ updated: number }> {
    return this.http.patch<{ updated: number }>(`${API}/notifications/read-all`, {});
  }

  delete(id: number): Observable<void> {
    return this.http.delete<void>(`${API}/notifications/${id}`);
  }
}

@Injectable({ providedIn: 'root' })
export class AuditApi {
  private readonly http = inject(HttpClient);

  search(query: Query): Observable<Page<AuditLog>> {
    return this.http.get<Page<AuditLog>>(`${API}/audit-logs`, { params: toParams(query) });
  }
}

@Injectable({ providedIn: 'root' })
export class DashboardApi {
  private readonly http = inject(HttpClient);

  get(): Observable<Dashboard> {
    return this.http.get<Dashboard>(`${API}/dashboard`);
  }
}
