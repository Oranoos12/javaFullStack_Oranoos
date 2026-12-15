import { TestBed } from '@angular/core/testing';
import { ActivatedRouteSnapshot, Router, RouterStateSnapshot, UrlTree, provideRouter } from '@angular/router';
import { AuthService } from '../services/auth.service';
import { authGuard, roleGuard } from './auth.guard';
 
describe('guards', () => {
  const state = {} as RouterStateSnapshot;
 
  function routeWithRole(role: string): ActivatedRouteSnapshot {
    return { data: { role } } as unknown as ActivatedRouteSnapshot;
  }
 
  beforeEach(() => {
    sessionStorage.clear();
    TestBed.configureTestingModule({ providers: [provideRouter([])] });
  });
 
  it('authGuard should send a visitor to /login', () => {
    const result = TestBed.runInInjectionContext(() => authGuard({} as ActivatedRouteSnapshot, state));
 
    expect(result).toEqual(TestBed.inject(Router).createUrlTree(['/login']));
  });
 
  it('authGuard should let a logged in klant pass', () => {
    TestBed.inject(AuthService).login('jan', 'KLANT');
 
    const result = TestBed.runInInjectionContext(() => authGuard({} as ActivatedRouteSnapshot, state));
 
    expect(result).toBe(true);
  });
 
  it('roleGuard should let a klant open a KLANT page', () => {
    TestBed.inject(AuthService).login('jan', 'KLANT');
 
    const result = TestBed.runInInjectionContext(() => roleGuard(routeWithRole('KLANT'), state));
 
    expect(result).toBe(true);
  });
 
  it('roleGuard should send a user without the role back to the welcome page', () => {
    const result = TestBed.runInInjectionContext(() => roleGuard(routeWithRole('KLANT'), state));
 
    expect(result instanceof UrlTree).toBe(true);
    expect((result as UrlTree).toString()).toBe('/');
  });
});