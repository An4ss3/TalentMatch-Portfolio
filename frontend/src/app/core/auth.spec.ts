import { HttpErrorResponse, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { HttpClient } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { ActivatedRouteSnapshot, Router, RouterStateSnapshot, UrlTree, provideRouter } from '@angular/router';

import { environment } from '../../environments/environment';
import { AuthService } from './auth.service';
import { authInterceptor, errorMessage, roleGuard } from './http';
import { User } from './models';

const API = environment.apiUrl;
const USER: User = {
  id: 2, email: 'sara@x.local', firstName: 'Sara', lastName: 'B', phone: null, role: 'RECRUITER', active: true, createdAt: '',
};

function login(http: HttpTestingController, auth: AuthService, expiresInMs = 3600_000): void {
  auth.login('sara@x.local', 'Demo@2026').subscribe();
  http.expectOne(`${API}/auth/login`).flush({
    accessToken: 'jwt-token', tokenType: 'Bearer', expiresAt: new Date(Date.now() + expiresInMs).toISOString(), user: USER,
  });
}

describe('authentication core', () => {
  let http: HttpTestingController;
  let auth: AuthService;

  beforeEach(() => {
    sessionStorage.clear();
    TestBed.configureTestingModule({
      providers: [provideRouter([]), provideHttpClient(withInterceptors([authInterceptor])), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpTestingController);
    auth = TestBed.inject(AuthService);
  });

  afterEach(() => http.verify());

  it('stores the token and the user after login', () => {
    login(http, auth);
    expect(auth.token).toBe('jwt-token');
    expect(auth.user()?.email).toBe('sara@x.local');
    expect(auth.hasRole('RECRUITER')).toBe(true);
    expect(auth.hasRole('ADMIN')).toBe(false);
  });

  it('ignores an expired token', () => {
    login(http, auth, -1000);
    expect(auth.token).toBeNull();
  });

  it('adds the bearer header to API calls only', () => {
    login(http, auth);
    const client = TestBed.inject(HttpClient);
    client.get(`${API}/jobs`).subscribe();
    client.get('https://example.org/data').subscribe();
    expect(http.expectOne(`${API}/jobs`).request.headers.get('Authorization')).toBe('Bearer jwt-token');
    expect(http.expectOne('https://example.org/data').request.headers.has('Authorization')).toBe(false);
  });

  it('logs out and redirects to login on 401 from the API', () => {
    login(http, auth);
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    TestBed.inject(HttpClient).get(`${API}/dashboard`).subscribe({ error: () => undefined });
    http.expectOne(`${API}/dashboard`).flush({ detail: 'expired' }, { status: 401, statusText: 'Unauthorized' });
    expect(auth.isLoggedIn()).toBe(false);
    expect(sessionStorage.getItem('tm.token')).toBeNull();
    expect(navigate).toHaveBeenCalledWith(['/login'], expect.objectContaining({ queryParams: expect.objectContaining({ expired: 1 }) }));
  });

  it('does not treat a failed login as an expired session', () => {
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigate');
    auth.login('sara@x.local', 'bad').subscribe({ error: () => undefined });
    http.expectOne(`${API}/auth/login`).flush({ detail: 'Invalid email or password' }, { status: 401, statusText: 'Unauthorized' });
    expect(navigate).not.toHaveBeenCalled();
  });

  it('roleGuard allows matching roles and redirects the others', () => {
    login(http, auth);
    const run = (roles: string[]) => TestBed.runInInjectionContext(() =>
      roleGuard({ data: { roles } } as unknown as ActivatedRouteSnapshot, {} as RouterStateSnapshot));
    expect(run(['RECRUITER'])).toBe(true);
    expect(run(['ADMIN'])).toBeInstanceOf(UrlTree);
  });

  it('builds readable error messages from ProblemDetail responses', () => {
    const problem = (status: number, body: unknown) => new HttpErrorResponse({ status, error: body });
    expect(errorMessage(problem(409, { detail: 'You have already applied to this job offer' })))
      .toBe('You have already applied to this job offer');
    expect(errorMessage(problem(400, { detail: 'x', fieldErrors: { email: 'must be a well-formed email address' } })))
      .toBe('must be a well-formed email address');
    expect(errorMessage(problem(0, null))).toContain('Cannot reach the server');
  });
});
