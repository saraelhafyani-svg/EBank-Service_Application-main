import { TestBed } from '@angular/core/testing';
import { ActivatedRouteSnapshot, RouterStateSnapshot, UrlTree, provideRouter } from '@angular/router';
import { Auth } from './auth';
import { loggedIn, withRole } from './guards';

describe('guards', () => {
  const run = (guard: typeof loggedIn, logged: boolean, roles: string[]) => {
    TestBed.configureTestingModule({
      providers: [provideRouter([]), {
        provide: Auth, useValue: { loggedIn: () => logged, hasRole: (r: string) => roles.includes(r) }
      }]
    });
    const result = TestBed.runInInjectionContext(() =>
      guard({} as ActivatedRouteSnapshot, {} as RouterStateSnapshot));
    return result instanceof UrlTree ? result.toString() : result;
  };

  it('sends a visitor to the login page', () => expect(run(loggedIn, false, [])).toBe('/login'));
  it('lets the right role in', () => expect(run(withRole('ADVISOR'), true, ['ADVISOR'])).toBe(true));
  it('sends the wrong role to its accounts', () => expect(run(withRole('ADVISOR'), true, ['CLIENT'])).toBe('/accounts'));
});
