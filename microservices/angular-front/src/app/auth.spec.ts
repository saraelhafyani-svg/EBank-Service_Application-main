import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Auth } from './auth';
import { KEYCLOAK_TOKEN } from './config';

export function fakeToken(roles: string[], secondsLeft = 300): string {
  const payload = { exp: Date.now() / 1000 + secondsLeft, preferred_username: 'client1', realm_access: { roles } };
  return `h.${btoa(JSON.stringify(payload))}.s`;
}

describe('Auth', () => {
  let auth: Auth;
  let http: HttpTestingController;

  beforeEach(() => {
    sessionStorage.clear();
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    auth = TestBed.inject(Auth);
    http = TestBed.inject(HttpTestingController);
  });
  afterEach(() => auth.logout());

  it('reads the user and roles from the token', async () => {
    const done = auth.login('client1', 'secret');
    const request = http.expectOne(KEYCLOAK_TOKEN);
    expect(request.request.body).toContain('grant_type=password');
    request.flush({ access_token: fakeToken(['CLIENT']) });
    await done;

    expect(auth.loggedIn()).toBe(true);
    expect(auth.username()).toBe('client1');
    expect(auth.hasRole('CLIENT')).toBe(true);
    expect(auth.hasRole('ADVISOR')).toBe(false);
  });

  it('forgets everything on logout', async () => {
    const done = auth.login('client1', 'secret');
    http.expectOne(KEYCLOAK_TOKEN).flush({ access_token: fakeToken(['CLIENT']), refresh_token: 'r' });
    await done;
    auth.logout();

    expect(auth.accessToken).toBeNull();
    expect(sessionStorage.length).toBe(0);
  });
});
