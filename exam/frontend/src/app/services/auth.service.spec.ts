import { TestBed } from '@angular/core/testing';
import { AuthService } from './auth.service';
 
describe('AuthService', () => {
  beforeEach(() => {
    sessionStorage.clear();
    TestBed.configureTestingModule({});
  });
 
  it('should start logged out', () => {
    const auth = TestBed.inject(AuthService);
 
    expect(auth.isLoggedIn()).toBe(false);
    expect(auth.user()).toBeNull();
  });
 
  it('login() should remember user and role', () => {
    const auth = TestBed.inject(AuthService);
 
    auth.login('jan', 'KLANT');
 
    expect(auth.isLoggedIn()).toBe(true);
    expect(auth.user()).toEqual({ id: 'jan', role: 'KLANT' });
    expect(auth.hasRole('KLANT')).toBe(true);
  });
 
  it('should restore the user from sessionStorage after a refresh', () => {
    TestBed.inject(AuthService).login('jan', 'KLANT');
    TestBed.resetTestingModule();
 
    const auth = TestBed.inject(AuthService);
 
    expect(auth.user()).toEqual({ id: 'jan', role: 'KLANT' });
  });
 
  it('should forget a broken value in sessionStorage', () => {
    sessionStorage.setItem('maaltijdboxen-user', 'geen json');
 
    const auth = TestBed.inject(AuthService);
 
    expect(auth.user()).toBeNull();
    expect(sessionStorage.getItem('maaltijdboxen-user')).toBeNull();
  });
 
  it('logout() should forget the user', () => {
    const auth = TestBed.inject(AuthService);
    auth.login('jan', 'KLANT');
 
    auth.logout();
 
    expect(auth.isLoggedIn()).toBe(false);
    expect(auth.hasRole('KLANT')).toBe(false);
  });
});