// TypeScript mirrors of the backend DTOs (backend/src/main/java/com/talentmatch/**/dto).

export type Role = 'ADMIN' | 'RECRUITER' | 'CANDIDATE';
export type JobStatus = 'DRAFT' | 'PUBLISHED' | 'CLOSED';
export type ContractType = 'CDI' | 'CDD' | 'INTERNSHIP' | 'FREELANCE';
export type WorkMode = 'ONSITE' | 'HYBRID' | 'REMOTE';
export type ApplicationStatus = 'SUBMITTED' | 'IN_REVIEW' | 'INTERVIEW' | 'ACCEPTED' | 'REJECTED' | 'WITHDRAWN';
export type InterviewStatus = 'SCHEDULED' | 'COMPLETED' | 'CANCELLED';
export type InterviewType = 'ONSITE' | 'VIDEO' | 'PHONE';
export type EducationLevel = 'BAC' | 'BAC_PLUS_2' | 'BAC_PLUS_3' | 'BAC_PLUS_5' | 'DOCTORATE';

export const CONTRACT_TYPES: ContractType[] = ['CDI', 'CDD', 'INTERNSHIP', 'FREELANCE'];
export const WORK_MODES: WorkMode[] = ['ONSITE', 'HYBRID', 'REMOTE'];
export const JOB_STATUSES: JobStatus[] = ['DRAFT', 'PUBLISHED', 'CLOSED'];
export const APPLICATION_STATUSES: ApplicationStatus[] =
  ['SUBMITTED', 'IN_REVIEW', 'INTERVIEW', 'ACCEPTED', 'REJECTED', 'WITHDRAWN'];
export const INTERVIEW_STATUSES: InterviewStatus[] = ['SCHEDULED', 'COMPLETED', 'CANCELLED'];
export const INTERVIEW_TYPES: InterviewType[] = ['VIDEO', 'ONSITE', 'PHONE'];
export const EDUCATION_LEVELS: EducationLevel[] = ['BAC', 'BAC_PLUS_2', 'BAC_PLUS_3', 'BAC_PLUS_5', 'DOCTORATE'];
export const ROLES: Role[] = ['ADMIN', 'RECRUITER', 'CANDIDATE'];

export interface Page<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

/** RFC 9457 ProblemDetail returned by the backend for every error. */
export interface Problem {
  title?: string;
  status?: number;
  detail?: string;
  fieldErrors?: Record<string, string>;
}

export interface User {
  id: number;
  email: string;
  firstName: string;
  lastName: string;
  phone: string | null;
  role: Role;
  active: boolean;
  createdAt: string;
}

export interface AuthResponse {
  accessToken: string;
  tokenType: string;
  expiresAt: string;
  user: User;
}

export interface CandidateProfile {
  userId: number;
  firstName: string;
  lastName: string;
  email: string;
  phone: string | null;
  headline: string | null;
  summary: string | null;
  skills: string | null;
  yearsExperience: number | null;
  educationLevel: EducationLevel | null;
  city: string | null;
  linkedinUrl: string | null;
  updatedAt: string;
}

export interface JobOffer {
  id: number;
  reference: string;
  title: string;
  description: string;
  department: string | null;
  location: string;
  contractType: ContractType;
  workMode: WorkMode;
  salaryMin: number | null;
  salaryMax: number | null;
  positions: number;
  deadline: string | null;
  status: JobStatus;
  publishedAt: string | null;
  recruiterId: number;
  recruiterName: string;
  openForApplications: boolean;
  createdAt: string;
  updatedAt: string;
}

export interface JobOfferRequest {
  title: string;
  description: string;
  department: string | null;
  location: string;
  contractType: ContractType;
  workMode: WorkMode;
  salaryMin: number | null;
  salaryMax: number | null;
  positions: number;
  deadline: string | null;
}

export interface ApplicationSummary {
  id: number;
  status: ApplicationStatus;
  submittedAt: string;
  updatedAt: string;
  candidateId: number;
  candidateName: string;
  candidateEmail: string;
  jobOfferId: number;
  jobReference: string;
  jobTitle: string;
  jobStatus: JobStatus;
  recruiterId: number;
  recruiterName: string;
}

export interface HistoryEntry {
  fromStatus: ApplicationStatus | null;
  toStatus: ApplicationStatus;
  comment: string | null;
  changedById: number;
  changedByName: string;
  changedAt: string;
}

export interface Interview {
  id: number;
  applicationId: number;
  jobOfferId: number;
  jobReference: string;
  jobTitle: string;
  candidateId: number;
  candidateName: string;
  interviewerId: number;
  interviewerName: string;
  scheduledAt: string;
  durationMinutes: number;
  type: InterviewType;
  locationOrLink: string | null;
  status: InterviewStatus;
  rating: number | null;
  feedback: string | null;
}

export interface InterviewRequest {
  scheduledAt: string;
  durationMinutes: number;
  type: InterviewType;
  locationOrLink: string | null;
}

export interface ApplicationDetail {
  application: ApplicationSummary;
  coverLetter: string | null;
  history: HistoryEntry[];
  interviews: Interview[];
  allowedTransitions: ApplicationStatus[];
  canScheduleInterview: boolean;
}

export interface AppNotification {
  id: number;
  type: string;
  message: string;
  link: string | null;
  read: boolean;
  createdAt: string;
}

export interface AuditLog {
  id: number;
  actorId: number | null;
  actorName: string;
  action: string;
  entityType: string;
  entityId: number | null;
  details: string | null;
  createdAt: string;
}

export interface Dashboard {
  role: Role;
  indicators: { key: string; label: string; value: number }[];
  charts: { key: string; label: string; type: 'bar' | 'doughnut' | 'line'; points: { label: string; value: number }[] }[];
  generatedAt: string;
}

/** Turns an enum value such as IN_REVIEW into "In review". */
export function labelOf(value: string | null | undefined): string {
  if (!value) {
    return '';
  }
  const special: Record<string, string> = {
    CDI: 'CDI', CDD: 'CDD', BAC: 'Bac', BAC_PLUS_2: 'Bac+2', BAC_PLUS_3: 'Bac+3', BAC_PLUS_5: 'Bac+5',
  };
  if (special[value]) {
    return special[value];
  }
  const text = value.replace(/_/g, ' ').toLowerCase();
  return text.charAt(0).toUpperCase() + text.slice(1);
}
