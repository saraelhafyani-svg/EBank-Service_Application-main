import { TestBed } from '@angular/core/testing';
import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Router } from '@angular/router';
import { Auth } from './auth';
import { authInterceptor } from './auth.interceptor';
import { API } from './config';

describe('authInterceptor', () => {
  const auth = { accessToken: 'abc', logout: vi.fn() };
  const router = { navigate: vi.fn() };
  let client: HttpClient;
  let http: HttpTestingController;

  beforeEach(() => {
    vi.clearAllMocks();
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(withInterceptors([authInterceptor])), provideHttpClientTesting(),
        { provide: Auth, useValue: auth }, { provide: Router, useValue: router }
      ]
    });
    client = TestBed.inject(HttpClient);
    http = TestBed.inject(HttpTestingController);
  });

  it('sends the token to the gateway only', () => {
    client.get(`${API}/accounts`).subscribe();
    client.get('https://example.com/').subscribe();
    expect(http.expectOne(`${API}/accounts`).request.headers.get('Authorization')).toBe('Bearer abc');
    expect(http.expectOne('https://example.com/').request.headers.has('Authorization')).toBe(false);
  });

  it('returns to the login page when the token is refused', () => {
    client.get(`${API}/accounts`).subscribe({ error: () => undefined });
    http.expectOne(`${API}/accounts`).flush('', { status: 401, statusText: 'Unauthorized' });
    expect(auth.logout).toHaveBeenCalled();
    expect(router.navigate).toHaveBeenCalledWith(['/login']);
  });
});
